package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.AiGeneratedSlideDraft
import com.example.engine.AiQuickAction
import com.example.engine.NexoDeskAiEngine
import com.example.ui.theme.CalcGreen
import com.example.ui.theme.ImpressAmber
import com.example.ui.theme.WriterBlue
import kotlinx.coroutines.launch

@Composable
fun TextAiAssistantDialog(
    title: String,
    sourceText: String,
    accentColor: Color = WriterBlue,
    canModifyDocument: Boolean,
    hasSelectionOrCursor: Boolean = false,
    onDismiss: () -> Unit,
    onAppendResult: ((String) -> Unit)? = null,
    onReplaceResult: ((String) -> Unit)? = null,
    onInsertAtSelection: ((String) -> Unit)? = null,
    onSaveAsDocument: ((String) -> Unit)? = null,
    onCopiedMessage: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var customPrompt by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var aiResult by remember { mutableStateOf<String?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var confirmReplaceAllResult by remember { mutableStateOf<String?>(null) }

    fun runPrompt(instruction: String) {
        if (isLoading) return
        isLoading = true
        aiError = null
        scope.launch {
            NexoDeskAiEngine.generateTextAssist(instruction, sourceText)
                .onSuccess { res ->
                    aiResult = res
                    isLoading = false
                }
                .onFailure { err ->
                    aiError = err.localizedMessage ?: "Error al consultar el asistente de IA."
                    isLoading = false
                }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.AutoAwesome, null, tint = accentColor) },
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Acciones rápidas:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AiQuickAction.entries.forEach { action ->
                        FilterChip(
                            selected = false,
                            onClick = { runPrompt(action.instruction) },
                            label = { Text(action.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = customPrompt,
                    onValueChange = { customPrompt = it },
                    label = { Text("O escribe una instrucción (ej. redacta un correo formal)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { runPrompt(customPrompt.ifBlank { AiQuickAction.SUMMARIZE.instruction }) },
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("Procesando con IA…")
                    } else {
                        Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (customPrompt.isBlank()) "Resumir contenido" else "Enviar a IA")
                    }
                }

                aiError?.let { err ->
                    Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                aiResult?.let { res ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Respuesta de la IA:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accentColor)
                            Text(res, style = MaterialTheme.typography.bodySmall)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(onClick = {
                                        clipboard.setText(AnnotatedString(res))
                                        onCopiedMessage("Respuesta copiada al portapapeles")
                                    }) {
                                        Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Copiar")
                                    }
                                    if (canModifyDocument && onAppendResult != null) {
                                        OutlinedButton(onClick = {
                                            onAppendResult(res)
                                            onDismiss()
                                        }) { Text("Insertar al final") }
                                    }
                                    if (canModifyDocument && onReplaceResult != null) {
                                        OutlinedButton(onClick = {
                                            if (sourceText.isNotBlank()) {
                                                confirmReplaceAllResult = res
                                            } else {
                                                onReplaceResult(res)
                                                onDismiss()
                                            }
                                        }) { Text("Sustituir") }
                                    }
                                }
                                if ((canModifyDocument && hasSelectionOrCursor && onInsertAtSelection != null) || onSaveAsDocument != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (canModifyDocument && hasSelectionOrCursor && onInsertAtSelection != null) {
                                            OutlinedButton(onClick = {
                                                onInsertAtSelection(res)
                                                onDismiss()
                                            }) { Text("En selección / cursor") }
                                        }
                                        if (onSaveAsDocument != null) {
                                            OutlinedButton(onClick = {
                                                onSaveAsDocument(res)
                                                onDismiss()
                                            }) { Text("Guardar como documento") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )

    confirmReplaceAllResult?.let { pendingReplacement ->
        AlertDialog(
            onDismissRequest = { confirmReplaceAllResult = null },
            title = { Text("Sustituir documento completo") },
            text = { Text("¿Sustituir todo el contenido del documento actual por el texto generado?") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmReplaceAllResult = null
                        onReplaceResult?.invoke(pendingReplacement)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor)
                ) { Text("Sustituir") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReplaceAllResult = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
fun CalcAiAssistantDialog(
    selectedCellRef: String,
    sheetSummary: String,
    onDismiss: () -> Unit,
    onInsertFormula: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var aiResult by remember { mutableStateOf<String?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }

    fun ask(q: String) {
        if (isLoading) return
        isLoading = true
        aiError = null
        scope.launch {
            NexoDeskAiEngine.generateCalcAssist(q, selectedCellRef, sheetSummary)
                .onSuccess {
                    aiResult = it
                    isLoading = false
                }
                .onFailure {
                    aiError = it.localizedMessage ?: "No se pudo consultar la IA."
                    isLoading = false
                }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.AutoAwesome, null, tint = CalcGreen) },
        title = { Text("Asistente IA de Cálculo ($selectedCellRef)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { ask("Analiza los datos de esta tabla y dime los totales, tendencias y posibles mejoras.") },
                        label = { Text("Analizar tabla") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { ask("Sugiere una fórmula útil para la celda $selectedCellRef usando las columnas con datos.") },
                        label = { Text("Sugerir fórmula") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { ask("Revisa si hay errores de cálculo o valores atípicos en la hoja.") },
                        label = { Text("Detectar anomalías") }
                    )
                }

                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Ej. Suma B2:B10 o calcula el IVA 21% de C4") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { ask(prompt.ifBlank { "Analiza los datos de esta hoja." }) },
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = CalcGreen),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("Analizando…")
                    } else {
                        Text("Consultar a la IA")
                    }
                }

                aiError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

                aiResult?.let { res ->
                    val detectedFormula = NexoDeskAiEngine.extractLeadingFormula(res)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(res, style = MaterialTheme.typography.bodySmall)
                            if (detectedFormula != null) {
                                Button(
                                    onClick = {
                                        onInsertFormula(detectedFormula)
                                        onDismiss()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CalcGreen)
                                ) {
                                    Text("Insertar «$detectedFormula» en $selectedCellRef")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
fun ImpressAiAssistantDialog(
    onDismiss: () -> Unit,
    onAddSlides: (List<AiGeneratedSlideDraft>) -> Unit
) {
    val scope = rememberCoroutineScope()
    var topic by remember { mutableStateOf("") }
    var slideCount by remember { mutableIntStateOf(4) }
    var isLoading by remember { mutableStateOf(false) }
    var drafts by remember { mutableStateOf<List<AiGeneratedSlideDraft>>(emptyList()) }
    var aiError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.AutoAwesome, null, tint = ImpressAmber) },
        title = { Text("Generar diapositivas con IA") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Tema o guion de la presentación") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Diapositivas:", style = MaterialTheme.typography.labelLarge)
                    listOf(3, 4, 5, 6).forEach { count ->
                        FilterChip(
                            selected = slideCount == count,
                            onClick = { slideCount = count },
                            label = { Text("$count") }
                        )
                    }
                }

                Button(
                    onClick = {
                        if (isLoading || topic.isBlank()) return@Button
                        isLoading = true
                        aiError = null
                        scope.launch {
                            NexoDeskAiEngine.generateImpressSlides(topic, slideCount)
                                .onSuccess { list ->
                                    drafts = list
                                    isLoading = false
                                }
                                .onFailure { err ->
                                    aiError = err.localizedMessage ?: "Error al generar diapositivas."
                                    isLoading = false
                                }
                        }
                    },
                    enabled = !isLoading && topic.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ImpressAmber),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("Generando estructura…")
                    } else {
                        Text("Generar esquema con IA")
                    }
                }

                aiError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

                if (drafts.isNotEmpty()) {
                    drafts.forEachIndexed { idx, d ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("${idx + 1}. ${d.title}", fontWeight = FontWeight.Bold, color = ImpressAmber)
                                if (d.body.isNotBlank()) {
                                    Text(d.body, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (drafts.isNotEmpty()) {
                Button(
                    onClick = {
                        onAddSlides(drafts)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ImpressAmber)
                ) {
                    Text("Añadir ${drafts.size} diapositivas")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}
