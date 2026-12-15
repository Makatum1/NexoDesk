package com.example.engine

import com.example.model.ParagraphKind
import com.example.model.WriterBlock
import com.example.model.WriterCharacterSpan
import com.example.model.WriterDocument
import com.example.model.WriterTextStyle

/**
 * Motor de estilos de carácter por selección, edición incremental con conservación de formato
 * y operaciones seguras de filas y columnas en tablas de Writer.
 */
object WriterTextAndTableEngine {

    /**
     * Devuelve el estilo efectivo de un carácter en [charIndex] dentro del párrafo [paragraph].
     */
    fun styleAtChar(paragraph: WriterBlock.Paragraph, charIndex: Int): WriterTextStyle {
        if (charIndex < 0 || charIndex >= paragraph.text.length) return paragraph.style
        return paragraph.spans.firstOrNull { charIndex in it.start until it.end }?.style ?: paragraph.style
    }

    /**
     * Normaliza la lista de spans de un párrafo: recorta a límites válidos, ordena,
     * fusiona intervalos adyacentes idénticos y omite los que coinciden con [baseStyle].
     */
    fun normalizeSpans(
        textLength: Int,
        baseStyle: WriterTextStyle,
        rawSpans: List<WriterCharacterSpan>
    ): List<WriterCharacterSpan> {
        if (textLength <= 0 || rawSpans.isEmpty()) return emptyList()
        val sorted = rawSpans
            .mapNotNull { span ->
                val s = span.start.coerceIn(0, textLength)
                val e = span.end.coerceIn(0, textLength)
                if (e > s && span.style != baseStyle) WriterCharacterSpan(s, e, span.style) else null
            }
            .sortedWith(compareBy({ it.start }, { it.end }))

        val merged = mutableListOf<WriterCharacterSpan>()
        for (span in sorted) {
            val prev = merged.lastOrNull()
            if (prev != null && prev.end >= span.start) {
                if (prev.style == span.style) {
                    merged[merged.lastIndex] = prev.copy(end = maxOf(prev.end, span.end))
                } else if (span.start < prev.end) {
                    if (span.start > prev.start) {
                        merged[merged.lastIndex] = prev.copy(end = span.start)
                        merged.add(span)
                    } else {
                        merged[merged.lastIndex] = span
                    }
                    if (prev.end > span.end) {
                        merged.add(WriterCharacterSpan(span.end, prev.end, prev.style))
                    }
                } else {
                    merged.add(span)
                }
            } else {
                merged.add(span)
            }
        }
        return merged.filter { it.end > it.start && it.style != baseStyle }
    }

    /**
     * Devuelve la cobertura completa de `[0, paragraph.text.length)` separada en runs contiguos.
     */
    fun resolveContinuousRuns(paragraph: WriterBlock.Paragraph): List<WriterCharacterSpan> {
        val len = paragraph.text.length
        if (len == 0) return emptyList()
        val norm = normalizeSpans(len, paragraph.style, paragraph.spans)
        if (norm.isEmpty()) return listOf(WriterCharacterSpan(0, len, paragraph.style))

        val result = mutableListOf<WriterCharacterSpan>()
        var cursor = 0
        for (span in norm) {
            if (span.start > cursor) {
                result.add(WriterCharacterSpan(cursor, span.start, paragraph.style))
            }
            result.add(span)
            cursor = span.end
        }
        if (cursor < len) {
            result.add(WriterCharacterSpan(cursor, len, paragraph.style))
        }
        return result
    }

    /**
     * Aplica [transform] únicamente al rango de caracteres `[rangeStart, rangeEnd)` dentro del párrafo.
     * No modifica caracteres fuera de la selección.
     */
    fun applyStyleToRange(
        paragraph: WriterBlock.Paragraph,
        rangeStart: Int,
        rangeEnd: Int,
        transform: (WriterTextStyle) -> WriterTextStyle
    ): WriterBlock.Paragraph {
        val len = paragraph.text.length
        val s = rangeStart.coerceIn(0, len)
        val e = rangeEnd.coerceIn(s, len)
        if (s == e) return paragraph

        val charStyles = Array(len) { idx ->
            val current = styleAtChar(paragraph, idx)
            if (idx in s until e) transform(current) else current
        }

        val allEqual = charStyles.all { it == charStyles[0] }
        if (allEqual) {
            return paragraph.copy(style = charStyles[0], spans = emptyList())
        }

        val runs = mutableListOf<WriterCharacterSpan>()
        var runStart = 0
        for (i in 1 until len) {
            if (charStyles[i] != charStyles[runStart]) {
                if (charStyles[runStart] != paragraph.style) {
                    runs.add(WriterCharacterSpan(runStart, i, charStyles[runStart]))
                }
                runStart = i
            }
        }
        if (charStyles[runStart] != paragraph.style) {
            runs.add(WriterCharacterSpan(runStart, len, charStyles[runStart]))
        }
        return paragraph.copy(spans = runs)
    }

