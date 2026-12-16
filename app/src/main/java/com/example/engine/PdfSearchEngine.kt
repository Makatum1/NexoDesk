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
    val pageAspectRatio: Float
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PdfPageSearchIndex) return false
        return pageIndex == other.pageIndex &&
            rawText == other.rawText &&
            normalizedText == other.normalizedText &&
            normToRawIndices.contentEquals(other.normToRawIndices) &&
            charBoxes == other.charBoxes &&
            pageAspectRatio == other.pageAspectRatio
    }

    override fun hashCode(): Int {
        var result = pageIndex
        result = 31 * result + rawText.hashCode()
        result = 31 * result + normalizedText.hashCode()
        result = 31 * result + normToRawIndices.contentHashCode()
        result = 31 * result + charBoxes.hashCode()
        result = 31 * result + pageAspectRatio.hashCode()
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

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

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
        val mapList = ArrayList<Int>(rawText.length)
        var lastWasSpace = true

        for (rawIdx in rawText.indices) {
            val ch = rawText[rawIdx]
            if (ch.isWhitespace() || ch == '\u00A0') {
                if (!lastWasSpace) {
                    normSb.append(' ')
                    mapList.add(rawIdx)
                    lastWasSpace = true
                }
                continue
            }

            val stripped = stripDiacriticsAndLower(ch.toString())
            if (stripped.isEmpty()) continue
            for (k in stripped.indices) {
                normSb.append(stripped[k])
                mapList.add(rawIdx)
                lastWasSpace = false
            }
        }

        if (normSb.isNotEmpty() && normSb.last() == ' ') {
            normSb.deleteCharAt(normSb.length - 1)
            mapList.removeAt(mapList.lastIndex)
        }

        return PdfPageSearchIndex(
            pageIndex = pageIndex,
            rawText = rawText,
            normalizedText = normSb.toString(),
            normToRawIndices = mapList.toIntArray(),
            charBoxes = charBoxes,
            pageAspectRatio = pageAspectRatio
        )
    }

    fun normalizeQuery(query: String): String {
        val cleaned = stripDiacriticsAndLower(query)
        val sb = StringBuilder(cleaned.length)
        var lastSpace = true
        for (ch in cleaned) {
            if (ch.isWhitespace() || ch == '\u00A0') {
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
     * Localiza TODAS las coincidencias en todas las páginas de [pages] normalizando mayúsculas y tildes.
     */
    fun search(
        pages: List<PdfPageSearchIndex>,
        query: String
    ): List<PdfSearchMatch> {
        val normQuery = normalizeQuery(query)
        if (normQuery.isEmpty() || pages.isEmpty()) return emptyList()

        val matches = mutableListOf<PdfSearchMatch>()
        var globalIdx = 0

        for (page in pages) {
            val haystack = page.normalizedText
            if (haystack.isEmpty()) continue
            var searchFrom = 0
            while (searchFrom <= haystack.length - normQuery.length) {
                val foundPos = haystack.indexOf(normQuery, startIndex = searchFrom)
                if (foundPos < 0) break

                val normEndInclusive = foundPos + normQuery.length - 1
                val origStart = page.normToRawIndices.getOrNull(foundPos) ?: 0
                val origEndInclusive = page.normToRawIndices.getOrNull(normEndInclusive) ?: origStart

                val glyphRects = ArrayList<PdfNormalizedRect>((origEndInclusive - origStart + 1).coerceAtLeast(1))
                for (rIdx in origStart..origEndInclusive.coerceAtMost(page.charBoxes.lastIndex)) {
                    page.charBoxes[rIdx]?.let { glyphRects.add(it) }
                }

                val mergedRects = mergeCharBoxesIntoLineRects(glyphRects)
                val firstRect = mergedRects.firstOrNull()

                val snippetStart = (origStart - 24).coerceAtLeast(0)
                val snippetEnd = (origEndInclusive + 1 + 36).coerceAtMost(page.rawText.length)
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
                searchFrom = foundPos + normQuery.length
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
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        val noMarks = DIACRITICS_REGEX.replace(decomposed, "")
        return noMarks.lowercase(EsFormat.spanishLocale)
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
