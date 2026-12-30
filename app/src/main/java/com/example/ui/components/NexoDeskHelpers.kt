package com.example.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import kotlin.math.abs
import kotlin.math.roundToInt
import com.example.ui.theme.NexoOrange
import java.util.Locale

class NexoDeskTtsController(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready by mutableStateOf(false)
    var isSpeaking by mutableStateOf(false)
        private set

    fun speak(rawText: String, onUnavailable: (String) -> Unit = {}) {
        val clean = rawText.trim()
        if (clean.isEmpty()) {
            onUnavailable("No hay texto disponible para leer en voz alta.")
            return
        }
        val existing = tts
        if (existing != null && ready) {
            speakChunks(existing, clean)
            return
        }
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val localeRes = engine.setLanguage(Locale.forLanguageTag("es-ES"))
                if (localeRes == TextToSpeech.LANG_MISSING_DATA || localeRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.language = Locale.getDefault()
                }
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        isSpeaking = true
                    }

                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == "nexodesk_last") {
                            isSpeaking = false
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        isSpeaking = false
                    }
                })
                ready = true
                speakChunks(engine, clean)
            } else {
                isSpeaking = false
                onUnavailable("El motor de lectura en voz alta no está disponible en este dispositivo.")
            }
        }
    }

    private fun speakChunks(engine: TextToSpeech, text: String) {
        engine.stop()
        val maxLen = 3200
        val chunks = mutableListOf<String>()
        var idx = 0
        while (idx < text.length) {
            val end = (idx + maxLen).coerceAtMost(text.length)
            chunks.add(text.substring(idx, end))
            idx = end
        }
        isSpeaking = true
        chunks.forEachIndexed { cIdx, chunk ->
            val mode = if (cIdx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val uttId = if (cIdx == chunks.lastIndex) "nexodesk_last" else "nexodesk_$cIdx"
            engine.speak(chunk, mode, null, uttId)
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
        isSpeaking = false
    }

    fun release() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ready = false
        isSpeaking = false
    }
}

@Composable
fun rememberNexoDeskTtsController(): NexoDeskTtsController {
    val context = LocalContext.current
    val controller = remember { NexoDeskTtsController(context) }
    DisposableEffect(Unit) {
        onDispose { controller.release() }
    }
    return controller
}

@Composable
fun rememberVoiceDictationLauncher(
    onTextRecognized: (String) -> Unit,
    onUnavailable: (String) -> Unit
): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                onTextRecognized(spoken)
            }
        }
    }

    return {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Dicta el texto para NexoDesk…")
        }
        try {
            launcher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            onUnavailable("Este dispositivo no tiene dictado por voz instalado.")
        }
    }
}

@RequiresApi(Build.VERSION_CODES.P)
private fun launchBiometricPromptApi28(
    context: Context,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
): CancellationSignal {
    val cancel = CancellationSignal()
    val executor = ContextCompat.getMainExecutor(context)
    val prompt = BiometricPrompt.Builder(context)
        .setTitle("Desbloquear NexoDesk")
        .setSubtitle("Usa tu huella o biometría para acceder a tus documentos")
        .setNegativeButton("Usar PIN", executor) { _, _ -> }
        .build()

    prompt.authenticate(
        cancel,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                ) {
                    onError(errString?.toString().orEmpty())
                }
            }
        }
    )
    return cancel
}

internal fun launchSystemBiometricPrompt(
    context: Context,
    title: String,
    subtitle: String,
    negativeLabel: String = "Usar PIN",
    onSuccess: () -> Unit,
    onUsePin: () -> Unit,
    onError: (String) -> Unit = {}
): CancellationSignal? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
        onUsePin()
        return null
    }
    return runCatching {
        val cancel = CancellationSignal()
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt.Builder(context)
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButton(negativeLabel, executor) { _, _ -> onUsePin() }
            .build()

        prompt.authenticate(
            cancel,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    when (errorCode) {
                        BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED,
                        BiometricPrompt.BIOMETRIC_ERROR_CANCELED -> Unit
                        BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS,
                        BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT,
                        BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE -> onUsePin()
                        else -> {
                            onError(errString?.toString().orEmpty())
                            onUsePin()
                        }
                    }
                }
            }
        )
        cancel
    }.getOrElse {
        onUsePin()
        null
    }
}