    /**
     * Limpia el formato de carácter (y de tipo de párrafo si cubre el párrafo completo)
     * únicamente en el rango `[rangeStart, rangeEnd)`.
     */
    fun clearFormatInRange(
        paragraph: WriterBlock.Paragraph,
        rangeStart: Int,
        rangeEnd: Int
    ): WriterBlock.Paragraph {
        val len = paragraph.text.length
        val s = rangeStart.coerceIn(0, len)
        val e = rangeEnd.coerceIn(s, len)
        val cleanDefault = WriterTextStyle(align = paragraph.style.align)
        if (s == 0 && e == len) {
            return paragraph.copy(kind = ParagraphKind.NORMAL, style = WriterTextStyle(), spans = emptyList())
        }
        return applyStyleToRange(paragraph, s, e) { cleanDefault }
    }

    /**
     * Aplica un cambio de formato sobre un rango global [globalStart, globalEnd) de una lista
     * contigua de párrafos unidos por `\n`.
     */
    fun applyStyleToParagraphRunSelection(
        paragraphs: List<WriterBlock.Paragraph>,
        globalStart: Int,
        globalEnd: Int,
        transform: (WriterTextStyle) -> WriterTextStyle
    ): List<WriterBlock.Paragraph> {
        if (paragraphs.isEmpty()) return paragraphs
        val joinedLen = paragraphs.sumOf { it.text.length } + (paragraphs.size - 1).coerceAtLeast(0)
        val selStart = globalStart.coerceIn(0, joinedLen)
        val selEnd = globalEnd.coerceIn(selStart, joinedLen)
        if (selStart == selEnd) return paragraphs

        var offset = 0
        return paragraphs.mapIndexed { idx, p ->
            val pStart = offset
            val pEnd = pStart + p.text.length
            offset = pEnd + if (idx < paragraphs.lastIndex) 1 else 0

            val overlapStart = maxOf(selStart, pStart) - pStart
            val overlapEnd = minOf(selEnd, pEnd) - pStart
            if (overlapEnd > overlapStart) {
                applyStyleToRange(p, overlapStart, overlapEnd, transform)
            } else {
                p
            }
        }
    }

    fun clearFormatInParagraphRunSelection(
        paragraphs: List<WriterBlock.Paragraph>,
        globalStart: Int,
        globalEnd: Int
    ): List<WriterBlock.Paragraph> {
        if (paragraphs.isEmpty()) return paragraphs
        val joinedLen = paragraphs.sumOf { it.text.length } + (paragraphs.size - 1).coerceAtLeast(0)
        val selStart = globalStart.coerceIn(0, joinedLen)
        val selEnd = globalEnd.coerceIn(selStart, joinedLen)
        if (selStart == selEnd) return paragraphs

        var offset = 0
        return paragraphs.mapIndexed { idx, p ->
            val pStart = offset
            val pEnd = pStart + p.text.length
            offset = pEnd + if (idx < paragraphs.lastIndex) 1 else 0

            val overlapStart = maxOf(selStart, pStart) - pStart
            val overlapEnd = minOf(selEnd, pEnd) - pStart
            if (overlapEnd > overlapStart) {
                clearFormatInRange(p, overlapStart, overlapEnd)
            } else {
                p
            }
        }
    }

