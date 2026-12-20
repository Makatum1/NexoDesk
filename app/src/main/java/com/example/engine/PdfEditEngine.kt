package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.example.R
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import com.tom_roush.pdfbox.util.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class PdfEditFontFamily(val spanishLabel: String, val fontResId: Int) {
    SANS("Sans (Inter)", R.font.inter),
    SERIF("Serif (Source)", R.font.source_serif_4),
    MONO("Monoespaciada", R.font.jetbrains_mono)
}

data class PdfEditableTextBlock(
    val id: String = UUID.randomUUID().toString(),
    val pageIndex: Int,
    val originalText: String,
    val leftNorm: Float,
    val topNorm: Float,
    val rightNorm: Float,
    val bottomNorm: Float,
    val fontSizePt: Float,
    val fontFamily: PdfEditFontFamily,
    val isBold: Boolean,
    val isItalic: Boolean
)

data class PdfTextModification(
    val id: String = UUID.randomUUID().toString(),
    val pageIndex: Int,
    val originalBlock: PdfEditableTextBlock,
    val newText: String,
    val fontSizePt: Float,
    val fontFamily: PdfEditFontFamily,
    val isBold: Boolean,
    val isItalic: Boolean,
    val textColorArgb: Int = Color.rgb(15, 23, 42),
    val backgroundColorArgb: Int = Color.WHITE
)

data class PdfAddedTextItem(
    val id: String = UUID.randomUUID().toString(),
    val pageIndex: Int,
    val xFraction: Float,
    val yFraction: Float,
    val text: String,
    val fontSizePt: Float = 13f,
    val fontFamily: PdfEditFontFamily = PdfEditFontFamily.SANS,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val colorArgb: Int = Color.rgb(15, 23, 42)
)

data class PdfAddedImageItem(
    val id: String = UUID.randomUUID().toString(),
    val pageIndex: Int,
    val xFraction: Float,
    val yFraction: Float,
    val widthFraction: Float = 0.28f,
    val aspectRatio: Float = 1.33f,
    val imageFile: File
)

data class PdfDocumentMetadata(
    val title: String = "",
    val author: String = "",
    val subject: String = "",
    val keywords: String = "",
    val creator: String = "",
    val producer: String = "",
    val pageCount: Int = 0
)

/**
 * Motor vectorial de edición directa de PDFs:
 * - Detecta líneas/bloques de texto editables con coordenadas exactas por página
 * - Permite modificar o borrar texto existente cubriendo con muestreo cromático del fondo
 * - Inserta texto Unicode completo (tildes, ñ, €) mediante fuentes TrueType embebidas e imágenes
 * - Edita metadatos/información del documento PDF (título, autor, asunto, palabras clave, creador)
 */
object PdfEditEngine {

