package com.example.engine.notes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import java.text.Normalizer

data class NoteTextMatchRange(
    val start: Int,
    val endExclusive: Int
)

/**
 * Buscador de Notas Nexo: ignora tildes, mayúsculas y minúsculas,
 * resaltando fragmentos en tarjetas y devolviendo rangos exactos dentro del editor.
 */
object NotesSearchEngine {
    private val combiningMarksRegex = Regex("\\p{M}+")

    private fun foldWithIndexMap(original: String): Pair<String, IntArray> {
        val folded = StringBuilder(original.length)
        val mapToOrig = IntArray(original.length * 2 + 1)
        var outIdx = 0
        var i = 0
        while (i < original.length) {
            val ch = original[i]
            val norm = Normalizer.normalize(ch.toString(), Normalizer.Form.NFD)
            val cleaned = combiningMarksRegex.replace(norm, "").lowercase()
            for (k in cleaned.indices) {
                if (outIdx < mapToOrig.size) {
                    mapToOrig[outIdx++] = i
                    folded.append(cleaned[k])
                }
            }
            i++
        }
        if (outIdx < mapToOrig.size) {
            mapToOrig[outIdx] = original.length
        }
        return folded.toString() to mapToOrig
    }

    fun findMatchRanges(text: String, rawQuery: String): List<NoteTextMatchRange> {
        val cleanQuery = foldForSearch(rawQuery.trim())
        if (cleanQuery.isEmpty() || text.isEmpty()) return emptyList()

        val (foldedText, indexMap) = foldWithIndexMap(text)
        if (foldedText.isEmpty()) return emptyList()

        val results = mutableListOf<NoteTextMatchRange>()
        var searchFrom = 0
        while (searchFrom <= foldedText.length - cleanQuery.length) {
            val found = foldedText.indexOf(cleanQuery, startIndex = searchFrom)
            if (found < 0) break
            val origStart = indexMap[found].coerceIn(0, text.length)
            val foldedEnd = found + cleanQuery.length
            val origEnd = if (foldedEnd < indexMap.size && indexMap[foldedEnd] >= origStart) {
                indexMap[foldedEnd].coerceIn(origStart, text.length)
            } else {
                (origStart + cleanQuery.length).coerceIn(origStart, text.length)
            }
            if (origEnd > origStart) {
                results += NoteTextMatchRange(origStart, origEnd)
            }
            searchFrom = found + cleanQuery.length.coerceAtLeast(1)
        }
        return results
    }

    fun foldForSearch(input: String): String {
        if (input.isEmpty()) return ""
        val norm = Normalizer.normalize(input, Normalizer.Form.NFD)
        return combiningMarksRegex.replace(norm, "").lowercase()
    }

    fun highlightMatches(
        text: String,
        query: String,
        activeIndex: Int = -1,
        highlightBg: Color = Color(0xFFFFD54F),
        activeBg: Color = Color(0xFFFF8F00)
    ): AnnotatedString {
        val ranges = findMatchRanges(text, query)
        if (ranges.isEmpty()) return AnnotatedString(text)
        return buildAnnotatedString {
            append(text)
            ranges.forEachIndexed { idx, r ->
                val isActive = idx == activeIndex
                addStyle(
                    style = SpanStyle(
                        background = if (isActive) activeBg else highlightBg,
                        color = if (isActive) Color.White else Color.Black,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    start = r.start.coerceIn(0, text.length),
                    end = r.endExclusive.coerceIn(0, text.length)
                )
            }
        }
    }

    /**
     * Extrae el fragmento relevante centrado en la primera coincidencia cuando hay búsqueda activa
     * para garantizar que la palabra resaltada siempre sea visible en la tarjeta resultado.
     */
    fun extractSnippetAroundFirstMatch(
        note: com.example.model.notes.NoteModel,
        query: String,
        defaultSnippet: String
    ): String {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return defaultSnippet

        val checklistText = if (note.type == com.example.model.notes.NoteType.CHECKLIST && note.checklist.isNotEmpty()) {
            note.checklist.sortedBy { it.orderIndex }.joinToString("\n") { item ->
                val box = if (item.checked) "☑" else "☐"
                "$box ${item.text}"
            }
        } else {
            ""
        }
        val sourceText = checklistText.ifEmpty { note.body }
        val matches = findMatchRanges(sourceText, cleanQuery)
        if (matches.isEmpty()) return defaultSnippet

        val first = matches.first()
        val windowStart = (first.start - 55).coerceAtLeast(0)
        val windowEnd = (first.endExclusive + 110).coerceAtMost(sourceText.length)
        val prefix = if (windowStart > 0) "…" else ""
        val suffix = if (windowEnd < sourceText.length) "…" else ""
        return prefix + sourceText.substring(windowStart, windowEnd).trimStart('\n') + suffix
    }
}
