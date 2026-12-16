package com.example.engine

import android.content.Context
import com.example.model.EsFormat
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Normalizer
import kotlin.math.abs

/**
 * Rectángulo normalizado en coordenadas visuales de página `[0f..1f, 0f..1f]`
 * con origen en la esquina superior izquierda tras aplicar la rotación propia del PDF.
 */
data class PdfNormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f
    val height: Float get() = (bottom - top).coerceAtLeast(0f)

    /**
     * Transforma este rectángulo cuando el visor rota la página en sentido horario [degrees] (0, 90, 180, 270).
     */
    fun rotatedClockwise(degrees: Int): PdfNormalizedRect {
        val rot = ((degrees % 360) + 360) % 360
        return when (rot) {
            90 -> PdfNormalizedRect(
                left = (1f - bottom).coerceIn(0f, 1f),
                top = left.coerceIn(0f, 1f),
                right = (1f - top).coerceIn(0f, 1f),
                bottom = right.coerceIn(0f, 1f)
            )
            180 -> PdfNormalizedRect(
                left = (1f - right).coerceIn(0f, 1f),
                top = (1f - bottom).coerceIn(0f, 1f),
                right = (1f - left).coerceIn(0f, 1f),
                bottom = (1f - top).coerceIn(0f, 1f)
            )
            270 -> PdfNormalizedRect(
                left = top.coerceIn(0f, 1f),
                top = (1f - right).coerceIn(0f, 1f),
                right = bottom.coerceIn(0f, 1f),
                bottom = (1f - left).coerceIn(0f, 1f)
            )
            else -> this
        }
    }
}

/**
 * Índice de texto normalizado y mapa de cajas por carácter para una página de PDF.
 */
data class PdfPageSearchIndex(
    val pageIndex: Int,
    val rawText: String,
    val normalizedText: String,
    val normToRawIndices: IntArray,
    val charBoxes: List<PdfNormalizedRect?>,
    val pageAspectRatio: Float,
    val looseText: String = normalizedText,
    val looseToRawIndices: IntArray = normToRawIndices,
    val compactText: String = normalizedText,
    val compactToRawIndices: IntArray = normToRawIndices
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PdfPageSearchIndex) return false
        return pageIndex == other.pageIndex &&
            rawText == other.rawText &&
            normalizedText == other.normalizedText &&
            normToRawIndices.contentEquals(other.normToRawIndices) &&
            charBoxes == other.charBoxes &&
            pageAspectRatio == other.pageAspectRatio &&
            looseText == other.looseText &&
            looseToRawIndices.contentEquals(other.looseToRawIndices) &&
            compactText == other.compactText &&
            compactToRawIndices.contentEquals(other.compactToRawIndices)
    }

    override fun hashCode(): Int {
        var result = pageIndex
        result = 31 * result + rawText.hashCode()
        result = 31 * result + normalizedText.hashCode()
        result = 31 * result + normToRawIndices.contentHashCode()
        result = 31 * result + charBoxes.hashCode()
        result = 31 * result + pageAspectRatio.hashCode()
        result = 31 * result + looseText.hashCode()
        result = 31 * result + looseToRawIndices.contentHashCode()
        result = 31 * result + compactText.hashCode()
        result = 31 * result + compactToRawIndices.contentHashCode()
        return result
    }
}

/**
 * Coincidencia localizada por el buscador en un PDF con su página, fragmento y rectángulos exactos.
 */
data class PdfSearchMatch(
    val globalIndex: Int,
    val pageIndex: Int,
    val snippet: String,
    val rects: List<PdfNormalizedRect>,
    val anchorXFraction: Float,
    val anchorYFraction: Float
)

data class PdfDocumentSearchIndexResult(
    val pages: List<PdfPageSearchIndex>,
    val hasSearchableText: Boolean
)

/**
 * Motor de extracción de texto con coordenadas exactas por glifo (vía PDFBox-Android) y búsqueda
 * insensible a mayúsculas, minúsculas y diacríticos/tildes con subrayado alineado.
 */
object PdfSearchEngine {

    private val DIACRITICS_REGEX = Regex("\\p{M}+")