    suspend fun extractEditableTextBlocks(
        context: Context,
        pdfFile: File,
        pageIndex: Int
    ): Result<List<PdfEditableTextBlock>> = withContext(Dispatchers.IO) {
        PdfToDocxConverter.ensureInitialized(context)
        if (!pdfFile.exists() || pdfFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("El archivo PDF no existe."))
        }
        var doc: PDDocument? = null
        try {
            doc = PDDocument.load(pdfFile, MemoryUsageSetting.setupTempFileOnly())
            if (doc.isEncrypted) {
                return@withContext Result.failure(SecurityException("El PDF está protegido con contraseña."))
            }
            if (pageIndex !in 0 until doc.numberOfPages) {
                return@withContext Result.success(emptyList())
            }
            val pdPage = doc.getPage(pageIndex)
            val cropBox = pdPage.cropBox ?: pdPage.mediaBox
            val rot = ((pdPage.rotation % 360) + 360) % 360
            val dispW = (if (rot == 90 || rot == 270) cropBox.height else cropBox.width).coerceAtLeast(1f)
            val dispH = (if (rot == 90 || rot == 270) cropBox.width else cropBox.height).coerceAtLeast(1f)

            val stripper = EditableLineCaptureStripper(pageIndex, dispW, dispH).apply {
                sortByPosition = true
                startPage = pageIndex + 1
                endPage = pageIndex + 1
            }
            stripper.getText(doc)
            Result.success(stripper.blocks.toList())
        } catch (_: InvalidPasswordException) {
            Result.failure(SecurityException("El PDF está protegido con contraseña."))
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            runCatching { doc?.close() }
        }
    }

    suspend fun readPdfMetadata(
        context: Context,
        pdfFile: File
    ): Result<PdfDocumentMetadata> = withContext(Dispatchers.IO) {
        PdfToDocxConverter.ensureInitialized(context)
        if (!pdfFile.exists() || pdfFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("El archivo PDF no existe."))
        }
        var doc: PDDocument? = null
        try {
            doc = PDDocument.load(pdfFile, MemoryUsageSetting.setupTempFileOnly())
            if (doc.isEncrypted) {
                return@withContext Result.failure(SecurityException("El PDF está protegido con contraseña."))
            }
            val info = doc.documentInformation
            Result.success(
                PdfDocumentMetadata(
                    title = info?.title.orEmpty(),
                    author = info?.author.orEmpty(),
                    subject = info?.subject.orEmpty(),
                    keywords = info?.keywords.orEmpty(),
                    creator = info?.creator.orEmpty(),
                    producer = info?.producer.orEmpty(),
                    pageCount = doc.numberOfPages
                )
            )
        } catch (_: InvalidPasswordException) {
            Result.failure(SecurityException("El PDF está protegido con contraseña."))
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            runCatching { doc?.close() }
        }
    }

    fun sampleBackgroundColorForRect(
        bitmap: Bitmap?,
        leftNorm: Float,
        topNorm: Float,
        rightNorm: Float,
        bottomNorm: Float
    ): Int {
        if (bitmap == null || bitmap.isRecycled || bitmap.width < 4 || bitmap.height < 4) return Color.WHITE
        val w = bitmap.width
        val h = bitmap.height
        val x0 = (leftNorm * w).roundToInt().coerceIn(0, w - 1)
        val x1 = (rightNorm * w).roundToInt().coerceIn(x0, w - 1)
        val y0 = (topNorm * h).roundToInt().coerceIn(0, h - 1)
        val y1 = (bottomNorm * h).roundToInt().coerceIn(y0, h - 1)

        val candidates = mutableListOf<Int>()
        val probePoints = listOf(
            max(0, x0 - 3) to y0,
            min(w - 1, x1 + 3) to y0,
            max(0, x0 - 3) to y1,
            min(w - 1, x1 + 3) to y1,
            ((x0 + x1) / 2) to max(0, y0 - 3),
            ((x0 + x1) / 2) to min(h - 1, y1 + 3)
        )
        for ((px, py) in probePoints) {
            val c = bitmap.getPixel(px.coerceIn(0, w - 1), py.coerceIn(0, h - 1))
            val luma = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
            if (luma >= 145.0) candidates.add(c)
        }
        return if (candidates.isEmpty()) Color.WHITE else candidates.maxByOrNull { c ->
            Color.red(c) + Color.green(c) + Color.blue(c)
        } ?: Color.WHITE
    }

    suspend fun applyPdfEdits(
        context: Context,
        sourceFile: File,
        modifications: List<PdfTextModification>,
        addedTexts: List<PdfAddedTextItem>,
        addedImages: List<PdfAddedImageItem>,
        metadataUpdate: PdfDocumentMetadata?,
        outputFile: File
    ): Result<Int> = withContext(Dispatchers.IO) {
        PdfToDocxConverter.ensureInitialized(context)
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("El PDF no existe o está vacío."))
        }

        var doc: PDDocument? = null
        val tempOut = File(outputFile.parentFile ?: context.cacheDir, "${outputFile.name}.edit.tmp")

        try {
            doc = try {
                PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly())
            } catch (_: InvalidPasswordException) {
                return@withContext Result.failure(SecurityException("El PDF está protegido con contraseña."))
            }
            if (doc.isEncrypted) {
                return@withContext Result.failure(SecurityException("El PDF está cifrado. Desbloquéalo primero."))
            }

            if (metadataUpdate != null) {
                val info = doc.documentInformation ?: PDDocumentInformation().also { doc.documentInformation = it }
                info.title = metadataUpdate.title.trim().takeIf { it.isNotEmpty() }
                info.author = metadataUpdate.author.trim().takeIf { it.isNotEmpty() }
                info.subject = metadataUpdate.subject.trim().takeIf { it.isNotEmpty() }
                info.keywords = metadataUpdate.keywords.trim().takeIf { it.isNotEmpty() }
                if (metadataUpdate.creator.isNotBlank()) info.creator = metadataUpdate.creator.trim()
                info.modificationDate = Calendar.getInstance()
            }

            val loadedFonts = mutableMapOf<PdfEditFontFamily, Pair<PDFont, Boolean>>()
            fun fontFor(family: PdfEditFontFamily): Pair<PDFont, Boolean> {
                return loadedFonts.getOrPut(family) {
                    val ttf = runCatching {
                        context.resources.openRawResource(family.fontResId).use { stream ->
                            PDType0Font.load(doc, stream)
                        }
                    }.getOrNull()
                    if (ttf != null) {
                        ttf to true
                    } else {
                        val fallback = when (family) {
                            PdfEditFontFamily.SERIF -> PDType1Font.TIMES_ROMAN
                            PdfEditFontFamily.MONO -> PDType1Font.COURIER
                            PdfEditFontFamily.SANS -> PDType1Font.HELVETICA
                        }
                        fallback to false
                    }
                }
            }

            val totalPages = doc.numberOfPages
            for (pageIdx in 0 until totalPages) {
                val pageMods = modifications.filter { it.pageIndex == pageIdx }
                val pageAddedTexts = addedTexts.filter { it.pageIndex == pageIdx && it.text.isNotBlank() }
                val pageAddedImgs = addedImages.filter { it.pageIndex == pageIdx && it.imageFile.exists() }
                if (pageMods.isEmpty() && pageAddedTexts.isEmpty() && pageAddedImgs.isEmpty()) continue

                val page = doc.getPage(pageIdx)
                val cropBox = page.cropBox ?: page.mediaBox
                val rot = ((page.rotation % 360) + 360) % 360
                val visualW = (if (rot == 90 || rot == 270) cropBox.height else cropBox.width).coerceAtLeast(1f)
                val visualH = (if (rot == 90 || rot == 270) cropBox.width else cropBox.height).coerceAtLeast(1f)
                val rad = Math.toRadians(rot.toDouble())

                PDPageContentStream(
                    doc,
                    page,
                    PDPageContentStream.AppendMode.APPEND,
                    true,
                    true
                ).use { cs ->
                    // 1. Imágenes insertadas primero (por debajo del texto editado/añadido)
                    pageAddedImgs.forEach { imgItem ->
                        val bmp = BitmapFactory.decodeFile(imgItem.imageFile.absolutePath)
                        if (bmp != null) {
                            try {
                                val pdImg = JPEGFactory.createFromImage(doc, bmp, 0.90f)
                                val imgW = (imgItem.widthFraction * visualW).coerceIn(32f, visualW * 0.95f)
                                val ratio = if (bmp.height > 0) bmp.width.toFloat() / bmp.height.toFloat() else imgItem.aspectRatio
                                val imgH = (imgW / ratio.coerceAtLeast(0.2f)).coerceIn(24f, visualH * 0.92f)
                                val (bx, by) = PdfToolboxEngine.normalizedScreenToPdfPoint(
                                    imgItem.xFraction,
                                    (imgItem.yFraction + imgH / visualH).coerceIn(0f, 1f),
                                    cropBox,
                                    rot
                                )
                                cs.saveGraphicsState()
                                if (rot != 0) {
                                    cs.transform(Matrix.getRotateInstance(rad, bx, by))
                                    cs.drawImage(pdImg, 0f, 0f, imgW, imgH)
                                } else {
                                    cs.drawImage(pdImg, bx, by, imgW, imgH)
                                }
                                cs.restoreGraphicsState()
                            } finally {
                                if (!bmp.isRecycled) bmp.recycle()
                            }
                        }
                    }

                    // 2. Modificaciones o borrado de texto existente
                    pageMods.forEach { mod ->
                        val b = mod.originalBlock
                        val padNormX = 2.5f / visualW
                        val padNormY = 1.8f / visualH
                        val corners = listOf(
                            PdfToolboxEngine.normalizedScreenToPdfPoint(b.leftNorm - padNormX, b.topNorm - padNormY, cropBox, rot),
                            PdfToolboxEngine.normalizedScreenToPdfPoint(b.rightNorm + padNormX, b.topNorm - padNormY, cropBox, rot),
                            PdfToolboxEngine.normalizedScreenToPdfPoint(b.rightNorm + padNormX, b.bottomNorm + padNormY, cropBox, rot),
                            PdfToolboxEngine.normalizedScreenToPdfPoint(b.leftNorm - padNormX, b.bottomNorm + padNormY, cropBox, rot)
                        )
                        val minX = corners.minOf { it.first }
                        val maxX = corners.maxOf { it.first }
                        val minY = corners.minOf { it.second }
                        val maxY = corners.maxOf { it.second }
                        cs.saveGraphicsState()
                        cs.setNonStrokingColor(
                            Color.red(mod.backgroundColorArgb) / 255f,
                            Color.green(mod.backgroundColorArgb) / 255f,
                            Color.blue(mod.backgroundColorArgb) / 255f
                        )
                        cs.addRect(minX, minY, (maxX - minX).coerceAtLeast(4f), (maxY - minY).coerceAtLeast(4f))
                        cs.fill()
                        cs.restoreGraphicsState()

                        val trimmedNew = mod.newText.trimEnd()
                        if (trimmedNew.isNotEmpty()) {
                            val boxHeightNorm = (b.bottomNorm - b.topNorm).coerceAtLeast(0.01f)
                            val baselineNormY = (b.bottomNorm - boxHeightNorm * 0.18f).coerceIn(0f, 1f)
                            drawStyledTextBlock(
                                cs = cs,
                                cropBox = cropBox,
                                pageRotDeg = rot,
                                xFraction = b.leftNorm,
                                yFraction = baselineNormY,
                                text = trimmedNew,
                                fontSizePt = mod.fontSizePt.coerceIn(7f, 54f),
                                fontFamily = mod.fontFamily,
                                isBold = mod.isBold,
                                isItalic = mod.isItalic,
                                colorArgb = mod.textColorArgb,
                                fontResolver = ::fontFor
                            )
                        }
                    }

                    // 3. Bloques de texto añadidos libremente
                    pageAddedTexts.forEach { item ->
                        val baselineYFrac = (item.yFraction + (item.fontSizePt * 0.85f / visualH)).coerceIn(0f, 1f)
                        drawStyledTextBlock(
                            cs = cs,
                            cropBox = cropBox,
                            pageRotDeg = rot,
                            xFraction = item.xFraction,
                            yFraction = baselineYFrac,
                            text = item.text,
                            fontSizePt = item.fontSizePt.coerceIn(7f, 54f),
                            fontFamily = item.fontFamily,
                            isBold = item.isBold,
                            isItalic = item.isItalic,
                            colorArgb = item.colorArgb,
                            fontResolver = ::fontFor
                        )
                    }
                }
            }

            outputFile.parentFile?.mkdirs()
            doc.save(tempOut)
            if (outputFile.exists()) outputFile.delete()
            if (!tempOut.renameTo(outputFile)) {
                tempOut.copyTo(outputFile, overwrite = true)
                tempOut.delete()
            }
            Result.success(modifications.size + addedTexts.size + addedImages.size + if (metadataUpdate != null) 1 else 0)
        } catch (t: Throwable) {
            runCatching { tempOut.delete() }
            Result.failure(t)
        } finally {
            runCatching { doc?.close() }
        }
    }

    private fun drawStyledTextBlock(
        cs: PDPageContentStream,
        cropBox: com.tom_roush.pdfbox.pdmodel.common.PDRectangle,
        pageRotDeg: Int,
        xFraction: Float,
        yFraction: Float,
        text: String,
        fontSizePt: Float,
        fontFamily: PdfEditFontFamily,
        isBold: Boolean,
        isItalic: Boolean,
        colorArgb: Int,
        fontResolver: (PdfEditFontFamily) -> Pair<PDFont, Boolean>
    ) {
        val (font, supportsUnicode) = fontResolver(fontFamily)
        val r = Color.red(colorArgb) / 255f
        val g = Color.green(colorArgb) / 255f
        val b = Color.blue(colorArgb) / 255f

        val (startX, startY) = PdfToolboxEngine.normalizedScreenToPdfPoint(xFraction, yFraction, cropBox, pageRotDeg)
        val rad = Math.toRadians(pageRotDeg.toDouble())
        val downDx = sin(rad).toFloat()
        val downDy = -cos(rad).toFloat()
        val lineLeading = fontSizePt * 1.24f

        cs.saveGraphicsState()
        cs.setNonStrokingColor(r, g, b)
        cs.setStrokingColor(r, g, b)
        if (isBold) {
            cs.setRenderingMode(RenderingMode.FILL_STROKE)
            cs.setLineWidth((fontSizePt * 0.032f).coerceIn(0.25f, 1.5f))
        } else {
            cs.setRenderingMode(RenderingMode.FILL)
        }

        val lines = text.lines()
        lines.forEachIndexed { idx, rawLine ->
            val printable = if (supportsUnicode) {
                rawLine.filter { it.code >= 0x20 }
            } else {
                PdfToolboxEngine.toWinAnsiSafeText(rawLine)
            }
            if (printable.isEmpty()) return@forEachIndexed

            val lx = startX + downDx * (idx * lineLeading)
            val ly = startY + downDy * (idx * lineLeading)
            val matrix = if (isItalic) {
                val skew = Matrix(1f, 0f, 0.21f, 1f, 0f, 0f)
                Matrix.getRotateInstance(rad, lx, ly).apply { concatenate(skew) }
            } else {
                Matrix.getRotateInstance(rad, lx, ly)
            }

            cs.beginText()
            cs.setFont(font, fontSizePt)
            cs.setTextMatrix(matrix)
            runCatching { cs.showText(printable) }.onFailure {
                // Respaldo seguro si un carácter raro no existe en la fuente TrueType
                val safeFallback = PdfToolboxEngine.toWinAnsiSafeText(printable)
                if (safeFallback.isNotEmpty()) runCatching { cs.showText(safeFallback) }
            }
            cs.endText()
        }
        cs.restoreGraphicsState()
    }

    private class EditableLineCaptureStripper(
        private val pageIndex: Int,
        private val dispW: Float,
        private val dispH: Float
    ) : PDFTextStripper() {
        val blocks = mutableListOf<PdfEditableTextBlock>()

        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
            val raw = text?.trim().orEmpty()
            if (raw.isEmpty() || textPositions.isNullOrEmpty()) return

            // Dividir por saltos horizontales grandes (> 1.8x tamaño de fuente) para editar celdas/columnas individualmente
            val splits = mutableListOf<Int>()
            for (i in 1 until textPositions.size) {
                val prev = textPositions[i - 1]
                val curr = textPositions[i]
                val gap = curr.xDirAdj - (prev.xDirAdj + prev.widthDirAdj)
                if (gap > max(18f, curr.fontSizeInPt * 1.8f)) {
                    splits.add(i)
                }
            }

            if (splits.isEmpty()) {
                emitEditableSegment(raw, textPositions)
            } else {
                var startIdx = 0
                for (endIdx in (splits + textPositions.size)) {
                    val sub = textPositions.subList(startIdx, endIdx)
                    val subText = sub.joinToString("") { it.unicode.orEmpty() }.trim()
                    if (subText.isNotEmpty()) {
                        emitEditableSegment(subText, sub)
                    }
                    startIdx = endIdx
                }
            }
        }

        private fun emitEditableSegment(text: String, positions: List<TextPosition>) {
            val minX = positions.minOf { it.xDirAdj }
            val maxX = positions.maxOf { it.xDirAdj + it.widthDirAdj }
            val avgBaseline = positions.map { it.yDirAdj }.average().toFloat()
            val maxH = positions.maxOf {
                it.heightDir.takeIf { h -> h > 0.5f } ?: it.fontSizeInPt.takeIf { fs -> fs > 0.5f } ?: 11f
            }
            val avgFs = positions.map { it.fontSizeInPt }.filter { it > 0f }.average()
                .takeIf { !it.isNaN() }?.toFloat()?.coerceIn(7f, 48f) ?: 12f
            val firstFontName = positions.first().font?.name.orEmpty().lowercase()
            val isBold = positions.any { tp ->
                val n = tp.font?.name?.lowercase().orEmpty()
                n.contains("bold") || n.contains("black") || n.contains("heavy") || n.contains("demi")
            }
            val isItalic = positions.any { tp ->
                val n = tp.font?.name?.lowercase().orEmpty()
                n.contains("italic") || n.contains("oblique") || n.contains("slant")
            }
            val family = when {
                firstFontName.contains("times") || firstFontName.contains("serif") || firstFontName.contains("georgia") -> PdfEditFontFamily.SERIF
                firstFontName.contains("courier") || firstFontName.contains("mono") || firstFontName.contains("consolas") -> PdfEditFontFamily.MONO
                else -> PdfEditFontFamily.SANS
            }

            blocks.add(
                PdfEditableTextBlock(
                    pageIndex = pageIndex,
                    originalText = text,
                    leftNorm = (minX / dispW).coerceIn(0f, 1f),
                    topNorm = ((avgBaseline - maxH * 1.15f) / dispH).coerceIn(0f, 1f),
                    rightNorm = (maxX / dispW).coerceIn(0f, 1f),
                    bottomNorm = ((avgBaseline + maxH * 0.25f) / dispH).coerceIn(0f, 1f),
                    fontSizePt = avgFs,
                    fontFamily = family,
                    isBold = isBold,
                    isItalic = isItalic
                )
            )
        }
    }
}
