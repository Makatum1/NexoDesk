package com.example.ui.notes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.notes.NoteColor
import com.example.model.notes.NoteExternalFormat
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteLabel
import com.example.model.notes.NoteType
import com.example.model.notes.NotesDomainRules
import com.example.ui.theme.NexoOrange

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteFolderPickerDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    folders: List<NoteFolder>,
    initialSelectedFolderId: String?,
    externalSaveNoteType: NoteType? = null,
    onDismiss: () -> Unit,
    onCreateInlineFolder: ((name: String, parentId: String?) -> Unit)? = null,
    onPickDeviceStorage: ((selectedInternalFolderId: String?, format: NoteExternalFormat, suggestedFileName: String) -> Unit)? = null,
    onConfirm: (selectedFolderId: String?) -> Unit
) {
    var selectedFolderId by remember(initialSelectedFolderId) { mutableStateOf(initialSelectedFolderId) }
    var newFolderName by remember { mutableStateOf("") }
    var inlineError by remember { mutableStateOf<String?>(null) }
    val supportedFormats = remember(externalSaveNoteType) {
        externalSaveNoteType?.supportedExternalFormats() ?: listOf(NoteExternalFormat.MD, NoteExternalFormat.TXT)
    }
    var selectedExtFormat by remember(externalSaveNoteType) {
        mutableStateOf(externalSaveNoteType?.defaultExternalFormat() ?: NoteExternalFormat.MD)
    }
    var externalBaseName by remember(externalSaveNoteType) {
        mutableStateOf(
            if (externalSaveNoteType != null) {
                NotesDomainRules.buildSuggestedExternalFileName(externalSaveNoteType, "", selectedExtFormat)
                    .substringBeforeLast('.')
            } else ""
        )
    }
    val flattened = remember(folders) { NotesDomainRules.flattenedFoldersWithPaths(folders) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Folder, null, tint = NexoOrange) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FolderPickerList(
                    flattenedFolders = flattened,
                    selectedFolderId = selectedFolderId,
                    onSelect = { selectedFolderId = it }
                )
                if (onCreateInlineFolder != null) {
                    HorizontalDivider()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = newFolderName,
                            onValueChange = {
                                newFolderName = it
                                inlineError = null
                            },
                            label = { Text("Nueva subcarpeta aquí") },
                            singleLine = true,
                            isError = inlineError != null,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val res = NotesDomainRules.validateFolderName(newFolderName, selectedFolderId, folders)
                                res.onSuccess { clean ->
                                    onCreateInlineFolder(clean, selectedFolderId)
                                    newFolderName = ""
                                    inlineError = null
                                }.onFailure { err ->
                                    inlineError = err.localizedMessage
                                }
                            }
                        ) {
                            Icon(Icons.Filled.CreateNewFolder, "Crear carpeta", tint = NexoOrange)
                        }
                    }
                    inlineError?.let { msg ->
                        Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (externalSaveNoteType != null && onPickDeviceStorage != null) {
                    HorizontalDivider()
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = NexoOrange.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, NexoOrange.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Guardar en tu disco / app de Archivos",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = NexoOrange
                            )
                            OutlinedTextField(
                                value = externalBaseName,
                                onValueChange = { externalBaseName = it },
                                label = { Text("Nombre en Archivos (.${selectedExtFormat.extension})") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                supportedFormats.forEach { fmt ->
                                    FilterChip(
                                        selected = selectedExtFormat == fmt,
                                        onClick = { selectedExtFormat = fmt },
                                        label = { Text(fmt.shortLabel) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = NexoOrange.copy(alpha = 0.16f),
                                            selectedLabelColor = NexoOrange
                                        )
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val suggested = NotesDomainRules.buildSuggestedExternalFileName(
                                        noteType = externalSaveNoteType,
                                        rawTitle = externalBaseName,
                                        format = selectedExtFormat
                                    )
                                    onPickDeviceStorage(selectedFolderId, selectedExtFormat, suggested)
                                },
                                border = BorderStroke(1.dp, NexoOrange),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = NexoOrange),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("note_pick_device_storage_btn")
                            ) {
                                Icon(Icons.Filled.FolderOpen, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Elegir carpeta en Archivos…")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedFolderId) },
                colors = ButtonDefaults.buttonColors(containerColor = NexoOrange),
                modifier = Modifier.testTag("note_folder_picker_confirm")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteExternalSaveOptionsDialog(
    noteType: NoteType,
    initialTitle: String,
    alreadyLinkedName: String?,
    onDismiss: () -> Unit,
    onConfirmSafPick: (format: NoteExternalFormat, suggestedFileName: String) -> Unit,
    onUnlink: (() -> Unit)? = null
) {
    val supported = remember(noteType) { noteType.supportedExternalFormats() }
    var chosenFormat by remember(noteType) { mutableStateOf(noteType.defaultExternalFormat()) }
    var fileBaseName by remember(initialTitle, noteType) {
        mutableStateOf(
            NotesDomainRules.buildSuggestedExternalFileName(noteType, initialTitle, chosenFormat)
                .substringBeforeLast('.')
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Save, null, tint = NexoOrange) },
        title = { Text(if (alreadyLinkedName != null) "Ubicación en Archivos" else "Guardar nota en Archivos") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!alreadyLinkedName.isNullOrBlank()) {
                    Text(
                        text = "Archivo vinculado actual: $alreadyLinkedName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = fileBaseName,
                    onValueChange = { fileBaseName = it },
                    label = { Text("Nombre del archivo (.${chosenFormat.extension})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    supported.forEach { fmt ->
                        FilterChip(
                            selected = chosenFormat == fmt,
                            onClick = { chosenFormat = fmt },
                            label = { Text(fmt.shortLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NexoOrange.copy(alpha = 0.16f),
                                selectedLabelColor = NexoOrange
                            )
                        )
                    }
                }
                if (onUnlink != null && !alreadyLinkedName.isNullOrBlank()) {
                    TextButton(onClick = onUnlink) {
                        Text("Desvincular del almacenamiento externo", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val suggested = NotesDomainRules.buildSuggestedExternalFileName(
                        noteType = noteType,
                        rawTitle = fileBaseName,
                        format = chosenFormat
                    )
                    onConfirmSafPick(chosenFormat, suggested)
                },
                colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
            ) {
                Icon(Icons.Filled.FolderOpen, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Elegir en Archivos…")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun FolderPickerList(
    flattenedFolders: List<Pair<NoteFolder, String>>,
    selectedFolderId: String?,
    onSelect: (String?) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(key = "root_folder") {
            FolderOptionRow(
                label = NotesDomainRules.ROOT_FOLDER_LABEL,
                isRoot = true,
                selected = selectedFolderId == null,
                onClick = { onSelect(null) }
            )
        }
        items(flattenedFolders, key = { it.first.id }) { (folder, fullPath) ->
            FolderOptionRow(
                label = fullPath,
                isRoot = false,
                selected = selectedFolderId == folder.id,
                onClick = { onSelect(folder.id) }
            )
        }
    }
}

@Composable
private fun FolderOptionRow(
    label: String,
    isRoot: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) NexoOrange.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (selected) BorderStroke(1.dp, NexoOrange) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isRoot) Icons.Filled.Home else Icons.Filled.Folder,
                contentDescription = null,
                tint = if (selected) NexoOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(Icons.Filled.Check, null, tint = NexoOrange, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun CreateOrRenameNoteFolderDialog(
    dialogTitle: String,
    initialName: String,
    parentPath: String?,
    existingFolders: List<NoteFolder>,
    parentId: String?,
    ignoreFolderId: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.CreateNewFolder, null, tint = NexoOrange) },
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!parentPath.isNullOrBlank()) {
                    Text(
                        text = "Ubicación: $parentPath",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text("Nombre de la carpeta") },
                    singleLine = true,
                    isError = errorMsg != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_folder_name_input")
                )
                errorMsg?.let { msg ->
                    Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val res = NotesDomainRules.validateFolderName(name, parentId, existingFolders, ignoreFolderId)
                    res.onSuccess { clean -> onConfirm(clean) }
                        .onFailure { err -> errorMsg = err.localizedMessage }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun DeleteNoteFolderConfirmDialog(
    folder: NoteFolder,
    notesCount: Int,
    subfoldersCount: Int,
    onDismiss: () -> Unit,
    onDeleteMovingToRoot: () -> Unit
) {
    val contentParts = buildList {
        if (notesCount > 0) add(if (notesCount == 1) "1 nota" else "$notesCount notas")
        if (subfoldersCount > 0) add(if (subfoldersCount == 1) "1 subcarpeta" else "$subfoldersCount subcarpetas")
    }.joinToString(" y ")

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Warning, null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Eliminar carpeta «${folder.name}»") },
        text = {
            Text(
                if (contentParts.isEmpty()) {
                    "¿Seguro que deseas eliminar la carpeta vacía «${folder.name}»?"
                } else {
                    "Esta carpeta contiene $contentParts. Para evitar perder datos, su contenido se moverá automáticamente a la raíz de notas antes de eliminarla."
                }
            )
        },
        confirmButton = {
            Button(
                onClick = onDeleteMovingToRoot,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text(if (contentParts.isEmpty()) "Eliminar" else "Mover a la raíz y eliminar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteColorPickerDialog(
    currentColor: NoteColor,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSelectColor: (NoteColor) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Palette, null, tint = NexoOrange) },
        title = { Text("Color de la nota") },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                NoteColor.entries.forEach { colorOption ->
                    val selected = colorOption == currentColor
                    val fill = Color(colorOption.backgroundColorLong(isDarkTheme))
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(fill)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) NexoOrange else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable {
                                onSelectColor(colorOption)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(Icons.Filled.Check, colorOption.spanishLabel, tint = NexoOrange, modifier = Modifier.size(20.dp))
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
fun NoteLabelsDialog(
    allLabels: List<NoteLabel>,
    selectedLabelIds: List<String>?,
    onToggleLabel: ((String) -> Unit)? = null,
    onCreateLabel: (name: String, color: NoteColor) -> Unit,
    onDeleteLabel: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newLabelName by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.AutoMirrored.Filled.Label, null, tint = NexoOrange) },
        title = { Text(if (selectedLabelIds != null) "Etiquetas de la nota" else "Gestionar etiquetas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = newLabelName,
                        onValueChange = {
                            newLabelName = it
                            errorMsg = null
                        },
                        label = { Text("Nueva etiqueta") },
                        singleLine = true,
                        isError = errorMsg != null,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val res = NotesDomainRules.validateLabelName(newLabelName, allLabels)
                            res.onSuccess { clean ->
                                onCreateLabel(clean, NoteColor.FOG)
                                newLabelName = ""
                                errorMsg = null
                            }.onFailure { err ->
                                errorMsg = err.localizedMessage
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                    ) { Text("Añadir") }
                }
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
                if (allLabels.isEmpty()) {
                    Text(
                        text = "Aún no has creado etiquetas. Crea una arriba para clasificar tus notas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                        items(allLabels, key = { it.id }) { label ->
                            LabelEntryRow(
                                label = label,
                                isChecked = selectedLabelIds?.contains(label.id),
                                onToggle = onToggleLabel?.let { fn -> { fn(label.id) } },
                                onDelete = { onDeleteLabel(label.id) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Listo") }
        }
    )
}

@Composable
private fun LabelEntryRow(
    label: NoteLabel,
    isChecked: Boolean?,
    onToggle: (() -> Unit)?,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onToggle != null) Modifier.clickable(onClick = onToggle) else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isChecked != null && onToggle != null) {
            Checkbox(checked = isChecked, onCheckedChange = { onToggle() })
        } else {
            Icon(Icons.AutoMirrored.Filled.Label, null, tint = NexoOrange, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = label.name,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Filled.Close, "Eliminar etiqueta", modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun NoteShareOptionsDialog(
    noteTitle: String,
    onDismiss: () -> Unit,
    onShareAsText: () -> Unit,
    onShareAsTxtFile: () -> Unit,
    onShareAsMarkdownFile: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Share, null, tint = NexoOrange) },
        title = { Text("Compartir «$noteTitle»") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Elige cómo enviarla por correo, mensajería o a tus contactos:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ShareOptionTile("Enviar como mensaje de texto", Icons.Filled.Description, onShareAsText)
                ShareOptionTile("Adjuntar como archivo .txt", Icons.AutoMirrored.Filled.InsertDriveFile, onShareAsTxtFile)
                ShareOptionTile("Adjuntar como Markdown .md", Icons.AutoMirrored.Filled.InsertDriveFile, onShareAsMarkdownFile)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun ShareOptionTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, null, tint = NexoOrange, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun NoteImageSourceDialog(
    onDismiss: () -> Unit,
    onPickFromCamera: () -> Unit,
    onPickFromGallery: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Image, null, tint = NexoOrange) },
        title = { Text("Añadir imagen a la nota") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShareOptionTile("Hacer foto con cámara", Icons.Filled.CameraAlt, onPickFromCamera)
                ShareOptionTile("Elegir imagen de la galería", Icons.Filled.Image, onPickFromGallery)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun NoteUnsavedChangesDialog(
    onSaveAndExit: () -> Unit,
    onDiscardAndExit: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        icon = { Icon(Icons.Filled.Warning, null, tint = NexoOrange) },
        title = { Text("¿Guardar cambios?") },
        text = { Text("Tienes cambios pendientes en esta nota. ¿Quieres guardarlos antes de salir?") },
        confirmButton = {
            Button(
                onClick = onSaveAndExit,
                colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
            ) { Text("Guardar") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDiscardAndExit) {
                    Text("Descartar", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onCancel) {
                    Text("Cancelar")
                }
            }
        }
    )
}

@Composable
fun NotePermanentDeleteDialog(
    noteTitle: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Eliminar definitivamente") },
        text = { Text("¿Seguro que quieres eliminar «$noteTitle» para siempre? Esta acción no se puede deshacer.") },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) { Text("Eliminar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