    /**
     * Obtiene el estilo representativo de la selección actual o de la posición del cursor.
     */
    fun styleForGlobalSelection(
        paragraphs: List<WriterBlock.Paragraph>,
        globalStart: Int,
        globalEnd: Int
    ): WriterTextStyle {
        if (paragraphs.isEmpty()) return WriterTextStyle()
        val minSel = minOf(globalStart, globalEnd)
        val maxSel = maxOf(globalStart, globalEnd)

        var offset = 0
        if (minSel == maxSel) {
            for (i in paragraphs.indices) {
                val p = paragraphs[i]
                val pStart = offset
                val pEnd = pStart + p.text.length
                if (minSel in pStart..pEnd) {
                    val local = minSel - pStart
                    return if (p.text.isEmpty()) {
                        p.style
                    } else if (local > 0) {
                        styleAtChar(p, (local - 1).coerceIn(0, p.text.lastIndex))
                    } else {
                        styleAtChar(p, 0)
                    }
                }
                offset = pEnd + 1
            }
            return paragraphs.last().style
        }

        // Selección activa: verificar estilo uniforme/combinado en los caracteres seleccionados
        val collected = mutableListOf<WriterTextStyle>()
        for (i in paragraphs.indices) {
            val p = paragraphs[i]
            val pStart = offset
            val pEnd = pStart + p.text.length
            val ovStart = (maxOf(minSel, pStart) - pStart).coerceIn(0, p.text.length)
            val ovEnd = (minOf(maxSel, pEnd) - pStart).coerceIn(ovStart, p.text.length)
            if (ovEnd > ovStart) {
                for (c in ovStart until ovEnd) {
                    collected.add(styleAtChar(p, c))
                }
            }
            offset = pEnd + 1
        }
        val first = collected.firstOrNull() ?: return paragraphs.first().style
        return first.copy(
            bold = collected.all { it.bold },
            italic = collected.all { it.italic },
            underline = collected.all { it.underline },
            strikethrough = collected.all { it.strikethrough }
        )
    }

