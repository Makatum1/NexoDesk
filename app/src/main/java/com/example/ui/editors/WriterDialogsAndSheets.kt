package com.example.ui.editors

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.PaginatedDocumentResult
import com.example.engine.WriterTextAndTableEngine
import com.example.model.EsFormat
import com.example.model.WriterBlock
import com.example.model.WriterComment
import com.example.model.WriterDocument
import com.example.ui.components.TextAiAssistantDialog
import com.example.ui.theme.WriterBlue

private val SPECIAL_CHARS = listOf(
    "©", "®", "€", "™", "±", "×", "÷", "≤", "≥", "≠", "°", "§", "¶", "«", "»", "—", "•", "¿", "¡", "→"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WriterDialogsAndSheets(
    document: WriterDocument,
    paginated: PaginatedDocumentResult,
    activeParagraph: WriterBlock.Paragraph?,
    globalRunSelection: TextRange,
    activeRunText: String,
    tableContextTarget: Triple<Int, Int, Int>?,
    onDismissTableContext: () -> Unit,
    pendingTableDeleteConfirm: Triple<Int, Int, Boolean>?,
    onDismissTableDeleteConfirm: () -> Unit,
    showTablePickerDialog: Boolean,
    onDismissTablePicker: () -> Unit,
    showLinkDialog: Boolean,
    onDismissLink: () -> Unit,
    showCommentDialog: Boolean,
    onDismissComment: () -> Unit,
    onShowCommentsStrip: () -> Unit,
    showSpecialCharsDialog: Boolean,
    onDismissSpecialChars: () -> Unit,
    showWordCountDialog: Boolean,
    onDismissWordCount: () -> Unit,
    showSpellCheckDialog: Boolean,
    onDismissSpellCheck: () -> Unit,
    showAiAssistantDialog: Boolean,
    onDismissAiAssistant: () -> Unit,
    showUnsavedExitDialog: Boolean,
    onDismissUnsavedExit: () -> Unit,
    onApplyTableMutation: (blockIndex: Int, newTable: WriterBlock.Table, summary: String) -> Unit,
    onRequestDeleteTableRow: (blockIndex: Int, table: WriterBlock.Table, rowIndex: Int) -> Unit,
    onRequestDeleteTableColumn: (blockIndex: Int, table: WriterBlock.Table, colIndex: Int) -> Unit,
    onInsertBlockAfterCursor: (WriterBlock, String) -> Unit,
    onInsertTextAtCursor: (String, String) -> Unit,
    onCommitDoc: (WriterDocument, String?) -> Unit,
    onExtractPlainDocumentText: () -> String,
    onAppendAiTextAtDocumentEnd: (String) -> Unit,
    onReplaceDocumentWithAiText: (String) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onDiscardAndBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    // ModalBottomSheet contextual para tablas
    tableContextTarget?.let { (tblBlockIdx, rIdx, cIdx) ->
        val targetTable = document.blocks.getOrNull(tblBlockIdx) as? WriterBlock.Table
        if (targetTable != null) {
            val colCount = targetTable.rows.maxOfOrNull { it.size } ?: 1
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = onDismissTableContext,
                sheetState = sheetState
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Tabla • Fila ${rIdx + 1}, Columna ${cIdx + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = WriterBlue,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    ListItem(
                        headlineContent = { Text("Insertar fila arriba") },
                        leadingContent = { Icon(Icons.Filled.KeyboardArrowUp, null, tint = WriterBlue) },
                        modifier = Modifier.clickable {
                            onDismissTableContext()
                            onApplyTableMutation(
                                tblBlockIdx,
                                WriterTextAndTableEngine.insertTableRow(targetTable, rIdx, above = true),
                                "Fila insertada arriba"
                            )
                        }
                    )
                    ListItem(
                        headlineContent = { Text("Insertar fila abajo") },
                        leadingContent = { Icon(Icons.Filled.KeyboardArrowDown, null, tint = WriterBlue) },
                        modifier = Modifier.clickable {
                            onDismissTableContext()
                            onApplyTableMutation(
                                tblBlockIdx,
                                WriterTextAndTableEngine.insertTableRow(targetTable, rIdx, above = false),
                                "Fila insertada abajo"
                            )
                        }
                    )
                    ListItem(
                        headlineContent = { Text("Insertar columna izquierda") },
                        leadingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, tint = WriterBlue) },
                        modifier = Modifier.clickable {
                            onDismissTableContext()
                            onApplyTableMutation(
                                tblBlockIdx,
                                WriterTextAndTableEngine.insertTableColumn(targetTable, cIdx, left = true),
                                "Columna insertada a la izquierda"
                            )
                        }
                    )
                    ListItem(
                        headlineContent = { Text("Insertar columna derecha") },
                        leadingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = WriterBlue) },
                        modifier = Modifier.clickable {
                            onDismissTableContext()
                            onApplyTableMutation(
                                tblBlockIdx,
                                WriterTextAndTableEngine.insertTableColumn(targetTable, cIdx, left = false),
                                "Columna insertada a la derecha"
                            )
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    ListItem(
                        headlineContent = {
                            Text(
                                "Eliminar fila",
                                color = if (targetTable.rows.size > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingContent = {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                null,
                                tint = if (targetTable.rows.size > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        modifier = Modifier.clickable {
                            onDismissTableContext()
                            onRequestDeleteTableRow(tblBlockIdx, targetTable, rIdx)
                        }
                    )
                    ListItem(
                        headlineContent = {
                            Text(
                                "Eliminar columna",
                                color = if (colCount > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingContent = {
                            Icon(
                                Icons.Filled.DeleteSweep,
                                null,
                                tint = if (colCount > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        modifier = Modifier.clickable {
                            onDismissTableContext()
                            onRequestDeleteTableColumn(tblBlockIdx, targetTable, cIdx)
                        }
                    )
                    Spacer(Modifier.height(14.dp))
                }
            }
        } else {
            onDismissTableContext()
        }
    }

    pendingTableDeleteConfirm?.let { (tblBlockIdx, targetIdx, isRow) ->
        val tbl = document.blocks.getOrNull(tblBlockIdx) as? WriterBlock.Table
        AlertDialog(
            onDismissRequest = onDismissTableDeleteConfirm,
            title = { Text(if (isRow) "Eliminar fila" else "Eliminar columna") },
            text = {
                Text(
                    if (isRow) "¿Eliminar esta fila (${targetIdx + 1})? Se perderá su contenido."
                    else "¿Eliminar esta columna (${targetIdx + 1})? Se perderá su contenido."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDismissTableDeleteConfirm()
                        if (tbl != null) {
                            val res = if (isRow) {
                                WriterTextAndTableEngine.deleteTableRow(tbl, targetIdx)
                            } else {
                                WriterTextAndTableEngine.deleteTableColumn(tbl, targetIdx)
                            }
                            res.onSuccess {
                                onApplyTableMutation(
                                    tblBlockIdx,
                                    it,
                                    if (isRow) "Fila eliminada de tabla" else "Columna eliminada de tabla"
                                )
                            }.onFailure {
                                onMessage(it.localizedMessage ?: "No se pudo eliminar.")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = onDismissTableDeleteConfirm) { Text("Cancelar") }
            }
        )
    }

    if (showTablePickerDialog) {
        VisualTableGridPickerDialog(
            onDismiss = onDismissTablePicker,
            onSelectSize = { rows, cols ->
                onDismissTablePicker()
                val tableRows = List(rows) { r ->
                    List(cols) { c -> if (r == 0) "Columna ${c + 1}" else "" }
                }
                onInsertBlockAfterCursor(
                    WriterBlock.Table(rows = tableRows, hasHeaderRow = true),
                    "Tabla ${rows}×${cols} insertada"
                )
            }
        )
    }

    if (showLinkDialog) {
        var label by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = onDismissLink,
            title = { Text("Insertar enlace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Texto visible") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Dirección URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDismissLink()
                        val linkText = if (label.isNotBlank()) "$label ($url)" else url
                        onInsertTextAtCursor(linkText, "Enlace insertado")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WriterBlue)
                ) { Text("Insertar") }
            },
            dismissButton = { TextButton(onClick = onDismissLink) { Text("Cancelar") } }
        )
    }

    if (showCommentDialog) {
        var commentText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onDismissComment,
            title = { Text("Insertar comentario") },
            text = {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    label = { Text("Nota o revisión") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (commentText.isNotBlank()) {
                            onCommitDoc(
                                document.copy(
                                    comments = document.comments + WriterComment(
                                        author = document.author,
                                        text = commentText.trim(),
                                        blockId = activeParagraph?.id
                                    )
                                ),
                                "Comentario añadido"
                            )
                            onShowCommentsStrip()
                        }
                        onDismissComment()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WriterBlue)
                ) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = onDismissComment) { Text("Cancelar") } }
        )
    }

    if (showSpecialCharsDialog) {
        AlertDialog(
            onDismissRequest = onDismissSpecialChars,
            title = { Text("Caracteres especiales") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SPECIAL_CHARS.chunked(5).forEach { rowChars ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowChars.forEach { sym ->
                                Surface(
                                    onClick = {
                                        onDismissSpecialChars()
                                        onInsertTextAtCursor(sym, "Símbolo $sym")
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(sym, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = onDismissSpecialChars) { Text("Cerrar") } }
        )
    }

    if (showWordCountDialog) {
        val paragraphCount = document.blocks.count { it is WriterBlock.Paragraph }
        val tableCount = document.blocks.count { it is WriterBlock.Table }
        val imageCount = document.blocks.count { it is WriterBlock.Image }
        AlertDialog(
            onDismissRequest = onDismissWordCount,
            title = { Text("Estadísticas del documento") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Páginas: ${paginated.pageCount}", fontWeight = FontWeight.SemiBold, color = WriterBlue)
                    Text("Palabras: ${document.wordCount()}", fontWeight = FontWeight.SemiBold)
                    Text("Caracteres (con espacios): ${document.charCount()}")
                    Text("Párrafos: $paragraphCount")
                    Text("Tablas: $tableCount")
                    Text("Imágenes: $imageCount")
                    Text("Comentarios: ${document.comments.size}")
                }
            },
            confirmButton = { TextButton(onClick = onDismissWordCount) { Text("Cerrar") } }
        )
    }

    if (showSpellCheckDialog) {
        val issues = remember(document.blocks) {
            val found = mutableListOf<String>()
            document.blocks.filterIsInstance<WriterBlock.Paragraph>().forEachIndexed { idx, p ->
                if (p.text.contains("  ")) {
                    found.add("Párrafo ${idx + 1}: contiene espacios dobles.")
                }
                val trimmed = p.text.trim()
                if (trimmed.isNotEmpty() && trimmed.first().isLowerCase()) {
                    found.add("Párrafo ${idx + 1}: comienza en minúscula («${trimmed.take(18)}…»).")
                }
                val normalizedUnits = EsFormat.normalizeMetricUnitSpacing(p.text)
                if (normalizedUnits != p.text) {
                    found.add("Párrafo ${idx + 1}: falta espacio entre número y unidad métrica/símbolo.")
                }
            }
            found
        }
        AlertDialog(
            onDismissRequest = onDismissSpellCheck,
            title = { Text("Revisión ortográfica (Español ES)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (issues.isEmpty()) {
                        Text("No se detectaron problemas ortográficos ni de formato en el documento.")
                    } else {
                        issues.forEach { msg ->
                            Text("• $msg", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                if (issues.isNotEmpty()) {
                    Button(
                        onClick = {
                            val fixed = document.blocks.map { b ->
                                if (b is WriterBlock.Paragraph) {
                                    val cleaned = EsFormat.normalizeMetricUnitSpacing(
                                        b.text.replace(Regex(" {2,}"), " ")
                                            .replaceFirstChar { ch -> if (ch.isLowerCase()) ch.uppercase() else ch.toString() }
                                    )
                                    b.copy(text = cleaned)
                                } else b
                            }
                            onCommitDoc(document.copy(blocks = fixed), "Ortografía corregida")
                            onDismissSpellCheck()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WriterBlue)
                    ) { Text("Corregir todo") }
                } else {
                    TextButton(onClick = onDismissSpellCheck) { Text("Aceptar") }
                }
            },
            dismissButton = {
                if (issues.isNotEmpty()) {
                    TextButton(onClick = onDismissSpellCheck) { Text("Cerrar") }
                }
            }
        )
    }

    if (showAiAssistantDialog) {
        TextAiAssistantDialog(
            title = "Asistente IA de Writer",
            sourceText = onExtractPlainDocumentText(),
            accentColor = WriterBlue,
            canModifyDocument = true,
            hasSelectionOrCursor = !globalRunSelection.collapsed || activeRunText.isNotEmpty(),
            onDismiss = onDismissAiAssistant,
            onAppendResult = { aiText ->
                onDismissAiAssistant()
                onAppendAiTextAtDocumentEnd(aiText)
            },
            onReplaceResult = { aiText ->
                onDismissAiAssistant()
                onReplaceDocumentWithAiText(aiText)
            },
            onInsertAtSelection = { aiText ->
                onDismissAiAssistant()
                onInsertTextAtCursor(EsFormat.normalizeMetricUnitSpacing(aiText), "Texto generado por IA en selección")
            },
            onCopiedMessage = onMessage
        )
    }

    if (showUnsavedExitDialog) {
        AlertDialog(
            onDismissRequest = onDismissUnsavedExit,
            title = { Text("¿Guardar cambios antes de salir?") },
            text = {
                Text("Tienes cambios sin guardar en «${document.title}». ¿Deseas guardarlos antes de cerrar el editor?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDismissUnsavedExit()
                        onSave()
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WriterBlue),
                    modifier = Modifier.testTag("unsaved_save_exit_btn")
                ) {
                    Text("Guardar y salir")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = onDismissUnsavedExit
                    ) {
                        Text("Cancelar")
                    }
                    TextButton(
                        onClick = {
                            onDismissUnsavedExit()
                            onDiscardAndBack()
                        },
                        modifier = Modifier.testTag("unsaved_discard_exit_btn")
                    ) {
                        Text("Salir sin guardar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        )
    }
}
