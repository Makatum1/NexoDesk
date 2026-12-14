package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.PointF
import com.example.model.DocumentFormat
import com.example.model.ParagraphKind
import com.example.model.TextAlignOption
import com.example.model.WriterBlock
import com.example.model.WriterDocument
import com.example.model.WriterTextStyle
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.contentstream.PDFGraphicsStreamEngine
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
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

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
 * Motor de conversión de PDF a DOCX en español usando Apache PDFBox-Android (texto con posiciones
 * e imágenes embebidas en orden de flujo) y ML Kit Text Recognition v2 para páginas escaneadas.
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
     * Convierte un archivo PDF en un WriterDocument listo para guardarse como .docx válido,
     * procesando página por página para controlar el consumo de memoria.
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
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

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

            val allBlocks = mutableListOf<WriterBlock>()
            val renderer = PDFRenderer(pdDoc)
            var ocrPagesCount = 0
            var totalImagesCount = 0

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
                val pageHeight = page.mediaBox?.height ?: 842f

                // 1. Extraer líneas de texto con coordenadas Y/X, tamaño y negrita
                val textStripper = PositionedPdfTextStripper().apply {
                    sortByPosition = true
                    startPage = pageNum
                    endPage = pageNum
                }
                textStripper.getText(pdDoc)
                val extractedLines = textStripper.lines.toList()

                // 2. Extraer imágenes embebidas en orden espacial con su coordenada Y
                val imageExtractor = PositionedImageExtractor(
                    page = page,
                    pageHeight = pageHeight,
                    mediaDir = mediaDir,
                    pageNumber = pageNum
                )
                runCatching { imageExtractor.processPage(page) }
                val extractedImages = imageExtractor.extractedImages.toList()

                val totalTextChars = extractedLines.sumOf { it.text.replace(Regex("\\s+"), "").length }
                val isScannedPage = totalTextChars < 25

                if (isScannedPage) {
                    // Página escaneada o basada en imagen -> aplicar OCR en español con ML Kit v2
                    onProgress(
                        PdfConversionProgress(
                            currentPage = pageNum,
                            totalPages = totalPages,
                            message = "Aplicando OCR en español (página $pageNum de $totalPages)…"
                        )
                    )

                    var renderedBitmap: Bitmap? = null
                    val ocrLines = try {
                        renderedBitmap = renderer.renderImageWithDPI(pageIndex, 150f)
                        runSpanishOcr(recognizer, renderedBitmap)
                    } catch (_: Throwable) {
                        emptyList()
                    } finally {
                        renderedBitmap?.recycle()
                    }

                    if (ocrLines.isNotEmpty()) {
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
                        ocrLines.forEach { lineText ->
                            val clean = lineText.trim()
                            if (clean.isNotEmpty()) {
                                allBlocks.add(buildParagraphFromLine(clean, fontSizeSp = 13.5f, isBold = false))
                            }
                        }
                    }

                    // Mantener las imágenes embebidas junto al texto reconocido por OCR
                    extractedImages.forEach { img ->
                        totalImagesCount++
                        allBlocks.add(
                            WriterBlock.Image(
                                imagePath = img.file.absolutePath,
                                caption = if (ocrLines.isNotEmpty()) {
                                    "Imagen original de la página $pageNum (texto editable extraído arriba con OCR)"
                                } else {
                                    "Imagen de la página $pageNum"
                                },
                                widthPx = img.widthPx,
                                heightPx = img.heightPx,
                                isFromOcr = ocrLines.isNotEmpty()
                            )
                        )
                    }
                } else {
                    // Página con capa de texto: agrupar párrafos e intercalar imágenes por posición Y exacta
                    val positionedParagraphs = groupLinesIntoPositionedParagraphs(extractedLines)
                    val flowItems = mutableListOf<PageFlowItem>()
                    positionedParagraphs.forEach { p ->
                        flowItems.add(PageFlowItem(yPos = p.yTop, xPos = p.xLeft, block = p.block))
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

                // Separador de página entre páginas consecutivas sin perder continuidad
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

            val writerDoc = WriterDocument(
                title = title,
                format = DocumentFormat.DOCX,
                blocks = allBlocks,
                author = author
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
            runCatching { recognizer.close() }
            runCatching { pdDoc?.close() }
        }
    }

    private suspend fun runSpanishOcr(
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        bitmap: Bitmap
    ): List<String> = suspendCancellableCoroutine { cont ->
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(inputImage)
            .addOnSuccessListener { visionText ->
                // Ordenar bloques visuales de arriba a abajo y de izquierda a derecha
                val sortedBlocks = visionText.textBlocks.sortedWith(
                    compareBy<com.google.mlkit.vision.text.Text.TextBlock> {
                        (it.boundingBox?.top ?: 0) / 24
                    }.thenBy {
                        it.boundingBox?.left ?: 0
                    }
                )
                val paragraphs = sortedBlocks.mapNotNull { block ->
                    val merged = block.lines.joinToString(" ") { it.text.trim() }.trim()
                    merged.takeIf { it.isNotEmpty() }
                }
                if (cont.isActive) cont.resume(paragraphs)
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(emptyList())
            }
    }

    // ==================== ESTRUCTURACIÓN DE LÍNEAS Y PÁRRAFOS ====================

    private data class ExtractedLine(
        val yTop: Float,
        val xLeft: Float,
        val fontSize: Float,
        val isBold: Boolean,
        val text: String
    )

    private data class PositionedParagraph(
        val yTop: Float,
        val xLeft: Float,
        val block: WriterBlock.Paragraph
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

    private fun groupLinesIntoPositionedParagraphs(lines: List<ExtractedLine>): List<PositionedParagraph> {
        val cleanLines = lines.filter { it.text.isNotBlank() }
        if (cleanLines.isEmpty()) return emptyList()

        // Calcular tamaño de fuente mediano del cuerpo para detectar encabezados
        val sortedSizes = cleanLines.map { it.fontSize }.sorted()
        val bodyFontSize = sortedSizes[sortedSizes.size / 2].coerceIn(8f, 16f)

        val result = mutableListOf<PositionedParagraph>()
        val currentText = StringBuilder()
        var currentStartY = cleanLines.first().yTop
        var currentStartX = cleanLines.first().xLeft
        var lastY = cleanLines.first().yTop
        var currentSize = cleanLines.first().fontSize
        var currentBold = cleanLines.first().isBold

        fun flush() {
            val txt = currentText.toString().trim()
            if (txt.isEmpty()) return
            val kind = detectParagraphKind(txt, currentSize, bodyFontSize, currentBold)
            val cleanedTxt = stripListPrefixIfNeeded(txt, kind)
            val displaySize = when (kind) {
                ParagraphKind.HEADING_1 -> 22f
                ParagraphKind.HEADING_2 -> 18f
                ParagraphKind.HEADING_3 -> 15.5f
                else -> currentSize.coerceIn(11f, 16f)
            }
            result.add(
                PositionedParagraph(
                    yTop = currentStartY,
                    xLeft = currentStartX,
                    block = WriterBlock.Paragraph(
                        text = cleanedTxt,
                        kind = kind,
                        style = WriterTextStyle(
                            bold = currentBold || kind == ParagraphKind.HEADING_1 || kind == ParagraphKind.HEADING_2,
                            fontSizeSp = displaySize,
                            align = TextAlignOption.LEFT
                        )
                    )
                )
            )
            currentText.clear()
        }

        cleanLines.forEachIndexed { idx, line ->
            val trimmed = line.text.trim()
            if (idx == 0) {
                currentText.append(trimmed)
                currentStartY = line.yTop
                currentStartX = line.xLeft
                lastY = line.yTop
                currentSize = line.fontSize
                currentBold = line.isBold
            } else {
                val verticalGap = abs(line.yTop - lastY)
                val sameFont = abs(line.fontSize - currentSize) < 1.8f && line.isBold == currentBold
                val startsList = startsLikeList(trimmed)
                val isHeading = line.fontSize >= bodyFontSize * 1.22f || currentSize >= bodyFontSize * 1.22f
                val prevEndedSentence = currentText.endsWith(".") || currentText.endsWith(":") || currentText.endsWith("?")
                val shouldBreak = verticalGap > max(18f, currentSize * 1.65f) ||
                    !sameFont ||
                    startsList ||
                    isHeading ||
                    (verticalGap > currentSize * 1.25f && prevEndedSentence)

                if (shouldBreak) {
                    flush()
                    currentText.append(trimmed)
                    currentStartY = line.yTop
                    currentStartX = line.xLeft
                    currentSize = line.fontSize
                    currentBold = line.isBold
                } else {
                    if (currentText.endsWith("-") && trimmed.firstOrNull()?.isLowerCase() == true) {
                        currentText.deleteCharAt(currentText.length - 1)
                        currentText.append(trimmed)
                    } else {
                        currentText.append(' ').append(trimmed)
                    }
                }
                lastY = line.yTop
            }
        }
        flush()
        return result
    }

    private fun startsLikeList(text: String): Boolean {
        return text.startsWith("•") ||
            text.startsWith("▪") ||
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
            text.startsWith("•") || text.startsWith("▪") || text.startsWith("- ") || text.startsWith("* ") -> ParagraphKind.BULLET
            Regex("^\\d+[.)]\\s+").containsMatchIn(text) -> ParagraphKind.NUMBERED
            fontSize >= bodyFontSize * 1.38f && text.length <= 120 -> ParagraphKind.HEADING_1
            (fontSize >= bodyFontSize * 1.15f || (isBold && text.length <= 80 && !text.endsWith("."))) -> ParagraphKind.HEADING_2
            else -> ParagraphKind.NORMAL
        }
    }

    private fun stripListPrefixIfNeeded(text: String, kind: ParagraphKind): String = when (kind) {
        ParagraphKind.BULLET -> text.removePrefix("•").removePrefix("▪").removePrefix("-").removePrefix("*").trim()
        ParagraphKind.NUMBERED -> text.replaceFirst(Regex("^\\d+[.)]\\s+"), "").trim()
        else -> text
    }

    private fun buildParagraphFromLine(text: String, fontSizeSp: Float, isBold: Boolean): WriterBlock.Paragraph {
        val kind = detectParagraphKind(text, fontSizeSp, 12f, isBold)
        return WriterBlock.Paragraph(
            text = stripListPrefixIfNeeded(text, kind),
            kind = kind,
            style = WriterTextStyle(bold = isBold, fontSizeSp = fontSizeSp)
        )
    }

    /**
     * PDFTextStripper personalizado que conserva las coordenadas visuales, tamaño de fuente y estilo
     * de cada línea en orden de lectura.
     */
    private class PositionedPdfTextStripper : PDFTextStripper() {
        val lines = mutableListOf<ExtractedLine>()

        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
            val clean = text?.trim().orEmpty()
            if (clean.isEmpty() || textPositions.isNullOrEmpty()) return
            val first = textPositions.first()
            val avgSize = textPositions.map { it.fontSizeInPt }.filter { it > 0f }
                .average().takeIf { !it.isNaN() }?.toFloat() ?: 12f
            val bold = textPositions.any { tp ->
                val name = tp.font?.name?.lowercase().orEmpty()
                name.contains("bold") || name.contains("black") || name.contains("heavy") || name.contains("demi")
            }
            lines.add(
                ExtractedLine(
                    yTop = first.yDirAdj,
                    xLeft = first.xDirAdj,
                    fontSize = avgSize,
                    isBold = bold,
                    text = clean
                )
            )
        }
    }

    /**
     * Extractor de imágenes embebidas (PDImageXObject) usando PDFGraphicsStreamEngine para conocer
     * la posición vertical exacta (CTM) de cada imagen en el flujo visual de la página.
     */
    private class PositionedImageExtractor(
        page: PDPage,
        private val pageHeight: Float,
        private val mediaDir: File,
        private val pageNumber: Int
    ) : PDFGraphicsStreamEngine(page) {

        val extractedImages = mutableListOf<ExtractedImageItem>()

        override fun drawImage(pdImage: PDImage?) {
            val xObj = pdImage as? PDImageXObject ?: return
            // Evitar máscaras o iconos decorativos diminutos
            if (xObj.width < 28 || xObj.height < 28) return

            val ctm = graphicsState.currentTransformationMatrix
            val yTop = (pageHeight - ctm.translateY - abs(ctm.scalingFactorY)).coerceAtLeast(0f)
            val xLeft = ctm.translateX.coerceAtLeast(0f)

            var bmp: Bitmap? = null
            try {
                bmp = xObj.image ?: return
                // Limitar resolución máxima para mantener uso de memoria y tamaño de DOCX óptimos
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
                        widthPx = scaledBmp.width,
                        heightPx = scaledBmp.height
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

        override fun appendRectangle(p0: PointF?, p1: PointF?, p2: PointF?, p3: PointF?) = Unit
        override fun clip(windingRule: Path.FillType?) = Unit
        override fun moveTo(x: Float, y: Float) = Unit
        override fun lineTo(x: Float, y: Float) = Unit
        override fun curveTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) = Unit
        override fun getCurrentPoint(): PointF = PointF(0f, 0f)
        override fun closePath() = Unit
        override fun endPath() = Unit
        override fun strokePath() = Unit
        override fun fillPath(windingRule: Path.FillType?) = Unit
        override fun fillAndStrokePath(windingRule: Path.FillType?) = Unit
        override fun shadingFill(shadingName: COSName?) = Unit
    }
}