    /**
     * Sincroniza la edición de texto (`oldText` -> `newText`) preservando exactamente
     * todos los estilos de carácter y párrafo existentes y aplicando [typingStyle] al texto recién escrito.
     */
    fun syncEditedParagraphRunWithSpans(
        oldParagraphs: List<WriterBlock.Paragraph>,
        newFullText: String,
        previousSelectionMin: Int,
        previousSelectionMax: Int,
        typingStyle: WriterTextStyle? = null
    ): List<WriterBlock.Paragraph> {
        val oldFullText = oldParagraphs.joinToString("\n") { it.text }
        if (oldFullText == newFullText) return oldParagraphs

        // Construir array paralelo de estilos + metadato de párrafo origen por cada char de oldFullText
        val oldLen = oldFullText.length
        val oldStyles = ArrayList<WriterTextStyle>(oldLen)
        val oldParaByLine = ArrayList<WriterBlock.Paragraph>(oldParagraphs.size)

        oldParagraphs.forEachIndexed { idx, p ->
            oldParaByLine.add(p)
            for (c in p.text.indices) {
                oldStyles.add(styleAtChar(p, c))
            }
            if (idx < oldParagraphs.lastIndex) {
                oldStyles.add(p.style) // posición del '\n'
            }
        }

        // Localizar prefijo y sufijo común respetando la selección previa para no desplazar estilos
        val maxPrefixLimit = minOf(previousSelectionMin.coerceIn(0, oldLen), newFullText.length)
        var prefix = 0
        while (prefix < maxPrefixLimit && oldFullText[prefix] == newFullText[prefix]) {
            prefix++
        }
        // Si el cambio ocurrió fuera del límite previo (ej. autocorrector o edición externa), extender prefijo
        if (prefix == maxPrefixLimit && maxPrefixLimit < minOf(oldLen, newFullText.length)) {
            while (prefix < minOf(oldLen, newFullText.length) && oldFullText[prefix] == newFullText[prefix]) {
                prefix++
            }
        }

        val maxSuffixFromOld = (oldLen - maxOf(previousSelectionMax, prefix)).coerceAtLeast(0)
        val maxSuffixLimit = minOf(oldLen - prefix, newFullText.length - prefix, maxSuffixFromOld.coerceAtLeast(0).let {
            if (it == 0 && previousSelectionMin == previousSelectionMax && oldFullText.length > prefix) {
                // Cuando autocorrección cambia antes del cursor, permitir sufijo real completo hasta prefix
                minOf(oldLen - prefix, newFullText.length - prefix)
            } else it
        })
        var suffix = 0
        while (suffix < minOf(oldLen - prefix, newFullText.length - prefix)) {
            if (suffix >= maxSuffixLimit && previousSelectionMax >= prefix && oldFullText[oldLen - 1 - suffix] != newFullText[newFullText.length - 1 - suffix]) {
                break
            }
            if (oldFullText[oldLen - 1 - suffix] != newFullText[newFullText.length - 1 - suffix]) break
            suffix++
            if (suffix >= maxSuffixLimit && maxSuffixLimit > 0 && (oldLen - suffix) <= previousSelectionMax) break
        }

        val insertedCount = (newFullText.length - prefix - suffix).coerceAtLeast(0)
        val fallbackStyle = when {
            typingStyle != null -> typingStyle
            prefix > 0 && prefix - 1 < oldStyles.size -> oldStyles[prefix - 1]
            prefix < oldStyles.size -> oldStyles[prefix]
            else -> oldParagraphs.lastOrNull()?.style ?: WriterTextStyle()
        }

        val newStyles = ArrayList<WriterTextStyle>(newFullText.length)
        for (i in 0 until prefix) {
            newStyles.add(oldStyles[i])
        }
        repeat(insertedCount) {
            newStyles.add(fallbackStyle)
        }
        val oldSuffixStart = (oldLen - suffix).coerceIn(0, oldLen)
        for (i in oldSuffixStart until oldLen) {
            newStyles.add(oldStyles[i])
        }

        // Determinar de qué párrafo origen hereda cada línea resultante (kind, indent, align, etc.)
        val newLines = newFullText.split('\n')
        val oldLineAtPrefix = lineIndexForOffset(oldFullText, prefix)
        val lineDelta = newLines.size - oldParagraphs.size

        var globalCharCursor = 0
        return newLines.mapIndexed { newLineIdx, lineText ->
            val srcPara: WriterBlock.Paragraph = when {
                lineDelta == 0 -> oldParagraphs.getOrNull(newLineIdx) ?: WriterBlock.Paragraph()
                lineDelta > 0 -> {
                    when {
                        newLineIdx <= oldLineAtPrefix -> oldParagraphs.getOrNull(newLineIdx) ?: WriterBlock.Paragraph()
                        newLineIdx <= oldLineAtPrefix + lineDelta -> {
                            val parent = oldParagraphs.getOrNull(oldLineAtPrefix) ?: WriterBlock.Paragraph()
                            val nextKind = when (parent.kind) {
                                ParagraphKind.HEADING_1, ParagraphKind.HEADING_2, ParagraphKind.HEADING_3 -> ParagraphKind.NORMAL
                                ParagraphKind.BULLET -> ParagraphKind.BULLET
                                ParagraphKind.NUMBERED -> ParagraphKind.NUMBERED
                                else -> ParagraphKind.NORMAL
                            }
                            val nextStyle = if (nextKind == ParagraphKind.NORMAL &&
                                (parent.kind == ParagraphKind.HEADING_1 ||
                                    parent.kind == ParagraphKind.HEADING_2 ||
                                    parent.kind == ParagraphKind.HEADING_3)
                            ) {
                                (typingStyle ?: parent.style).copy(
                                    bold = typingStyle?.bold ?: false,
                                    fontSizeSp = ParagraphKind.NORMAL.defaultFontSizeSp
                                )
                            } else {
                                typingStyle ?: parent.style
                            }
                            WriterBlock.Paragraph(kind = nextKind, style = nextStyle)
                        }
                        else -> oldParagraphs.getOrNull(newLineIdx - lineDelta) ?: WriterBlock.Paragraph()
                    }
                }
                else -> {
                    val mergeLine = lineIndexForOffset(newFullText, prefix)
                    if (newLineIdx <= mergeLine) {
                        oldParagraphs.getOrNull(newLineIdx) ?: WriterBlock.Paragraph()
                    } else {
                        oldParagraphs.getOrNull(newLineIdx - lineDelta) ?: WriterBlock.Paragraph()
                    }
                }
            }

            val lineStart = globalCharCursor
            val lineEnd = lineStart + lineText.length
            globalCharCursor = lineEnd + 1

            if (lineText.isEmpty()) {
                val emptyStyle = typingStyle?.takeIf { newLineIdx == lineIndexForOffset(newFullText, prefix + insertedCount) }
                    ?: srcPara.style
                srcPara.copy(text = "", style = emptyStyle, spans = emptyList())
            } else {
                val sliceStyles = (lineStart until lineEnd).map { idx ->
                    newStyles.getOrElse(idx) { srcPara.style }
                }
                val baseStyle = srcPara.style
                val allSameAsSingle = sliceStyles.all { it == sliceStyles[0] }
                if (allSameAsSingle && sliceStyles[0] != baseStyle && newParagraphsMatchLine(lineText, sliceStyles[0], srcPara)) {
                    srcPara.copy(text = lineText, style = sliceStyles[0], spans = emptyList())
                } else {
                    val rebuiltSpans = mutableListOf<WriterCharacterSpan>()
                    var rStart = 0
                    for (k in 1 until sliceStyles.size) {
                        if (sliceStyles[k] != sliceStyles[rStart]) {
                            if (sliceStyles[rStart] != baseStyle) {
                                rebuiltSpans.add(WriterCharacterSpan(rStart, k, sliceStyles[rStart]))
                            }
                            rStart = k
                        }
                    }
                    if (sliceStyles[rStart] != baseStyle) {
                        rebuiltSpans.add(WriterCharacterSpan(rStart, sliceStyles.size, sliceStyles[rStart]))
                    }
                    srcPara.copy(text = lineText, style = baseStyle, spans = rebuiltSpans)
                }
            }
        }
    }

