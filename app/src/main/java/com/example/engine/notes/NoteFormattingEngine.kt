package com.example.engine.notes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.example.model.notes.NoteTextSpan

data class PendingNoteFormatting(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val headingLevel: Int = 0,
    val highlightColorHex: String? = null,
    val textColorHex: String? = null
) {
    val hasAny: Boolean
        get() = bold || italic || underline || strikethrough || headingLevel > 0 ||
            !highlightColorHex.isNullOrBlank() || !textColorHex.isNullOrBlank()
}

/**
 * Motor de formato enriquecido para el cuerpo de las Notas Nexo.
 * Soporta selección parcial exacta, formato pendiente al escribir y ajuste de rangos al editar.
 */
object NoteFormattingEngine {

    fun adjustSpansForTextChange(
        oldText: String,
        newText: String,
        oldSpans: List<NoteTextSpan>,
        pending: PendingNoteFormatting
    ): List<NoteTextSpan> {
        if (oldText == newText) return normalizeSpans(oldSpans, newText.length)

        // Calcular prefijo y sufijo común
        var prefix = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) {
            prefix++
        }
        var oldSuffix = oldText.length
        var newSuffix = newText.length
        while (oldSuffix > prefix && newSuffix > prefix &&
            oldText[oldSuffix - 1] == newText[newSuffix - 1]
        ) {
            oldSuffix--
            newSuffix--
        }

        val delta = (newText.length - oldText.length)
        val removedStart = prefix
        val removedEnd = oldSuffix
        val insertedLen = newSuffix - prefix

        val updated = mutableListOf<NoteTextSpan>()
        for (span in oldSpans) {
            val s = span.start
            val e = span.end
            if (e <= s) continue

            if (e <= removedStart) {
                updated += span
            } else if (s >= removedEnd) {
                val ns = (s + delta).coerceIn(0, newText.length)
                val ne = (e + delta).coerceIn(ns, newText.length)
                if (ne > ns) updated += span.copy(start = ns, end = ne)
            } else {
                // Span solapado con el tramo editado
                val ns = minOf(s, removedStart).coerceIn(0, newText.length)
                val ne = (e + delta).coerceIn(ns, newText.length)
                if (ne > ns) updated += span.copy(start = ns, end = ne)
            }
        }

        // Si el usuario insertó caracteres nuevos con formato pendiente activo, añadir span
        if (insertedLen > 0 && pending.hasAny) {
            updated += NoteTextSpan(
                start = prefix,
                end = (prefix + insertedLen).coerceAtMost(newText.length),
                bold = pending.bold,
                italic = pending.italic,
                underline = pending.underline,
                strikethrough = pending.strikethrough,
                headingLevel = pending.headingLevel,
                highlightColorHex = pending.highlightColorHex,
                textColorHex = pending.textColorHex
            )
        }

