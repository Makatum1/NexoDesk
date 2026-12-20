package com.example.ui.editors

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.PdfDocumentMetadata
import com.example.engine.PdfEditFontFamily
import com.example.engine.PdfEditableTextBlock
import com.example.ui.theme.PdfRed
import kotlin.math.roundToInt

private val EDIT_TEXT_COLORS = listOf(
    AndroidColor.rgb(15, 23, 42),
    AndroidColor.rgb(0, 102, 204),
    AndroidColor.rgb(211, 47, 47),
    AndroidColor.rgb(21, 128, 61),
    AndroidColor.rgb(71, 85, 105)
)

@Composable
internal fun PdfAddOrModifyTextDialog(
    title: String,
    initialText: String,
    initialFontSizePt: Float,
    initialFontFamily: PdfEditFontFamily,
    initialBold: Boolean,
    initialItalic: Boolean,
    initialColorArgb: Int,
    allowDeleteText: Boolean,
    deleteButtonLabel: String = "Borrar texto",
    onDismiss: () -> Unit,
    onDelete: () -> Unit = {},
    onConfirm: (
        newText: String,
        fontSizePt: Float,
        fontFamily: PdfEditFontFamily,
        bold: Boolean,
        italic: Boolean,
        colorArgb: Int
    ) -> Unit
) {
    var textVal by remember { mutableStateOf(initialText) }
    var fontSize by remember { mutableFloatStateOf(initialFontSizePt.coerceIn(8f, 44f)) }
    var family by remember { mutableStateOf(initialFontFamily) }
    var isBold by remember { mutableStateOf(initialBold) }
    var isItalic by remember { mutableStateOf(initialItalic) }
    var colorArgb by remember { mutableIntStateOf(initialColorArgb) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = PdfRed) },
        title = { Text(title) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = textVal,
                    onValueChange = { textVal = it },
                    label = { Text("Texto en el PDF") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pdf_edit_text_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Tamaño y estilo", style = MaterialTheme.typography.labelMedium)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = { fontSize = (fontSize - 1f).coerceAtLeast(8f) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = "Reducir tamaño", modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = "${fontSize.roundToInt()} pt",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = { fontSize = (fontSize + 1f).coerceAtMost(44f) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Aumentar tamaño", modifier = Modifier.size(16.dp))
                        }
                        FilterChip(
                            selected = isBold,
                            onClick = { isBold = !isBold },
                            label = { Icon(Icons.Filled.FormatBold, contentDescription = "Negrita", modifier = Modifier.size(16.dp)) }
                        )
                        FilterChip(
                            selected = isItalic,
                            onClick = { isItalic = !isItalic },
                            label = { Icon(Icons.Filled.FormatItalic, contentDescription = "Cursiva", modifier = Modifier.size(16.dp)) }
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    PdfEditFontFamily.entries.forEach { fam ->
                        FilterChip(
                            selected = family == fam,
                            onClick = { family = fam },
                            label = { Text(fam.spanishLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Color:", style = MaterialTheme.typography.labelMedium)
                    EDIT_TEXT_COLORS.forEach { c ->
                        val selected = colorArgb == c
                        Surface(
                            onClick = { colorArgb = c },
                            shape = CircleShape,
                            color = Color(c),
                            border = BorderStroke(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) PdfRed else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.size(26.dp)
                        ) {}
                    }
                }

                if (allowDeleteText) {
                    OutlinedButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(deleteButtonLabel)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(textVal, fontSize, family, isBold, isItalic, colorArgb)
                },
                enabled = textVal.isNotBlank() || allowDeleteText,
                colors = ButtonDefaults.buttonColors(containerColor = PdfRed)
            ) {
                Text("Aplicar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
internal fun PdfEditableBlocksPickerDialog(
    pageNumber: Int,
    blocks: List<PdfEditableTextBlock>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSelectBlock: (PdfEditableTextBlock) -> Unit
) {
    var filterQuery by remember { mutableStateOf("") }
    val filtered = remember(blocks, filterQuery) {
        val q = filterQuery.trim().lowercase()
        if (q.isEmpty()) blocks else blocks.filter { it.originalText.lowercase().contains(q) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.TextFields, contentDescription = null, tint = PdfRed) },
        title = { Text("Textos detectados • Pág. $pageNumber") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = { Text("Filtrar texto de esta página…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isLoading) {
                    Text("Analizando texto editable de la página…", style = MaterialTheme.typography.bodySmall)
                } else if (filtered.isEmpty()) {
                    Text(
                        text = if (blocks.isEmpty()) {
                            "No se detectaron bloques de texto nativo en esta página (usa «Añadir texto» si es una página escaneada)."
                        } else {
                            "Ningún bloque coincide con el filtro."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                    ) {
                        items(filtered, key = { it.id }) { block ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectBlock(block) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = block.originalText,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${block.fontSizePt.roundToInt()} pt",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PdfRed
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
internal fun PdfDocumentMetadataDialog(
    initialMetadata: PdfDocumentMetadata,
    onDismiss: () -> Unit,
    onConfirm: (PdfDocumentMetadata) -> Unit
) {
    var title by remember { mutableStateOf(initialMetadata.title) }
    var author by remember { mutableStateOf(initialMetadata.author) }
    var subject by remember { mutableStateOf(initialMetadata.subject) }
    var keywords by remember { mutableStateOf(initialMetadata.keywords) }
    var creator by remember { mutableStateOf(initialMetadata.creator.ifBlank { "NexoDesk PDF" }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Info, contentDescription = null, tint = PdfRed) },
        title = { Text("Información del documento PDF") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título del documento") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text("Autor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Asunto / Descripción") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = keywords,
                    onValueChange = { keywords = it },
                    label = { Text("Palabras clave") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = creator,
                    onValueChange = { creator = it },
                    label = { Text("Creador / Aplicación") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text(
                    text = "Páginas: ${initialMetadata.pageCount} • Productor: ${initialMetadata.producer.ifBlank { "Estándar PDF" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        initialMetadata.copy(
                            title = title,
                            author = author,
                            subject = subject,
                            keywords = keywords,
                            creator = creator
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = PdfRed)
            ) {
                Text("Aplicar info")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
internal fun PdfSaveEditsDialog(
    sourceTitle: String,
    modificationsCount: Int,
    addedTextsCount: Int,
    addedImagesCount: Int,
    hasMetadataUpdate: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (overwrite: Boolean, newTitle: String?) -> Unit
) {
    var overwrite by remember { mutableStateOf(true) }
    var copyTitle by remember(sourceTitle) { mutableStateOf("${sourceTitle}_editado") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Guardar ediciones del PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val summaryParts = buildList {
                    if (modificationsCount > 0) add("$modificationsCount texto(s) modificado(s)/borrado(s)")
                    if (addedTextsCount > 0) add("$addedTextsCount texto(s) añadido(s)")
                    if (addedImagesCount > 0) add("$addedImagesCount imagen(es) añadida(s)")
                    if (hasMetadataUpdate) add("información del documento actualizada")
                }.joinToString(", ")
                Text(
                    text = "Cambios pendientes: ${summaryParts.ifEmpty { "ninguno" }}.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Sobrescribir el PDF actual")
                    Switch(checked = overwrite, onCheckedChange = { overwrite = it })
                }
                if (!overwrite) {
                    OutlinedTextField(
                        value = copyTitle,
                        onValueChange = { copyTitle = it },
                        label = { Text("Nombre del nuevo PDF") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(overwrite, if (overwrite) null else copyTitle) },
                colors = ButtonDefaults.buttonColors(containerColor = PdfRed)
            ) {
                Text("Guardar PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
