package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.util.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

data class PdfFileSummary(
    val pageCount: Int,
    val isEncrypted: Boolean,
    val fileSizeBytes: Long,
    val title: String,
    val author: String
)

data class PdfPageSpec(
    val sourceFile: File,
    val sourcePageIndex: Int,
    val extraRotationDegrees: Int = 0
)

data class PdfInkAnnotation(
    val pageIndex: Int,
    val points: List<Pair<Float, Float>>,
    val colorArgb: Int,
    val strokeWidthFraction: Float = 0.0045f,
    val isHighlighter: Boolean = false
)

data class PdfTextStampAnnotation(
    val pageIndex: Int,
    val xFraction: Float,
    val yFraction: Float,
    val text: String,
    val colorArgb: Int,
    val fontSizePt: Float = 13f,
    val isBoxedStamp: Boolean = false
)

data class PdfWatermarkOptions(
    val text: String = "",
    val opacity: Float = 0.22f,
    val colorArgb: Int = Color.rgb(210, 45, 45),
    val diagonal: Boolean = true,
    val addPageNumbers: Boolean = false
)

enum class PdfCompressionLevel(
    val spanishLabel: String,
    val description: String,
    val maxImageDimension: Int,
    val jpegQuality: Float
) {
    HIGH_QUALITY("Alta calidad", "Mantiene gran nitidez y reduce imágenes pesadas (1600 px)", 1600, 0.82f),
    BALANCED("Equilibrada", "Ideal para enviar por correo o mensajería (1200 px)", 1200, 0.68f),
    COMPACT("Máxima compresión", "Tamaño mínimo para archivos pesados (900 px)", 900, 0.50f)
}

sealed interface PdfSplitMode {
    data class ExtractRangesSingle(val rangesExpression: String) : PdfSplitMode
    data class ExtractRangesSeparate(val rangesExpression: String) : PdfSplitMode
    data class EveryNPages(val pagesPerFile: Int) : PdfSplitMode
    data class SelectedPagesSingle(val pages1Based: List<Int>) : PdfSplitMode
}

data class SplitPdfChunk(
    val suffixLabel: String,
    val pageIndices0Based: List<Int>
)

data class SplitPdfResultItem(
    val file: File,
    val title: String,
    val pageCount: Int,
    val rangeLabel: String
)

data class PdfCompressionStats(
    val originalBytes: Long,
    val compressedBytes: Long,
    val imagesOptimized: Int,
    val pageCount: Int
)

/**
 * Motor profesional de herramientas PDF estilo Adobe basado en Apache PDFBox-Android:
 * unión vectorial, división/extracción por rangos o bloques, organización/rotación/reordenado,
 * anotaciones vectoriales (tinta, resaltador, textos, sellos), marcas de agua, numeración,
 * compresión de imágenes y protección/desbloqueo con contraseña.
 */
object PdfToolboxEngine {

