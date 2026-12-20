package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.PointF
import com.example.model.DocumentFormat
import com.example.model.PageOrientation
import com.example.model.PageSizeOption
import com.example.model.ParagraphKind
import com.example.model.TextAlignOption
import com.example.model.WriterBlock
import com.example.model.WriterCharacterSpan
import com.example.model.WriterDocument
import com.example.model.WriterTextStyle
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.contentstream.PDFGraphicsStreamEngine
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingColor
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingColorN
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingColorSpace
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingDeviceCMYKColor
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingDeviceGrayColor
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingDeviceRGBColor
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImage
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.IdentityHashMap
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class PdfErrorKind {
    PASSWORD_PROTECTED,
    CORRUPT_FILE,
    NO_CONTENT,
    UNKNOWN
}

data class PdfConversionProgress(
    val currentPage: Int,
    val totalPages: Int,
    val message: String
)

sealed interface PdfConversionResult {
    data class Success(
        val document: WriterDocument,
        val pageCount: Int,
        val ocrPages: Int,
        val imageCount: Int
    ) : PdfConversionResult

    data class Error(
        val kind: PdfErrorKind,
        val message: String
    ) : PdfConversionResult
}

/**
 * Motor de conversión de PDF a DOCX en español usando Apache PDFBox-Android
 * conservando al máximo tipografía (fuente, tamaño, negrita, cursiva, subrayado, colores),
 * alineación, tamaño/orientación de hoja, tablas, reglas horizontales e imágenes embebidas,
 * y ML Kit Text Recognition v2 para páginas escaneadas.
 */
object PdfToDocxConverter {

    @Volatile
    private var pdfBoxInitialized = false

    fun ensureInitialized(context: Context) {
        if (!pdfBoxInitialized) {
            synchronized(this) {
                if (!pdfBoxInitialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    pdfBoxInitialized = true
                }
            }
        }
    }

    /**
     * Extrae el texto por página para el buscador integrado del visor de PDF.
     */
    suspend fun extractPageTexts(context: Context, pdfFile: File): Result<List<String>> =
        withContext(Dispatchers.IO) {
            ensureInitialized(context)
            var doc: PDDocument? = null
            try {
                doc = PDDocument.load(pdfFile)
                if (doc.isEncrypted) {
                    return@withContext Result.failure(
                        SecurityException("El PDF está protegido con contraseña.")
                    )
                }
                val total = doc.numberOfPages
                val stripper = PDFTextStripper().apply { sortByPosition = true }
                val result = ArrayList<String>(total)
                for (p in 1..total) {
                    stripper.startPage = p
                    stripper.endPage = p
                    result.add(stripper.getText(doc) ?: "")
                }
                Result.success(result)
            } catch (e: InvalidPasswordException) {
                Result.failure(SecurityException("El PDF está protegido con contraseña."))
            } catch (e: Throwable) {
                Result.failure(e)
            } finally {
                runCatching { doc?.close() }
            }
        }