    private fun newParagraphsMatchLine(
        lineText: String,
        uniformStyle: WriterTextStyle,
        srcPara: WriterBlock.Paragraph
    ): Boolean = lineText.isNotEmpty() && srcPara.text.isEmpty() && uniformStyle != srcPara.style

    private fun lineIndexForOffset(text: String, offset: Int): Int {
        val safe = offset.coerceIn(0, text.length)
        var lines = 0
        for (i in 0 until safe) {
            if (text[i] == '\n') lines++
        }
        return lines
    }

    // ==================== OPERACIONES EN TABLAS DE WRITER ====================

    fun insertTableRow(
        table: WriterBlock.Table,
        rowIndex: Int,
        above: Boolean
    ): WriterBlock.Table {
        val cols = table.rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        val targetIdx = if (above) rowIndex.coerceIn(0, table.rows.size) else (rowIndex + 1).coerceIn(0, table.rows.size)
        val mutable = table.rows.toMutableList()
        mutable.add(targetIdx, List(cols) { "" })
        return table.copy(rows = mutable)
    }

    fun insertTableColumn(
        table: WriterBlock.Table,
        colIndex: Int,
        left: Boolean
    ): WriterBlock.Table {
        val cols = table.rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        val targetIdx = if (left) colIndex.coerceIn(0, cols) else (colIndex + 1).coerceIn(0, cols)
        val newRows = table.rows.mapIndexed { rIdx, row ->
            val padded = if (row.size < cols) row + List(cols - row.size) { "" } else row
            val mutableRow = padded.toMutableList()
            val label = if (table.hasHeaderRow && rIdx == 0) "Columna ${cols + 1}" else ""
            mutableRow.add(targetIdx, label)
            mutableRow
        }
        return table.copy(rows = newRows)
    }

    fun deleteTableRow(
        table: WriterBlock.Table,
        rowIndex: Int
    ): Result<WriterBlock.Table> {
        if (table.rows.size <= 1) {
            return Result.failure(IllegalStateException("No se puede eliminar la única fila de la tabla."))
        }
        val safeIdx = rowIndex.coerceIn(0, table.rows.lastIndex)
        val remaining = table.rows.filterIndexed { idx, _ -> idx != safeIdx }
        return Result.success(table.copy(rows = remaining))
    }

    fun deleteTableColumn(
        table: WriterBlock.Table,
        colIndex: Int
    ): Result<WriterBlock.Table> {
        val cols = table.rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        if (cols <= 1) {
            return Result.failure(IllegalStateException("No se puede eliminar la única columna de la tabla."))
        }
        val safeIdx = colIndex.coerceIn(0, cols - 1)
        val newRows = table.rows.map { row ->
            val padded = if (row.size < cols) row + List(cols - row.size) { "" } else row
            padded.filterIndexed { idx, _ -> idx != safeIdx }
        }
        return Result.success(table.copy(rows = newRows))
    }

    fun tableRowHasContent(table: WriterBlock.Table, rowIndex: Int): Boolean {
        return table.rows.getOrNull(rowIndex)?.any { it.isNotBlank() } == true
    }

    fun tableColumnHasContent(table: WriterBlock.Table, colIndex: Int): Boolean {
        return table.rows.any { row -> row.getOrNull(colIndex)?.isNotBlank() == true }
    }

    fun appendBlocksWithCursorOffset(document: WriterDocument, extraParagraphs: List<WriterBlock.Paragraph>): WriterDocument {
        val isSingleBlankDoc = document.blocks.size == 1 &&
            (document.blocks.firstOrNull() as? WriterBlock.Paragraph)?.text?.isBlank() == true
        val finalBlocks = if (isSingleBlankDoc) extraParagraphs else (document.blocks + extraParagraphs)
        return document.copy(blocks = finalBlocks)
    }
}