        return normalizeSpans(updated, newText.length)
    }

    fun toggleStyleOnSelection(
        textLength: Int,
        spans: List<NoteTextSpan>,
        selStart: Int,
        selEnd: Int,
        transform: (NoteTextSpan) -> NoteTextSpan
    ): List<NoteTextSpan> {
        val a = minOf(selStart, selEnd).coerceIn(0, textLength)
        val b = maxOf(selStart, selEnd).coerceIn(0, textLength)
        if (a >= b) return normalizeSpans(spans, textLength)

        val result = mutableListOf<NoteTextSpan>()
        var covered = false
        for (span in spans) {
            if (span.end <= a || span.start >= b) {
                result += span
                continue
            }
            covered = true
            if (span.start < a) {
                result += span.copy(end = a)
            }
            val midStart = maxOf(span.start, a)
            val midEnd = minOf(span.end, b)
            val transformed = transform(span.copy(start = midStart, end = midEnd))
            if (!isEmptyStyle(transformed) && transformed.end > transformed.start) {
                result += transformed
            }
            if (span.end > b) {
                result += span.copy(start = b)
            }
        }
        if (!covered) {
            val fresh = transform(NoteTextSpan(start = a, end = b))
            if (!isEmptyStyle(fresh)) {
                result += fresh
            }
        }
        return normalizeSpans(result, textLength)
    }

    fun clearFormattingOnSelection(
        textLength: Int,
        spans: List<NoteTextSpan>,
        selStart: Int,
        selEnd: Int
    ): List<NoteTextSpan> {
        val a = minOf(selStart, selEnd).coerceIn(0, textLength)
        val b = maxOf(selStart, selEnd).coerceIn(0, textLength)
        if (a >= b) return normalizeSpans(spans, textLength)

        val result = mutableListOf<NoteTextSpan>()
        for (span in spans) {
            if (span.end <= a || span.start >= b) {
                result += span
            } else {
                if (span.start < a) result += span.copy(end = a)
                if (span.end > b) result += span.copy(start = b)
            }
        }
        return normalizeSpans(result, textLength)
    }

    fun activeStyleAtCursor(
        spans: List<NoteTextSpan>,
        selStart: Int,
        selEnd: Int
    ): PendingNoteFormatting {
        val a = minOf(selStart, selEnd)
        val b = maxOf(selStart, selEnd)
        val overlapping = if (a == b) {
            val probe = (a - 1).coerceAtLeast(0)
            spans.filter { probe >= it.start && probe < it.end }
        } else {
            spans.filter { it.end > a && it.start < b }
        }
        if (overlapping.isEmpty()) return PendingNoteFormatting()
        return PendingNoteFormatting(
            bold = overlapping.any { it.bold },
            italic = overlapping.any { it.italic },
            underline = overlapping.any { it.underline },
            strikethrough = overlapping.any { it.strikethrough },
            headingLevel = overlapping.maxOf { it.headingLevel },
            highlightColorHex = overlapping.firstOrNull { !it.highlightColorHex.isNullOrBlank() }?.highlightColorHex,
            textColorHex = overlapping.firstOrNull { !it.textColorHex.isNullOrBlank() }?.textColorHex
        )
    }

    fun buildAnnotatedBody(
        text: String,
        spans: List<NoteTextSpan>,
        searchQuery: String = "",
        activeSearchIndex: Int = -1
    ): AnnotatedString {
        return buildAnnotatedString {
            append(text)
            spans.forEach { span ->
                val s = span.start.coerceIn(0, text.length)
                val e = span.end.coerceIn(s, text.length)
                if (s < e) {
                    val dec = when {
                        span.underline && span.strikethrough ->
                            TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                        span.underline -> TextDecoration.Underline
                        span.strikethrough -> TextDecoration.LineThrough
                        else -> TextDecoration.None
                    }
                    val size = when (span.headingLevel) {
                        1 -> 22.sp
                        2 -> 18.sp
                        else -> androidx.compose.ui.unit.TextUnit.Unspecified
                    }
                    val weight = when {
                        span.bold || span.headingLevel > 0 -> FontWeight.Bold
                        else -> null
                    }
                    val bgColor = parseHexColor(span.highlightColorHex)
                    val fgColor = parseHexColor(span.textColorHex)
                    addStyle(
                        style = SpanStyle(
                            fontWeight = weight,
                            fontStyle = if (span.italic) FontStyle.Italic else null,
                            textDecoration = dec,
                            fontSize = size,
                            background = bgColor ?: Color.Unspecified,
                            color = fgColor ?: Color.Unspecified
                        ),
                        start = s,
                        end = e
                    )
                }
            }
            if (searchQuery.isNotBlank()) {
                val matches = NotesSearchEngine.findMatchRanges(text, searchQuery)
                matches.forEachIndexed { idx, r ->
                    val isActive = idx == activeSearchIndex
                    addStyle(
                        style = SpanStyle(
                            background = if (isActive) Color(0xFFFF8F00) else Color(0xFFFFD54F),
                            color = if (isActive) Color.White else Color.Black,
                            fontWeight = FontWeight.Bold
                        ),
                        start = r.start.coerceIn(0, text.length),
                        end = r.endExclusive.coerceIn(0, text.length)
                    )
                }
            }
        }
    }

    fun parseHexColor(hex: String?): Color? {
        val clean = hex?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching {
            Color(android.graphics.Color.parseColor(clean))
        }.getOrNull()
    }

    private fun isEmptyStyle(span: NoteTextSpan): Boolean =
        !span.bold && !span.italic && !span.underline && !span.strikethrough &&
            span.headingLevel == 0 && span.highlightColorHex.isNullOrBlank() && span.textColorHex.isNullOrBlank()

    private fun normalizeSpans(spans: List<NoteTextSpan>, maxLen: Int): List<NoteTextSpan> {
        return spans.mapNotNull { s ->
            val a = s.start.coerceIn(0, maxLen)
            val b = s.end.coerceIn(a, maxLen)
            if (a >= b || isEmptyStyle(s)) null else s.copy(start = a, end = b)
        }.sortedBy { it.start }
    }
}