    /**
     * Convierte un archivo PDF en un WriterDocument preservando al máximo estilos, colores,
     * alineación, tablas, tamaño de página e imágenes, procesando página por página.
     */
    suspend fun convertPdfToWriterDocument(
        context: Context,
        pdfFile: File,
        title: String,
        author: String,
        mediaDir: File,
        onProgress: (PdfConversionProgress) -> Unit
    ): PdfConversionResult = withContext(Dispatchers.IO) {
        ensureInitialized(context)
        mediaDir.mkdirs()

        if (!pdfFile.exists() || pdfFile.length() == 0L) {
            return@withContext PdfConversionResult.Error(
                PdfErrorKind.CORRUPT_FILE,
                "El archivo PDF no existe o está vacío."
            )
        }

        var pdDoc: PDDocument? = null
        var recognizer: com.google.mlkit.vision.text.TextRecognizer? = null

        try {
            pdDoc = PDDocument.load(pdfFile)
            if (pdDoc.isEncrypted) {
                return@withContext PdfConversionResult.Error(
                    PdfErrorKind.PASSWORD_PROTECTED,
                    "Este archivo PDF está protegido con contraseña o cifrado y no se puede convertir sin desbloquearlo."
                )
            }

            val totalPages = pdDoc.numberOfPages
            if (totalPages <= 0) {
                return@withContext PdfConversionResult.Error(
                    PdfErrorKind.NO_CONTENT,
                    "El archivo PDF no contiene páginas."
                )
            }

            val firstPage = pdDoc.getPage(0)
            val firstBox = firstPage.cropBox ?: firstPage.mediaBox
            val firstRot = ((firstPage.rotation % 360) + 360) % 360
            val firstVisWidthPt = if (firstRot == 90 || firstRot == 270) firstBox.height else firstBox.width
            val firstVisHeightPt = if (firstRot == 90 || firstRot == 270) firstBox.width else firstBox.height
            val (detectedPageSize, detectedOrientation) = detectPageSizeAndOrientation(firstVisWidthPt, firstVisHeightPt)

            val allBlocks = mutableListOf<WriterBlock>()
            val renderer = PDFRenderer(pdDoc)
            var ocrPagesCount = 0
            var totalImagesCount = 0
            val marginSamplesPt = mutableListOf<Float>()

            for (pageIndex in 0 until totalPages) {
                val pageNum = pageIndex + 1
                onProgress(
                    PdfConversionProgress(
                        currentPage = pageNum,
                        totalPages = totalPages,
                        message = "Analizando página $pageNum de $totalPages…"
                    )
                )

                val page = pdDoc.getPage(pageIndex)
                val box = page.cropBox ?: page.mediaBox
                val rot = ((page.rotation % 360) + 360) % 360
                val pageWidthPt = (if (rot == 90 || rot == 270) box?.height else box?.width) ?: 595f
                val pageHeightPt = (if (rot == 90 || rot == 270) box?.width else box?.height) ?: 842f

                // 1. Extraer líneas y fragmentos de texto con tipografía, color y coordenadas
                val textStripper = PositionedPdfTextStripper().apply {
                    sortByPosition = true
                    startPage = pageNum
                    endPage = pageNum
                }
                textStripper.getText(pdDoc)
                val extractedLines = textStripper.lines.toList()

                // 2. Extraer imágenes embebidas y líneas vectoriales (subrayados/reglas)
                val imageExtractor = PositionedImageExtractor(
                    page = page,
                    pageHeight = box?.height ?: pageHeightPt,
                    mediaDir = mediaDir,
                    pageNumber = pageNum
                )
                runCatching { imageExtractor.processPage(page) }
                val extractedImages = imageExtractor.extractedImages.toList()
                val horizontalRules = imageExtractor.horizontalLines.toList()

                val totalTextChars = extractedLines.sumOf { it.text.replace(Regex("\\s+"), "").length }
                val isScannedPage = totalTextChars < 25

                if (isScannedPage) {
                    onProgress(
                        PdfConversionProgress(
                            currentPage = pageNum,
                            totalPages = totalPages,
                            message = "Aplicando OCR en español (página $pageNum de $totalPages)…"
                        )
                    )

                    var renderedBitmap: Bitmap? = null
                    val ocrBlocks = try {
                        renderedBitmap = renderer.renderImageWithDPI(pageIndex, 150f)
                        val activeRecognizer = recognizer
                            ?: TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).also {
                                recognizer = it
                            }
                        runSpanishOcrStructured(activeRecognizer, renderedBitmap, renderedBitmap.width)
                    } catch (_: Throwable) {
                        emptyList()
                    } finally {
                        renderedBitmap?.recycle()
                    }

                    if (ocrBlocks.isNotEmpty()) {
                        ocrPagesCount++
                        allBlocks.add(
                            WriterBlock.Paragraph(
                                text = "Contenido extraído mediante OCR (Página $pageNum)",
                                kind = ParagraphKind.QUOTE,
                                style = WriterTextStyle(
                                    italic = true,
                                    fontSizeSp = 12f,
                                    textColorHex = "#0066CC"
                                )
                            )
                        )
                        ocrBlocks.forEach { ocrPara -> allBlocks.add(ocrPara) }
                    }

                    extractedImages.forEach { img ->
                        totalImagesCount++
                        allBlocks.add(
                            WriterBlock.Image(
                                imagePath = img.file.absolutePath,
                                caption = if (ocrBlocks.isNotEmpty()) {
                                    "Imagen original de la página $pageNum (texto editable extraído arriba con OCR)"
                                } else {
                                    "Imagen de la página $pageNum"
                                },
                                widthPx = img.widthPx,
                                heightPx = img.heightPx,
                                isFromOcr = ocrBlocks.isNotEmpty()
                            )
                        )
                    }
                } else {
                    val leftCandidates = extractedLines.map { it.xLeft }.filter { it > 14f && it < pageWidthPt * 0.45f }
                    val minLeftMargin = leftCandidates.minOrNull() ?: 48f
                    marginSamplesPt.add(minLeftMargin)

                    val rightCandidates = extractedLines.map { it.xRight }.filter { it > pageWidthPt * 0.55f && it < pageWidthPt - 10f }
                    val maxRightMargin = rightCandidates.maxOrNull() ?: (pageWidthPt - minLeftMargin)

                    val flowBlocks = buildPositionedBlocksForPage(
                        rawLines = extractedLines,
                        horizontalRules = horizontalRules,
                        pageWidthPt = pageWidthPt,
                        leftMarginPt = minLeftMargin,
                        rightMarginPt = maxRightMargin
                    )

                    val flowItems = mutableListOf<PageFlowItem>()
                    flowBlocks.forEach { fb ->
                        flowItems.add(PageFlowItem(yPos = fb.yTop, xPos = fb.xLeft, block = fb.block))
                    }
                    extractedImages.forEach { img ->
                        totalImagesCount++
                        flowItems.add(
                            PageFlowItem(
                                yPos = img.yTop,
                                xPos = img.xLeft,
                                block = WriterBlock.Image(
                                    imagePath = img.file.absolutePath,
                                    widthPx = img.widthPx,
                                    heightPx = img.heightPx,
                                    isFromOcr = false
                                )
                            )
                        )
                    }
                    flowItems.sortWith(compareBy<PageFlowItem> { it.yPos }.thenBy { it.xPos })
                    flowItems.forEach { allBlocks.add(it.block) }
                }

                if (pageIndex < totalPages - 1 && allBlocks.isNotEmpty()) {
                    allBlocks.add(WriterBlock.HorizontalRule())
                }
            }

            if (allBlocks.isEmpty()) {
                return@withContext PdfConversionResult.Error(
                    PdfErrorKind.NO_CONTENT,
                    "No se encontró texto ni imágenes extraíbles en este documento PDF."
                )
            }

            val avgMarginPt = marginSamplesPt.average().takeIf { !it.isNaN() }?.toFloat() ?: 56f
            val estimatedMarginDp = ((avgMarginPt / 2.2f).roundToInt()).coerceIn(14, 42)
            val resolvedDocAuthor = pdDoc.documentInformation?.author?.trim()?.takeIf { it.isNotEmpty() } ?: author

            val writerDoc = WriterDocument(
                title = title,
                format = DocumentFormat.DOCX,
                blocks = allBlocks,
                author = resolvedDocAuthor,
                pageMarginDp = estimatedMarginDp,
                orientation = detectedOrientation,
                pageSize = detectedPageSize
            )
            PdfConversionResult.Success(
                document = writerDoc,
                pageCount = totalPages,
                ocrPages = ocrPagesCount,
                imageCount = totalImagesCount
            )
        } catch (e: InvalidPasswordException) {
            PdfConversionResult.Error(
                PdfErrorKind.PASSWORD_PROTECTED,
                "Este archivo PDF está protegido con contraseña y no se puede convertir."
            )
        } catch (e: IOException) {
            PdfConversionResult.Error(
                PdfErrorKind.CORRUPT_FILE,
                "El archivo PDF parece estar dañado o tiene un formato no válido (${e.localizedMessage ?: "error de lectura"})."
            )
        } catch (e: Throwable) {
            PdfConversionResult.Error(
                PdfErrorKind.UNKNOWN,
                "No se pudo completar la conversión a DOCX: ${e.localizedMessage ?: "error inesperado"}."
            )
        } finally {
            recognizer?.let { rec -> runCatching { rec.close() } }
            runCatching { pdDoc?.close() }
        }
    }

    private fun detectPageSizeAndOrientation(widthPt: Float, heightPt: Float): Pair<PageSizeOption, PageOrientation> {
        val orientation = if (widthPt > heightPt + 6f) PageOrientation.LANDSCAPE else PageOrientation.PORTRAIT
        val shortPt = min(widthPt, heightPt)
        val longPt = max(widthPt, heightPt)
        val matched = PageSizeOption.entries.minByOrNull { opt ->
            val ow = opt.widthPt(PageOrientation.PORTRAIT)
            val oh = opt.heightPt(PageOrientation.PORTRAIT)
            abs(ow - shortPt) + abs(oh - longPt)
        } ?: PageSizeOption.A4
        return matched to orientation
    }

    private suspend fun runSpanishOcrStructured(
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        bitmap: Bitmap,
        bitmapWidthPx: Int
    ): List<WriterBlock.Paragraph> = suspendCancellableCoroutine { cont ->
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(inputImage)
            .addOnSuccessListener { visionText ->
                val sortedBlocks = visionText.textBlocks.sortedWith(
                    compareBy<com.google.mlkit.vision.text.Text.TextBlock> {
                        (it.boundingBox?.top ?: 0) / 24
                    }.thenBy {
                        it.boundingBox?.left ?: 0
                    }
                )
                val medianLineH = sortedBlocks.flatMap { it.lines }
                    .mapNotNull { it.boundingBox?.height() }
                    .filter { it > 4 }
                    .sorted()
                    .let { list -> if (list.isEmpty()) 24 else list[list.size / 2] }
                    .coerceAtLeast(10)

                val paragraphs = sortedBlocks.mapNotNull { block ->
                    val merged = block.lines.joinToString(" ") { it.text.trim() }.trim()
                    if (merged.isEmpty()) return@mapNotNull null
                    val box = block.boundingBox
                    val avgBlockLineH = block.lines.mapNotNull { it.boundingBox?.height() }.average()
                        .takeIf { !it.isNaN() }?.toFloat() ?: medianLineH.toFloat()
                    val sizeRatio = avgBlockLineH / medianLineH.toFloat()
                    val inferredFontSize = (12.5f * sizeRatio).coerceIn(10f, 26f)
                    val isBoldHeading = sizeRatio >= 1.25f && merged.length <= 100
                    val align = if (box != null && bitmapWidthPx > 0) {
                        val centerRatio = ((box.left + box.right) / 2f) / bitmapWidthPx.toFloat()
                        val widthRatio = box.width().toFloat() / bitmapWidthPx.toFloat()
                        when {
                            widthRatio < 0.72f && abs(centerRatio - 0.5f) < 0.08f -> TextAlignOption.CENTER
                            widthRatio < 0.55f && box.left > bitmapWidthPx * 0.45f -> TextAlignOption.RIGHT
                            else -> TextAlignOption.LEFT
                        }
                    } else TextAlignOption.LEFT

                    val kind = detectParagraphKind(merged, inferredFontSize, 12.5f, isBoldHeading)
                    WriterBlock.Paragraph(
                        text = stripListPrefixIfNeeded(merged, kind),
                        kind = kind,
                        style = WriterTextStyle(
                            bold = isBoldHeading,
                            fontSizeSp = inferredFontSize,
                            align = align
                        )
                    )
                }
                if (cont.isActive) cont.resume(paragraphs)
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(emptyList())
            }
    }

    // ==================== ESTRUCTURACIÓN DE LÍNEAS, SPANS Y TABLAS ====================

    private data class StyledRun(
        val text: String,
        val fontSize: Float,
        val fontFamily: String,
        val isBold: Boolean,
        val isItalic: Boolean,
        val isUnderline: Boolean = false,
        val textColorHex: String = "#171C24"
    )

    private data class ExtractedLine(
        val yTop: Float,
        val xLeft: Float,
        val xRight: Float,
        val fontSize: Float,
        val fontFamily: String,
        val isBold: Boolean,
        val isItalic: Boolean,
        val textColorHex: String,
        val runs: List<StyledRun>,
        val text: String
    )

    private data class ExtractedHorizontalLine(
        val yTop: Float,
        val xLeft: Float,
        val xRight: Float,
        val thickness: Float
    )

    private data class PositionedBlock(
        val yTop: Float,
        val xLeft: Float,
        val block: WriterBlock
    )

    private data class ExtractedImageItem(
        val yTop: Float,
        val xLeft: Float,
        val file: File,
        val widthPx: Int,
        val heightPx: Int
    )

    private data class PageFlowItem(
        val yPos: Float,
        val xPos: Float,
        val block: WriterBlock
    )

    private fun buildPositionedBlocksForPage(
        rawLines: List<ExtractedLine>,
        horizontalRules: List<ExtractedHorizontalLine>,
        pageWidthPt: Float,
        leftMarginPt: Float,
        rightMarginPt: Float
    ): List<PositionedBlock> {
        val clean = rawLines.filter { it.text.isNotBlank() }
            .sortedWith(compareBy<ExtractedLine> { it.yTop }.thenBy { it.xLeft })
        if (clean.isEmpty()) return emptyList()

        // Marcar subrayado vectorial si existe una línea horizontal fina justo debajo del fragmento
        val decoratedLines = clean.map { line ->
            val hasUnderlineBelow = horizontalRules.any { rule ->
                rule.thickness in 0.25f..2.6f &&
                    rule.yTop >= line.yTop - 1.5f &&
                    rule.yTop <= line.yTop + line.fontSize * 0.45f &&
                    rule.xLeft <= line.xLeft + 8f &&
                    rule.xRight >= line.xRight - 8f &&
                    (rule.xRight - rule.xLeft) <= (line.xRight - line.xLeft) * 1.35f
            }
            if (hasUnderlineBelow) {
                line.copy(runs = line.runs.map { it.copy(isUnderline = true) })
            } else line
        }

        // Agrupar fragmentos por bandas horizontales (filas Y) para detectar tablas reales
        val bands = mutableListOf<MutableList<ExtractedLine>>()
        decoratedLines.forEach { seg ->
            val lastBand = bands.lastOrNull()
            if (lastBand == null) {
                bands.add(mutableListOf(seg))
            } else {
                val bandY = lastBand.map { it.yTop }.average().toFloat()
                val avgFs = lastBand.map { it.fontSize }.average().toFloat().coerceAtLeast(8f)
                if (abs(seg.yTop - bandY) <= avgFs * 0.55f) {
                    lastBand.add(seg)
                } else {
                    bands.add(mutableListOf(seg))
                }
            }
        }
        bands.forEach { band -> band.sortBy { it.xLeft } }

        val result = mutableListOf<PositionedBlock>()
        val bodyFontSize = clean.map { it.fontSize }.sorted().let { it[it.size / 2] }.coerceIn(8f, 16f)

        var bandIdx = 0
        val pendingParagraphBands = mutableListOf<List<ExtractedLine>>()

        fun flushParagraphs() {
            if (pendingParagraphBands.isEmpty()) return
            val singleStream = pendingParagraphBands.map { band ->
                if (band.size == 1) band[0] else mergeBandIntoSingleLine(band)
            }
            result.addAll(
                groupLinesIntoPositionedParagraphs(
                    lines = singleStream,
                    bodyFontSize = bodyFontSize,
                    pageWidthPt = pageWidthPt,
                    leftMarginPt = leftMarginPt,
                    rightMarginPt = rightMarginPt
                )
            )
            pendingParagraphBands.clear()
        }

        while (bandIdx < bands.size) {
            val currentBand = bands[bandIdx]
            if (isTabularBand(currentBand)) {
                var endIdx = bandIdx + 1
                while (endIdx < bands.size && isCompatibleTableBand(currentBand, bands[endIdx])) {
                    endIdx++
                }
                val rowCount = endIdx - bandIdx
                if (rowCount >= 2) {
                    flushParagraphs()
                    val tableBlock = buildTableFromBands(bands.subList(bandIdx, endIdx))
                    result.add(
                        PositionedBlock(
                            yTop = currentBand.first().yTop,
                            xLeft = currentBand.first().xLeft,
                            block = tableBlock
                        )
                    )
                    bandIdx = endIdx
                    continue
                }
            }
            pendingParagraphBands.add(currentBand)
            bandIdx++
        }
        flushParagraphs()
        return result
    }

    private fun isTabularBand(band: List<ExtractedLine>): Boolean {
        if (band.size !in 2..8) return false
        return band.all { it.text.length <= 160 }
    }

    private fun isCompatibleTableBand(seedBand: List<ExtractedLine>, candidateBand: List<ExtractedLine>): Boolean {
        if (candidateBand.size !in 2..8) return false
        if (candidateBand.any { it.text.length > 160 }) return false
        val yGap = candidateBand.first().yTop - seedBand.first().yTop
        if (yGap < 0f) return false
        val alignedCount = candidateBand.count { cand ->
            seedBand.any { seed -> abs(cand.xLeft - seed.xLeft) <= 34f || abs(cand.xRight - seed.xRight) <= 34f }
        }
        return alignedCount >= min(seedBand.size, candidateBand.size).coerceAtLeast(2) - 1
    }

    private fun buildTableFromBands(bands: List<List<ExtractedLine>>): WriterBlock.Table {
        // Determinar anclas de columna usando el conjunto de xLeft de las filas más anchas
        val anchors = mutableListOf<Float>()
        bands.flatten().sortedBy { it.xLeft }.forEach { cell ->
            val existing = anchors.indexOfFirst { abs(it - cell.xLeft) <= 28f }
            if (existing < 0) anchors.add(cell.xLeft)
        }
        anchors.sort()
        val colCount = anchors.size.coerceIn(2, 8)
        val trimmedAnchors = anchors.take(colCount)

        val rows = bands.map { rowSegs ->
            val rowCells = MutableList(colCount) { "" }
            rowSegs.forEach { seg ->
                val targetCol = trimmedAnchors.indices.minByOrNull { cIdx -> abs(trimmedAnchors[cIdx] - seg.xLeft) } ?: 0
                rowCells[targetCol] = if (rowCells[targetCol].isEmpty()) seg.text else "${rowCells[targetCol]} ${seg.text}"
            }
            rowCells.toList()
        }
        val firstRowBold = bands.firstOrNull()?.all { it.isBold } == true
        return WriterBlock.Table(rows = rows, hasHeaderRow = firstRowBold)
    }

    private fun mergeBandIntoSingleLine(band: List<ExtractedLine>): ExtractedLine {
        val mergedText = StringBuilder()
        val mergedRuns = mutableListOf<StyledRun>()
        band.forEachIndexed { idx, seg ->
            if (idx > 0 && mergedText.isNotEmpty()) {
                mergedText.append(' ')
                val lastStyle = mergedRuns.lastOrNull()
                if (lastStyle != null) {
                    mergedRuns[mergedRuns.lastIndex] = lastStyle.copy(text = lastStyle.text + " ")
                }
            }
            mergedText.append(seg.text)
            mergedRuns.addAll(seg.runs)
        }
        val first = band.first()
        return ExtractedLine(
            yTop = first.yTop,
            xLeft = first.xLeft,
            xRight = band.maxOf { it.xRight },
            fontSize = band.map { it.fontSize }.average().toFloat(),
            fontFamily = first.fontFamily,
            isBold = band.all { it.isBold },
            isItalic = band.all { it.isItalic },
            textColorHex = first.textColorHex,
            runs = mergedRuns,
            text = mergedText.toString()
        )
    }

    private fun groupLinesIntoPositionedParagraphs(
        lines: List<ExtractedLine>,
        bodyFontSize: Float,
        pageWidthPt: Float,
        leftMarginPt: Float,
        rightMarginPt: Float
    ): List<PositionedBlock> {
        val cleanLines = lines.filter { it.text.isNotBlank() }
        if (cleanLines.isEmpty()) return emptyList()

        val result = mutableListOf<PositionedBlock>()
        val paraRuns = mutableListOf<StyledRun>()
        val currentText = StringBuilder()
        var currentStartY = cleanLines.first().yTop
        var currentStartX = cleanLines.first().xLeft
        var maxLineRightX = cleanLines.first().xRight
        var minLineLeftX = cleanLines.first().xLeft
        var lineCountInPara = 1
        var linesReachingRight = 0
        var lastY = cleanLines.first().yTop
        var currentSize = cleanLines.first().fontSize
        var currentFamily = cleanLines.first().fontFamily
        var currentBold = cleanLines.first().isBold
        var currentItalic = cleanLines.first().isItalic
        var currentColor = cleanLines.first().textColorHex

        fun appendRunsForLine(line: ExtractedLine, appendLeadingSpace: Boolean, trimHyphen: Boolean) {
            if (trimHyphen && currentText.isNotEmpty() && currentText.endsWith("-")) {
                currentText.deleteCharAt(currentText.length - 1)
                val lastIdx = paraRuns.lastIndex
                if (lastIdx >= 0 && paraRuns[lastIdx].text.endsWith("-")) {
                    val trimmedRun = paraRuns[lastIdx].text.dropLast(1)
                    if (trimmedRun.isEmpty()) paraRuns.removeAt(lastIdx) else paraRuns[lastIdx] = paraRuns[lastIdx].copy(text = trimmedRun)
                }
            } else if (appendLeadingSpace && currentText.isNotEmpty()) {
                currentText.append(' ')
                if (paraRuns.isNotEmpty()) {
                    val last = paraRuns.last()
                    paraRuns[paraRuns.lastIndex] = last.copy(text = last.text + " ")
                }
            }
            line.runs.forEach { r ->
                currentText.append(r.text)
                paraRuns.add(r)
            }
        }

        fun flush() {
            val txt = currentText.toString().trim()
            if (txt.isEmpty()) return
            val leadingTrim = currentText.length - currentText.toString().trimStart().length
            val kind = detectParagraphKind(txt, currentSize, bodyFontSize, currentBold)
            val cleanedTxt = stripListPrefixIfNeeded(txt, kind)
            val prefixDropped = txt.length - cleanedTxt.length
            val totalDropFromStart = leadingTrim + prefixDropped

            val resolvedAlign = inferParagraphAlignment(
                lineCount = lineCountInPara,
                linesReachingRight = linesReachingRight,
                minLeftX = minLineLeftX,
                maxRightX = maxLineRightX,
                pageWidthPt = pageWidthPt,
                leftMarginPt = leftMarginPt,
                rightMarginPt = rightMarginPt
            )

            val indentLevels = ((minLineLeftX - leftMarginPt) / 22f).roundToInt().coerceIn(0, 4)
            val baseStyle = WriterTextStyle(
                bold = currentBold || kind == ParagraphKind.HEADING_1 || kind == ParagraphKind.HEADING_2,
                italic = currentItalic || kind == ParagraphKind.QUOTE,
                fontSizeSp = currentSize.coerceIn(9f, 36f),
                fontFamilyName = currentFamily,
                textColorHex = currentColor,
                align = resolvedAlign,
                indentLevel = if (kind == ParagraphKind.BULLET || kind == ParagraphKind.NUMBERED) 0 else indentLevels
            )

            val spans = mutableListOf<WriterCharacterSpan>()
            var pos = -totalDropFromStart
            paraRuns.forEach { r ->
                val rawStart = pos
                val rawEnd = pos + r.text.length
                pos = rawEnd
                val spanStart = max(0, rawStart)
                val spanEnd = min(cleanedTxt.length, rawEnd)
                if (spanEnd > spanStart) {
                    val runStyle = WriterTextStyle(
                        bold = r.isBold,
                        italic = r.isItalic,
                        underline = r.isUnderline,
                        fontSizeSp = r.fontSize.coerceIn(8.5f, 36f),
                        fontFamilyName = r.fontFamily,
                        textColorHex = r.textColorHex,
                        align = resolvedAlign,
                        indentLevel = baseStyle.indentLevel
                    )
                    if (runStyle != baseStyle) {
                        spans.add(WriterCharacterSpan(spanStart, spanEnd, runStyle))
                    }
                }
            }

            result.add(
                PositionedBlock(
                    yTop = currentStartY,
                    xLeft = currentStartX,
                    block = WriterBlock.Paragraph(
                        text = cleanedTxt,
                        kind = kind,
                        style = baseStyle,
                        spans = WriterTextAndTableEngine.normalizeSpans(cleanedTxt.length, baseStyle, spans)
                    )
                )
            )
            currentText.clear()
            paraRuns.clear()
        }

        cleanLines.forEachIndexed { idx, line ->
            val trimmed = line.text.trim()
            if (idx == 0) {
                appendRunsForLine(line, appendLeadingSpace = false, trimHyphen = false)
                currentStartY = line.yTop
                currentStartX = line.xLeft
                minLineLeftX = line.xLeft
                maxLineRightX = line.xRight
                lineCountInPara = 1
                linesReachingRight = if (abs(line.xRight - rightMarginPt) <= 18f) 1 else 0
                lastY = line.yTop
                currentSize = line.fontSize
                currentFamily = line.fontFamily
                currentBold = line.isBold
                currentItalic = line.isItalic
                currentColor = line.textColorHex
            } else {
                val verticalGap = abs(line.yTop - lastY)
                val sameBaseSize = abs(line.fontSize - currentSize) < 2.2f
                val startsList = startsLikeList(trimmed)
                val isHeadingBreak = (line.fontSize >= bodyFontSize * 1.24f || currentSize >= bodyFontSize * 1.24f) &&
                    line.isBold != currentBold
                val prevEndedSentence = currentText.endsWith(".") || currentText.endsWith(":") || currentText.endsWith("?")
                val indentChanged = abs(line.xLeft - minLineLeftX) > 22f && prevEndedSentence
                val shouldBreak = verticalGap > max(18f, currentSize * 1.7f) ||
                    !sameBaseSize ||
                    startsList ||
                    isHeadingBreak ||
                    indentChanged ||
                    (verticalGap > currentSize * 1.28f && prevEndedSentence)

                if (shouldBreak) {
                    flush()
                    appendRunsForLine(line, appendLeadingSpace = false, trimHyphen = false)
                    currentStartY = line.yTop
                    currentStartX = line.xLeft
                    minLineLeftX = line.xLeft
                    maxLineRightX = line.xRight
                    lineCountInPara = 1
                    linesReachingRight = if (abs(line.xRight - rightMarginPt) <= 18f) 1 else 0
                    currentSize = line.fontSize
                    currentFamily = line.fontFamily
                    currentBold = line.isBold
                    currentItalic = line.isItalic
                    currentColor = line.textColorHex
                } else {
                    val deHyphenate = currentText.endsWith("-") && trimmed.firstOrNull()?.isLowerCase() == true
                    appendRunsForLine(line, appendLeadingSpace = true, trimHyphen = deHyphenate)
                    minLineLeftX = min(minLineLeftX, line.xLeft)
                    maxLineRightX = max(maxLineRightX, line.xRight)
                    lineCountInPara++
                    if (abs(line.xRight - rightMarginPt) <= 18f) linesReachingRight++
                }
                lastY = line.yTop
            }
        }
        flush()
        return result
    }

    private fun inferParagraphAlignment(
        lineCount: Int,
        linesReachingRight: Int,
        minLeftX: Float,
        maxRightX: Float,
        pageWidthPt: Float,
        leftMarginPt: Float,
        rightMarginPt: Float
    ): TextAlignOption {
        val effectiveRightMargin = max(rightMarginPt, pageWidthPt - leftMarginPt)
        val printableW = (effectiveRightMargin - leftMarginPt).coerceAtLeast(120f)
        val lineW = (maxRightX - minLeftX).coerceAtLeast(1f)
        val lineCenter = (minLeftX + maxRightX) / 2f
        val pageCenter = (leftMarginPt + rightMarginPt) / 2f
        val physicalPageCenter = pageWidthPt / 2f

        if (lineW < printableW * 0.82f) {
            if (minLeftX > leftMarginPt + 18f &&
                (abs(lineCenter - pageCenter) <= 22f || abs(lineCenter - physicalPageCenter) <= 24f)
            ) {
                return TextAlignOption.CENTER
            }
            if (minLeftX > pageWidthPt * 0.45f &&
                (abs(maxRightX - rightMarginPt) <= 24f || abs(maxRightX - effectiveRightMargin) <= 24f)
            ) {
                return TextAlignOption.RIGHT
            }
        }
        if (lineCount >= 2 && linesReachingRight >= lineCount - 1 && minLeftX <= leftMarginPt + 12f) {
            return TextAlignOption.JUSTIFY
        }
        return TextAlignOption.LEFT
    }

    private fun startsLikeList(text: String): Boolean {
        return text.startsWith("•") ||
            text.startsWith("▪") ||
            text.startsWith("◦") ||
            text.startsWith("- ") ||
            text.startsWith("* ") ||
            Regex("^\\d+[.)]\\s+").containsMatchIn(text)
    }

    private fun detectParagraphKind(
        text: String,
        fontSize: Float,
        bodyFontSize: Float,
        isBold: Boolean
    ): ParagraphKind {
        return when {
            text.startsWith("•") || text.startsWith("▪") || text.startsWith("◦") || text.startsWith("- ") || text.startsWith("* ") -> ParagraphKind.BULLET
            Regex("^\\d+[.)]\\s+").containsMatchIn(text) -> ParagraphKind.NUMBERED
            fontSize >= bodyFontSize * 1.38f && text.length <= 120 -> ParagraphKind.HEADING_1
            (fontSize >= bodyFontSize * 1.15f && text.length <= 120) || (isBold && fontSize >= bodyFontSize * 1.05f && text.length <= 75 && !text.endsWith(".")) -> ParagraphKind.HEADING_2
            else -> ParagraphKind.NORMAL
        }
    }

    private fun stripListPrefixIfNeeded(text: String, kind: ParagraphKind): String = when (kind) {
        ParagraphKind.BULLET -> text.removePrefix("•").removePrefix("▪").removePrefix("◦").removePrefix("-").removePrefix("*").trim()
        ParagraphKind.NUMBERED -> text.replaceFirst(Regex("^\\d+[.)]\\s+"), "").trim()
        else -> text
    }

    internal fun mapPdfFontFamily(pdfFontName: String?): String {
        val raw = pdfFontName?.substringAfter('+')?.lowercase().orEmpty()
        return when {
            raw.contains("times") || raw.contains("garamond") || raw.contains("cambria") || raw.contains("palatino") -> "Times New Roman"
            raw.contains("georgia") -> "Georgia"
            raw.contains("courier") || raw.contains("mono") || raw.contains("consolas") -> "Courier New"
            raw.contains("calibri") -> "Calibri"
            raw.contains("verdana") || raw.contains("tahoma") -> "Verdana"
            raw.contains("opensans") || raw.contains("open sans") -> "Open Sans"
            raw.contains("arial") || raw.contains("helvetica") || raw.contains("nimbus") -> "Arial"
            else -> "Roboto"
        }
    }

    /**
     * PDFTextStripper enriquecido que captura coordenadas exactas, familia tipográfica, tamaño,
     * negrita, cursiva y color de texto real (`nonStrokingColor`), además de dividir columnas de tabla.
     */
    private class PositionedPdfTextStripper : PDFTextStripper() {
        val lines = mutableListOf<ExtractedLine>()
        private val colorByPos = IdentityHashMap<TextPosition, String>()

        init {
            addOperator(SetNonStrokingColorSpace())
            addOperator(SetNonStrokingColor())
            addOperator(SetNonStrokingColorN())
            addOperator(SetNonStrokingDeviceGrayColor())
            addOperator(SetNonStrokingDeviceRGBColor())
            addOperator(SetNonStrokingDeviceCMYKColor())
        }

        override fun processTextPosition(text: TextPosition) {
            super.processTextPosition(text)
            val colorHex = runCatching {
                val color = graphicsState.nonStrokingColor
                val rgbInt = runCatching { color.toRGB() }.getOrElse {
                    val comps = color.components
                    when (comps.size) {
                        1 -> {
                            val v = (comps[0].coerceIn(0f, 1f) * 255f).roundToInt()
                            (v shl 16) or (v shl 8) or v
                        }
                        3 -> {
                            val r = (comps[0].coerceIn(0f, 1f) * 255f).roundToInt()
                            val g = (comps[1].coerceIn(0f, 1f) * 255f).roundToInt()
                            val b = (comps[2].coerceIn(0f, 1f) * 255f).roundToInt()
                            (r shl 16) or (g shl 8) or b
                        }
                        4 -> {
                            val k = 1f - comps[3].coerceIn(0f, 1f)
                            val r = ((1f - comps[0].coerceIn(0f, 1f)) * k * 255f).roundToInt()
                            val g = ((1f - comps[1].coerceIn(0f, 1f)) * k * 255f).roundToInt()
                            val b = ((1f - comps[2].coerceIn(0f, 1f)) * k * 255f).roundToInt()
                            (r shl 16) or (g shl 8) or b
                        }
                        else -> 0
                    }
                }
                String.format(java.util.Locale.US, "%06X", rgbInt and 0xFFFFFF)
            }.getOrNull()
            if (colorHex != null) {
                val normalized = if (colorHex == "000000") "#171C24" else "#$colorHex"
                colorByPos[text] = normalized
            }
        }

        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
            val raw = text.orEmpty()
            if (raw.isBlank() || textPositions.isNullOrEmpty()) return

            // Dividir en sub-segmentos si existe un hueco horizontal grande (típico de columnas de tabla)
            val gapIndices = mutableListOf<Int>()
            for (i in 1 until textPositions.size) {
                val prev = textPositions[i - 1]
                val curr = textPositions[i]
                val gap = curr.xDirAdj - (prev.xDirAdj + prev.widthDirAdj)
                val threshold = max(18f, curr.fontSizeInPt * 1.75f)
                if (gap > threshold) {
                    gapIndices.add(i)
                }
            }

            if (gapIndices.isEmpty()) {
                emitLineFromPositions(raw.trim(), textPositions)
            } else {
                var startIdx = 0
                val boundaries = gapIndices + textPositions.size
                for (endIdx in boundaries) {
                    val sub = textPositions.subList(startIdx, endIdx)
                    val subStr = sub.joinToString("") { it.unicode.orEmpty() }.trim()
                    if (subStr.isNotEmpty()) {
                        emitLineFromPositions(subStr, sub)
                    }
                    startIdx = endIdx
                }
            }
        }

        private fun emitLineFromPositions(text: String, positions: List<TextPosition>) {
            if (text.isEmpty() || positions.isEmpty()) return

            // Reconstruir runs manteniendo la longitud exacta para mapeo posterior de WriterCharacterSpan
            val runs = mutableListOf<StyledRun>()
            var posCursor = 0
            fun styleForTp(tp: TextPosition): StyledRun {
                val fontName = tp.font?.name.orEmpty()
                val lower = fontName.lowercase()
                val fd = runCatching { tp.font?.fontDescriptor }.getOrNull()
                val bold = lower.contains("bold") || lower.contains("black") || lower.contains("heavy") ||
                    lower.contains("demi") || lower.contains("semibold") ||
                    (fd?.fontWeight ?: 0f) >= 600f || fd?.isForceBold == true
                val italic = lower.contains("italic") || lower.contains("oblique") || lower.contains("slant") ||
                    fd?.isItalic == true
                return StyledRun(
                    text = "",
                    fontSize = tp.fontSizeInPt.takeIf { it > 0f } ?: 12f,
                    fontFamily = mapPdfFontFamily(fontName),
                    isBold = bold,
                    isItalic = italic,
                    isUnderline = false,
                    textColorHex = colorByPos[tp] ?: "#171C24"
                )
            }

            var currentStyle = styleForTp(positions.first())
            val runSb = StringBuilder()

            for (ch in text) {
                if (ch.isWhitespace()) {
                    runSb.append(ch)
                    val nextTp = positions.getOrNull(posCursor)
                    if (nextTp != null && nextTp.unicode?.all { it.isWhitespace() } == true) {
                        posCursor++
                    }
                } else {
                    while (posCursor < positions.size && positions[posCursor].unicode?.all { it.isWhitespace() } == true) {
                        posCursor++
                    }
                    val tp = positions.getOrNull(posCursor) ?: positions.last()
                    posCursor++
                    val nextStyle = styleForTp(tp)
                    val styleChanged = nextStyle.isBold != currentStyle.isBold ||
                        nextStyle.isItalic != currentStyle.isItalic ||
                        nextStyle.textColorHex != currentStyle.textColorHex ||
                        nextStyle.fontFamily != currentStyle.fontFamily ||
                        abs(nextStyle.fontSize - currentStyle.fontSize) >= 1.5f
                    if (styleChanged && runSb.isNotEmpty()) {
                        runs.add(currentStyle.copy(text = runSb.toString()))
                        runSb.clear()
                    }
                    currentStyle = nextStyle
                    runSb.append(ch)
                }
            }
            if (runSb.isNotEmpty()) {
                runs.add(currentStyle.copy(text = runSb.toString()))
            }

            val first = positions.first()
            val avgSize = positions.map { it.fontSizeInPt }.filter { it > 0f }.average()
                .takeIf { !it.isNaN() }?.toFloat() ?: 12f
            val mostlyBold = runs.count { it.isBold } > runs.size / 2 || runs.all { it.isBold }
            val mostlyItalic = runs.all { it.isItalic }
            val dominantStyle = runs.firstOrNull() ?: currentStyle

            lines.add(
                ExtractedLine(
                    yTop = first.yDirAdj,
                    xLeft = first.xDirAdj,
                    xRight = positions.maxOf { it.xDirAdj + it.widthDirAdj },
                    fontSize = avgSize,
                    fontFamily = dominantStyle.fontFamily,
                    isBold = mostlyBold,
                    isItalic = mostlyItalic,
                    textColorHex = dominantStyle.textColorHex,
                    runs = runs,
                    text = text
                )
            )
        }
    }

    /**
     * Extractor de imágenes embebidas (PDImageXObject) y trazos horizontales (subrayados/separadores)
     * usando PDFGraphicsStreamEngine.
     */
    private class PositionedImageExtractor(
        page: PDPage,
        private val pageHeight: Float,
        private val mediaDir: File,
        private val pageNumber: Int
    ) : PDFGraphicsStreamEngine(page) {

        val extractedImages = mutableListOf<ExtractedImageItem>()
        val horizontalLines = mutableListOf<ExtractedHorizontalLine>()
        private var currentPt = PointF(0f, 0f)
        private val pendingSubPathSegments = mutableListOf<Pair<PointF, PointF>>()

        override fun drawImage(pdImage: PDImage?) {
            val xObj = pdImage as? PDImageXObject ?: return
            if (xObj.width < 28 || xObj.height < 28) return

            val ctm = graphicsState.currentTransformationMatrix
            val yTop = (pageHeight - ctm.translateY - abs(ctm.scalingFactorY)).coerceAtLeast(0f)
            val xLeft = ctm.translateX.coerceAtLeast(0f)
            val displayWidthPx = (abs(ctm.scalingFactorX) * 96f / 72f).roundToInt().coerceIn(80, 1280)
            val displayHeightPx = (abs(ctm.scalingFactorY) * 96f / 72f).roundToInt().coerceIn(60, 1600)

            var bmp: Bitmap? = null
            try {
                bmp = xObj.image ?: return
                val maxDim = 1280
                val scaledBmp = if (bmp.width > maxDim || bmp.height > maxDim) {
                    val ratio = min(maxDim.toFloat() / bmp.width, maxDim.toFloat() / bmp.height)
                    Bitmap.createScaledBitmap(
                        bmp,
                        max(1, (bmp.width * ratio).toInt()),
                        max(1, (bmp.height * ratio).toInt()),
                        true
                    )
                } else {
                    bmp
                }

                val outFile = File(
                    mediaDir,
                    "pdf_p${pageNumber}_${UUID.randomUUID().toString().take(8)}.png"
                )
                FileOutputStream(outFile).use { fos ->
                    scaledBmp.compress(Bitmap.CompressFormat.PNG, 90, fos)
                }
                extractedImages.add(
                    ExtractedImageItem(
                        yTop = yTop,
                        xLeft = xLeft,
                        file = outFile,
                        widthPx = if (abs(ctm.scalingFactorX) > 20f) displayWidthPx else scaledBmp.width,
                        heightPx = if (abs(ctm.scalingFactorY) > 20f) displayHeightPx else scaledBmp.height
                    )
                )
                if (scaledBmp !== bmp) {
                    scaledBmp.recycle()
                }
            } catch (_: Throwable) {
                // Omitir imagen corrupta sin abortar el resto del documento
            } finally {
                bmp?.recycle()
            }
        }

        override fun appendRectangle(p0: PointF?, p1: PointF?, p2: PointF?, p3: PointF?) {
            if (p0 == null || p2 == null) return
            val h = abs(p0.y - p2.y)
            val w = abs(p0.x - p2.x)
            if (h in 0.25f..3f && w >= 12f) {
                horizontalLines.add(
                    ExtractedHorizontalLine(
                        yTop = pageHeight - min(p0.y, p2.y),
                        xLeft = min(p0.x, p2.x),
                        xRight = max(p0.x, p2.x),
                        thickness = h
                    )
                )
            }
        }

        override fun clip(windingRule: Path.FillType?) = Unit
        override fun moveTo(x: Float, y: Float) {
            currentPt = PointF(x, y)
        }
        override fun lineTo(x: Float, y: Float) {
            val next = PointF(x, y)
            pendingSubPathSegments.add(currentPt to next)
            currentPt = next
        }
        override fun curveTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
            currentPt = PointF(x3, y3)
        }
        override fun getCurrentPoint(): PointF = currentPt
        override fun closePath() = Unit
        override fun endPath() {
            pendingSubPathSegments.clear()
        }
        override fun strokePath() {
            val lw = graphicsState.lineWidth.coerceIn(0.3f, 4f)
            pendingSubPathSegments.forEach { (a, b) ->
                if (abs(a.y - b.y) <= 1.2f && abs(a.x - b.x) >= 12f) {
                    horizontalLines.add(
                        ExtractedHorizontalLine(
                            yTop = pageHeight - a.y,
                            xLeft = min(a.x, b.x),
                            xRight = max(a.x, b.x),
                            thickness = lw
                        )
                    )
                }
            }
            pendingSubPathSegments.clear()
        }
        override fun fillPath(windingRule: Path.FillType?) {
            pendingSubPathSegments.clear()
        }
        override fun fillAndStrokePath(windingRule: Path.FillType?) = strokePath()
        override fun shadingFill(shadingName: COSName?) = Unit
    }
}
