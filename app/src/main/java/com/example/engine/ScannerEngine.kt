package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import android.net.Uri
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ScannerFilter(val spanishLabel: String) {
    ORIGINAL("Original"),
    MAGIC_COLOR("Color mágico"),
    GRAYSCALE("Escala de grises"),
    BLACK_AND_WHITE("Blanco y negro")
}

/**
 * Cuatro esquinas normalizadas (0f..1f) para recorte manual con corrección de perspectiva.
 */
data class NormalizedQuad(
    val topLeft: Pair<Float, Float> = 0f to 0f,
    val topRight: Pair<Float, Float> = 1f to 0f,
    val bottomRight: Pair<Float, Float> = 1f to 1f,
    val bottomLeft: Pair<Float, Float> = 0f to 1f
) {
    fun isFullImage(): Boolean {
        val eps = 0.005f
        return topLeft.first <= eps && topLeft.second <= eps &&
            topRight.first >= 1f - eps && topRight.second <= eps &&
            bottomRight.first >= 1f - eps && bottomRight.second >= 1f - eps &&
            bottomLeft.first <= eps && bottomLeft.second >= 1f - eps
    }

    companion object {
        val FULL = NormalizedQuad()
    }
}

data class ScannedPage(
    val id: String = UUID.randomUUID().toString(),
    val rawFilePath: String,
    val quad: NormalizedQuad = NormalizedQuad.FULL,
    val rotationDegrees: Int = 0,
    val filter: ScannerFilter = ScannerFilter.ORIGINAL
)

/**
 * Motor de escaneo de documentos para NexoDesk:
 * - Importación desde cámara y galería con corrección EXIF automática
 * - Recorte manual de 4 esquinas con transformación de perspectiva real (Matrix.setPolyToPoly)
 * - Filtros de mejora documental (Original, Color mágico, Grises, Blanco y negro)
 * - Exportación a PDF multipágina página a página controlando la memoria
 */
object ScannerEngine {

    fun createCameraCaptureFile(context: Context): File {
        val scansDir = File(context.cacheDir, "scans").apply { mkdirs() }
        return File(scansDir, "cam_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
    }

    suspend fun importUriToScanFile(context: Context, uri: Uri): File? = withContext(Dispatchers.IO) {
        runCatching {
            val scansDir = File(context.cacheDir, "scans").apply { mkdirs() }
            val tempFile = File(scansDir, "imp_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null

            normalizeAndPersistScanFile(tempFile)
        }.getOrNull()
    }

    suspend fun normalizeCameraCapture(file: File): File? = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() == 0L) return@withContext null
        runCatching { normalizeAndPersistScanFile(file) }.getOrNull()
    }