    private fun isInvisibleSearchChar(ch: Char): Boolean {
        return ch == '\u00AD' || // soft hyphen
            ch == '\u200B' || // zero-width space
            ch == '\u200C' || // ZWNJ
            ch == '\u200D' || // ZWJ
            ch == '\u2060' || // word joiner
            ch == '\uFEFF' || // BOM / zero-width no-break space
            ch in '\uFE00'..'\uFE0F'
    }

    private fun isSearchWhitespace(ch: Char): Boolean {
        return ch.isWhitespace() ||
            Character.isSpaceChar(ch) ||
            ch == '\u00A0' ||
            ch == '\u2007' ||
            ch == '\u202F'
    }

    private fun isFoldableSeparatorPunctuation(ch: Char): Boolean {
        return ch == '.' || ch == ',' || ch == ';' || ch == ':' ||
            ch == '!' || ch == '¡' || ch == '?' || ch == '¿' ||
            ch == '(' || ch == ')' || ch == '[' || ch == ']' || ch == '{' || ch == '}' ||
            ch == '"' || ch == '\'' || ch == '«' || ch == '»' ||
            ch == '-' || ch == '_' || ch == '/' || ch == '\\' ||
            ch == '@' || ch == '|' || ch == '~' || ch == '·' || ch == '•' || ch == '*'
    }

    private fun isLineBreakHyphen(text: String, idx: Int): Boolean {
        val ch = text[idx]
        if (ch != '-' && ch != '\u2010') return false
        if (idx <= 0 || !text[idx - 1].isLetter()) return false

        var p = idx + 1
        var sawLineBreak = false
        while (p < text.length) {
            val next = text[p]
            if (next == '\n' || next == '\r') {
                sawLineBreak = true
                p++
            } else if (isSearchWhitespace(next) || isInvisibleSearchChar(next)) {
                p++
            } else {
                return sawLineBreak && next.isLetter()
            }
        }
        return false
    }

    suspend fun extractSearchIndex(
        context: Context,
        pdfFile: File
    ): Result<PdfDocumentSearchIndexResult> = withContext(Dispatchers.IO) {
        PdfToDocxConverter.ensureInitialized(context)
        if (!pdfFile.exists() || pdfFile.length() == 0L) {
            return@withContext Result.failure(
                IllegalStateException("El archivo PDF no está disponible o está vacío.")
            )
        }
        var doc: PDDocument? = null
        try {
            doc = PDDocument.load(pdfFile)
            if (doc.isEncrypted) {
                return@withContext Result.failure(
                    SecurityException("Este archivo PDF está protegido con contraseña y no permite búsqueda de texto.")
                )
            }
            val totalPages = doc.numberOfPages
            if (totalPages <= 0) {
                return@withContext Result.success(PdfDocumentSearchIndexResult(emptyList(), hasSearchableText = false))
            }

            val pages = ArrayList<PdfPageSearchIndex>(totalPages)
            var anyNonBlank = false
            for (pIdx in 0 until totalPages) {
                val pdPage = doc.getPage(pIdx)
                val crop = pdPage.cropBox ?: pdPage.mediaBox
                val rot = ((pdPage.rotation % 360) + 360) % 360
                val dispW = (if (rot == 90 || rot == 270) crop.height else crop.width).coerceAtLeast(1f)
                val dispH = (if (rot == 90 || rot == 270) crop.width else crop.height).coerceAtLeast(1f)

                val stripper = CoordinateCaptureStripper(dispW = dispW, dispH = dispH).apply {
                    sortByPosition = true
                    startPage = pIdx + 1
                    endPage = pIdx + 1
                }
                stripper.getText(doc)
                val raw = stripper.textBuilder.toString()
                if (raw.any { !it.isWhitespace() }) anyNonBlank = true

                pages.add(
                    buildPageIndexFromText(
                        pageIndex = pIdx,
                        rawText = raw,
                        charBoxes = stripper.charBoxes,
                        pageAspectRatio = (dispW / dispH).coerceIn(0.35f, 3.0f)
                    )
                )
            }
            Result.success(PdfDocumentSearchIndexResult(pages = pages, hasSearchableText = anyNonBlank))
        } catch (_: SecurityException) {
            Result.failure(
                SecurityException("Este archivo PDF está protegido con contraseña y no permite búsqueda de texto.")
            )
        } catch (t: Throwable) {
            val msg = t.localizedMessage.orEmpty()
            if (msg.contains("password", ignoreCase = true) || msg.contains("decrypt", ignoreCase = true)) {
                Result.failure(
                    SecurityException("Este archivo PDF está protegido con contraseña.")
                )
            } else {
                Result.failure(
                    IllegalStateException("No se pudo analizar el texto del PDF: ${msg.ifBlank { "archivo dañado o no legible" }}")
                )
            }
        } finally {
            runCatching { doc?.close() }
        }
    }

