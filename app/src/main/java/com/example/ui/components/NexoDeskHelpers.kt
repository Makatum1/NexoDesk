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
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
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
 * Detector de gesto pinch-to-zoom con DOS dedos únicamente.
 * Con un solo dedo deja pasar íntegros el scroll, la selección de texto y la posición del cursor.
 */
fun Modifier.detectTwoFingerPinchZoom(
    currentZoomProvider: () -> Float,
    minZoom: Float = 50f,
    maxZoom: Float = 300f,
    onZoomChange: (Float) -> Unit,
    onPinchActiveChange: (Boolean) -> Unit = {}
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        var pinching = false
        while (true) {
            val event = awaitPointerEvent()
            val pressedCount = event.changes.count { it.pressed }
            if (pressedCount == 0) {
                if (pinching) {
                    pinching = false
                    onPinchActiveChange(false)
                }
                break
            }
            if (pressedCount >= 2) {
                if (!pinching) {
                    pinching = true
                    onPinchActiveChange(true)
                }
                val factor = event.calculateZoom()
                if (abs(factor - 1f) > 0.002f) {
                    val updated = (currentZoomProvider() * factor).coerceIn(minZoom, maxZoom)
                    onZoomChange(updated)
                    event.changes.forEach { change ->
                        if (change.positionChanged()) {
                            change.consume()
                        }
                    }
                }
            } else if (pinching) {
                pinching = false
                onPinchActiveChange(false)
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
 * Aplica escala estrictamente visual (graphicsLayer) sin alterar la medición lógica del contenido ni el texto.
 */
fun Modifier.visualZoomLayout(zoomScale: Float): Modifier = this.layout { measurable, constraints ->
    val z = zoomScale.coerceIn(0.5f, 3.0f)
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