    /**
     * Convierte expresiones tipo "1-3, 5, 8-10" (1-based) en índices 0-based ordenados sin duplicados.
     */
    fun parsePageRanges(expression: String, totalPages: Int): Result<List<Int>> {
        if (totalPages <= 0) {
            return Result.failure(IllegalArgumentException("El documento no tiene páginas."))
        }
        val clean = expression.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Indica al menos una página o rango (ej.: 1-3, 5)."))
        }
        val selected = LinkedHashSet<Int>()
        val tokens = clean.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) {
            return Result.failure(IllegalArgumentException("Formato de páginas no válido."))
        }

        for (token in tokens) {
            if (token.contains('-')) {
                val parts = token.split('-').map { it.trim() }
                if (parts.size != 2) {
                    return Result.failure(IllegalArgumentException("Rango inválido: «$token». Usa formato inicio-fin (ej. 2-5)."))
                }
                val start = parts[0].toIntOrNull()
                val end = parts[1].toIntOrNull()
                if (start == null || end == null) {
                    return Result.failure(IllegalArgumentException("Rango numérico inválido: «$token»."))
                }
                if (start < 1 || end < 1 || start > totalPages || end > totalPages) {
                    return Result.failure(
                        IllegalArgumentException("El rango «$token» está fuera de las $totalPages páginas del PDF.")
                    )
                }
                val step = if (start <= end) 1 else -1
                var p = start
                while (true) {
                    selected.add(p - 1)
                    if (p == end) break
                    p += step
                }
            } else {
                val page = token.toIntOrNull()
                    ?: return Result.failure(IllegalArgumentException("Número de página inválido: «$token»."))
                if (page < 1 || page > totalPages) {
                    return Result.failure(
                        IllegalArgumentException("La página $page está fuera de rango (1..$totalPages).")
                    )
                }
                selected.add(page - 1)
            }
        }
        return Result.success(selected.toList())
    }

    /**
     * Genera los bloques de páginas 0-based según el modo de división elegido.
     */
    fun buildSplitChunks(mode: PdfSplitMode, totalPages: Int): Result<List<SplitPdfChunk>> {
        if (totalPages <= 0) {
            return Result.failure(IllegalArgumentException("El PDF no tiene páginas visibles."))
        }
        return when (mode) {
            is PdfSplitMode.ExtractRangesSingle -> {
                parsePageRanges(mode.rangesExpression, totalPages).map { indices ->
                    listOf(
                        SplitPdfChunk(
                            suffixLabel = "extracto_${formatPageSummary(indices)}",
                            pageIndices0Based = indices
                        )
                    )
                }
            }

            is PdfSplitMode.ExtractRangesSeparate -> {
                val tokens = mode.rangesExpression.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
                if (tokens.isEmpty()) {
                    return Result.failure(IllegalArgumentException("Indica rangos o páginas para dividir."))
                }
                val chunks = mutableListOf<SplitPdfChunk>()
                tokens.forEachIndexed { idx, tok ->
                    val parsed = parsePageRanges(tok, totalPages).getOrElse { return Result.failure(it) }
                    chunks.add(
                        SplitPdfChunk(
                            suffixLabel = "parte_${idx + 1}_pag_${tok.replace("-", "a")}",
                            pageIndices0Based = parsed
                        )
                    )
                }
                Result.success(chunks)
            }

            is PdfSplitMode.EveryNPages -> {
                val n = mode.pagesPerFile
                if (n < 1) {
                    return Result.failure(IllegalArgumentException("El número de páginas por archivo debe ser al menos 1."))
                }
                val chunks = mutableListOf<SplitPdfChunk>()
                var start = 0
                var part = 1
                while (start < totalPages) {
                    val endExclusive = (start + n).coerceAtMost(totalPages)
                    val indices = (start until endExclusive).toList()
                    val label = if (indices.size == 1) {
                        "pag_${start + 1}"
                    } else {
                        "parte_${part}_pags_${start + 1}-${endExclusive}"
                    }
                    chunks.add(SplitPdfChunk(suffixLabel = label, pageIndices0Based = indices))
                    start = endExclusive
                    part++
                }
                Result.success(chunks)
            }

            is PdfSplitMode.SelectedPagesSingle -> {
                val valid = mode.pages1Based.filter { it in 1..totalPages }.distinct().map { it - 1 }
                if (valid.isEmpty()) {
                    return Result.failure(IllegalArgumentException("Selecciona al menos una página válida."))
                }
                Result.success(
                    listOf(
                        SplitPdfChunk(
                            suffixLabel = "seleccion_${formatPageSummary(valid)}",
                            pageIndices0Based = valid
                        )
                    )
                )
            }
        }
    }

    /**
     * Mapea coordenadas normalizadas de pantalla (0..1, origen arriba-izquierda tras rotación visual)
     * al espacio de usuario PDF sin rotar (origen abajo-izquierda dentro de cropBox).
     */
    fun normalizedScreenToPdfPoint(
        fx: Float,
        fy: Float,
        cropBox: PDRectangle,
        pageRotationDegrees: Int
    ): Pair<Float, Float> {
        val x = fx.coerceIn(0f, 1f)
        val y = fy.coerceIn(0f, 1f)
        val rot = ((pageRotationDegrees % 360) + 360) % 360
        return when (rot) {
            90 -> (cropBox.lowerLeftX + y * cropBox.width) to (cropBox.lowerLeftY + x * cropBox.height)
            180 -> (cropBox.lowerLeftX + (1f - x) * cropBox.width) to (cropBox.lowerLeftY + y * cropBox.height)
            270 -> (cropBox.lowerLeftX + (1f - y) * cropBox.width) to (cropBox.lowerLeftY + (1f - x) * cropBox.height)
            else -> (cropBox.lowerLeftX + x * cropBox.width) to (cropBox.lowerLeftY + (1f - y) * cropBox.height)
        }
    }

    /**
     * Normaliza texto a caracteres seguros para WinAnsiEncoding (fuentes Type1 estándar de PDFBox).
     */
    fun toWinAnsiSafeText(raw: String): String {
        val normalized = raw
            .replace('\u2022', '-')
            .replace('\u2014', '-')
            .replace('\u2013', '-')
            .replace('\u201C', '"')
            .replace('\u201D', '"')
            .replace('\u2018', '\'')
            .replace('\u2019', '\'')
            .replace("\u2026", "...")
            .replace('\u00A0', ' ')
        val sb = StringBuilder(normalized.length)
        for (ch in normalized) {
            when {
                ch == '\n' || ch == '\r' || ch == '\t' -> sb.append(' ')
                ch.code in 0x20..0xFF -> sb.append(ch)
                ch == '€' -> sb.append("EUR")
                else -> sb.append('?')
            }
        }
        return sb.toString()
    }

    private fun formatPageSummary(indices0Based: List<Int>): String {
        if (indices0Based.isEmpty()) return "0"
        if (indices0Based.size == 1) return "p${indices0Based.first() + 1}"
        return "p${indices0Based.first() + 1}-p${indices0Based.last() + 1}"
    }

    suspend fun probePdfSummary(context: Context, pdfFile: File): Result<PdfFileSummary> =
        withContext(Dispatchers.IO) {
            PdfToDocxConverter.ensureInitialized(context)
            if (!pdfFile.exists() || pdfFile.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("El archivo PDF no existe o está vacío."))
            }
            var doc: PDDocument? = null
            try {
                doc = PDDocument.load(pdfFile, MemoryUsageSetting.setupTempFileOnly())
                val info = doc.documentInformation
                Result.success(
                    PdfFileSummary(
                        pageCount = doc.numberOfPages,
                        isEncrypted = doc.isEncrypted,
                        fileSizeBytes = pdfFile.length(),
                        title = info?.title?.takeIf { it.isNotBlank() } ?: pdfFile.nameWithoutExtension,
                        author = info?.author.orEmpty()
                    )
                )
            } catch (_: InvalidPasswordException) {
                Result.success(
                    PdfFileSummary(
                        pageCount = 0,
                        isEncrypted = true,
                        fileSizeBytes = pdfFile.length(),
                        title = pdfFile.nameWithoutExtension,
                        author = ""
                    )
                )
            } catch (t: Throwable) {
                Result.failure(IllegalStateException("No se pudo leer el PDF: ${t.localizedMessage ?: "formato inválido"}"))
            } finally {
                runCatching { doc?.close() }
            }
        }

    /**
     * Une múltiples PDFs en orden conservando su contenido vectorial original.
     */
    suspend fun mergePdfs(
        context: Context,
        sourceFiles: List<File>,
        outputFile: File,
        onProgress: (currentFile: Int, totalFiles: Int) -> Unit = { _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        PdfToDocxConverter.ensureInitialized(context)
        if (sourceFiles.size < 2) {
            return@withContext Result.failure(IllegalArgumentException("Selecciona al menos 2 archivos PDF para unir."))
        }

        val openedSources = mutableListOf<PDDocument>()
        var outDoc: PDDocument? = null
        val tempOut = File(outputFile.parentFile ?: context.cacheDir, "${outputFile.name}.merge.tmp")

        try {
            outDoc = PDDocument(MemoryUsageSetting.setupTempFileOnly())
            var totalPages = 0

            sourceFiles.forEachIndexed { idx, srcFile ->
                onProgress(idx + 1, sourceFiles.size)
                if (!srcFile.exists() || srcFile.length() == 0L) {
                    throw IllegalStateException("Uno de los archivos PDF no existe o está vacío (${srcFile.name}).")
                }
                val srcDoc = try {
                    PDDocument.load(srcFile, MemoryUsageSetting.setupTempFileOnly())
                } catch (_: InvalidPasswordException) {
                    throw SecurityException("«${srcFile.name}» está protegido con contraseña. Desbloquéalo antes de unirlo.")
                }
                if (srcDoc.isEncrypted) {
                    srcDoc.close()
                    throw SecurityException("«${srcFile.name}» está cifrado. Desbloquéalo antes de unirlo.")
                }
                openedSources.add(srcDoc)

                for (p in 0 until srcDoc.numberOfPages) {
                    outDoc.importPage(srcDoc.getPage(p))
                    totalPages++
                }
            }

            if (totalPages == 0) {
                throw IllegalStateException("Los archivos seleccionados no contienen páginas.")
            }

            outputFile.parentFile?.mkdirs()
            outDoc.save(tempOut)
            if (outputFile.exists()) outputFile.delete()
            if (!tempOut.renameTo(outputFile)) {
                tempOut.copyTo(outputFile, overwrite = true)
                tempOut.delete()
            }
            Result.success(totalPages)
        } catch (t: Throwable) {
            runCatching { tempOut.delete() }
            Result.failure(t)
        } finally {
            runCatching { outDoc?.close() }
            openedSources.forEach { runCatching { it.close() } }
        }
    }

    /**
     * Divide un PDF o extrae rangos/páginas en uno o varios PDFs vectoriales sin pérdida.
     */
    suspend fun splitPdf(
        context: Context,
        sourceFile: File,
        mode: PdfSplitMode,
        outputDir: File,
        baseTitle: String,
        onProgress: (currentPart: Int, totalParts: Int) -> Unit = { _, _ -> }
    ): Result<List<SplitPdfResultItem>> = withContext(Dispatchers.IO) {
        PdfToDocxConverter.ensureInitialized(context)
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("El archivo PDF origen no existe."))
        }

        var srcDoc: PDDocument? = null
        try {
            srcDoc = try {
                PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly())
            } catch (_: InvalidPasswordException) {
                return@withContext Result.failure(SecurityException("El PDF está protegido con contraseña. Desbloquéalo primero."))
            }
            if (srcDoc.isEncrypted) {
                return@withContext Result.failure(SecurityException("El PDF está cifrado. Desbloquéalo primero."))
            }

            val totalPages = srcDoc.numberOfPages
            val chunks = buildSplitChunks(mode, totalPages).getOrElse { return@withContext Result.failure(it) }
            outputDir.mkdirs()

            val safeBase = baseTitle.replace(Regex("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ_-]"), "_")
                .take(32).ifBlank { "PDF" }
            val results = mutableListOf<SplitPdfResultItem>()

            chunks.forEachIndexed { idx, chunk ->
                onProgress(idx + 1, chunks.size)
                var outDoc: PDDocument? = null
                try {
                    outDoc = PDDocument(MemoryUsageSetting.setupTempFileOnly())
                    chunk.pageIndices0Based.forEach { pageIdx ->
                        outDoc.importPage(srcDoc.getPage(pageIdx))
                    }
                    val fileName = "${safeBase}_${chunk.suffixLabel}_${System.currentTimeMillis()}_${idx + 1}.pdf"
                    val outFile = File(outputDir, fileName)
                    outDoc.save(outFile)

                    val humanRange = if (chunk.pageIndices0Based.size == 1) {
                        "Pág. ${chunk.pageIndices0Based.first() + 1}"
                    } else {
                        "Págs. ${chunk.pageIndices0Based.first() + 1}–${chunk.pageIndices0Based.last() + 1}"
                    }
                    val partTitle = if (chunks.size == 1) {
                        "$baseTitle (${humanRange})"
                    } else {
                        "$baseTitle - Parte ${idx + 1} ($humanRange)"
                    }
                    results.add(
                        SplitPdfResultItem(
                            file = outFile,
                            title = partTitle,
                            pageCount = chunk.pageIndices0Based.size,
                            rangeLabel = humanRange
                        )
                    )
                } finally {
                    runCatching { outDoc?.close() }
                }
            }

            Result.success(results)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            runCatching { srcDoc?.close() }
        }
    }

    /**
     * Reorganiza, rota, duplica, elimina o inserta páginas de múltiples fuentes en un nuevo PDF.
     */
    suspend fun organizePdfPages(
        context: Context,
        pageSpecs: List<PdfPageSpec>,
        outputFile: File
    ): Result<Int> = withContext(Dispatchers.IO) {
        PdfToDocxConverter.ensureInitialized(context)
        if (pageSpecs.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("El documento debe conservar al menos 1 página."))
        }

        val docCache = LinkedHashMap<String, PDDocument>()
        var outDoc: PDDocument? = null
        val tempOut = File(outputFile.parentFile ?: context.cacheDir, "${outputFile.name}.org.tmp")

        try {
            outDoc = PDDocument(MemoryUsageSetting.setupTempFileOnly())

            pageSpecs.forEach { spec ->
                val key = spec.sourceFile.absolutePath
                val srcDoc = docCache.getOrPut(key) {
                    if (!spec.sourceFile.exists()) {
                        throw IllegalStateException("No se encontró ${spec.sourceFile.name}.")
                    }
                    val loaded = try {
                        PDDocument.load(spec.sourceFile, MemoryUsageSetting.setupTempFileOnly())
                    } catch (_: InvalidPasswordException) {
                        throw SecurityException("«${spec.sourceFile.name}» está protegido con contraseña.")
                    }
                    if (loaded.isEncrypted) {
                        loaded.close()
                        throw SecurityException("«${spec.sourceFile.name}» está cifrado.")
                    }
                    loaded
                }
                if (spec.sourcePageIndex !in 0 until srcDoc.numberOfPages) {
                    throw IllegalArgumentException("Índice de página fuera de rango: ${spec.sourcePageIndex + 1}")
                }
                val imported = outDoc.importPage(srcDoc.getPage(spec.sourcePageIndex))
                val newRotation = (((imported.rotation + spec.extraRotationDegrees) % 360) + 360) % 360
                imported.rotation = newRotation
            }

            outputFile.parentFile?.mkdirs()
            outDoc.save(tempOut)
            if (outputFile.exists()) outputFile.delete()
            if (!tempOut.renameTo(outputFile)) {
                tempOut.copyTo(outputFile, overwrite = true)
                tempOut.delete()
            }
            Result.success(pageSpecs.size)
        } catch (t: Throwable) {
            runCatching { tempOut.delete() }
            Result.failure(t)
        } finally {
            runCatching { outDoc?.close() }
            docCache.values.forEach { runCatching { it.close() } }
        }
    }

    /**
     * Aplica anotaciones vectoriales (trazos de firma/tinta, resaltadores, textos/sellos,
     * marca de agua y numeración de páginas) directamente sobre el PDF sin rasterizarlo.
     */
    suspend fun applyAnnotationsAndMarks(
        context: Context,
        sourceFile: File,
        inkStrokes: List<PdfInkAnnotation>,
        textStamps: List<PdfTextStampAnnotation>,
        watermark: PdfWatermarkOptions?,
        outputFile: File
    ): Result<Int> = withContext(Dispatchers.IO) {
        PdfToDocxConverter.ensureInitialized(context)
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("El PDF no existe o está vacío."))
        }

        var doc: PDDocument? = null
        val tempOut = File(outputFile.parentFile ?: context.cacheDir, "${outputFile.name}.ann.tmp")

        try {
            doc = try {
                PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly())
            } catch (_: InvalidPasswordException) {
                return@withContext Result.failure(SecurityException("El PDF está protegido con contraseña. Desbloquéalo para anotarlo."))
            }
            if (doc.isEncrypted) {
                return@withContext Result.failure(SecurityException("El PDF está cifrado. Desbloquéalo primero."))
            }

            val totalPages = doc.numberOfPages
            val fontRegular = PDType1Font.HELVETICA
            val fontBold = PDType1Font.HELVETICA_BOLD

            for (pageIdx in 0 until totalPages) {
                val page = doc.getPage(pageIdx)
                val pageInk = inkStrokes.filter { it.pageIndex == pageIdx && it.points.size >= 2 }
                val pageStamps = textStamps.filter { it.pageIndex == pageIdx && it.text.isNotBlank() }
                val hasWatermark = watermark != null && (watermark.text.isNotBlank() || watermark.addPageNumbers)

                if (pageInk.isEmpty() && pageStamps.isEmpty() && !hasWatermark) continue

                val cropBox = page.cropBox ?: page.mediaBox
                val rot = ((page.rotation % 360) + 360) % 360
                val visualW = if (rot == 90 || rot == 270) cropBox.height else cropBox.width
                val visualH = if (rot == 90 || rot == 270) cropBox.width else cropBox.height

                PDPageContentStream(
                    doc,
                    page,
                    PDPageContentStream.AppendMode.APPEND,
                    true,
                    true
                ).use { cs ->
                    // 1. Trazos de tinta y resaltador
                    pageInk.forEach { stroke ->
                        cs.saveGraphicsState()
                        if (stroke.isHighlighter) {
                            val gs = PDExtendedGraphicsState().apply {
                                strokingAlphaConstant = 0.35f
                            }
                            cs.setGraphicsStateParameters(gs)
                        }
                        cs.setStrokingColor(
                            Color.red(stroke.colorArgb) / 255f,
                            Color.green(stroke.colorArgb) / 255f,
                            Color.blue(stroke.colorArgb) / 255f
                        )
                        val lineW = (stroke.strokeWidthFraction * visualW).coerceIn(1.2f, 28f)
                        cs.setLineWidth(lineW)
                        cs.setLineCapStyle(1)
                        cs.setLineJoinStyle(1)

                        stroke.points.forEachIndexed { ptIdx, (fx, fy) ->
                            val (px, py) = normalizedScreenToPdfPoint(fx, fy, cropBox, rot)
                            if (ptIdx == 0) cs.moveTo(px, py) else cs.lineTo(px, py)
                        }
                        cs.stroke()
                        cs.restoreGraphicsState()
                    }

                    // 2. Textos libres y sellos
                    pageStamps.forEach { stamp ->
                        val safeText = toWinAnsiSafeText(stamp.text.trim())
                        if (safeText.isNotEmpty()) {
                            val (px, py) = normalizedScreenToPdfPoint(stamp.xFraction, stamp.yFraction, cropBox, rot)
                            val fontSize = stamp.fontSizePt.coerceIn(8f, 36f)
                            val textW = runCatching {
                                fontBold.getStringWidth(safeText) / 1000f * fontSize
                            }.getOrDefault(safeText.length * fontSize * 0.55f)

                            if (stamp.isBoxedStamp) {
                                val rad = Math.toRadians(rot.toDouble())
                                val padX = 8f
                                val padY = 5f
                                val boxW = textW + padX * 2
                                val boxH = fontSize + padY * 2
                                cs.saveGraphicsState()
                                val gs = PDExtendedGraphicsState().apply {
                                    nonStrokingAlphaConstant = 0.14f
                                }
                                cs.setGraphicsStateParameters(gs)
                                cs.setNonStrokingColor(
                                    Color.red(stamp.colorArgb) / 255f,
                                    Color.green(stamp.colorArgb) / 255f,
                                    Color.blue(stamp.colorArgb) / 255f
                                )
                                cs.setStrokingColor(
                                    Color.red(stamp.colorArgb) / 255f,
                                    Color.green(stamp.colorArgb) / 255f,
                                    Color.blue(stamp.colorArgb) / 255f
                                )
                                cs.setLineWidth(1.6f)
                                val rectMatrix = Matrix.getRotateInstance(rad, px, py)
                                cs.transform(rectMatrix)
                                cs.addRect(0f, -padY, boxW, boxH)
                                cs.fillAndStroke()
                                cs.restoreGraphicsState()

                                val textOriginX = px + padX * cos(rad).toFloat() - 1f * sin(rad).toFloat()
                                val textOriginY = py + padX * sin(rad).toFloat() + 1f * cos(rad).toFloat()
                                cs.saveGraphicsState()
                                cs.setNonStrokingColor(
                                    Color.red(stamp.colorArgb) / 255f,
                                    Color.green(stamp.colorArgb) / 255f,
                                    Color.blue(stamp.colorArgb) / 255f
                                )
                                cs.beginText()
                                cs.setFont(fontBold, fontSize)
                                cs.setTextMatrix(Matrix.getRotateInstance(rad, textOriginX, textOriginY))
                                cs.showText(safeText)
                                cs.endText()
                                cs.restoreGraphicsState()
                            } else {
                                cs.saveGraphicsState()
                                cs.setNonStrokingColor(
                                    Color.red(stamp.colorArgb) / 255f,
                                    Color.green(stamp.colorArgb) / 255f,
                                    Color.blue(stamp.colorArgb) / 255f
                                )
                                cs.beginText()
                                cs.setFont(fontBold, fontSize)
                                cs.setTextMatrix(Matrix.getRotateInstance(Math.toRadians(rot.toDouble()), px, py))
                                cs.showText(safeText)
                                cs.endText()
                                cs.restoreGraphicsState()
                            }
                        }
                    }

                    // 3. Marca de agua diagonal y numeración de páginas
                    if (watermark != null) {
                        if (watermark.text.isNotBlank()) {
                            val wmText = toWinAnsiSafeText(watermark.text.trim())
                            val wmFontSize = (minOf(visualW, visualH) * 0.085f).coerceIn(24f, 64f)
                            val wmWidth = runCatching {
                                fontBold.getStringWidth(wmText) / 1000f * wmFontSize
                            }.getOrDefault(wmText.length * wmFontSize * 0.5f)

                            val (cx, cy) = normalizedScreenToPdfPoint(0.5f, 0.5f, cropBox, rot)
                            val angleDeg = rot + if (watermark.diagonal) 35.0 else 0.0
                            val rad = Math.toRadians(angleDeg)
                            val dx = (wmWidth / 2f) * kotlin.math.cos(rad).toFloat()
                            val dy = (wmWidth / 2f) * kotlin.math.sin(rad).toFloat()

                            cs.saveGraphicsState()
                            val gs = PDExtendedGraphicsState().apply {
                                nonStrokingAlphaConstant = watermark.opacity.coerceIn(0.08f, 0.65f)
                            }
                            cs.setGraphicsStateParameters(gs)
                            cs.setNonStrokingColor(
                                Color.red(watermark.colorArgb) / 255f,
                                Color.green(watermark.colorArgb) / 255f,
                                Color.blue(watermark.colorArgb) / 255f
                            )
                            cs.beginText()
                            cs.setFont(fontBold, wmFontSize)
                            cs.setTextMatrix(Matrix.getRotateInstance(rad, cx - dx, cy - dy))
                            cs.showText(wmText)
                            cs.endText()
                            cs.restoreGraphicsState()
                        }

                        if (watermark.addPageNumbers) {
                            val label = toWinAnsiSafeText("Página ${pageIdx + 1} de $totalPages")
                            val numSize = 9.5f
                            val labelW = runCatching {
                                fontRegular.getStringWidth(label) / 1000f * numSize
                            }.getOrDefault(label.length * 5f)
                            val (nx, ny) = normalizedScreenToPdfPoint(0.5f, 0.965f, cropBox, rot)
                            val rad = Math.toRadians(rot.toDouble())
                            val dx = (labelW / 2f) * kotlin.math.cos(rad).toFloat()
                            val dy = (labelW / 2f) * kotlin.math.sin(rad).toFloat()

                            cs.saveGraphicsState()
                            cs.setNonStrokingColor(71 / 255f, 85 / 255f, 105 / 255f)
                            cs.beginText()
                            cs.setFont(fontRegular, numSize)
                            cs.setTextMatrix(Matrix.getRotateInstance(rad, nx - dx, ny - dy))
                            cs.showText(label)
                            cs.endText()
                            cs.restoreGraphicsState()
                        }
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
            Result.success(totalPages)
        } catch (t: Throwable) {
            runCatching { tempOut.delete() }
            Result.failure(t)
        } finally {
            runCatching { doc?.close() }
        }
    }

    /**
     * Comprime imágenes embebidas pesadas dentro de un PDF conservando todo el texto vectorial.
     */
    suspend fun compressPdf(
        context: Context,
        sourceFile: File,
        level: PdfCompressionLevel,
        outputFile: File
    ): Result<PdfCompressionStats> = withContext(Dispatchers.IO) {
        PdfToDocxConverter.ensureInitialized(context)
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("El PDF no existe o está vacío."))
        }

        val originalSize = sourceFile.length()
        var doc: PDDocument? = null
        val tempOut = File(outputFile.parentFile ?: context.cacheDir, "${outputFile.name}.cmp.tmp")

        try {
            doc = try {
                PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly())
            } catch (_: InvalidPasswordException) {
                return@withContext Result.failure(SecurityException("El PDF está protegido con contraseña. Desbloquéalo antes de comprimirlo."))
            }
            if (doc.isEncrypted) {
                return@withContext Result.failure(SecurityException("El PDF está cifrado. Desbloquéalo antes de comprimirlo."))
            }

            var imagesOptimized = 0
            for (i in 0 until doc.numberOfPages) {
                val page = doc.getPage(i)
                val resources = page.resources ?: continue
                val xObjectNames = resources.xObjectNames?.toList().orEmpty()
                for (name in xObjectNames) {
                    val xObj = runCatching { resources.getXObject(name) }.getOrNull()
                    if (xObj is PDImageXObject) {
                        val bmp = runCatching { xObj.image }.getOrNull() ?: continue
                        val maxSide = max(bmp.width, bmp.height)
                        val scaled = if (maxSide > level.maxImageDimension) {
                            val ratio = level.maxImageDimension.toFloat() / maxSide.toFloat()
                            val tw = (bmp.width * ratio).roundToInt().coerceAtLeast(1)
                            val th = (bmp.height * ratio).roundToInt().coerceAtLeast(1)
                            Bitmap.createScaledBitmap(bmp, tw, th, true).also {
                                if (it !== bmp) bmp.recycle()
                            }
                        } else {
                            bmp
                        }
                        if (!scaled.hasAlpha()) {
                            val origBytes = xObj.cosObject.length
                            val recompressed = runCatching {
                                JPEGFactory.createFromImage(doc, scaled, level.jpegQuality)
                            }.getOrNull()
                            if (recompressed != null && (origBytes <= 0L || recompressed.cosObject.length < origBytes)) {
                                resources.put(name, recompressed)
                                imagesOptimized++
                            }
                        }
                        if (!scaled.isRecycled) scaled.recycle()
                    }
                }
            }

            outputFile.parentFile?.mkdirs()
            doc.save(tempOut)
            val finalBytes = if (tempOut.length() > originalSize && imagesOptimized == 0) {
                sourceFile.copyTo(outputFile, overwrite = true)
                tempOut.delete()
                originalSize
            } else {
                if (outputFile.exists()) outputFile.delete()
                if (!tempOut.renameTo(outputFile)) {
                    tempOut.copyTo(outputFile, overwrite = true)
                    tempOut.delete()
                }
                outputFile.length()
            }

            Result.success(
                PdfCompressionStats(
                    originalBytes = originalSize,
                    compressedBytes = finalBytes,
                    imagesOptimized = imagesOptimized,
                    pageCount = doc.numberOfPages
                )
            )
        } catch (t: Throwable) {
            runCatching { tempOut.delete() }
            Result.failure(t)
        } finally {
            runCatching { doc?.close() }
        }
    }

    /**
     * Protege un PDF con contraseña AES-128.
     */
    suspend fun protectPdf(
        context: Context,
        sourceFile: File,
        userPassword: String,
        allowPrinting: Boolean,
        allowCopying: Boolean,
        outputFile: File
    ): Result<Int> = withContext(Dispatchers.IO) {
        PdfToDocxConverter.ensureInitialized(context)
        val cleanPwd = userPassword.trim()
        if (cleanPwd.length < 3) {
            return@withContext Result.failure(IllegalArgumentException("La contraseña debe tener al menos 3 caracteres."))
        }
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("El archivo PDF no existe."))
        }

        var doc: PDDocument? = null
        val tempOut = File(outputFile.parentFile ?: context.cacheDir, "${outputFile.name}.enc.tmp")
        try {
            doc = try {
                PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly())
            } catch (_: InvalidPasswordException) {
                return@withContext Result.failure(SecurityException("El PDF ya está protegido con contraseña."))
            }
            val ap = AccessPermission().apply {
                setCanPrint(allowPrinting)
                setCanExtractContent(allowCopying)
                setCanModify(false)
            }
            val spp = StandardProtectionPolicy(cleanPwd, cleanPwd, ap).apply {
                encryptionKeyLength = 128
            }
            doc.protect(spp)
            outputFile.parentFile?.mkdirs()
            doc.save(tempOut)
            if (outputFile.exists()) outputFile.delete()
            if (!tempOut.renameTo(outputFile)) {
                tempOut.copyTo(outputFile, overwrite = true)
                tempOut.delete()
            }
            Result.success(doc.numberOfPages)
        } catch (t: Throwable) {
            runCatching { tempOut.delete() }
            Result.failure(t)
        } finally {
            runCatching { doc?.close() }
        }
    }

    /**
     * Desbloquea un PDF protegido con contraseña y guarda una copia sin cifrado.
     */
    suspend fun unlockPdf(
        context: Context,
        sourceFile: File,
        password: String,
        outputFile: File
    ): Result<Int> = withContext(Dispatchers.IO) {
        PdfToDocxConverter.ensureInitialized(context)
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("El archivo PDF no existe."))
        }

        var doc: PDDocument? = null
        val tempOut = File(outputFile.parentFile ?: context.cacheDir, "${outputFile.name}.dec.tmp")
        try {
            doc = try {
                PDDocument.load(sourceFile, password, MemoryUsageSetting.setupTempFileOnly())
            } catch (_: InvalidPasswordException) {
                return@withContext Result.failure(SecurityException("Contraseña incorrecta. Verifica la clave e inténtalo de nuevo."))
            }
            doc.isAllSecurityToBeRemoved = true
            outputFile.parentFile?.mkdirs()
            doc.save(tempOut)
            if (outputFile.exists()) outputFile.delete()
            if (!tempOut.renameTo(outputFile)) {
                tempOut.copyTo(outputFile, overwrite = true)
                tempOut.delete()
            }
            Result.success(doc.numberOfPages)
        } catch (t: Throwable) {
            runCatching { tempOut.delete() }
            Result.failure(t)
        } finally {
            runCatching { doc?.close() }
        }
    }
}