    /**
     * Construye el índice normalizado de una página preservando un mapeo 1:1 desde cada carácter
     * normalizado al carácter original y su caja de coordenadas.
     */
    fun buildPageIndexFromText(
        pageIndex: Int,
        rawText: String,
        charBoxes: List<PdfNormalizedRect?>,
        pageAspectRatio: Float = 210f / 297f
    ): PdfPageSearchIndex {
        val normSb = StringBuilder(rawText.length)
        val normMap = ArrayList<Int>(rawText.length)
        val looseSb = StringBuilder(rawText.length)
        val looseMap = ArrayList<Int>(rawText.length)
        val compactSb = StringBuilder(rawText.length)
        val compactMap = ArrayList<Int>(rawText.length)

        var lastNormSpace = true
        var lastLooseSpace = true
        var lastCompactSpace = true

        fun appendSpaceToAll(rawIdx: Int) {
            if (!lastNormSpace) {
                normSb.append(' ')
                normMap.add(rawIdx)
                lastNormSpace = true
            }
            if (!lastLooseSpace) {
                looseSb.append(' ')
                looseMap.add(rawIdx)
                lastLooseSpace = true
            }
            if (!lastCompactSpace) {
                compactSb.append(' ')
                compactMap.add(rawIdx)
                lastCompactSpace = true
            }
        }

        var rawIdx = 0
        while (rawIdx < rawText.length) {
            val ch = rawText[rawIdx]
            if (isInvisibleSearchChar(ch)) {
                rawIdx++
                continue
            }
            if (isLineBreakHyphen(rawText, rawIdx)) {
                rawIdx++
                while (rawIdx < rawText.length &&
                    (isSearchWhitespace(rawText[rawIdx]) || isInvisibleSearchChar(rawText[rawIdx]))
                ) {
                    rawIdx++
                }
                continue
            }
            if (isSearchWhitespace(ch)) {
                appendSpaceToAll(rawIdx)
                rawIdx++
                continue
            }

            val stripped = stripDiacriticsAndLower(ch.toString())
            if (stripped.isEmpty()) {
                rawIdx++
                continue
            }
            for (k in stripped.indices) {
                val folded = stripped[k]
                normSb.append(folded)
                normMap.add(rawIdx)
                lastNormSpace = false

                if (isFoldableSeparatorPunctuation(folded)) {
                    if (!lastLooseSpace) {
                        looseSb.append(' ')
                        looseMap.add(rawIdx)
                        lastLooseSpace = true
                    }
                    // En compactSb se omiten separadores dentro de un token para emparejar "D.N.I." con "dni"
                } else {
                    looseSb.append(folded)
                    looseMap.add(rawIdx)
                    lastLooseSpace = false

                    compactSb.append(folded)
                    compactMap.add(rawIdx)
                    lastCompactSpace = false
                }
            }
            rawIdx++
        }

        if (normSb.isNotEmpty() && normSb.last() == ' ') {
            normSb.deleteCharAt(normSb.length - 1)
            normMap.removeAt(normMap.lastIndex)
        }
        if (looseSb.isNotEmpty() && looseSb.last() == ' ') {
            looseSb.deleteCharAt(looseSb.length - 1)
            looseMap.removeAt(looseMap.lastIndex)
        }
        if (compactSb.isNotEmpty() && compactSb.last() == ' ') {
            compactSb.deleteCharAt(compactSb.length - 1)
            compactMap.removeAt(compactMap.lastIndex)
        }

        return PdfPageSearchIndex(
            pageIndex = pageIndex,
            rawText = rawText,
            normalizedText = normSb.toString(),
            normToRawIndices = normMap.toIntArray(),
            charBoxes = charBoxes,
            pageAspectRatio = pageAspectRatio,
            looseText = looseSb.toString(),
            looseToRawIndices = looseMap.toIntArray(),
            compactText = compactSb.toString(),
            compactToRawIndices = compactMap.toIntArray()
        )
    }

