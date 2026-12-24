package com.harakattashkeel.app.engine

import android.graphics.Bitmap
import android.util.Base64
import com.harakattashkeel.app.model.AiConfig
import com.harakattashkeel.app.model.AiProvider
import com.harakattashkeel.app.model.AiStats
import com.harakattashkeel.app.model.HybridAiMode
import com.harakattashkeel.app.model.ProcessProgress
import com.harakattashkeel.app.model.ProcessResult
import com.harakattashkeel.app.model.TashkeelMode
import com.harakattashkeel.app.model.WordToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

class AiApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val resolvedGeminiModels = ConcurrentHashMap<String, String>()

    suspend fun runHybridRepair(
        baseResult: ProcessResult,
        lastMark: Boolean,
        aiConfig: AiConfig,
        installId: String = "",
        onProgress: ((ProcessProgress) -> Unit)? = null
    ): ProcessResult = withContext(Dispatchers.IO) {
        val useFreeProxy = aiConfig.hybridAiMode == HybridAiMode.FREE_PROXY
        if (useFreeProxy) {
            val proxyUrl = aiConfig.proxyUrl.trim().trimEnd('/')
            require(proxyUrl.startsWith("https://") || proxyUrl.startsWith("http://")) {
                "Free AI proxy URL is not configured."
            }
        } else {
            require(aiConfig.apiKey.trim().isNotEmpty()) {
                "API Key is required for BYOK Hybrid AI Repair."
            }
        }

        data class RepairTarget(
            val lineIdx: Int,
            val tokIdx: Int,
            val word: String,
            val ctx: String
        )

        val hasTokens = baseResult.lines.isNotEmpty()
        val mutableLines = if (hasTokens) {
            baseResult.lines.map { it.toMutableList() }.toMutableList()
        } else {
            mutableListOf()
        }
        val splitPlainLines = if (!hasTokens) {
            baseResult.plainText.split(Regex("\\r?\\n")).map { line ->
                Regex("\\s+").splitToSequence(line).toMutableList()
            }.toMutableList()
        } else {
            null
        }

        val targets = mutableListOf<RepairTarget>()
        var totalWords = 0

        if (hasTokens) {
            for (lineIdx in mutableLines.indices) {
                val tokens = mutableLines[lineIdx]
                val rawWords = tokens.map { it.chosen }
                for (tokIdx in tokens.indices) {
                    val tok = tokens[tokIdx]
                    if (ArabicTextUtils.countArabicLetters(tok.chosen) > 0) totalWords++
                    if (ArabicTextUtils.needsAiRepair(tok, baseResult.mode)) {
                        val core = ArabicTextUtils.stripEdgePunctuation(tok.chosen).core.ifEmpty { tok.chosen }
                        targets.add(
                            RepairTarget(
                                lineIdx = lineIdx,
                                tokIdx = tokIdx,
                                word = core,
                                ctx = ArabicTextUtils.buildContextWindow(rawWords, tokIdx, 2)
                            )
                        )
                    }
                }
            }
        } else if (splitPlainLines != null) {
            for (lineIdx in splitPlainLines.indices) {
                val words = splitPlainLines[lineIdx]
                for (wi in words.indices) {
                    val w = words[wi]
                    if (ArabicTextUtils.countArabicLetters(w) > 0) totalWords++
                    if (ArabicTextUtils.needsAiRepair(w, baseResult.mode, null)) {
                        val core = ArabicTextUtils.stripEdgePunctuation(w).core.ifEmpty { w }
                        targets.add(
                            RepairTarget(
                                lineIdx = lineIdx,
                                tokIdx = wi,
                                word = core,
                                ctx = ArabicTextUtils.buildContextWindow(words, wi, 2)
                            )
                        )
                    }
                }
            }
        }

        val flaggedCount = targets.size
        if (flaggedCount == 0) {
            return@withContext baseResult.copy(
                engineLabel = "hybrid",
                aiStats = AiStats(
                    mode = "hybrid",
                    totalWords = totalWords,
                    flaggedCount = 0,
                    repairedCount = 0,
                    apiCalls = 0,
                    totalTokens = 0,
                    skippedAi = true
                )
            )
        }

        val batchSize = 40
        val totalBatches = ceil(flaggedCount.toDouble() / batchSize).toInt()
        var repairedCount = 0
        var totalTokens = 0
        val providersUsed = linkedSetOf<String>()

        for (b in 0 until totalBatches) {
            val from = b * batchSize
            val to = minOf(flaggedCount, (b + 1) * batchSize)
            val slice = targets.subList(from, to)

            onProgress?.invoke(
                ProcessProgress(
                    phase = "ai-repair",
                    done = b,
                    total = totalBatches,
                    percent = 80 + ((b * 20) / totalBatches),
                    flaggedCount = flaggedCount
                )
            )

            val wordsArray = buildJsonArray {
                slice.forEachIndexed { idx, t ->
                    add(buildJsonObject {
                        put("i", idx)
                        put("w", t.word)
                        put("ctx", t.ctx)
                    })
                }
            }

            val fixes = if (useFreeProxy) {
                val proxyRes = invokeProxyRepair(
                    proxyBaseUrl = aiConfig.proxyUrl,
                    mode = baseResult.mode,
                    lastMark = lastMark,
                    wordsArray = wordsArray,
                    installId = installId
                )
                totalTokens += proxyRes.tokens
                if (proxyRes.provider.isNotBlank()) providersUsed.add(proxyRes.provider)
                proxyRes.fixes
            } else {
                val systemPrompt = buildRepairSystemPrompt(baseResult.mode, lastMark)
                val (rawOut, batchTokens) = invokeTextModel(systemPrompt, wordsArray.toString(), aiConfig)
                totalTokens += batchTokens
                providersUsed.add(if (aiConfig.provider == AiProvider.GEMINI) "gemini" else "openai")
                parseRepairJson(rawOut)
            }
            for (el in fixes) {
                val obj = el as? JsonObject ?: continue
                val idx = obj["i"]?.jsonPrimitive?.intOrNull ?: continue
                val fixed = obj["f"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (idx !in slice.indices || fixed.isEmpty()) continue
                val target = slice[idx]

                if (hasTokens) {
                    val tok = mutableLines[target.lineIdx][target.tokIdx]
                    val oldWord = tok.chosen
                    val updated = ArabicTextUtils.applyFixedWord(oldWord, fixed)
                    if (updated != oldWord) {
                        val mergedSuggest = (listOf(updated, oldWord) + tok.suggest).distinct()
                        mutableLines[target.lineIdx][target.tokIdx] = tok.copy(
                            original = oldWord,
                            chosen = updated,
                            aiFixed = true,
                            lowConf = false,
                            suggest = mergedSuggest
                        )
                        repairedCount++
                    }
                } else if (splitPlainLines != null) {
                    val oldWord = splitPlainLines[target.lineIdx][target.tokIdx]
                    val updated = ArabicTextUtils.applyFixedWord(oldWord, fixed)
                    if (updated != oldWord) {
                        splitPlainLines[target.lineIdx][target.tokIdx] = updated
                        repairedCount++
                    }
                }
            }

            onProgress?.invoke(
                ProcessProgress(
                    phase = "ai-repair",
                    done = b + 1,
                    total = totalBatches,
                    percent = 80 + (((b + 1) * 20) / totalBatches),
                    flaggedCount = flaggedCount
                )
            )
        }

        val updatedPlain = if (hasTokens) {
            mutableLines.joinToString("\n") { line -> line.joinToString(" ") { it.chosen } }
        } else {
            splitPlainLines?.joinToString("\n") { it.joinToString(" ") } ?: baseResult.plainText
        }

        baseResult.copy(
            lines = if (hasTokens) mutableLines else emptyList(),
            plainText = updatedPlain,
            engineLabel = "hybrid",
            aiStats = AiStats(
                mode = "hybrid",
                totalWords = totalWords,
                flaggedCount = flaggedCount,
                repairedCount = repairedCount,
                apiCalls = totalBatches,
                totalTokens = totalTokens,
                skippedAi = false,
                providerUsed = providersUsed.joinToString("/").ifBlank { null }
            )
        )
    }

    suspend fun recognizeArabicWithVision(
        bitmap: Bitmap,
        aiConfig: AiConfig
    ): String = withContext(Dispatchers.IO) {
        val apiKey = aiConfig.apiKey.trim()
        require(apiKey.isNotEmpty()) { "API Key is required for Vision AI OCR." }

        val jpegBase64 = encodeBitmapAsJpegBase64(bitmap)
        val prompt = """
            You are an expert Arabic OCR transcriber specializing in printed books, classical kitab pages, and handwritten Arabic notes.
            Transcribe ONLY the Arabic text visible in the image accurately, preserving natural paragraph breaks and reading order (RTL).
            Do not add explanations, markdown code fences, translations, or commentary.
            If a line contains Latin/numbers mixed with Arabic, transcribe them faithfully.
        """.trimIndent()

        if (aiConfig.provider == AiProvider.GEMINI) {
            val preferred = resolvedGeminiModels[apiKey]
                ?: aiConfig.model.trim().ifEmpty { "gemini-2.5-flash" }
            val body = buildJsonObject {
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("role", "user")
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", prompt) })
                            add(buildJsonObject {
                                put("inline_data", buildJsonObject {
                                    put("mime_type", "image/jpeg")
                                    put("data", jpegBase64)
                                })
                            })
                        })
                    })
                })
                put("generationConfig", buildJsonObject { put("temperature", 0.0) })
            }.toString()
            val (text, _) = invokeGeminiWithFallback(preferred, body, apiKey)
            return@withContext text.trim()
        }

        val baseUrl = aiConfig.baseUrl.trim().trimEnd('/').ifEmpty { "https://api.openai.com/v1" }
        val model = aiConfig.model.trim().ifEmpty { "gpt-4o-mini" }
        val body = buildJsonObject {
            put("model", model)
            put("temperature", 0.0)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("content", buildJsonArray {
                        add(buildJsonObject {
                            put("type", "text")
                            put("text", prompt)
                        })
                        add(buildJsonObject {
                            put("type", "image_url")
                            put("image_url", buildJsonObject {
                                put("url", "data:image/jpeg;base64,$jpegBase64")
                            })
                        })
                    })
                })
            })
        }.toString()

        val (text, _) = executeOpenAiChat(baseUrl, apiKey, body)
        text.trim()
    }

    private fun buildRepairSystemPrompt(mode: TashkeelMode, lastMark: Boolean): String {
        val modeRule = when {
            mode == TashkeelMode.REDUCED ->
                "Apply reduced/essential Arabic harakat only (shadda, tanwin, disambiguating vowels)."
            lastMark ->
                "Apply full Arabic harakat including accurate final-letter i'rab."
            else ->
                "Apply full Arabic harakat inside each word, omitting final-letter i'rab."
        }
        return "You are an expert Arabic proofreader and linguist. " +
            "You will receive a JSON array of ONLY the Arabic words that an offline neural diacritizer (Ichkil) flagged with low confidence, missing harakat, or typo/OCR issues, each with short context (ctx). " +
            "For each item {i, w, ctx}: fix any typo/OCR error if present and diacritize w accurately using ctx. " +
            "$modeRule " +
            "If w is a valid proper noun, loanword, or already correct, return it accurately vocalized or unchanged. " +
            "Return ONLY a strict JSON array: [{\"i\":0,\"f\":\"fixed_word\"}]. No explanations, no markdown fences, no extra text."
    }

    private fun invokeTextModel(
        systemPrompt: String,
        userPayload: String,
        aiConfig: AiConfig
    ): Pair<String, Int> {
        val apiKey = aiConfig.apiKey.trim()
        if (aiConfig.provider == AiProvider.GEMINI) {
            val preferred = resolvedGeminiModels[apiKey]
                ?: aiConfig.model.trim().ifEmpty { "gemini-2.5-flash" }
            val body = buildJsonObject {
                put("systemInstruction", buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", systemPrompt) })
                    })
                })
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("role", "user")
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", userPayload) })
                        })
                    })
                })
                put("generationConfig", buildJsonObject { put("temperature", 0.1) })
            }.toString()
            return invokeGeminiWithFallback(preferred, body, apiKey)
        }

        val baseUrl = aiConfig.baseUrl.trim().trimEnd('/').ifEmpty { "https://api.openai.com/v1" }
        val model = aiConfig.model.trim().ifEmpty { "gpt-4o-mini" }
        val body = buildJsonObject {
            put("model", model)
            put("temperature", 0.1)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", userPayload)
                })
            })
        }.toString()
        return executeOpenAiChat(baseUrl, apiKey, body)
    }

    private fun invokeGeminiWithFallback(
        preferredModel: String,
        bodyJson: String,
        apiKey: String
    ): Pair<String, Int> {
        var attempt = executeGeminiGenerate(preferredModel, bodyJson, apiKey)
        if (!attempt.ok) {
            val msg = attempt.errorMessage
            val isModelUnavailable = attempt.code == 404 ||
                msg.contains("no longer available", ignoreCase = true) ||
                msg.contains("not found", ignoreCase = true) ||
                msg.contains("not supported", ignoreCase = true) ||
                msg.contains("limit: 0", ignoreCase = true)

            if (isModelUnavailable) {
                resolvedGeminiModels.remove(apiKey)
                val candidates = listGeminiModels(apiKey)
                for (cand in candidates) {
                    if (cand == preferredModel) continue
                    val next = executeGeminiGenerate(cand, bodyJson, apiKey)
                    attempt = next
                    if (next.ok) {
                        resolvedGeminiModels[apiKey] = cand
                        break
                    }
                    val nextMsg = next.errorMessage
                    val retryable = next.code == 404 ||
                        nextMsg.contains("no longer available", ignoreCase = true) ||
                        nextMsg.contains("not found", ignoreCase = true) ||
                        nextMsg.contains("limit: 0", ignoreCase = true)
                    if (!retryable) break
                }
            }
        }
        if (!attempt.ok) {
            error(attempt.errorMessage.ifEmpty { "Gemini API HTTP ${attempt.code}" })
        }
        if (attempt.text.isBlank()) {
            error("Empty response from Gemini API")
        }
        return attempt.text to attempt.totalTokens
    }

    private data class ApiAttempt(
        val ok: Boolean,
        val code: Int,
        val text: String = "",
        val totalTokens: Int = 0,
        val errorMessage: String = ""
    )

    private fun executeGeminiGenerate(modelName: String, bodyJson: String, apiKey: String): ApiAttempt {
        val encModel = URLEncoder.encode(modelName, "UTF-8")
        val encKey = URLEncoder.encode(apiKey, "UTF-8")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$encModel:generateContent?key=$encKey"
        val req = Request.Builder()
            .url(url)
            .post(bodyJson.toRequestBody(jsonMediaType))
            .build()

        client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
            if (!res.isSuccessful) {
                val errMsg = root?.get("error")?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                    ?: "Gemini API HTTP ${res.code}"
                return ApiAttempt(ok = false, code = res.code, errorMessage = errMsg)
            }
            val text = root?.get("candidates")?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray
                ?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull.orEmpty() }
                .orEmpty()
            val tokens = root?.get("usageMetadata")?.jsonObject?.get("totalTokenCount")?.jsonPrimitive?.intOrNull ?: 0
            return ApiAttempt(ok = true, code = res.code, text = text, totalTokens = tokens)
        }
    }

    private fun listGeminiModels(apiKey: String): List<String> {
        val encKey = URLEncoder.encode(apiKey, "UTF-8")
        val url = "https://generativelanguage.googleapis.com/v1beta/models?key=$encKey"
        val req = Request.Builder().url(url).get().build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("Failed to list Gemini models (HTTP ${res.code})")
            val raw = res.body?.string().orEmpty()
            val root = json.parseToJsonElement(raw).jsonObject
            val models = root["models"]?.jsonArray.orEmpty()
            val candidates = models.mapNotNull { el ->
                val obj = el.jsonObject
                val methods = obj["supportedGenerationMethods"]?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
                if ("generateContent" !in methods) return@mapNotNull null
                val name = obj["name"]?.jsonPrimitive?.contentOrNull?.removePrefix("models/") ?: return@mapNotNull null
                val excluded = listOf("omni", "embedding", "tts", "image", "audio", "robotics", "computer-use")
                if (!name.startsWith("gemini-") || excluded.any { name.contains(it) }) null else name
            }
            val flash = candidates.filter { it.contains("flash") && !it.contains("lite") }.sortedDescending()
            val lite = candidates.filter { it.contains("flash") && it.contains("lite") }.sortedDescending()
            val rest = candidates.filter { !it.contains("flash") }.sortedDescending()
            val ordered = (flash + lite + rest).distinct()
            if (ordered.isEmpty()) error("No compatible Gemini generateContent model found for this API key.")
            return ordered
        }
    }

    private fun executeOpenAiChat(baseUrl: String, apiKey: String, bodyJson: String): Pair<String, Int> {
        val req = Request.Builder()
            .url("$baseUrl/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .post(bodyJson.toRequestBody(jsonMediaType))
            .build()

        client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
            if (!res.isSuccessful) {
                val errMsg = root?.get("error")?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                    ?: "AI API HTTP ${res.code}"
                error(errMsg)
            }
            val text = root?.get("choices")?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
                .orEmpty()
            if (text.isBlank()) error("Empty response from AI API")
            val tokens = root?.get("usage")?.jsonObject?.get("total_tokens")?.jsonPrimitive?.intOrNull ?: 0
            return text to tokens
        }
    }

    private fun invokeProxyRepair(
        proxyBaseUrl: String,
        mode: TashkeelMode,
        lastMark: Boolean,
        wordsArray: JsonArray,
        installId: String
    ): ProxyRepairResult {
        val cleanBase = proxyBaseUrl.trim().trimEnd('/')
        require(cleanBase.startsWith("https://") || cleanBase.startsWith("http://")) {
            "Proxy URL must start with https:// or http://"
        }
        val body = buildProxyRepairBody(mode, lastMark, wordsArray)
        val reqBuilder = Request.Builder()
            .url("$cleanBase/repair")
            .post(body.toRequestBody(jsonMediaType))
        if (installId.isNotBlank()) {
            reqBuilder.header("X-Install-Id", installId.take(48))
        }
        client.newCall(reqBuilder.build()).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val errMsg = runCatching {
                    json.parseToJsonElement(raw).jsonObject["error"]?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                error(errMsg?.ifBlank { null } ?: "Free AI Proxy HTTP ${res.code}")
            }
            return parseProxyRepairResponse(raw)
        }
    }

    private fun parseRepairJson(rawText: String): JsonArray {
        val cleaned = rawText.trim()
            .replace(Regex("^```(?:json)?\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*```$"), "")
            .trim()
        val start = cleaned.indexOf('[')
        val end = cleaned.lastIndexOf(']')
        require(start != -1 && end >= start) {
            "AI repair response did not contain a valid JSON array."
        }
        return json.parseToJsonElement(cleaned.substring(start, end + 1)).jsonArray
    }

    private fun encodeBitmapAsJpegBase64(bitmap: Bitmap): String {
        val maxSide = 1600
        val scaled = if (maxOf(bitmap.width, bitmap.height) > maxSide) {
            val scale = maxSide.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat()
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val stream = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 86, stream)
        val bytes = stream.toByteArray()
        if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    internal data class ProxyRepairResult(
        val fixes: JsonArray,
        val provider: String,
        val model: String,
        val tokens: Int
    )

    internal companion object {
        private val companionJson = Json { ignoreUnknownKeys = true }

        internal fun buildProxyRepairBody(
            mode: TashkeelMode,
            lastMark: Boolean,
            wordsArray: JsonArray
        ): String = buildJsonObject {
            put("mode", if (mode == TashkeelMode.REDUCED) "REDUCED" else "FULL")
            put("lastMark", lastMark)
            put("words", wordsArray)
        }.toString()

        internal fun parseProxyRepairResponse(raw: String): ProxyRepairResult {
            val root = companionJson.parseToJsonElement(raw).jsonObject
            val fixes = root["fixes"]?.jsonArray
                ?: error("Proxy response missing fixes array.")
            val provider = root["provider"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val model = root["model"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val tokens = root["tokens"]?.jsonPrimitive?.intOrNull ?: 0
            return ProxyRepairResult(
                fixes = fixes,
                provider = provider,
                model = model,
                tokens = tokens
            )
        }
    }
}
