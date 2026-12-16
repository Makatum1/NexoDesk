package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.StaticLayout
import android.text.TextPaint
import android.util.LruCache
import com.example.data.DocumentEntity
import com.example.model.DocumentFormat
import com.example.model.OfficeModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Generador ligero en segundo plano (con caché LRU en memoria) de miniaturas reales
 * de primera página para documentos PDF y documentos de Office en la vista de cuadrícula.
 */
object DocumentThumbnailEngine {

    private const val TARGET_WIDTH_PX = 270
    private const val TARGET_HEIGHT_PX = 360

    private val memoryCache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    suspend fun loadThumbnail(context: Context, doc: DocumentEntity): Bitmap? = withContext(Dispatchers.IO) {
        val cacheKey = "${doc.id}_${doc.lastModified}_${doc.sizeBytes}_${doc.formatExtension}_${doc.title}"
        memoryCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@withContext it }

        val generated = runCatching {
            if (doc.format == DocumentFormat.PDF) {
                renderPdfFirstPageThumbnail(File(doc.filePath))
            } else {
                renderOfficePreviewThumbnail(doc)
            }
        }.getOrNull()

        if (generated != null && !generated.isRecycled) {
            memoryCache.put(cacheKey, generated)
        }
        generated
    }

    private fun renderPdfFirstPageThumbnail(file: File): Bitmap? {
        if (!file.exists() || file.length() == 0L) return null
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount <= 0) return@use null
                renderer.openPage(0).use { page ->
                    val pageW = page.width.coerceAtLeast(1)
                    val pageH = page.height.coerceAtLeast(1)
                    val ratio = pageH.toFloat() / pageW.toFloat()
                    val bmpW = TARGET_WIDTH_PX
                    val bmpH = (bmpW * ratio).roundToInt().coerceIn(180, 440)
                    val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                    Canvas(bmp).drawColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            }
        }
    }

    private fun renderOfficePreviewThumbnail(doc: DocumentEntity): Bitmap {
        val bmp = Bitmap.createBitmap(TARGET_WIDTH_PX, TARGET_HEIGHT_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val accentColor = when (doc.module) {
            OfficeModule.WRITER -> Color.rgb(0, 102, 204)
            OfficeModule.CALC -> Color.rgb(16, 124, 65)
            OfficeModule.IMPRESS -> Color.rgb(210, 71, 38)
        }

        val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(225, 229, 235)
            strokeWidth = 1.5f
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(25, 31, 42)
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(75, 85, 99)
            textSize = 11.5f
            typeface = Typeface.SANS_SERIF
        }

        when (doc.module) {
            OfficeModule.WRITER -> {
                // Cabecera discreta y texto real del inicio del documento
                canvas.drawRect(22f, 22f, 110f, 26f, bandPaint)
                drawWrappedText(canvas, doc.title, titlePaint, left = 22f, top = 36f, width = TARGET_WIDTH_PX - 44, maxLines = 2)
                val body = doc.previewSnippet.ifBlank { "Documento de texto preparado en NexoDesk." }
                drawWrappedText(canvas, body, bodyPaint, left = 22f, top = 84f, width = TARGET_WIDTH_PX - 44, maxLines = 15)
            }

            OfficeModule.CALC -> {
                // Mini cuadrícula con barra de título verde y datos de ejemplo/resumen
                val headerRect = RectF(0f, 0f, TARGET_WIDTH_PX.toFloat(), 26f)
                canvas.drawRect(headerRect, bandPaint)
                val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 11f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText(doc.title.take(24), 12f, 17f, whitePaint)

                val cols = 3
                val rows = 10
                val startY = 34f
                val colW = (TARGET_WIDTH_PX - 20f) / cols
                val rowH = 29f
                val altBg = Paint().apply { color = Color.rgb(241, 248, 244) }
                canvas.drawRect(10f, startY, TARGET_WIDTH_PX - 10f, startY + rowH, altBg)
                for (r in 0..rows) {
                    val y = startY + r * rowH
                    canvas.drawLine(10f, y, TARGET_WIDTH_PX - 10f, y, linePaint)
                }
                for (c in 0..cols) {
                    val x = 10f + c * colW
                    canvas.drawLine(x, startY, x, startY + rows * rowH, linePaint)
                }
                val preview = doc.previewSnippet.ifBlank { "Hoja 1" }
                drawWrappedText(canvas, preview, bodyPaint, left = 14f, top = startY + 7f, width = TARGET_WIDTH_PX - 28, maxLines = 12)
            }

            OfficeModule.IMPRESS -> {
                // Tarjeta estilo diapositiva 16:9 centrada sobre lienzo limpio
                val slideBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 247, 243) }
                val slideBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor.let { Color.argb(90, Color.red(it), Color.green(it), Color.blue(it)) }
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                }
                val slideRect = RectF(16f, 88f, TARGET_WIDTH_PX - 16f, 250f)
                canvas.drawRoundRect(slideRect, 8f, 8f, slideBg)
                canvas.drawRoundRect(slideRect, 8f, 8f, slideBorder)
                canvas.drawRect(16f, 88f, TARGET_WIDTH_PX - 16f, 96f, bandPaint)
                drawWrappedText(canvas, doc.title, titlePaint, left = 26f, top = 108f, width = TARGET_WIDTH_PX - 52, maxLines = 2)
                val body = doc.previewSnippet.ifBlank { "Presentación de diapositivas" }
                drawWrappedText(canvas, body, bodyPaint, left = 26f, top = 152f, width = TARGET_WIDTH_PX - 52, maxLines = 5)
            }
        }
        return bmp
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        left: Float,
        top: Float,
        width: Int,
        maxLines: Int
    ) {
        if (text.isBlank() || width <= 0) return
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setMaxLines(maxLines)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
    }
}
