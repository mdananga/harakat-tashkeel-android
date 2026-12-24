package com.harakattashkeel.app.engine

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.util.Xml
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.exifinterface.media.ExifInterface
import com.harakattashkeel.app.R
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object DocumentHelper {

    @Volatile
    private var pdfBoxReady = false

    suspend fun importTextFromUri(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val name = getDisplayName(context, uri).lowercase()
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()

        when {
            name.endsWith(".docx") || mime.contains("wordprocessingml") -> {
                context.contentResolver.openInputStream(uri)?.use { readDocxText(it) }
                    ?: error("Cannot open Word file.")
            }
            name.endsWith(".pdf") || mime.contains("pdf") -> {
                if (!pdfBoxReady) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    pdfBoxReady = true
                }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    PDDocument.load(stream).use { doc ->
                        PDFTextStripper().getText(doc).replace("\r\n", "\n").trim()
                    }
                } ?: error("Cannot open PDF file.")
            }
            else -> {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText().replace("\r\n", "\n")
                } ?: error("Cannot open text file.")
            }
        }
    }

    private fun readDocxText(inputStream: java.io.InputStream): String {
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    val xmlBytes = zip.readBytes()
                    return parseWordDocumentXml(xmlBytes)
                }
                entry = zip.nextEntry
            }
        }
        error("Invalid .docx archive (missing word/document.xml).")
    }

    private fun parseWordDocumentXml(xmlBytes: ByteArray): String {
        val parser = Xml.newPullParser()
        parser.setInput(xmlBytes.inputStream(), "UTF-8")
        val sb = StringBuilder()
        var inText = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "t", "w:t" -> inText = true
                        "tab", "w:tab" -> sb.append('\t')
                        "br", "w:br" -> sb.append('\n')
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inText) sb.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t", "w:t" -> inText = false
                        "p", "w:p" -> sb.append('\n')
                    }
                }
            }
            event = parser.next()
        }
        return sb.toString().replace(Regex("\n{3,}"), "\n\n").trim()
    }

    suspend fun loadBitmapWithExif(context: Context, uri: Uri, maxDim: Int = 2400): Bitmap =
        withContext(Dispatchers.IO) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: error("Cannot decode image.")

            val orientation = runCatching {
                context.contentResolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            rotateBitmapIfNeeded(decoded, orientation)
        }

    fun rotateBitmapIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap && !bitmap.isRecycled) bitmap.recycle()
        return rotated
    }

    fun cropBitmapNormalized(
        bitmap: Bitmap,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ): Bitmap {
        val l = (left.coerceIn(0f, 0.95f) * bitmap.width).toInt()
        val t = (top.coerceIn(0f, 0.95f) * bitmap.height).toInt()
        val r = (right.coerceIn(left + 0.05f, 1f) * bitmap.width).toInt()
        val b = (bottom.coerceIn(top + 0.05f, 1f) * bitmap.height).toInt()
        val w = (r - l).coerceAtLeast(1)
        val h = (b - t).coerceAtLeast(1)
        return Bitmap.createBitmap(bitmap, l, t, w, h)
    }

    suspend fun exportAndShare(
        context: Context,
        text: String,
        format: String
    ): File = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        val (file, mime) = when (format.lowercase()) {
            "md" -> {
                val f = File(exportDir, "tashkeel-$stamp.md")
                f.writeText(text, Charsets.UTF_8)
                f to "text/markdown"
            }
            "docx" -> {
                val f = File(exportDir, "tashkeel-$stamp.docx")
                writeDocx(f, text)
                f to "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            }
            "pdf" -> {
                val f = File(exportDir, "tashkeel-$stamp.pdf")
                writePdf(context, f, text)
                f to "application/pdf"
            }
            else -> {
                val f = File(exportDir, "tashkeel-$stamp.txt")
                f.writeText(text, Charsets.UTF_8)
                f to "text/plain"
            }
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, file.name).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        file
    }

    private fun writePdf(context: Context, outputFile: File, text: String) {
        val doc = PdfDocument()
        val pageWidth = 595 // A4 pt
        val pageHeight = 842
        val margin = 48
        val contentWidth = pageWidth - margin * 2
        val contentHeight = pageHeight - margin * 2

        val amiriTypeface: Typeface = runCatching {
            ResourcesCompat.getFont(context, R.font.amiri_regular)
        }.getOrNull() ?: Typeface.SERIF

        val paint = TextPaint().apply {
            isAntiAlias = true
            color = Color.parseColor("#111827")
            textSize = 18f
            typeface = amiriTypeface
        }

        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(6f, 1.45f)
            .setIncludePad(true)
            .build()

        var lineIdx = 0
        var pageNum = 1
        while (lineIdx < layout.lineCount) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum++).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            val startTop = layout.getLineTop(lineIdx)
            val maxBottom = startTop + contentHeight

            var endLine = lineIdx
            while (endLine < layout.lineCount && layout.getLineBottom(endLine) <= maxBottom) {
                endLine++
            }
            if (endLine == lineIdx) endLine = lineIdx + 1

            val endBottom = layout.getLineBottom(endLine - 1)
            canvas.save()
            canvas.translate(margin.toFloat(), margin.toFloat() - startTop.toFloat())
            canvas.clipRect(0, startTop, contentWidth, endBottom)
            layout.draw(canvas)
            canvas.restore()

            doc.finishPage(page)
            lineIdx = endLine
        }

        FileOutputStream(outputFile).use { doc.writeTo(it) }
        doc.close()
    }

    private fun writeDocx(outputFile: File, text: String) {
        val escapedLines = text.split(Regex("\\r?\\n")).joinToString("\n") { line ->
            val safe = escapeXml(line)
            """
            <w:p>
              <w:pPr>
                <w:bidi/>
                <w:jc w:val="right"/>
                <w:spacing w:after="140" w:line="360" w:lineRule="auto"/>
              </w:pPr>
              <w:r>
                <w:rPr>
                  <w:rFonts w:ascii="Amiri" w:hAnsi="Amiri" w:cs="Amiri"/>
                  <w:rtl/>
                  <w:sz w:val="28"/>
                  <w:szCs w:val="32"/>
                </w:rPr>
                <w:t xml:space="preserve">$safe</w:t>
              </w:r>
            </w:p>
            """.trimIndent()
        }

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $escapedLines
    <w:sectPr>
      <w:pgSz w:w="11906" w:h="16838"/>
      <w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1134"/>
    </w:sectPr>
  </w:body>
</w:document>"""

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val buffer = ByteArrayOutputStream()
        ZipOutputStream(buffer).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(contentTypes.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(rootRels.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(documentXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        outputFile.writeBytes(buffer.toByteArray())
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    fun getDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx).orEmpty()
                }
            }
        return uri.lastPathSegment.orEmpty()
    }
}
