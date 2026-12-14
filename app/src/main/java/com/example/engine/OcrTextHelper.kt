package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class OcrLineBox(
    val text: String,
    val leftFraction: Float,
    val topFraction: Float,
    val rightFraction: Float,
    val bottomFraction: Float
)

data class OcrRecognitionOutput(
    val fullText: String,
    val lines: List<OcrLineBox>
)

/**
 * Helper compartido de reconocimiento OCR con ML Kit para generar PDFs buscables
 * (capa de texto invisible posicionada) y extraer texto rápido al portapapeles.
 */
object OcrTextHelper {

    suspend fun recognizeBitmapWithLines(bitmap: Bitmap): OcrRecognitionOutput =
        withContext(Dispatchers.Default) {
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val w = bitmap.width.coerceAtLeast(1).toFloat()
            val h = bitmap.height.coerceAtLeast(1).toFloat()
            try {
                suspendCancellableCoroutine { cont ->
                    val input = InputImage.fromBitmap(bitmap, 0)
                    recognizer.process(input)
                        .addOnSuccessListener { result ->
                            val lineBoxes = mutableListOf<OcrLineBox>()
                            result.textBlocks.forEach { block ->
                                block.lines.forEach { line ->
                                    val txt = line.text.trim()
                                    val box = line.boundingBox
                                    if (txt.isNotEmpty() && box != null) {
                                        lineBoxes.add(
                                            OcrLineBox(
                                                text = txt,
                                                leftFraction = (box.left / w).coerceIn(0f, 1f),
                                                topFraction = (box.top / h).coerceIn(0f, 1f),
                                                rightFraction = (box.right / w).coerceIn(0f, 1f),
                                                bottomFraction = (box.bottom / h).coerceIn(0f, 1f)
                                            )
                                        )
                                    }
                                }
                            }
                            if (cont.isActive) {
                                cont.resume(
                                    OcrRecognitionOutput(
                                        fullText = result.text.trim(),
                                        lines = lineBoxes
                                    )
                                )
                            }
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(OcrRecognitionOutput("", emptyList()))
                        }
                }
            } finally {
                runCatching { recognizer.close() }
            }
        }

    suspend fun extractOcrTextFromPdf(
        context: Context,
        pdfFile: File,
        pageIndices0Based: List<Int>? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!pdfFile.exists() || pdfFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("El archivo PDF no existe."))
        }
        runCatching {
            val sb = StringBuilder()
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val indices = pageIndices0Based?.filter { it in 0 until renderer.pageCount }
                        ?: (0 until renderer.pageCount).toList()
                    indices.forEachIndexed { orderIdx, pIdx ->
                        renderer.openPage(pIdx).use { page ->
                            val targetW = 1400
                            val scale = targetW.toFloat() / page.width.coerceAtLeast(1)
                            val bmpW = targetW.coerceIn(400, 1800)
                            val bmpH = (page.height * scale).roundToInt().coerceIn(400, 2600)
                            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            try {
                                Canvas(bmp).drawColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val ocr = recognizeBitmapWithLines(bmp)
                                if (indices.size > 1) {
                                    if (orderIdx > 0) sb.append("\n\n")
                                    sb.append("--- Página ${pIdx + 1} ---\n")
                                }
                                sb.append(ocr.fullText)
                            } finally {
                                if (!bmp.isRecycled) bmp.recycle()
                            }
                        }
                    }
                }
            }
            sb.toString().trim()
        }
    }
}