@Composable
fun AppLockScreen(
    useBiometric: Boolean,
    onVerifyPin: (String) -> Boolean,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    var pinInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun triggerBiometric() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && useBiometric) {
            runCatching {
                launchBiometricPromptApi28(
                    context = context,
                    onSuccess = onUnlocked,
                    onError = { msg -> if (msg.isNotBlank()) errorMessage = msg }
                )
            }
        }
    }

    LaunchedEffect(useBiometric) {
        if (useBiometric && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            triggerBiometric()
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_nexodesk_logo),
                contentDescription = "NexoDesk",
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Lock, null, tint = NexoOrange, modifier = Modifier.size(20.dp))
                Text("NexoDesk bloqueado", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Introduce tu PIN para acceder a tus documentos",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(20.dp))

            // Indicadores de dígitos del PIN
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(4.coerceAtLeast(pinInput.length)) { idx ->
                    val filled = idx < pinInput.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (filled) NexoOrange else MaterialTheme.colorScheme.outlineVariant)
                    )
                }
            }

            errorMessage?.let { err ->
                Spacer(Modifier.height(10.dp))
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(22.dp))

            // Teclado numérico
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("CLR", "0", "DEL")
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEach { key ->
                            Surface(
                                onClick = {
                                    errorMessage = null
                                    when (key) {
                                        "CLR" -> pinInput = ""
                                        "DEL" -> if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                        else -> {
                                            if (pinInput.length < 8) {
                                                pinInput += key
                                                if (pinInput.length >= 4 && onVerifyPin(pinInput)) {
                                                    onUnlocked()
                                                }
                                            }
                                        }
                                    }
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.size(66.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when (key) {
                                        "DEL" -> Icon(Icons.AutoMirrored.Filled.Backspace, "Borrar")
                                        "CLR" -> Text("C", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                        else -> Text(key, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        if (onVerifyPin(pinInput)) {
                            onUnlocked()
                        } else {
                            errorMessage = "PIN incorrecto"
                            pinInput = ""
                        }
                    },
                    enabled = pinInput.length >= 4,
                    colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                ) {
                    Text("Desbloquear")
                }

                if (useBiometric && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    OutlinedButton(onClick = { triggerBiometric() }) {
                        Icon(Icons.Filled.Fingerprint, null, tint = NexoOrange, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Huella")
                    }
                }
            }
        }
    }
}

/**
 * Utilidades matemáticas puras para transformar la vista y calcular el scroll manteniendo fijo
 * el punto de pellizco (centroide entre dos dedos).
 */
internal object FocalZoomMath {

    /**
     * Calcula el nuevo factor de escala relativo [previewRatio] y desplazamiento [previewOffset]
     * para un gesto multitáctil con origen de transformación `(0, 0)`, de forma que el punto de
     * contenido bajo [previousCentroid] permanezca visualmente en [currentCentroid].
     */
    fun stepFocalTransform(
        currentRatio: Float,
        currentOffset: Offset,
        previousCentroid: Offset,
        currentCentroid: Offset,
        zoomChange: Float,
        minRatio: Float,
        maxRatio: Float
    ): Pair<Float, Offset> {
        val safeCurrRatio = currentRatio.coerceAtLeast(1e-4f)
        val safeMin = minRatio.coerceAtLeast(1e-4f)
        val safeMax = maxRatio.coerceAtLeast(safeMin)
        val newRatio = (safeCurrRatio * zoomChange).coerceIn(safeMin, safeMax)
        val deltaRatio = newRatio / safeCurrRatio
        val newOffset = currentCentroid - (previousCentroid - currentOffset) * deltaRatio
        return newRatio to newOffset
    }

    /**
     * Calcula el scroll X exacto para un contenedor centrado de anchura mínima `viewportWidthPx`
     * (p. ej. hojas de Writer, páginas PDF verticales o escenario de Impress).
     */
    fun computeCenteredContentTargetScroll(
        viewportSizePx: Float,
        scaledContentSizeOld: Float,
        symmetricPaddingPx: Float,
        scrollOldPx: Float,
        scaledContentSizeNew: Float,
        viewportPosOld: Float,
        viewportPosNew: Float
    ): Int {
        if (viewportSizePx <= 0f) return 0
        val rowOld = maxOf(viewportSizePx, scaledContentSizeOld + symmetricPaddingPx * 2f)
        val contentStartOld = (rowOld - scaledContentSizeOld) * 0.5f - scrollOldPx
        val docFraction = if (scaledContentSizeOld > 1f) {
            (viewportPosOld - contentStartOld) / scaledContentSizeOld
        } else {
            0.5f
        }
        val rowNew = maxOf(viewportSizePx, scaledContentSizeNew + symmetricPaddingPx * 2f)
        val contentStartInRowNew = (rowNew - scaledContentSizeNew) * 0.5f
        val desiredScroll = contentStartInRowNew + docFraction * scaledContentSizeNew - viewportPosNew
        val maxScroll = (rowNew - viewportSizePx).coerceAtLeast(0f)
        return desiredScroll.roundToInt().coerceIn(0, maxScroll.roundToInt())
    }

    /**
     * Calcula el desplazamiento lineal exacto (usado en cuadrículas alineadas al origen como Calc).
     */
    fun computeLinearTargetScroll(
        oldScrollPx: Float,
        oldZoomScale: Float,
        newZoomScale: Float,
        oldViewportPos: Float,
        newViewportPos: Float,
        stickyHeaderOldPx: Float = 0f,
        stickyHeaderNewPx: Float = 0f
    ): Int {
        val safeOldScale = oldZoomScale.coerceAtLeast(0.01f)
        val unscaledDocPos = ((oldViewportPos - stickyHeaderOldPx + oldScrollPx) / safeOldScale).coerceAtLeast(0f)
        val desired = unscaledDocPos * newZoomScale - (newViewportPos - stickyHeaderNewPx)
        return desired.roundToInt().coerceAtLeast(0)
    }

    /**
     * Convierte un evento [LazyListLayoutInfo] + lista de tamaños estimados por ítem en `(index, scrollOffset)`
     * exacto para mantener el ítem y fracción vertical bajo el centroide tras cambiar el zoom.
     */
    fun computeLazyListTargetPosition(
        layoutInfo: LazyListLayoutInfo,
        anchorItemIndex: Int,
        anchorFractionInItem: Float,
        targetViewportPosPx: Float,
        estimatedItemSizeAfterZoom: (index: Int) -> Int
    ): Pair<Int, Int> {
        val total = layoutInfo.totalItemsCount
        if (total <= 0) return 0 to 0
        val safeIdx = anchorItemIndex.coerceIn(0, total - 1)
        val visibleNew = layoutInfo.visibleItemsInfo.firstOrNull { it.index == safeIdx }
        val newItemSize = (visibleNew?.size ?: estimatedItemSizeAfterZoom(safeIdx)).coerceAtLeast(1)
        val beforePad = layoutInfo.beforeContentPadding.toFloat()
        val spacing = layoutInfo.mainAxisItemSpacing.toFloat()

        // Posición deseada del borde superior del ítem en coordenadas del viewport (0 = borde superior del LazyColumn/Row)
        var desiredTopInViewport = targetViewportPosPx - anchorFractionInItem * newItemSize
        var walkIdx = safeIdx
        while (desiredTopInViewport > beforePad && walkIdx > 0) {
            walkIdx--
            val prevSize = (layoutInfo.visibleItemsInfo.firstOrNull { it.index == walkIdx }?.size
                ?: estimatedItemSizeAfterZoom(walkIdx)).coerceAtLeast(1)
            desiredTopInViewport -= (prevSize.toFloat() + spacing)
        }
        val scrollOffset = if (walkIdx == 0 && desiredTopInViewport >= beforePad) {
            0
        } else {
            (beforePad - desiredTopInViewport).roundToInt().coerceAtLeast(0)
        }
        return walkIdx to scrollOffset
    }
}

/**
 * Estado observable para zoom visual centrado en el punto de pellizco durante el gesto y commit fluido.
 */
@Stable
class FocalPinchZoomState(
    initialZoomPercent: Float,
    val minZoom: Float = 50f,
    val maxZoom: Float = 300f
) {
    var settledZoomPercent by mutableFloatStateOf(initialZoomPercent.coerceIn(minZoom, maxZoom))
    var isPinching by mutableStateOf(false)
    var previewRatio by mutableFloatStateOf(1f)
    var previewOffset by mutableStateOf(Offset.Zero)
    var lastCentroid by mutableStateOf(Offset.Zero)
    var baseZoomPercent by mutableFloatStateOf(initialZoomPercent.coerceIn(minZoom, maxZoom))

    val displayZoomPercent: Float
        get() = if (isPinching) {
            (baseZoomPercent * previewRatio).coerceIn(minZoom, maxZoom)
        } else {
            settledZoomPercent
        }

    fun startPinch(initialCentroid: Offset, currentSettledZoom: Float) {
        val safeZoom = currentSettledZoom.coerceIn(minZoom, maxZoom)
        settledZoomPercent = safeZoom
        baseZoomPercent = safeZoom
        previewRatio = 1f
        previewOffset = Offset.Zero
        if (initialCentroid.isSpecified) {
            lastCentroid = initialCentroid
        }
        isPinching = true
    }

    fun stepPinch(previousCentroid: Offset, currentCentroid: Offset, zoomChange: Float) {
        val minRatio = minZoom / baseZoomPercent.coerceAtLeast(1f)
        val maxRatio = maxZoom / baseZoomPercent.coerceAtLeast(1f)
        val (nextRatio, nextOffset) = FocalZoomMath.stepFocalTransform(
            currentRatio = previewRatio,
            currentOffset = previewOffset,
            previousCentroid = previousCentroid,
            currentCentroid = currentCentroid,
            zoomChange = zoomChange,
            minRatio = minRatio,
            maxRatio = maxRatio
        )
        previewRatio = nextRatio
        previewOffset = nextOffset
        lastCentroid = currentCentroid
    }
}

@Composable
fun rememberFocalPinchZoomState(
    zoomPercent: Float,
    minZoom: Float = 50f,
    maxZoom: Float = 300f
): FocalPinchZoomState = remember(minZoom, maxZoom) {
    FocalPinchZoomState(zoomPercent, minZoom, maxZoom)
}.also { state ->
    if (!state.isPinching) {
        state.settledZoomPercent = zoomPercent.coerceIn(minZoom, maxZoom)
    }
}

/**
 * Busca en un [LazyListLayoutInfo] el ítem visible (dentro de `[0, maxItemIndexExclusive)`) que
 * contiene a [viewportPosPx] o el más cercano al mismo, devolviendo `(index, fractionInItem)`.
 */
fun findLazyListFocalAnchor(
    layoutInfo: LazyListLayoutInfo,
    viewportPosPx: Float,
    maxItemIndexExclusive: Int
): Pair<Int, Float>? {
    val candidates = layoutInfo.visibleItemsInfo.filter { it.index in 0 until maxItemIndexExclusive }
    if (candidates.isEmpty()) return null
    val beforePad = layoutInfo.beforeContentPadding.toFloat()
    val containing = candidates.firstOrNull { item ->
        val top = item.offset.toFloat() + beforePad
        val bottom = top + item.size.toFloat()
        viewportPosPx in top..bottom
    } ?: candidates.minByOrNull { item ->
        val top = item.offset.toFloat() + beforePad
        val center = top + item.size.toFloat() * 0.5f
        abs(viewportPosPx - center)
    } ?: return null

    val topPx = containing.offset.toFloat() + beforePad
    val fraction = ((viewportPosPx - topPx) / containing.size.toFloat().coerceAtLeast(1f))
    return containing.index to fraction
}

/**
 * Desplaza inmediatamente un [ScrollState] hasta [targetScrollPx] una vez completada la medición.
 */
suspend fun ScrollState.commitFocalScroll(targetScrollPx: Int) {
    val clamped = targetScrollPx.coerceIn(0, maxValue.coerceAtLeast(0))
    if (value != clamped) {
        scrollTo(clamped)
    }
}

/**
 * Ajusta inmediatamente un [LazyListState] usando el ancla focal capturada.
 */
suspend fun LazyListState.commitFocalPosition(
    anchorItemIndex: Int,
    anchorFractionInItem: Float,
    targetViewportPosPx: Float,
    estimatedItemSizeAfterZoom: (index: Int) -> Int
) {
    val (idx, offset) = FocalZoomMath.computeLazyListTargetPosition(
        layoutInfo = layoutInfo,
        anchorItemIndex = anchorItemIndex,
        anchorFractionInItem = anchorFractionInItem,
        targetViewportPosPx = targetViewportPosPx,
        estimatedItemSizeAfterZoom = estimatedItemSizeAfterZoom
    )
    scrollToItem(idx, offset)
}

/**
 * Detector de gesto pinch-to-zoom con DOS dedos centrado en el centroide.
 * Con un solo dedo no consume ningún evento, manteniendo íntegros scroll, selección, cursor y dibujo.
 */
fun Modifier.detectTwoFingerPinchZoom(
    onPinchStart: (initialCentroid: Offset) -> Unit,
    onTransform: (previousCentroid: Offset, currentCentroid: Offset, zoomChange: Float) -> Unit,
    onPinchEnd: () -> Unit
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        var pinching = false
        var pastTouchSlop = false
        var hadPinch = false
        var accZoom = 1f
        var accPan = Offset.Zero
        val touchSlop = viewConfiguration.touchSlop

        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val pressedCount = event.changes.count { it.pressed }
            if (pressedCount == 0) {
                if (pinching) {
                    pinching = false
                    onPinchEnd()
                }
                break
            }
            if (pressedCount >= 2) {
                val zoomChange = event.calculateZoom()
                val panChange = event.calculatePan()
                val centroidSize = event.calculateCentroidSize(useCurrent = false)

                if (!pastTouchSlop) {
                    accZoom *= zoomChange
                    accPan += panChange
                    val zoomMotion = abs(1f - accZoom) * centroidSize
                    val panMotion = accPan.getDistance()
                    if (zoomMotion > touchSlop || panMotion > touchSlop) {
                        pastTouchSlop = true
                    }
                }

                if (pastTouchSlop) {
                    val currCentroid = event.calculateCentroid(useCurrent = true)
                    val prevCentroidRaw = event.calculateCentroid(useCurrent = false)
                    val safePrev = if (prevCentroidRaw.isSpecified) {
                        prevCentroidRaw
                    } else if (currCentroid.isSpecified) {
                        currCentroid - panChange
                    } else {
                        Offset.Zero
                    }
                    if (!pinching) {
                        pinching = true
                        hadPinch = true
                        onPinchStart(if (safePrev.isSpecified) safePrev else currCentroid)
                    }
                    if (currCentroid.isSpecified && (abs(zoomChange - 1f) > 0.0005f || panChange != Offset.Zero)) {
                        onTransform(safePrev, currCentroid, zoomChange)
                    }
                    event.changes.forEach { change ->
                        if (change.positionChanged()) {
                            change.consume()
                        }
                    }
                }
            } else {
                if (pinching) {
                    pinching = false
                    onPinchEnd()
                }
                pastTouchSlop = false
                accZoom = 1f
                accPan = Offset.Zero
                if (hadPinch) {
                    event.changes.forEach { change ->
                        if (change.changedToUp() || change.positionChanged()) {
                            change.consume()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ZoomPercentageIndicatorOverlay(
    zoomPercent: Float,
    visible: Boolean,
    accentColor: Color,
    onResetZoom: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
            shadowElevation = 4.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "${zoomPercent.roundToInt()} %",
                    color = accentColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                if (onResetZoom != null && abs(zoomPercent - 100f) >= 0.5f) {
                    Surface(
                        onClick = onResetZoom,
                        shape = RoundedCornerShape(12.dp),
                        color = accentColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "100 %",
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Aplica escala visual estrictamente en capa gráfica manteniendo ancho completo del contenedor estable.
 */
fun Modifier.visualZoomLayout(zoomScale: Float): Modifier = this.layout { measurable, constraints ->
    val z = zoomScale.coerceIn(0.2f, 5.0f)
    val placeable = measurable.measure(constraints)
    val scaledW = (placeable.width * z).roundToInt().coerceAtLeast(1)
    val scaledH = (placeable.height * z).roundToInt().coerceAtLeast(1)
    layout(scaledW, scaledH) {
        placeable.placeWithLayer(0, 0) {
            scaleX = z
            scaleY = z
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}