    fun normalizeQuery(query: String): String {
        val cleaned = stripDiacriticsAndLower(query)
        val sb = StringBuilder(cleaned.length)
        var lastSpace = true
        for (ch in cleaned) {
            if (isInvisibleSearchChar(ch)) continue
            if (isSearchWhitespace(ch)) {
                if (!lastSpace) {
                    sb.append(' ')
                    lastSpace = true
                }
            } else {
                sb.append(ch)
                lastSpace = false
            }
        }
        return sb.toString().trim()
    }

    fun normalizeQueryIgnoringPunctuation(query: String): String {
        val cleaned = stripDiacriticsAndLower(query)
        val sb = StringBuilder(cleaned.length)
        var lastSpace = true
        for (ch in cleaned) {
            if (isInvisibleSearchChar(ch)) continue
            if (isSearchWhitespace(ch) || isFoldableSeparatorPunctuation(ch)) {
                if (!lastSpace) {
                    sb.append(' ')
                    lastSpace = true
                }
            } else {
                sb.append(ch)
                lastSpace = false
            }
        }
        return sb.toString().trim()
    }

    fun normalizeQueryCompactTokens(query: String): String {
        val cleaned = stripDiacriticsAndLower(query)
        val sb = StringBuilder(cleaned.length)
        var lastSpace = true
        for (ch in cleaned) {
            if (isInvisibleSearchChar(ch) || isFoldableSeparatorPunctuation(ch)) continue
            if (isSearchWhitespace(ch)) {
                if (!lastSpace) {
                    sb.append(' ')
                    lastSpace = true
                }
            } else {
                sb.append(ch)
                lastSpace = false
            }
        }
        return sb.toString().trim()
    }

    /**
     * Normaliza un texto para comparaciones tolerantes a tildes, diéresis, ligaduras, mayúsculas y puntuación.
     */
    fun foldForTextMatch(input: String): String = normalizeQueryIgnoringPunctuation(input)

