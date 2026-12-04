package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.DocumentFontChoice
import com.example.model.DocumentStyleConfig
import com.example.model.RenderedPdfPage
import com.example.model.StructuredFormat
import com.example.model.TargetImageFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object DocumentConverterEngine {

    private val ARABIC_REGEX = Regex("[\\u0600-\\u06FF]")

    fun resolveAndroidTypeface(context: Context, choice: DocumentFontChoice): Typeface {
        val resId = when (choice) {
            DocumentFontChoice.CAIRO -> R.font.cairo
            DocumentFontChoice.TAJAWAL -> R.font.tajawal
            DocumentFontChoice.AMIRI -> R.font.amiri
            DocumentFontChoice.READEX_PRO -> R.font.readex_pro
            DocumentFontChoice.JETBRAINS_MONO -> R.font.jetbrains_mono
        }
        return try {
            ResourcesCompat.getFont(context, resId) ?: Typeface.DEFAULT
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
    }

    private fun resolveEffectiveColors(
        style: DocumentStyleConfig,
        isDarkUi: Boolean
    ): Pair<Int, Int> {
        return if (style.preserveOriginalStyle) {
            if (isDarkUi) {
                // Keep clean crisp paper or dark slate matching original chat card
                0xFFF1F5F9.toInt() to 0xFF111820.toInt()
            } else {
                0xFF111827.toInt() to 0xFFFFFFFF.toInt()
            }
        } else {
            style.textColorArgb to style.backgroundColorArgb
        }
    }

    private fun detectTextIsRtl(text: String, forceRtl: Boolean?): Boolean {
        return forceRtl ?: ARABIC_REGEX.containsMatchIn(text)
    }

    suspend fun renderPdfPages(
        context: Context,
        pdfUri: Uri,
        scale: Float,
        maxPages: Int = 40
    ): Result<List<RenderedPdfPage>> = withContext(Dispatchers.IO) {
        try {
            val pfd = context.contentResolver.openFileDescriptor(pdfUri, "r")
                ?: return@withContext Result.failure(IllegalStateException("Could not open PDF file"))
            val pages = mutableListOf<RenderedPdfPage>()
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val count = min(renderer.pageCount, maxPages)
                    for (idx in 0 until count) {
                        currentCoroutineContext().ensureActive()
                        renderer.openPage(idx).use { page ->
                            val targetW = max(1, (page.width * scale).roundToInt()).coerceAtMost(2800)
                            val targetH = max(1, (page.height * scale).roundToInt()).coerceAtMost(4000)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bmp)
                            canvas.drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            pages.add(RenderedPdfPage(pageIndex = idx, bitmap = bmp))
                        }
                    }
                }
            }
            Result.success(pages)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun buildImagesZipBytes(
        items: List<Pair<String, Bitmap>>,
        format: TargetImageFormat,
        quality: Int
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val compressFormat = when (format) {
                TargetImageFormat.PNG -> Bitmap.CompressFormat.PNG
                TargetImageFormat.JPG -> Bitmap.CompressFormat.JPEG
                TargetImageFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
            }
            val safeQuality = if (format == TargetImageFormat.PNG) 100 else quality.coerceIn(20, 100)
            val baos = ByteArrayOutputStream()
            ZipOutputStream(baos).use { zip ->
                items.forEachIndexed { idx, (rawName, bmp) ->
                    currentCoroutineContext().ensureActive()
                    val base = rawName.substringBeforeLast('.').ifBlank { "page_${idx + 1}" }
                    val entryName = "${base}_${idx + 1}.${format.extension}"
                    zip.putNextEntry(ZipEntry(entryName))
                    bmp.compress(compressFormat, safeQuality, zip)
                    zip.closeEntry()
                }
            }
            Result.success(baos.toByteArray())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun buildStyledPdfBytes(
        context: Context,
        rawText: String,
        title: String,
        style: DocumentStyleConfig,
        isDarkUi: Boolean
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val contentText = rawText.trim().ifBlank { " " }
            val (textColor, bgColor) = resolveEffectiveColors(style, isDarkUi)
            val margin = style.marginPreset.marginPt
            val pageW = 595 // A4 width in points
            val pageH = 842 // A4 height in points
            val contentW = (pageW - margin * 2f).roundToInt().coerceAtLeast(180)
            val footerReserve = 28f
            val usableH = (pageH - margin * 2f - footerReserve).coerceAtLeast(180f)

            val typeface = resolveAndroidTypeface(context, style.fontChoice)
            val isRtl = detectTextIsRtl(contentText, style.forceRtl)

            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = style.fontSizeSp.coerceIn(10f, 28f)
                this.typeface = typeface
            }
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = (style.fontSizeSp + 4f).coerceIn(14f, 32f)
                this.typeface = Typeface.create(typeface, Typeface.BOLD)
            }
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(
                    155,
                    Color.red(textColor),
                    Color.green(textColor),
                    Color.blue(textColor)
                )
                textSize = 9.5f
                this.typeface = typeface
                textAlign = Paint.Align.CENTER
            }

            val direction = if (isRtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.FIRSTSTRONG_LTR
            val fullText = if (title.isNotBlank()) "$title\n\n$contentText" else contentText

            val layout = StaticLayout.Builder
                .obtain(fullText, 0, fullText.length, bodyPaint, contentW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(direction)
                .setLineSpacing(4f, 1.25f)
                .setIncludePad(true)
                .build()

            val pdfDoc = PdfDocument()
            var startLine = 0
            var pageNum = 1

            while (startLine < layout.lineCount) {
                currentCoroutineContext().ensureActive()
                val startTop = layout.getLineTop(startLine)
                var endLine = startLine
                while (endLine < layout.lineCount) {
                    val lineBottom = layout.getLineBottom(endLine) - startTop
                    if (lineBottom > usableH && endLine > startLine) {
                        break
                    }
                    endLine++
                }

                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
                val page = pdfDoc.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(bgColor)

                // Draw only lines [startLine, endLine) clipped cleanly to their bounding box
                canvas.save()
                val sliceHeight = (layout.getLineBottom(endLine - 1) - startTop).toFloat()
                canvas.translate(margin, margin - startTop.toFloat())
                canvas.clipRect(0f, startTop.toFloat(), contentW.toFloat(), startTop.toFloat() + sliceHeight)
                layout.draw(canvas)
                canvas.restore()

                // Header accent bar & page number footer
                val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(0, 122, 61)
                    strokeWidth = 2f
                }
                canvas.drawLine(margin, margin - 10f, pageW - margin, margin - 10f, accentPaint)
                canvas.drawText(
                    "Iraqi AI • $pageNum",
                    pageW / 2f,
                    pageH - margin * 0.45f,
                    footerPaint
                )

                pdfDoc.finishPage(page)
                startLine = endLine
                pageNum++
            }

            // Touch titlePaint so compiler never treats it as unused if needed for bold heading later
            titlePaint.alpha = 255

            val out = ByteArrayOutputStream()
            pdfDoc.writeTo(out)
            pdfDoc.close()
            Result.success(out.toByteArray())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun buildStyledTextBitmap(
        context: Context,
        rawText: String,
        title: String,
        style: DocumentStyleConfig,
        isDarkUi: Boolean
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val contentText = rawText.trim().ifBlank { " " }
            val (textColor, bgColor) = resolveEffectiveColors(style, isDarkUi)
            val width = 1080
            val marginPx = (style.marginPreset.marginPt * 1.6f).roundToInt()
            val contentW = (width - marginPx * 2).coerceAtLeast(300)

            val typeface = resolveAndroidTypeface(context, style.fontChoice)
            val isRtl = detectTextIsRtl(contentText, style.forceRtl)
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = (style.fontSizeSp * 2.1f).coerceIn(22f, 54f)
                this.typeface = typeface
            }
            val fullText = if (title.isNotBlank()) "$title\n\n$contentText" else contentText
            val direction = if (isRtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.FIRSTSTRONG_LTR
            val layout = StaticLayout.Builder
                .obtain(fullText, 0, fullText.length, textPaint, contentW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(direction)
                .setLineSpacing(8f, 1.28f)
                .setIncludePad(true)
                .build()

            val footerH = 72
            val height = ceil((layout.height + marginPx * 2 + footerH).toDouble()).toInt()
                .coerceIn(480, 4200)

            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(bgColor)

            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(0, 122, 61)
                strokeWidth = 6f
            }
            canvas.drawLine(marginPx.toFloat(), marginPx - 20f, (width - marginPx).toFloat(), marginPx - 20f, barPaint)

            canvas.save()
            canvas.translate(marginPx.toFloat(), marginPx.toFloat())
            canvas.clipRect(0, 0, contentW, height - marginPx - footerH)
            layout.draw(canvas)
            canvas.restore()

            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(170, Color.red(textColor), Color.green(textColor), Color.blue(textColor))
                textSize = 24f
                this.typeface = typeface
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Iraqi AI", width / 2f, height - 28f, brandPaint)

            Result.success(bmp)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun convertStructuredText(rawInput: String, target: StructuredFormat): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""

        // Step 1: Parse input into structured table/records if possible
        val parsedRows: List<List<String>>? = parseInputAsRows(trimmed)

        return when (target) {
            StructuredFormat.JSON -> {
                if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
                    try {
                        if (trimmed.startsWith("[")) JSONArray(trimmed).toString(2)
                        else JSONObject(trimmed).toString(2)
                    } catch (_: Exception) {
                        buildJsonFromLines(trimmed)
                    }
                } else if (parsedRows != null && parsedRows.size >= 2) {
                    val headers = parsedRows.first()
                    val arr = JSONArray()
                    parsedRows.drop(1).forEach { row ->
                        val obj = JSONObject()
                        headers.forEachIndexed { idx, key ->
                            obj.put(key.ifBlank { "col_${idx + 1}" }, row.getOrElse(idx) { "" })
                        }
                        arr.put(obj)
                    }
                    arr.toString(2)
                } else {
                    buildJsonFromLines(trimmed)
                }
            }
            StructuredFormat.CSV -> {
                if (parsedRows != null && parsedRows.isNotEmpty()) {
                    parsedRows.joinToString("\n") { row ->
                        row.joinToString(",") { cell -> escapeCsvCell(cell) }
                    }
                } else {
                    val lines = trimmed.lines().filter { it.isNotBlank() }
                    "line_number,content\n" + lines.mapIndexed { idx, line ->
                        "${idx + 1},${escapeCsvCell(line)}"
                    }.joinToString("\n")
                }
            }
            StructuredFormat.MD -> {
                if (parsedRows != null && parsedRows.size >= 2) {
                    val headers = parsedRows.first()
                    val headerLine = "| " + headers.joinToString(" | ") + " |"
                    val sepLine = "| " + headers.joinToString(" | ") { "---" } + " |"
                    val bodyLines = parsedRows.drop(1).joinToString("\n") { row ->
                        "| " + headers.indices.joinToString(" | ") { i -> row.getOrElse(i) { "" } } + " |"
                    }
                    "$headerLine\n$sepLine\n$bodyLines"
                } else {
                    trimmed.lines().joinToString("\n") { line ->
                        if (line.trim().startsWith("#") || line.trim().startsWith("-") || line.trim().startsWith("*")) line
                        else line
                    }
                }
            }
            StructuredFormat.TXT -> {
                if (parsedRows != null && parsedRows.isNotEmpty()) {
                    parsedRows.joinToString("\n") { it.joinToString("  |  ") }
                } else {
                    trimmed
                        .replace(Regex("```[a-zA-Z0-9_-]*"), "")
                        .replace("```", "")
                        .replace(Regex("^#{1,6}\\s*", RegexOption.MULTILINE), "")
                        .replace("**", "")
                        .trim()
                }
            }
        }
    }

    private fun parseInputAsRows(trimmed: String): List<List<String>>? {
        // 1. JSONArray of JSONObjects
        if (trimmed.startsWith("[")) {
            try {
                val arr = JSONArray(trimmed)
                if (arr.length() > 0 && arr.optJSONObject(0) != null) {
                    val keys = linkedSetOf<String>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val iter = obj.keys()
                        while (iter.hasNext()) keys.add(iter.next())
                    }
                    val headerList = keys.toList()
                    val rows = mutableListOf(headerList)
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        rows.add(headerList.map { k -> obj.opt(k)?.toString().orEmpty() })
                    }
                    return rows
                }
            } catch (_: Exception) {
            }
        }
        // 2. Markdown table
        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size >= 2 && lines[0].startsWith("|") && lines[1].contains("---")) {
            return lines.filterIndexed { idx, _ -> idx != 1 }
                .filter { it.startsWith("|") }
                .map { line -> line.trim('|').split('|').map { it.trim() } }
        }
        // 3. CSV
        if (lines.size >= 2 && lines[0].contains(',')) {
            val parsed = lines.map { parseCsvLine(it) }
            if (parsed.first().size >= 2) return parsed
        }
        return null
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    cur.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(cur.toString().trim())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        result.add(cur.toString().trim())
        return result
    }

    private fun escapeCsvCell(cell: String): String {
        val needsQuotes = cell.contains(',') || cell.contains('"') || cell.contains('\n')
        val escaped = cell.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }

    private fun buildJsonFromLines(raw: String): String {
        val arr = JSONArray()
        raw.lines().filter { it.isNotBlank() }.forEach { arr.put(it.trim()) }
        return JSONObject().apply {
            put("source", "Iraqi AI")
            put("lines", arr)
        }.toString(2)
    }
}
