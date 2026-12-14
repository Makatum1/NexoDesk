package com.example.engine

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.model.CalcWorkbook
import com.example.model.CellCoord
import com.example.model.ImpressPresentation
import com.example.model.ParagraphKind
import com.example.model.SlideElementKind
import com.example.model.WriterBlock
import com.example.model.WriterDocument
import java.io.File
import java.io.FileOutputStream

object PdfExporter {

    fun exportWriterToPdf(document: WriterDocument, outFile: File) {
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 72dpi
        val pageHeight = 842
        val margin = 48f
        val maxWidth = pageWidth - margin * 2

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = margin + 16f

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - margin) {
                pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = margin + 16f
            }
        }

        var numberedIdx = 1
        document.blocks.forEach { block ->
            when (block) {
                is WriterBlock.Paragraph -> {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textSize = block.style.fontSizeSp.coerceIn(10f, 30f)
                        color = runCatching { Color.parseColor(block.style.textColorHex) }.getOrDefault(Color.DKGRAY)
                        val tfStyle = when {
                            block.style.bold && block.style.italic -> Typeface.BOLD_ITALIC
                            block.style.bold -> Typeface.BOLD
                            block.style.italic -> Typeface.ITALIC
                            else -> Typeface.NORMAL
                        }
                        typeface = Typeface.create(Typeface.SANS_SERIF, tfStyle)
                        isUnderlineText = block.style.underline
                        isStrikeThruText = block.style.strikethrough
                    }
                    val prefix = when (block.kind) {
                        ParagraphKind.BULLET -> "• "
                        ParagraphKind.NUMBERED -> "${numberedIdx++}. "
                        ParagraphKind.QUOTE -> "│ "
                        else -> { numberedIdx = 1; "" }
                    }
                    val lines = wrapText(prefix + block.text, paint, maxWidth)
                    val lineHeight = paint.textSize * 1.45f
                    lines.forEach { line ->
                        ensureSpace(lineHeight)
                        canvas.drawText(line, margin, y, paint)
                        y += lineHeight
                    }
                    y += if (block.kind == ParagraphKind.HEADING_1) 12f else 6f
                }
                is WriterBlock.Table -> {
                    numberedIdx = 1
                    val colCount = block.rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
                    val colWidth = maxWidth / colCount
                    val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.DKGRAY }
                    val borderPaint = Paint().apply { style = Paint.Style.STROKE; color = Color.LTGRAY; strokeWidth = 1f }
                    val headerBg = Paint().apply { style = Paint.Style.FILL; color = Color.parseColor("#E8EFF8") }

                    block.rows.forEachIndexed { rIdx, row ->
                        val rowHeight = 24f
                        ensureSpace(rowHeight + 4f)
                        if (rIdx == 0 && block.hasHeaderRow) {
                            canvas.drawRect(margin, y - 16f, margin + maxWidth, y - 16f + rowHeight, headerBg)
                            cellPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        } else {
                            cellPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                        }
                        row.forEachIndexed { cIdx, cellText ->
                            val x = margin + cIdx * colWidth
                            canvas.drawRect(x, y - 16f, x + colWidth, y - 16f + rowHeight, borderPaint)
                            canvas.drawText(cellText.take(28), x + 4f, y, cellPaint)
                        }
                        y += rowHeight
                    }
                    y += 10f
                }
                is WriterBlock.HorizontalRule -> {
                    numberedIdx = 1
                    ensureSpace(16f)
                    val linePaint = Paint().apply { color = Color.LTGRAY; strokeWidth = 1.5f }
                    canvas.drawLine(margin, y, margin + maxWidth, y, linePaint)
                    y += 16f
                }
                is WriterBlock.Image -> {
                    numberedIdx = 1
                    val bmp = runCatching { android.graphics.BitmapFactory.decodeFile(block.imagePath) }.getOrNull()
                    if (bmp != null) {
                        val scale = (maxWidth / bmp.width.coerceAtLeast(1)).coerceAtMost(1f)
                        val drawW = (bmp.width * scale).coerceAtMost(maxWidth)
                        val drawH = (bmp.height * scale).coerceAtMost(pageHeight - margin * 2 - 40f)
                        ensureSpace(drawH + 14f)
                        val dst = android.graphics.RectF(margin, y, margin + drawW, y + drawH)
                        canvas.drawBitmap(bmp, null, dst, null)
                        y += drawH + 12f
                        bmp.recycle()
                    }
                }
            }
        }

        pdf.finishPage(page)
        outFile.parentFile?.mkdirs()
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
    }

    fun exportCalcToPdf(workbook: CalcWorkbook, outFile: File) {
        val pdf = PdfDocument()
        val pageWidth = 842 // A4 Landscape
        val pageHeight = 595
        val margin = 36f
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = Color.parseColor("#1D7F47")
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f; color = Color.DKGRAY }
        val borderPaint = Paint().apply { style = Paint.Style.STROKE; color = Color.LTGRAY; strokeWidth = 0.8f }
        val headerBg = Paint().apply { style = Paint.Style.FILL; color = Color.parseColor("#E0F5E9") }

        workbook.sheets.forEachIndexed { sheetIdx, sheet ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, sheetIdx + 1).create())
            val canvas = page.canvas
            canvas.drawText("${workbook.title} — ${sheet.name}", margin, margin + 12f, titlePaint)

            val maxRow = (sheet.cells.keys.maxOfOrNull { it.row } ?: 5).coerceAtMost(24)
            val maxCol = (sheet.cells.keys.maxOfOrNull { it.col } ?: 4).coerceIn(3, 8)
            val colWidth = (pageWidth - margin * 2) / (maxCol + 1)
            val rowHeight = 20f
            var y = margin + 36f

            for (r in 0..maxRow) {
                for (c in 0..maxCol) {
                    val x = margin + c * colWidth
                    if (r == 0) {
                        canvas.drawRect(x, y, x + colWidth, y + rowHeight, headerBg)
                        cellPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    } else {
                        cellPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    }
                    canvas.drawRect(x, y, x + colWidth, y + rowHeight, borderPaint)
                    val value = FormulaEngine.evaluateCell(sheet, CellCoord(r, c)).displayValue
                    canvas.drawText(value.take(22), x + 4f, y + 14f, cellPaint)
                }
                y += rowHeight
            }
            pdf.finishPage(page)
        }

        outFile.parentFile?.mkdirs()
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
    }

    fun exportImpressToPdf(presentation: ImpressPresentation, outFile: File) {
        val pdf = PdfDocument()
        val pageWidth = 842
        val pageHeight = 474 // 16:9 widescreen
        val bgColor = runCatching { Color.parseColor(presentation.theme.backgroundHex) }.getOrDefault(Color.WHITE)
        val accentColor = runCatching { Color.parseColor(presentation.theme.accentHex) }.getOrDefault(Color.parseColor("#D4531A"))
        val titleColor = runCatching { Color.parseColor(presentation.theme.titleColorHex) }.getOrDefault(Color.BLACK)
        val bodyColor = runCatching { Color.parseColor(presentation.theme.bodyColorHex) }.getOrDefault(Color.DKGRAY)

        presentation.slides.forEachIndexed { idx, slide ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create())
            val canvas = page.canvas
            canvas.drawColor(bgColor)
            val accentPaint = Paint().apply { color = accentColor }
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 12f, accentPaint)

            var y = 76f
            slide.elements.forEach { el ->
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = (el.fontSizeSp * 1.1f).coerceIn(13f, 34f)
                    color = if (el.kind == SlideElementKind.TITLE) titleColor else bodyColor
                    typeface = Typeface.create(
                        Typeface.SANS_SERIF,
                        if (el.bold) Typeface.BOLD else Typeface.NORMAL
                    )
                }
                el.text.lines().forEach { line ->
                    val prefix = if (el.kind == SlideElementKind.BULLETS) "• " else ""
                    wrapText(prefix + line, paint, pageWidth - 112f).forEach { wrapped ->
                        canvas.drawText(wrapped, 56f, y, paint)
                        y += paint.textSize * 1.4f
                    }
                }
                y += 16f
            }

            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = bodyColor }
            canvas.drawText("NexoDesk • ${idx + 1} / ${presentation.slides.size}", pageWidth - 140f, pageHeight - 20f, footerPaint)
            pdf.finishPage(page)
        }

        outFile.parentFile?.mkdirs()
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isEmpty()) return listOf("")
        val result = mutableListOf<String>()
        text.split('\n').forEach { paragraph ->
            val words = paragraph.split(' ')
            val line = StringBuilder()
            words.forEach { word ->
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    line.clear()
                    line.append(candidate)
                } else {
                    if (line.isNotEmpty()) result.add(line.toString())
                    line.clear()
                    line.append(word)
                }
            }
            result.add(line.toString())
        }
        return result
    }
}