    /**
     * Localiza TODAS las coincidencias en todas las páginas de [pages] ignorando tildes, diéresis,
     * ligaduras, mayúsculas/minúsculas, guiones de salto de línea y separadores de puntuación según la consulta.
     */
    fun search(
        pages: List<PdfPageSearchIndex>,
        query: String
    ): List<PdfSearchMatch> {
        val strictQuery = normalizeQuery(query)
        val looseQuery = normalizeQueryIgnoringPunctuation(query)
        val compactQuery = normalizeQueryCompactTokens(query)
        if ((strictQuery.isEmpty() && looseQuery.isEmpty()) || pages.isEmpty()) return emptyList()

        val hasExplicitPunctuation = strictQuery.any { isFoldableSeparatorPunctuation(it) }

        fun findRawSpans(
            haystack: String,
            mapIndices: IntArray,
            needle: String
        ): List<Pair<Int, Int>> {
            if (needle.isEmpty() || haystack.length < needle.length || mapIndices.isEmpty()) {
                return emptyList()
            }
            val found = ArrayList<Pair<Int, Int>>()
            var searchFrom = 0
            while (searchFrom <= haystack.length - needle.length) {
                val foundPos = haystack.indexOf(needle, startIndex = searchFrom)
                if (foundPos < 0) break
                val normEndInclusive = (foundPos + needle.length - 1).coerceAtMost(mapIndices.lastIndex)
                val origStart = mapIndices.getOrNull(foundPos) ?: 0
                val origEndInclusive = (mapIndices.getOrNull(normEndInclusive) ?: origStart).coerceAtLeast(origStart)
                found.add(origStart to origEndInclusive)
                searchFrom = foundPos + needle.length
            }
            return found
        }

        fun mergeUniqueSpans(
            accepted: MutableList<Pair<Int, Int>>,
            incoming: List<Pair<Int, Int>>
        ) {
            for (cand in incoming) {
                val overlaps = accepted.any { (aStart, aEnd) ->
                    cand.first <= aEnd && cand.second >= aStart
                }
                if (!overlaps) {
                    accepted.add(cand)
                }
            }
        }

        val perPageSpans = ArrayList<Pair<PdfPageSearchIndex, List<Pair<Int, Int>>>>(pages.size)

        if (hasExplicitPunctuation) {
            var anyStrictMatch = false
            for (page in pages) {
                val strictSpans = findRawSpans(page.normalizedText, page.normToRawIndices, strictQuery)
                if (strictSpans.isNotEmpty()) anyStrictMatch = true
                perPageSpans.add(page to strictSpans)
            }
            if (!anyStrictMatch) {
                perPageSpans.clear()
                for (page in pages) {
                    val merged = mutableListOf<Pair<Int, Int>>()
                    mergeUniqueSpans(merged, findRawSpans(page.looseText, page.looseToRawIndices, looseQuery))
                    mergeUniqueSpans(merged, findRawSpans(page.compactText, page.compactToRawIndices, compactQuery))
                    merged.sortBy { it.first }
                    perPageSpans.add(page to merged)
                }
            }
        } else {
            for (page in pages) {
                val merged = mutableListOf<Pair<Int, Int>>()
                mergeUniqueSpans(merged, findRawSpans(page.normalizedText, page.normToRawIndices, strictQuery))
                mergeUniqueSpans(merged, findRawSpans(page.looseText, page.looseToRawIndices, looseQuery))
                mergeUniqueSpans(merged, findRawSpans(page.compactText, page.compactToRawIndices, compactQuery))
                merged.sortBy { it.first }
                perPageSpans.add(page to merged)
            }
        }

        val matches = mutableListOf<PdfSearchMatch>()
        var globalIdx = 0

        for ((page, spans) in perPageSpans) {
            if (spans.isEmpty()) continue
            for ((origStart, origEndInclusive) in spans) {
                val safeStart = origStart.coerceIn(0, (page.rawText.length - 1).coerceAtLeast(0))
                val safeEnd = origEndInclusive.coerceIn(safeStart, (page.rawText.length - 1).coerceAtLeast(0))

                val glyphRects = ArrayList<PdfNormalizedRect>((safeEnd - safeStart + 1).coerceAtLeast(1))
                for (rIdx in safeStart..safeEnd.coerceAtMost(page.charBoxes.lastIndex)) {
                    page.charBoxes[rIdx]?.let { glyphRects.add(it) }
                }

                val mergedRects = mergeCharBoxesIntoLineRects(glyphRects)
                val firstRect = mergedRects.firstOrNull()

                val snippetStart = (safeStart - 24).coerceAtLeast(0)
                val snippetEnd = (safeEnd + 1 + 36).coerceAtMost(page.rawText.length)
                val snippet = page.rawText
                    .substring(snippetStart, snippetEnd)
                    .replace('\n', ' ')
                    .replace('\r', ' ')
                    .replace(Regex("\\s+"), " ")
                    .trim()

                matches.add(
                    PdfSearchMatch(
                        globalIndex = globalIdx++,
                        pageIndex = page.pageIndex,
                        snippet = snippet,
                        rects = mergedRects,
                        anchorXFraction = firstRect?.centerX ?: 0.5f,
                        anchorYFraction = firstRect?.centerY ?: 0.25f
                    )
                )
            }
        }
        return matches
    }

    /**
     * Agrupa los rectángulos de caracteres consecutivos en el mismo renglón visual en cajas continuas.
     */
    fun mergeCharBoxesIntoLineRects(glyphRects: List<PdfNormalizedRect>): List<PdfNormalizedRect> {
        if (glyphRects.isEmpty()) return emptyList()
        val merged = ArrayList<PdfNormalizedRect>()
        var current = glyphRects[0]

        for (i in 1 until glyphRects.size) {
            val next = glyphRects[i]
            val lineHeight = maxOf(current.height, next.height, 0.008f)
            val sameLine = abs(current.centerY - next.centerY) <= lineHeight * 0.85f
            val contiguousHorizontally = next.left >= current.left - 0.03f &&
                (next.left - current.right) <= lineHeight * 2.5f

            if (sameLine && contiguousHorizontally) {
                current = PdfNormalizedRect(
                    left = minOf(current.left, next.left),
                    top = minOf(current.top, next.top),
                    right = maxOf(current.right, next.right),
                    bottom = maxOf(current.bottom, next.bottom)
                )
            } else {
                merged.add(current)
                current = next
            }
        }
        merged.add(current)
        return merged
    }

