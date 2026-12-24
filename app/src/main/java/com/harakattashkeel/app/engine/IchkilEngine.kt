package com.harakattashkeel.app.engine

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import com.harakattashkeel.app.model.ProcessProgress
import com.harakattashkeel.app.model.ProcessResult
import com.harakattashkeel.app.model.SuggestionOption
import com.harakattashkeel.app.model.TashkeelMode
import com.harakattashkeel.app.model.WordToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.LongBuffer
import kotlin.math.round

class IchkilEngine(private val context: Context) {

    private val mutex = Mutex()
    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var sym2id: Map<Char, Long> = emptyMap()
    private var unkId: Long = 1L
    private var numTags: Int = 16
    private var maxSeqLen: Int = 1024
    private var inputName: String = "input_ids"
    private var outputName: String = "logits"

    @Volatile
    var isReady: Boolean = false
        private set

    var modelVersion: String = "0.3.0"
        private set

    suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        if (isReady && session != null) return@withContext
        mutex.withLock {
            if (isReady && session != null) return@withLock

            val modelDir = File(context.filesDir, "ichkil").apply { mkdirs() }
            val modelFile = File(modelDir, "model.onnx")
            if (!modelFile.exists() || modelFile.length() < 1_000_000L) {
                context.assets.open("model.onnx").use { input ->
                    modelFile.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                }
            }

            val configText = context.assets.open("config.json").bufferedReader().use { it.readText() }
            val root = Json.parseToJsonElement(configText).jsonObject
            numTags = root["num_tags"]?.jsonPrimitive?.int ?: 16
            maxSeqLen = root["max_seq_len"]?.jsonPrimitive?.int ?: 1024
            modelVersion = root["version"]?.jsonPrimitive?.content ?: "0.3.0"

            val symObj = root["sym2id"]?.jsonObject ?: error("Invalid config.json: missing sym2id")
            val parsedMap = HashMap<Char, Long>(symObj.size)
            for ((k, v) in symObj) {
                val id = v.jsonPrimitive.int.toLong()
                if (k == "<unk>") {
                    unkId = id
                } else if (k.length == 1) {
                    parsedMap[k[0]] = id
                }
            }
            sym2id = parsedMap

            val ortEnv = OrtEnvironment.getEnvironment()
            val opts = OrtSession.SessionOptions().apply {
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                setIntraOpNumThreads(minOf(4, Runtime.getRuntime().availableProcessors().coerceAtLeast(1)))
            }
            val ortSession = ortEnv.createSession(modelFile.absolutePath, opts)
            inputName = ortSession.inputNames.firstOrNull() ?: "input_ids"
            outputName = ortSession.outputNames.firstOrNull() ?: "logits"

            env = ortEnv
            session = ortSession
            isReady = true
        }
    }

    suspend fun process(
        text: String,
        mode: TashkeelMode,
        lastMark: Boolean,
        onProgress: ((ProcessProgress) -> Unit)? = null
    ): ProcessResult = withContext(Dispatchers.Default) {
        if (text.isBlank()) {
            return@withContext ProcessResult(mode = mode, lines = emptyList(), plainText = "")
        }

        if (mode == TashkeelMode.STRIP) {
            return@withContext ProcessResult(
                mode = mode,
                lines = emptyList(),
                plainText = ArabicTextUtils.stripAllHarakat(text),
                engineLabel = "ichkil-onnx"
            )
        }

        if (mode == TashkeelMode.NORMALIZE) {
            return@withContext ProcessResult(
                mode = mode,
                lines = emptyList(),
                plainText = ArabicTextUtils.normalizeArabicText(text),
                engineLabel = "ichkil-onnx"
            )
        }

        ensureInitialized()

        val reduced = mode == TashkeelMode.REDUCED
        val rawLines = text.split(Regex("\\r?\\n"))
        val totalWork = rawLines.count { it.isNotBlank() }.coerceAtLeast(1)
        val includeTokens = totalWork <= 120
        val maxChunkLen = (maxSeqLen - 64).coerceIn(200, 800)

        val resultLines = mutableListOf<List<WordToken>>()
        val plainLines = mutableListOf<String>()
        var doneWork = 0

        val mdRegex = Regex("^(\\s*(?:#{1,6}\\s+|[-*+]\\s+|\\>\\s+))(.*)$")

        for (line in rawLines) {
            if (line.isBlank()) {
                if (includeTokens) resultLines.add(emptyList())
                plainLines.add("")
                continue
            }

            val mdMatch = mdRegex.find(line)
            val mdPrefix = mdMatch?.groupValues?.get(1) ?: ""
            val textPart = mdMatch?.groupValues?.get(2) ?: line

            if (textPart.isBlank()) {
                val trimmed = line.trimEnd()
                if (includeTokens) resultLines.add(listOf(WordToken(chosen = trimmed, suggest = listOf(trimmed))))
                plainLines.add(line)
                doneWork++
                onProgress?.invoke(ProcessProgress("ichkil", doneWork, totalWork, (doneWork * 100) / totalWork))
                continue
            }

            val subChunks = ArabicTextUtils.splitLongLine(textPart, maxChunkLen)
            val lineTokens = mutableListOf<WordToken>()
            val plainParts = mutableListOf<String>()

            for (chunk in subChunks) {
                if (chunk.isBlank()) {
                    plainParts.add(chunk)
                    continue
                }
                val chunkTokens = analyzeChunk(chunk, lastMark = lastMark, reduced = reduced)
                if (includeTokens) lineTokens.addAll(chunkTokens)
                plainParts.add(chunkTokens.joinToString(" ") { it.chosen })
            }

            plainLines.add(mdPrefix + plainParts.joinToString(" ").replace(Regex("\\s{2,}"), " "))
            if (includeTokens) {
                if (mdPrefix.isNotEmpty()) {
                    val pref = mdPrefix.trimEnd()
                    resultLines.add(listOf(WordToken(chosen = pref, suggest = listOf(pref))) + lineTokens)
                } else {
                    resultLines.add(lineTokens)
                }
            }

            doneWork++
            onProgress?.invoke(ProcessProgress("ichkil", doneWork, totalWork, (doneWork * 100) / totalWork))
        }

        ProcessResult(
            mode = mode,
            lines = if (includeTokens) resultLines else emptyList(),
            plainText = plainLines.joinToString("\n"),
            largeFileMode = !includeTokens,
            engineLabel = "ichkil-onnx"
        )
    }

    private suspend fun analyzeChunk(
        chunk: String,
        lastMark: Boolean,
        reduced: Boolean
    ): List<WordToken> {
        val base = ArabicTextUtils.normalizeForIchkil(chunk)
        if (base.isEmpty()) return emptyList()

        val chars = base.toCharArray()
        val ids = LongArray(chars.size) { idx -> sym2id[chars[idx]] ?: unkId }

        val logitsArray = mutex.withLock {
            val ortEnv = env ?: error("Ichkil environment not initialized")
            val ortSession = session ?: error("Ichkil session not initialized")
            OnnxTensor.createTensor(ortEnv, LongBuffer.wrap(ids), longArrayOf(1L, ids.size.toLong())).use { input ->
                ortSession.run(mapOf(inputName to input)).use { outputs ->
                    val outTensor = outputs.get(outputName).orElse(outputs[0]) as OnnxTensor
                    val buf = outTensor.floatBuffer
                    val arr = FloatArray(buf.remaining())
                    buf.get(arr)
                    arr
                }
            }
        }

        val tokens = mutableListOf<WordToken>()
        var i = 0
        while (i < chars.size) {
            if (chars[i].isWhitespace()) {
                i++
                continue
            }
            val start = i
            while (i < chars.size && !chars[i].isWhitespace()) i++

            val entries = ArrayList<ArabicTextUtils.CharEntry>(i - start)
            var minProb = 1.0
            var arCount = 0

            for (pos in start until i) {
                val ch = chars[pos]
                if (!ArabicTextUtils.isIchkilArabicLetter(ch)) {
                    entries.add(ArabicTextUtils.CharEntry(ch, false, "", 1.0, emptyList()))
                    continue
                }
                arCount++
                val offset = pos * numTags
                if (offset + numTags > logitsArray.size) {
                    entries.add(ArabicTextUtils.CharEntry(ch, true, "", 1.0, emptyList()))
                    continue
                }

                val probs = ArabicTextUtils.softmax(logitsArray, offset, numTags)
                val ranked = (0 until numTags)
                    .map { k -> k to probs[k] }
                    .sortedByDescending { it.second }

                val (bestK, bestP) = ranked[0]
                val bestCombo = ArabicTextUtils.LABEL_TO_COMBO.getOrElse(bestK) { "" }
                if (bestP < minProb) minProb = bestP

                val alts = mutableListOf<ArabicTextUtils.CharAlt>()
                for (r in 1 until minOf(4, ranked.size)) {
                    val (candK, candP) = ranked[r]
                    if (candP >= ArabicTextUtils.ALT_PROB_THRESHOLD && candK != 0) {
                        val combo = ArabicTextUtils.LABEL_TO_COMBO.getOrElse(candK) { "" }
                        if (combo != bestCombo) {
                            alts.add(ArabicTextUtils.CharAlt(combo, candP))
                        }
                    }
                }
                entries.add(ArabicTextUtils.CharEntry(ch, true, bestCombo, bestP, alts))
            }

            val rawChosen = buildString {
                for (e in entries) {
                    append(e.ch)
                    append(e.bestCombo)
                }
            }

            val transform: (String) -> String = { w ->
                var v = if (lastMark) w else ArabicTextUtils.stripLastMarkFromWord(w)
                if (reduced) v = ArabicTextUtils.reduceWordHarakat(v)
                v
            }

            val chosen = transform(rawChosen)
            val confidence = if (arCount > 0) round(minProb * 10000.0) / 10000.0 else 1.0
            val rawSuggestScores = if (arCount > 0) {
                ArabicTextUtils.buildWordSuggestions(entries, rawChosen, confidence)
            } else {
                listOf(SuggestionOption(rawChosen, 1.0))
            }

            val dedupedScores = mutableListOf<SuggestionOption>()
            val seen = mutableSetOf<String>()
            for (opt in rawSuggestScores) {
                val transformed = transform(opt.word)
                if (transformed.isNotEmpty() && seen.add(transformed)) {
                    dedupedScores.add(SuggestionOption(transformed, opt.probability))
                }
            }

            tokens.add(
                WordToken(
                    chosen = chosen,
                    suggest = dedupedScores.map { it.word },
                    suggestScores = dedupedScores,
                    confidence = confidence,
                    lowConf = arCount > 0 && confidence < ArabicTextUtils.AI_CONFIDENCE_THRESHOLD
                )
            )
        }
        return tokens
    }

    fun close() {
        runCatching { session?.close() }
        runCatching { env?.close() }
        session = null
        env = null
        isReady = false
    }
}
