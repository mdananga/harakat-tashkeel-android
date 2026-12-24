package com.harakattashkeel.app.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Canvas
import android.graphics.Paint
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class TesseractOcrEngine(private val context: Context) {

    private val mutex = Mutex()
    private var tessDataParentDir: File? = null

    private fun ensureTrainedData(): File {
        tessDataParentDir?.let { parent ->
            val file = File(parent, "tessdata/ara.traineddata")
            if (file.exists() && file.length() > 100_000L) return parent
        }
        val parent = File(context.filesDir, "tesseract").apply { mkdirs() }
        val tessDir = File(parent, "tessdata").apply { mkdirs() }
        val araFile = File(tessDir, "ara.traineddata")
        if (!araFile.exists() || araFile.length() < 100_000L) {
            context.assets.open("tessdata/ara.traineddata").use { input ->
                araFile.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            }
        }
        tessDataParentDir = parent
        return parent
    }

    suspend fun recognizeArabic(bitmap: Bitmap): String = withContext(Dispatchers.Default) {
        mutex.withLock {
            val dataDir = ensureTrainedData()
            val prepared = preprocessForOcr(bitmap)
            val tess = TessBaseAPI()
            try {
                val ok = tess.init(dataDir.absolutePath, "ara")
                if (!ok) {
                    error("Failed to initialize Tesseract Arabic OCR engine.")
                }
                tess.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
                tess.setImage(prepared)
                val text = tess.utF8Text.orEmpty().trim()
                text
            } finally {
                tess.recycle()
                if (prepared !== bitmap && !prepared.isRecycled) {
                    prepared.recycle()
                }
            }
        }
    }

    /**
     * Light grayscale + mild contrast boost to help Tesseract on photographed Arabic pages.
     */
    private fun preprocessForOcr(source: Bitmap): Bitmap {
        val maxSide = 2200
        val scale = if (maxOf(source.width, source.height) > maxSide) {
            maxSide.toFloat() / maxOf(source.width, source.height).toFloat()
        } else {
            1f
        }
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)

        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val gray = ColorMatrix().apply { setSaturation(0f) }
        val contrast = 1.25f
        val translate = (-0.5f * contrast + 0.5f) * 255f
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        gray.postConcat(contrastMatrix)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(gray)
        }
        val srcRect = android.graphics.Rect(0, 0, source.width, source.height)
        val dstRect = android.graphics.Rect(0, 0, targetW, targetH)
        canvas.drawBitmap(source, srcRect, dstRect, paint)
        return out
    }
}
