package com.tzerone.tznotes.export

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.tzerone.tznotes.R
import com.tzerone.tznotes.data.model.Note
import com.tzerone.tznotes.data.model.PdfTheme
import com.tzerone.tznotes.domain.ColorUtils
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object NoteExporter {

    private val INVALID_FILENAME_CHARS = Regex("[\\\\/:*?\"<>|]+")

    fun sanitizeFilename(name: String?): String {
        val cleaned = (name ?: "Untitled")
            .replace(INVALID_FILENAME_CHARS, " ")
            .trim()
            .take(80)
        return if (cleaned.isEmpty() || cleaned == "." || cleaned == "..") "Untitled" else cleaned
    }

    fun buildShareText(title: String, body: String): String {
        val cleanTitle = title.trim()
        val cleanBody = body.trimEnd()
        return when {
            cleanTitle.isNotEmpty() && cleanBody.isNotBlank() -> "$cleanTitle\n\n$cleanBody"
            cleanTitle.isNotEmpty() -> cleanTitle
            else -> cleanBody
        }
    }

    fun shareNote(context: Context, title: String, body: String): Result<Unit> = runCatching {
        val cleanTitle = title.trim()
        val shareText = buildShareText(cleanTitle, body)
        require(shareText.isNotBlank()) { "Nothing to share" }

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            if (cleanTitle.isNotEmpty()) {
                putExtra(Intent.EXTRA_SUBJECT, cleanTitle)
            }
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(sendIntent, "Share note")
        if (context !is Activity) {
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun buildTxtContent(note: Note): String {
        val lines = mutableListOf<String>()
        lines.add(note.title.trim().ifEmpty { "Untitled" })
        val label = note.label?.normalized()
        if (label != null) {
            lines.add("[${label.text}]")
        }
        lines.add("")
        lines.add(note.displayBody())
        lines.add("")
        lines.add("© TZ Notes")
        return lines.joinToString("\n")
    }

    fun exportTxt(context: Context, note: Note): Result<String> = runCatching {
        val fileName = "${sanitizeFilename(note.title)}.txt"
        val bytes = buildTxtContent(note).toByteArray(Charsets.UTF_8)
        saveToDownloads(context, fileName, "text/plain") { out ->
            out.write(bytes)
        }
        fileName
    }

    fun exportNotesBatch(context: Context, notes: List<Note>): Result<String> {
        if (notes.isEmpty()) {
            return Result.failure(IllegalArgumentException("No notes selected"))
        }
        if (notes.size == 1) {
            return exportTxt(context, notes.first())
        }
        return runCatching {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val zipFileName = "TZ_Notes_${notes.size}_$stamp.zip"
            val usedEntryNames = HashSet<String>(notes.size)

            saveToDownloads(context, zipFileName, "application/zip") { rawOut ->
                ZipOutputStream(BufferedOutputStream(rawOut)).use { zos ->
                    for (note in notes) {
                        val base = sanitizeFilename(note.title)
                        var entryName = "$base.txt"
                        var suffix = 2
                        while (!usedEntryNames.add(entryName.lowercase(Locale.ROOT))) {
                            entryName = "$base ($suffix).txt"
                            suffix += 1
                        }
                        val entry = ZipEntry(entryName)
                        zos.putNextEntry(entry)
                        zos.write(buildTxtContent(note).toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                    }
                    zos.finish()
                }
            }
            zipFileName
        }
    }

    fun exportPdf(context: Context, note: Note, theme: PdfTheme): Result<String> = runCatching {
        val fileName = "${sanitizeFilename(note.title)}.pdf"
        val isDark = theme == PdfTheme.DARK

        val pageBg = Color.parseColor(if (isDark) "#0D0E11" else "#FFFFFF")
        val headerBg = Color.parseColor(if (isDark) "#08090B" else "#EFEFF3")
        val textColor = Color.parseColor(if (isDark) "#ECECEF" else "#16171C")
        val mutedColor = Color.parseColor(if (isDark) "#8B8C96" else "#6B6C76")
        val headerTextColor = Color.parseColor(if (isDark) "#FFFFFF" else "#16171C")

        val pageW = 595
        val pageH = 842
        val margin = 48f
        val headerH = 76f
        val footerH = 40f
        val contentW = (pageW - margin * 2).toInt()
        val maxContentBottom = pageH - footerH - 14f

        val doc = PdfDocument()
        try {
            var pageNumber = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create())
            var canvas = page.canvas

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedColor
                strokeWidth = 1f
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedColor
                textSize = 8.5f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }

            val brandDrawable = ContextCompat.getDrawable(context, R.drawable.ic_brand_mark)?.mutate()?.also {
                DrawableCompat.setTint(it, headerTextColor)
            }

            fun paintPageChrome(c: Canvas, drawHeaderText: Boolean) {
                bgPaint.color = pageBg
                c.drawRect(0f, 0f, pageW.toFloat(), pageH.toFloat(), bgPaint)

                bgPaint.color = headerBg
                c.drawRect(0f, 0f, pageW.toFloat(), headerH, bgPaint)

                if (drawHeaderText) {
                    var textX = margin
                    if (brandDrawable != null) {
                        brandDrawable.setBounds(margin.toInt(), 20, (margin + 34).toInt(), 54)
                        brandDrawable.draw(c)
                        textX += 44f
                    }
                    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = headerTextColor
                        textSize = 15f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    c.drawText("TZ Notes", textX, 42f, brandPaint)
                }

                c.drawText("© TZ Notes", pageW / 2f, pageH - footerH / 2f + 3f, footerPaint)
            }

            fun nextPage(): Float {
                doc.finishPage(page)
                pageNumber += 1
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create())
                canvas = page.canvas
                paintPageChrome(canvas, drawHeaderText = false)
                return headerH + 40f
            }

            paintPageChrome(canvas, drawHeaderText = true)
            var y = headerH + 40f

            // Label badge
            val label = note.label?.normalized()
            if (label != null) {
                val labelText = label.text.uppercase()
                val borderInt = ColorUtils.parseColorInt(label.border, Color.parseColor("#8B5CF6"))
                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = borderInt
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val padX = 8f
                val labelW = labelPaint.measureText(labelText) + padX * 2
                val labelH = 18f
                val rect = RectF(margin, y, margin + labelW, y + labelH)

                val pillFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = Color.parseColor(if (isDark) "#1A1B21" else "#F5F5F8")
                }
                val pillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                    color = borderInt
                }
                canvas.drawRoundRect(rect, 5f, 5f, pillFill)
                canvas.drawRoundRect(rect, 5f, 5f, pillStroke)
                canvas.drawText(labelText, margin + padX, y + 12.5f, labelPaint)
                y += labelH + 16f
            }

            // Title
            val titleStr = note.title.trim().ifEmpty { "Untitled" }
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 20f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val titleLayout = StaticLayout.Builder
                .obtain(titleStr, 0, titleStr.length, titlePaint, contentW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(6f, 1f)
                .setIncludePad(false)
                .build()

            for (lineIdx in 0 until titleLayout.lineCount) {
                val lineH = (titleLayout.getLineBottom(lineIdx) - titleLayout.getLineTop(lineIdx)).toFloat()
                if (y + lineH > maxContentBottom) {
                    y = nextPage()
                }
                val lineStart = titleLayout.getLineStart(lineIdx).coerceIn(0, titleStr.length)
                val lineEnd = titleLayout.getLineEnd(lineIdx).coerceIn(lineStart, titleStr.length)
                val lineText = titleStr.substring(lineStart, lineEnd).trimEnd('\n')
                if (lineText.isNotEmpty()) {
                    canvas.drawText(lineText, margin, y - titleLayout.getLineAscent(lineIdx), titlePaint)
                }
                y += lineH + 4f
            }

            y += 8f
            canvas.drawLine(margin, y, pageW - margin, y, linePaint)
            y += 24f

            // Body (with full native Android Unicode/Bengali/Emoji support via StaticLayout)
            val bodyText = note.displayBody().ifBlank { "(This note is empty)" }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 11.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val bodyLayout = StaticLayout.Builder
                .obtain(bodyText, 0, bodyText.length, bodyPaint, contentW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(5.5f, 1f)
                .setIncludePad(false)
                .build()

            for (lineIdx in 0 until bodyLayout.lineCount) {
                val lineH = (bodyLayout.getLineBottom(lineIdx) - bodyLayout.getLineTop(lineIdx)).toFloat()
                if (y + lineH > maxContentBottom) {
                    y = nextPage()
                }
                val lineStart = bodyLayout.getLineStart(lineIdx).coerceIn(0, bodyText.length)
                val lineEnd = bodyLayout.getLineEnd(lineIdx).coerceIn(lineStart, bodyText.length)
                val lineText = bodyText.substring(lineStart, lineEnd).trimEnd('\n')
                if (lineText.isNotEmpty()) {
                    canvas.drawText(lineText, margin, y - bodyLayout.getLineAscent(lineIdx), bodyPaint)
                }
                y += lineH
            }

            doc.finishPage(page)
            saveToDownloads(context, fileName, "application/pdf") { out ->
                doc.writeTo(out)
            }
        } finally {
            doc.close()
        }
        fileName
    }

    private fun saveToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create Downloads entry")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    writer(out)
                } ?: throw IllegalStateException("Could not open output stream")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                ?: throw IllegalStateException("Downloads directory unavailable")
            if (!dir.exists() && !dir.mkdirs()) {
                throw IllegalStateException("Could not create Downloads directory")
            }
            val dotIdx = fileName.lastIndexOf('.')
            val base = if (dotIdx > 0) fileName.substring(0, dotIdx) else fileName
            val ext = if (dotIdx > 0) fileName.substring(dotIdx) else ""
            var targetFile = File(dir, fileName)
            var suffix = 2
            while (targetFile.exists()) {
                targetFile = File(dir, "$base ($suffix)$ext")
                suffix += 1
            }
            try {
                FileOutputStream(targetFile).use { out ->
                    writer(out)
                    out.flush()
                }
            } catch (t: Throwable) {
                runCatching { if (targetFile.exists()) targetFile.delete() }
                throw t
            }
        }
    }
}