    private fun stripDiacriticsAndLower(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFKD)
        val noMarks = DIACRITICS_REGEX.replace(decomposed, "")
        val lowered = DIACRITICS_REGEX.replace(noMarks.lowercase(EsFormat.spanishLocale), "")
        if (lowered.isEmpty()) return ""
        val sb = StringBuilder(lowered.length)
        for (ch in lowered) {
            when (ch) {
                'ß' -> sb.append("ss")
                'æ' -> sb.append("ae")
                'œ' -> sb.append("oe")
                'ø' -> sb.append('o')
                'đ' -> sb.append('d')
                'ł' -> sb.append('l')
                'ı' -> sb.append('i')
                '‘', '’', '‚', '‛' -> sb.append('\'')
                '“', '”', '„', '‟' -> sb.append('"')
                '‐', '‑', '‒', '–', '—', '―', '−' -> sb.append('-')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private class CoordinateCaptureStripper(
        private val dispW: Float,
        private val dispH: Float
    ) : PDFTextStripper() {

        val textBuilder = StringBuilder()
        val charBoxes = ArrayList<PdfNormalizedRect?>()

        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
            if (text.isNullOrEmpty() && textPositions.isNullOrEmpty()) return
            val positions = textPositions ?: emptyList()

            if (text != null && text.length == positions.size) {
                for (i in text.indices) {
                    val ch = text[i]
                    val tp = positions[i]
                    textBuilder.append(ch)
                    charBoxes.add(if (ch.isWhitespace()) null else rectFromPosition(tp))
                }
            } else if (positions.isNotEmpty()) {
                for (tp in positions) {
                    val u = tp.unicode
                    if (u.isNullOrEmpty()) continue
                    val fullRect = rectFromPosition(tp)
                    if (u.length == 1) {
                        textBuilder.append(u[0])
                        charBoxes.add(if (u[0].isWhitespace()) null else fullRect)
                    } else {
                        val sliceW = (fullRect.right - fullRect.left) / u.length.toFloat()
                        for (k in u.indices) {
                            val ch = u[k]
                            textBuilder.append(ch)
                            if (ch.isWhitespace()) {
                                charBoxes.add(null)
                            } else {
                                charBoxes.add(
                                    PdfNormalizedRect(
                                        left = (fullRect.left + k * sliceW).coerceIn(0f, 1f),
                                        top = fullRect.top,
                                        right = (fullRect.left + (k + 1) * sliceW).coerceIn(0f, 1f),
                                        bottom = fullRect.bottom
                                    )
                                )
                            }
                        }
                    }
                }
            } else if (!text.isNullOrEmpty()) {
                for (ch in text) {
                    textBuilder.append(ch)
                    charBoxes.add(null)
                }
            }
        }

        override fun writeWordSeparator() {
            textBuilder.append(' ')
            charBoxes.add(null)
        }

        override fun writeLineSeparator() {
            textBuilder.append('\n')
            charBoxes.add(null)
        }

        override fun writeParagraphEnd() {
            if (textBuilder.isNotEmpty() && textBuilder.last() != '\n') {
                textBuilder.append('\n')
                charBoxes.add(null)
            }
        }

        private fun rectFromPosition(tp: TextPosition): PdfNormalizedRect {
            val baselineY = tp.yDirAdj
            val glyphH = tp.heightDir.takeIf { it > 0.5f } ?: tp.fontSizeInPt.takeIf { it > 0.5f } ?: 11f
            val xLeft = tp.xDirAdj
            val xWidth = tp.widthDirAdj.coerceAtLeast(1f)
            val left = (xLeft / dispW).coerceIn(0f, 1f)
            val right = ((xLeft + xWidth) / dispW).coerceIn(left, 1f)
            val top = ((baselineY - glyphH * 1.12f) / dispH).coerceIn(0f, 1f)
            val bottom = ((baselineY + glyphH * 0.25f) / dispH).coerceIn(top, 1f)
            return PdfNormalizedRect(left = left, top = top, right = right, bottom = bottom)
        }
    }
}
