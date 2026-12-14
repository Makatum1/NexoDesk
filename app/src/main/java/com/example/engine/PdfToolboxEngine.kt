package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDChoice
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDRadioButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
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

enum class PdfImageExportFormat(val extension: String, val compressFormat: Bitmap.CompressFormat) {
    JPG("jpg", Bitmap.CompressFormat.JPEG),
    PNG("png", Bitmap.CompressFormat.PNG)
}

data class PdfSignaturePlacement(
    val pageIndex: Int,
    val strokes: List<List<Pair<Float, Float>>>,
    val xFraction: Float,
    val yFraction: Float,
    val widthFraction: Float,
    val heightFraction: Float,
    val colorArgb: Int
)

enum class PdfFormFieldKind {
    TEXT,
    CHECKBOX,
    CHOICE,
    RADIO
}

data class PdfFormFieldInfo(
    val fullName: String,
    val label: String,
    val kind: PdfFormFieldKind,
    val value: String,
    val isChecked: Boolean,
    val options: List<String> = emptyList(),
    val isReadOnly: Boolean = false
)

data class PdfPageDiffItem(
    val pageNumber: Int,
    val status: String,
    val addedLines: List<String>,
    val removedLines: List<String>
)

data class PdfComparisonReport(
    val pagesA: Int,
    val pagesB: Int,
    val similarityPercent: Int,
    val totalAdded: Int,
    val totalRemoved: Int,
    val pageDiffs: List<PdfPageDiffItem>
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

    /**
     * Convierte un conjunto de firmas posicionadas a trazos vectoriales normalizados.
     */
    fun expandSignaturesToInk(placements: List<PdfSignaturePlacement>): List<PdfInkAnnotation> {
        val out = mutableListOf<PdfInkAnnotation>()
        placements.forEach { placement ->
            placement.strokes.forEach { stroke ->
                if (stroke.size >= 2) {
                    val mapped = stroke.map { (sx, sy) ->
                        (placement.xFraction + sx.coerceIn(0f, 1f) * placement.widthFraction).coerceIn(0f, 1f) to
                            (placement.yFraction + sy.coerceIn(0f, 1f) * placement.heightFraction).coerceIn(0f, 1f)
                    }
                    out.add(
                        PdfInkAnnotation(
                            pageIndex = placement.pageIndex,
                            points = mapped,
                            colorArgb = placement.colorArgb,
                            strokeWidthFraction = 0.0042f,
                            isHighlighter = false
                        )
                    )
                }
            }
        }
        return out
    }

    /**
     * Exporta páginas de un PDF como imágenes JPG o PNG nítidas.
     */
    suspend fun exportPdfPagesToImages(
        context: Context,
        sourceFile: File,
        pageIndices0Based: List<Int>?,
        format: PdfImageExportFormat,
        outputDir: File,
        baseName: String,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<List<File>> = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("El archivo PDF no existe."))
        }
        outputDir.mkdirs()
        val safeBase = baseName.replace(Regex("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ_-]"), "_").take(30).ifBlank { "pagina" }
        val exported = mutableListOf<File>()
        try {
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val targets = pageIndices0Based?.filter { it in 0 until renderer.pageCount }
                        ?.takeIf { it.isNotEmpty() }
                        ?: (0 until renderer.pageCount).toList()
                    targets.forEachIndexed { idx, pIdx ->
                        onProgress(idx + 1, targets.size)
                        renderer.openPage(pIdx).use { page ->
                            val targetW = 1600
                            val scale = (targetW.toFloat() / page.width.coerceAtLeast(1)).coerceIn(1f, 3f)
                            val w = (page.width * scale).roundToInt().coerceIn(480, 2200)
                            val h = (page.height * scale).roundToInt().coerceIn(480, 3200)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            try {
                                Canvas(bmp).drawColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val outFile = File(outputDir, "${safeBase}_pag_${pIdx + 1}.${format.extension}")
                                FileOutputStream(outFile).use { fos ->
                                    bmp.compress(format.compressFormat, 92, fos)
                                }
                                exported.add(outFile)
                            } finally {
                                if (!bmp.isRecycled) bmp.recycle()
                            }
                        }
                    }
                }
            }
            Result.success(exported)
        } catch (_: SecurityException) {
            Result.failure(SecurityException("El PDF está protegido con contraseña. Desbloquéalo primero."))
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    /**
     * Convierte una lista de imágenes (URIs) en un PDF multipágina, con opción de capa OCR buscable.
     */
    suspend fun imagesToPdf(
        context: Context,
        imageUris: List<Uri>,
        outputFile: File,
        makeSearchableWithOcr: Boolean = false,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        PdfToDocxConverter.ensureInitialized(context)
        if (imageUris.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Selecciona al menos una imagen."))
        }
        val tempFiles = mutableListOf<File>()
        var doc: PDDocument? = null
        try {
            doc = PDDocument(MemoryUsageSetting.setupTempFileOnly())
            var pageCount = 0
            imageUris.forEachIndexed { idx, uri ->
                onProgress(idx + 1, imageUris.size)
                val localFile = ScannerEngine.importUriToScanFile(context, uri) ?: return@forEachIndexed
                tempFiles.add(localFile)
                val bmp = BitmapFactory.decodeFile(localFile.absolutePath) ?: return@forEachIndexed
                try {
                    val isLandscape = bmp.width > bmp.height
                    val pageRect = if (isLandscape) {
                        PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
                    } else {
                        PDRectangle.A4
                    }
                    val page = PDPage(pageRect)
                    doc.addPage(page)
                    val margin = 16f
                    val availW = pageRect.width - margin * 2
                    val availH = pageRect.height - margin * 2
                    val scale = min(availW / bmp.width.coerceAtLeast(1), availH / bmp.height.coerceAtLeast(1))
                    val drawW = bmp.width * scale
                    val drawH = bmp.height * scale
                    val drawX = (pageRect.width - drawW) / 2f
                    val drawY = (pageRect.height - drawH) / 2f

                    val pdImg = JPEGFactory.createFromImage(doc, bmp, 0.88f)
                    val ocrOutput = if (makeSearchableWithOcr) OcrTextHelper.recognizeBitmapWithLines(bmp) else null

                    PDPageContentStream(doc, page).use { cs ->
                        cs.drawImage(pdImg, drawX, drawY, drawW, drawH)
                        if (ocrOutput != null && ocrOutput.lines.isNotEmpty()) {
                            drawInvisibleOcrLayerOnImageRect(
                                cs = cs,
                                lines = ocrOutput.lines,
                                imgX = drawX,
                                imgY = drawY,
                                imgW = drawW,
                                imgH = drawH
                            )
                        }
                    }
                    pageCount++
                } finally {
                    if (!bmp.isRecycled) bmp.recycle()
                }
            }
            if (pageCount == 0) {
                throw IllegalStateException("No se pudo procesar ninguna imagen válida.")
            }
            outputFile.parentFile?.mkdirs()
            doc.save(outputFile)
            Result.success(pageCount)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            runCatching { doc?.close() }
            tempFiles.forEach { runCatching { it.delete() } }
        }
    }

    /**
     * Dibuja una capa de texto invisible (RenderingMode.NEITHER) alineada sobre una imagen en PDF
     * para convertir páginas escaneadas o fotos en PDF buscable y seleccionable.
     */
    fun drawInvisibleOcrLayerOnImageRect(
        cs: PDPageContentStream,
        lines: List<OcrLineBox>,
        imgX: Float,
        imgY: Float,
        imgW: Float,
        imgH: Float,
        pageRotationDegrees: Int = 0,
        cropBox: PDRectangle? = null
    ) {
        val font = PDType1Font.HELVETICA
        cs.saveGraphicsState()
        cs.setRenderingMode(RenderingMode.NEITHER)
        lines.forEach { line ->
            val safe = toWinAnsiSafeText(line.text).trim()
            if (safe.isEmpty()) return@forEach
            val boxHFrac = (line.bottomFraction - line.topFraction).coerceIn(0.012f, 0.2f)
            val fontSize = (boxHFrac * imgH * 0.82f).coerceIn(6f, 32f)
            if (cropBox != null) {
                val (px, py) = normalizedScreenToPdfPoint(
                    fx = line.leftFraction,
                    fy = line.bottomFraction,
                    cropBox = cropBox,
                    pageRotationDegrees = pageRotationDegrees
                )
                cs.beginText()
                cs.setFont(font, fontSize)
                cs.setTextMatrix(Matrix.getRotateInstance(Math.toRadians(pageRotationDegrees.toDouble()), px, py))
                cs.showText(safe)
                cs.endText()
            } else {
                val px = imgX + line.leftFraction * imgW
                val py = imgY + (1f - line.bottomFraction) * imgH
                cs.beginText()
                cs.setFont(font, fontSize)
                cs.newLineAtOffset(px, py)
                cs.showText(safe)
                cs.endText()
            }
        }
        cs.restoreGraphicsState()
    }

    /**
     * Añade capa de texto OCR invisible a un PDF existente (p. ej. documentos escaneados)
     * para hacerlo buscable sin modificar su apariencia visual.
     */
    suspend fun makePdfSearchableWithOcr(
        context: Context,
        sourceFile: File,
        outputFile: File,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        PdfToDocxConverter.ensureInitialized(context)
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("El PDF no existe."))
        }
        var doc: PDDocument? = null
        val tempOut = File(outputFile.parentFile ?: context.cacheDir, "${outputFile.name}.ocr.tmp")
        var totalRecognizedLines = 0
        try {
            doc = try {
                PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly())
            } catch (_: InvalidPasswordException) {
                return@withContext Result.failure(SecurityException("El PDF está protegido con contraseña."))
            }
            if (doc.isEncrypted) {
                return@withContext Result.failure(SecurityException("El PDF está cifrado."))
            }

            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = min(renderer.pageCount, doc.numberOfPages)
                    for (idx in 0 until count) {
                        onProgress(idx + 1, count)
                        val pdPage = doc.getPage(idx)
                        val cropBox = pdPage.cropBox ?: pdPage.mediaBox
                        val rot = ((pdPage.rotation % 360) + 360) % 360
                        val visualW = if (rot == 90 || rot == 270) cropBox.height else cropBox.width
                        val visualH = if (rot == 90 || rot == 270) cropBox.width else cropBox.height

                        val ocrLines = renderer.openPage(idx).use { page ->
                            val bmpW = 1400
                            val scale = bmpW.toFloat() / page.width.coerceAtLeast(1)
                            val bmpH = (page.height * scale).roundToInt().coerceIn(400, 2600)
                            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            try {
                                Canvas(bmp).drawColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                OcrTextHelper.recognizeBitmapWithLines(bmp).lines
                            } finally {
                                if (!bmp.isRecycled) bmp.recycle()
                            }
                        }

                        if (ocrLines.isNotEmpty()) {
                            totalRecognizedLines += ocrLines.size
                            PDPageContentStream(
                                doc,
                                pdPage,
                                PDPageContentStream.AppendMode.APPEND,
                                true,
                                true
                            ).use { cs ->
                                drawInvisibleOcrLayerOnImageRect(
                                    cs = cs,
                                    lines = ocrLines,
                                    imgX = cropBox.lowerLeftX,
                                    imgY = cropBox.lowerLeftY,
                                    imgW = visualW,
                                    imgH = visualH,
                                    pageRotationDegrees = rot,
                                    cropBox = cropBox
                                )
                            }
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
            Result.success(totalRecognizedLines)
        } catch (t: Throwable) {
            runCatching { tempOut.delete() }
            Result.failure(t)
        } finally {
            runCatching { doc?.close() }
        }
    }

    /**
     * Lee los campos de formulario interactivos (AcroForm) de un PDF.
     */
    suspend fun readAcroFormFields(context: Context, sourceFile: File): Result<List<PdfFormFieldInfo>> =
        withContext(Dispatchers.IO) {
            PdfToDocxConverter.ensureInitialized(context)
            if (!sourceFile.exists() || sourceFile.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("El PDF no existe."))
            }
            var doc: PDDocument? = null
            try {
                doc = PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly())
                if (doc.isEncrypted) {
                    return@withContext Result.failure(SecurityException("El PDF está protegido con contraseña."))
                }
                val acroForm = doc.documentCatalog?.acroForm ?: return@withContext Result.success(emptyList())
                val fields = mutableListOf<PdfFormFieldInfo>()
                for (field in acroForm.fieldTree) {
                    val label = field.alternateFieldName?.takeIf { it.isNotBlank() } ?: field.partialName ?: field.fullyQualifiedName
                    val ro = field.isReadOnly
                    when (field) {
                        is PDTextField -> fields.add(
                            PdfFormFieldInfo(
                                fullName = field.fullyQualifiedName,
                                label = label,
                                kind = PdfFormFieldKind.TEXT,
                                value = field.value.orEmpty(),
                                isChecked = false,
                                isReadOnly = ro
                            )
                        )
                        is PDCheckBox -> fields.add(
                            PdfFormFieldInfo(
                                fullName = field.fullyQualifiedName,
                                label = label,
                                kind = PdfFormFieldKind.CHECKBOX,
                                value = field.value.orEmpty(),
                                isChecked = field.isChecked,
                                isReadOnly = ro
                            )
                        )
                        is PDRadioButton -> fields.add(
                            PdfFormFieldInfo(
                                fullName = field.fullyQualifiedName,
                                label = label,
                                kind = PdfFormFieldKind.RADIO,
                                value = field.value.orEmpty(),
                                isChecked = false,
                                options = field.onValues.toList(),
                                isReadOnly = ro
                            )
                        )
                        is PDChoice -> fields.add(
                            PdfFormFieldInfo(
                                fullName = field.fullyQualifiedName,
                                label = label,
                                kind = PdfFormFieldKind.CHOICE,
                                value = field.value.firstOrNull().orEmpty(),
                                isChecked = false,
                                options = field.options.orEmpty(),
                                isReadOnly = ro
                            )
                        )
                    }
                }
                Result.success(fields)
            } catch (_: InvalidPasswordException) {
                Result.failure(SecurityException("El PDF está protegido con contraseña."))
            } catch (t: Throwable) {
                Result.failure(t)
            } finally {
                runCatching { doc?.close() }
            }
        }

    /**
     * Rellena los campos AcroForm de un PDF y opcionalmente los aplana de forma permanente.
     */
    suspend fun fillAcroFormFields(
        context: Context,
        sourceFile: File,
        textValues: Map<String, String>,
        checkValues: Map<String, Boolean>,
        flattenForm: Boolean,
        outputFile: File
    ): Result<Int> = withContext(Dispatchers.IO) {
        PdfToDocxConverter.ensureInitialized(context)
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("El PDF no existe."))
        }
        var doc: PDDocument? = null
        val tempOut = File(outputFile.parentFile ?: context.cacheDir, "${outputFile.name}.form.tmp")
        try {
            doc = PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly())
            val acroForm = doc.documentCatalog?.acroForm
                ?: return@withContext Result.failure(IllegalStateException("Este PDF no contiene campos de formulario rellenables."))
            var updatedCount = 0
            for (field in acroForm.fieldTree) {
                if (field.isReadOnly) continue
                val key = field.fullyQualifiedName
                when (field) {
                    is PDTextField -> if (key in textValues) {
                        field.setValue(toWinAnsiSafeText(textValues[key].orEmpty()))
                        updatedCount++
                    }
                    is PDCheckBox -> if (key in checkValues) {
                        if (checkValues[key] == true) field.check() else field.unCheck()
                        updatedCount++
                    }
                    is PDRadioButton -> if (key in textValues) {
                        val v = textValues[key].orEmpty()
                        if (v.isNotBlank()) {
                            runCatching { field.setValue(v) }
                            updatedCount++
                        }
                    }
                    is PDChoice -> if (key in textValues) {
                        val v = textValues[key].orEmpty()
                        if (v.isNotBlank()) {
                            runCatching { field.setValue(v) }
                            updatedCount++
                        }
                    }
                }
            }
            if (flattenForm) {
                runCatching { acroForm.flatten() }
            }
            outputFile.parentFile?.mkdirs()
            doc.save(tempOut)
            if (outputFile.exists()) outputFile.delete()
            if (!tempOut.renameTo(outputFile)) {
                tempOut.copyTo(outputFile, overwrite = true)
                tempOut.delete()
            }
            Result.success(updatedCount)
        } catch (t: Throwable) {
            runCatching { tempOut.delete() }
            Result.failure(t)
        } finally {
            runCatching { doc?.close() }
        }
    }

    /**
     * Compara dos PDFs página a página por su texto extraído y genera un informe de cambios.
     */
    suspend fun comparePdfs(
        context: Context,
        fileA: File,
        fileB: File
    ): Result<PdfComparisonReport> = withContext(Dispatchers.IO) {
        PdfToDocxConverter.ensureInitialized(context)
        val pagesA = PdfToDocxConverter.extractPageTexts(context, fileA).getOrElse { return@withContext Result.failure(it) }
        val pagesB = PdfToDocxConverter.extractPageTexts(context, fileB).getOrElse { return@withContext Result.failure(it) }

        val maxPages = max(pagesA.size, pagesB.size)
        val diffs = mutableListOf<PdfPageDiffItem>()
        var totalAdded = 0
        var totalRemoved = 0
        var totalLinesA = 0
        var matchingLines = 0

        for (i in 0 until maxPages) {
            val linesA = pagesA.getOrNull(i).orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() }
            val linesB = pagesB.getOrNull(i).orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() }
            totalLinesA += linesA.size

            val setA = linesA.toSet()
            val setB = linesB.toSet()
            val added = linesB.filter { it !in setA }
            val removed = linesA.filter { it !in setB }
            matchingLines += linesA.count { it in setB }
            totalAdded += added.size
            totalRemoved += removed.size

            val status = when {
                i >= pagesA.size -> "Página añadida en B"
                i >= pagesB.size -> "Página eliminada en B"
                added.isEmpty() && removed.isEmpty() -> "Sin cambios"
                else -> "${added.size} añadida(s) • ${removed.size} eliminada(s)"
            }
            diffs.add(
                PdfPageDiffItem(
                    pageNumber = i + 1,
                    status = status,
                    addedLines = added,
                    removedLines = removed
                )
            )
        }

        val unionLines = (totalLinesA + totalAdded).coerceAtLeast(1)
        val similarity = ((matchingLines.toDouble() / unionLines.toDouble()) * 100.0)
            .roundToInt().coerceIn(0, 100)

        Result.success(
            PdfComparisonReport(
                pagesA = pagesA.size,
                pagesB = pagesB.size,
                similarityPercent = if (totalAdded == 0 && totalRemoved == 0) 100 else similarity,
                totalAdded = totalAdded,
                totalRemoved = totalRemoved,
                pageDiffs = diffs
            )
        )
    }
}