    private fun normalizeAndPersistScanFile(file: File): File {
        val exifRotation = readExifRotationDegrees(file)
        val raw = decodeSampledBitmap(file, maxDimension = 2048) ?: return file
        val oriented = if (exifRotation != 0) {
            val rotated = rotateBitmap(raw, exifRotation)
            if (rotated !== raw) raw.recycle()
            rotated
        } else {
            raw
        }

        FileOutputStream(file).use { out ->
            oriented.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        oriented.recycle()
        return file
    }

    private fun readExifRotationDegrees(file: File): Int {
        return runCatching {
            val exif = ExifInterface(file.absolutePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        }.getOrDefault(0)
    }

    fun decodeRawPreview(filePath: String, maxDimension: Int = 1280): Bitmap? {
        val file = File(filePath)
        if (!file.exists()) return null
        return decodeSampledBitmap(file, maxDimension)
    }

    /**
     * Aplica recorte manual por perspectiva (4 esquinas), rotación y filtro de mejora documental.
     */
    fun renderProcessedPage(page: ScannedPage, maxDimension: Int = 1400): Bitmap? {
        val file = File(page.rawFilePath)
        if (!file.exists()) return null
        val source = decodeSampledBitmap(file, maxDimension) ?: return null

        val warped = if (page.quad.isFullImage()) {
            source
        } else {
            val w = perspectiveCrop(source, page.quad, maxDimension)
            if (w !== source) source.recycle()
            w
        }

        val rotated = if (page.rotationDegrees % 360 != 0) {
            val r = rotateBitmap(warped, page.rotationDegrees)
            if (r !== warped) warped.recycle()
            r
        } else {
            warped
        }

        return if (page.filter == ScannerFilter.ORIGINAL) {
            rotated
        } else {
            val filtered = applyFilter(rotated, page.filter)
            if (filtered !== rotated) rotated.recycle()
            filtered
        }
    }

    /**
     * Genera un archivo PDF multipágina con todas las páginas escaneadas ya recortadas y mejoradas.
     * Si makeSearchableWithOcr = true, incrusta una capa invisible de texto OCR en cada página.
     */
    suspend fun exportScannedPagesToPdf(
        context: Context,
        pages: List<ScannedPage>,
        outputFile: File,
        makeSearchableWithOcr: Boolean = false,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): File = withContext(Dispatchers.IO) {
        if (!makeSearchableWithOcr) {
            val pdfDoc = PdfDocument()
            try {
                pages.forEachIndexed { index, scannedPage ->
                    onProgress(index + 1, pages.size)
                    val bitmap = renderProcessedPage(scannedPage, maxDimension = 1800) ?: return@forEachIndexed
                    try {
                        val isLandscape = bitmap.width > bitmap.height
                        val pageWidth = if (isLandscape) 842 else 595
                        val pageHeight = if (isLandscape) 595 else 842
                        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
                        val pdfPage = pdfDoc.startPage(pageInfo)
                        val canvas = pdfPage.canvas
                        canvas.drawColor(AndroidColor.WHITE)

                        val margin = 16f
                        val availW = pageWidth - margin * 2f
                        val availH = pageHeight - margin * 2f
                        val scale = min(availW / bitmap.width.toFloat(), availH / bitmap.height.toFloat())
                        val drawW = bitmap.width * scale
                        val drawH = bitmap.height * scale
                        val left = (pageWidth - drawW) / 2f
                        val top = (pageHeight - drawH) / 2f

                        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                        canvas.drawBitmap(
                            bitmap,
                            null,
                            RectF(left, top, left + drawW, top + drawH),
                            paint
                        )
                        pdfDoc.finishPage(pdfPage)
                    } finally {
                        if (!bitmap.isRecycled) bitmap.recycle()
                    }
                }
                outputFile.parentFile?.mkdirs()
                FileOutputStream(outputFile).use { fos ->
                    pdfDoc.writeTo(fos)
                }
                outputFile
            } finally {
                pdfDoc.close()
            }
        } else {
            PdfToDocxConverter.ensureInitialized(context)
            val pdDoc = PDDocument(MemoryUsageSetting.setupTempFileOnly())
            try {
                pages.forEachIndexed { index, scannedPage ->
                    onProgress(index + 1, pages.size)
                    val bitmap = renderProcessedPage(scannedPage, maxDimension = 1800) ?: return@forEachIndexed
                    try {
                        val isLandscape = bitmap.width > bitmap.height
                        val pageRect = if (isLandscape) {
                            PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
                        } else {
                            PDRectangle.A4
                        }
                        val page = PDPage(pageRect)
                        pdDoc.addPage(page)

                        val margin = 16f
                        val availW = pageRect.width - margin * 2f
                        val availH = pageRect.height - margin * 2f
                        val scale = min(availW / bitmap.width.toFloat(), availH / bitmap.height.toFloat())
                        val drawW = bitmap.width * scale
                        val drawH = bitmap.height * scale
                        val drawX = (pageRect.width - drawW) / 2f
                        val drawY = (pageRect.height - drawH) / 2f

                        val pdImg = JPEGFactory.createFromImage(pdDoc, bitmap, 0.88f)
                        val ocr = OcrTextHelper.recognizeBitmapWithLines(bitmap)
                        PDPageContentStream(pdDoc, page).use { cs ->
                            cs.drawImage(pdImg, drawX, drawY, drawW, drawH)
                            if (ocr.lines.isNotEmpty()) {
                                PdfToolboxEngine.drawInvisibleOcrLayerOnImageRect(
                                    cs = cs,
                                    lines = ocr.lines,
                                    imgX = drawX,
                                    imgY = drawY,
                                    imgW = drawW,
                                    imgH = drawH
                                )
                            }
                        }
                    } finally {
                        if (!bitmap.isRecycled) bitmap.recycle()
                    }
                }
                outputFile.parentFile?.mkdirs()
                pdDoc.save(outputFile)
                outputFile
            } finally {
                pdDoc.close()
            }
        }
    }

    /**
     * Extrae texto OCR rápido de una o varias páginas escaneadas para copiar al portapapeles.
     */
    suspend fun extractOcrText(pages: List<ScannedPage>): String = withContext(Dispatchers.IO) {
        val sb = StringBuilder()
        pages.forEachIndexed { idx, scannedPage ->
            val bmp = renderProcessedPage(scannedPage, maxDimension = 1600) ?: return@forEachIndexed
            try {
                val out = OcrTextHelper.recognizeBitmapWithLines(bmp)
                if (out.fullText.isNotBlank()) {
                    if (sb.isNotEmpty()) sb.append("\n\n")
                    if (pages.size > 1) sb.append("--- Página ${idx + 1} ---\n")
                    sb.append(out.fullText)
                }
            } finally {
                if (!bmp.isRecycled) bmp.recycle()
            }
        }
        sb.toString().trim()
    }

    private fun decodeSampledBitmap(file: File, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > maxDimension * 1.4f) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
        val longest = max(decoded.width, decoded.height)
        if (longest > maxDimension) {
            val ratio = maxDimension.toFloat() / longest.toFloat()
            val scaled = Bitmap.createScaledBitmap(
                decoded,
                max(1, (decoded.width * ratio).roundToInt()),
                max(1, (decoded.height * ratio).roundToInt()),
                true
            )
            if (scaled !== decoded) decoded.recycle()
            return scaled
        }
        return decoded
    }

    private fun perspectiveCrop(source: Bitmap, quad: NormalizedQuad, maxDimension: Int): Bitmap {
        val w = source.width.toFloat()
        val h = source.height.toFloat()

        val tlX = quad.topLeft.first.coerceIn(0f, 1f) * w
        val tlY = quad.topLeft.second.coerceIn(0f, 1f) * h
        val trX = quad.topRight.first.coerceIn(0f, 1f) * w
        val trY = quad.topRight.second.coerceIn(0f, 1f) * h
        val brX = quad.bottomRight.first.coerceIn(0f, 1f) * w
        val brY = quad.bottomRight.second.coerceIn(0f, 1f) * h
        val blX = quad.bottomLeft.first.coerceIn(0f, 1f) * w
        val blY = quad.bottomLeft.second.coerceIn(0f, 1f) * h

        val topWidth = hypot((trX - tlX).toDouble(), (trY - tlY).toDouble()).toFloat()
        val bottomWidth = hypot((brX - blX).toDouble(), (brY - blY).toDouble()).toFloat()
        val leftHeight = hypot((blX - tlX).toDouble(), (blY - tlY).toDouble()).toFloat()
        val rightHeight = hypot((brX - trX).toDouble(), (brY - trY).toDouble()).toFloat()

        var dstW = max(topWidth, bottomWidth).coerceAtLeast(120f)
        var dstH = max(leftHeight, rightHeight).coerceAtLeast(120f)

        val longest = max(dstW, dstH)
        if (longest > maxDimension) {
            val ratio = maxDimension.toFloat() / longest
            dstW *= ratio
            dstH *= ratio
        }

        val outW = dstW.roundToInt().coerceAtLeast(64)
        val outH = dstH.roundToInt().coerceAtLeast(64)

        val srcPoly = floatArrayOf(
            tlX, tlY,
            trX, trY,
            brX, brY,
            blX, blY
        )
        val dstPoly = floatArrayOf(
            0f, 0f,
            outW.toFloat(), 0f,
            outW.toFloat(), outH.toFloat(),
            0f, outH.toFloat()
        )

        val matrix = Matrix()
        if (!matrix.setPolyToPoly(srcPoly, 0, dstPoly, 0, 4)) {
            return source
        }

        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(AndroidColor.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return output
    }

    private fun rotateBitmap(source: Bitmap, degrees: Int): Bitmap {
        val norm = ((degrees % 360) + 360) % 360
        if (norm == 0) return source
        val matrix = Matrix().apply { postRotate(norm.toFloat()) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun applyFilter(source: Bitmap, filter: ScannerFilter): Bitmap {
        val colorMatrix = when (filter) {
            ScannerFilter.ORIGINAL -> return source
            ScannerFilter.MAGIC_COLOR -> {
                // Aumentar contraste, claridad del fondo blanco y nitidez cromática de tintas
                val contrast = 1.32f
                val brightness = 16f
                val translate = (-0.5f * contrast + 0.5f) * 255f + brightness
                val contrastCm = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                val satCm = ColorMatrix().apply { setSaturation(1.18f) }
                contrastCm.postConcat(satCm)
                contrastCm
            }
            ScannerFilter.GRAYSCALE -> {
                val gray = ColorMatrix().apply { setSaturation(0f) }
                val contrast = 1.28f
                val translate = (-0.5f * contrast + 0.5f) * 255f + 18f
                val lift = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                gray.postConcat(lift)
                gray
            }
            ScannerFilter.BLACK_AND_WHITE -> {
                // Alto contraste documental tipo fotocopia limpia en blanco y negro
                val gray = ColorMatrix().apply { setSaturation(0f) }
                val contrast = 2.65f
                val translate = (-0.5f * contrast + 0.5f) * 255f + 42f
                val threshold = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                gray.postConcat(threshold)
                gray
            }
        }

        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(colorMatrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }
}
