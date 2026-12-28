package com.example.ui.notes

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.notes.NotesRepository
import com.example.model.notes.NoteColorOption
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteLabel
import com.example.model.notes.NoteModel
import com.example.model.notes.NoteSection
import com.example.model.notes.NoteViewMode
import com.example.ui.theme.NexoOrange
import com.example.viewmodel.NotesUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NotesScreen(
    uiState: NotesUiState,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onSectionChange: (NoteSection) -> Unit,
    onFolderFilterChange: (String?) -> Unit,
    onLabelFilterChange: (String?) -> Unit,
    onOnlyUnlocatedChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleViewMode: () -> Unit,
    onSaveNote: (
        existing: NoteModel?,
        title: String,
        body: String,
        color: NoteColorOption,
        folderId: String?,
        labelIds: List<String>
    ) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleArchive: (String) -> Unit,
    onTrashNote: (String) -> Unit,
    onRestoreNote: (String) -> Unit,
    onDeleteNotePermanently: (String) -> Unit,
    onEmptyTrash: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onCreateLabel: (String) -> Unit,
    onRenameLabel: (String, String) -> Unit,
    onDeleteLabel: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var showSearchBar by remember { mutableStateOf(false) }
    var showFoldersDialog by remember { mutableStateOf(false) }
    var showLabelsDialog by remember { mutableStateOf(false) }
    var showEmptyTrashConfirm by remember { mutableStateOf(false) }
    var editorTarget by remember { mutableStateOf<NoteModel?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }

    val selectedFolder = remember(uiState.allFolders, uiState.selectedFolderId) {
        uiState.allFolders.firstOrNull { it.id == uiState.selectedFolderId }
    }
    val selectedLabel = remember(uiState.allLabels, uiState.selectedLabelId) {
        uiState.allLabels.firstOrNull { it.id == uiState.selectedLabelId }
    }

    val topTitle = when {
        selectedFolder != null -> selectedFolder.name
        selectedLabel != null -> selectedLabel.name
        uiState.onlyUnlocated -> "Sin ubicar"
        else -> uiState.section.spanishLabel
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("notes_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_nexo_note),
                            contentDescription = null,
                            tint = NexoOrange,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = topTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Notas Nexo",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) onSearchQueryChange("")
                        },
                        modifier = Modifier.testTag("notes_search_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = "Buscar en Notas"
                        )
                    }
                    IconButton(
                        onClick = onToggleViewMode,
                        modifier = Modifier.testTag("notes_view_mode_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.viewMode == NoteViewMode.GRID) {
                                Icons.AutoMirrored.Filled.ViewList
                            } else {
                                Icons.Filled.GridView
                            },
                            contentDescription = "Cambiar vista cuadrícula o lista"
                        )
                    }
                    IconButton(
                        onClick = { showFoldersDialog = true },
                        modifier = Modifier.testTag("notes_manage_folders_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CreateNewFolder,
                            contentDescription = "Carpetas de notas"
                        )
                    }
                    IconButton(
                        onClick = { showLabelsDialog = true },
                        modifier = Modifier.testTag("notes_manage_labels_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Label,
                            contentDescription = "Etiquetas de notas"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            if (uiState.section != NoteSection.TRASH) {
                FloatingActionButton(
                    onClick = {
                        editorTarget = null
                        isCreatingNew = true
                    },
                    containerColor = NexoOrange,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("notes_create_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Nueva nota")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(innerPadding)
        ) {
            AnimatedVisibility(visible = showSearchBar) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Buscar en títulos, contenido, carpetas y etiquetas…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Limpiar búsqueda")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("notes_search_input")
                )
            }

            // Fila principal de secciones
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = uiState.section == NoteSection.ACTIVE && !uiState.onlyUnlocated && uiState.selectedFolderId == null && uiState.selectedLabelId == null,
                    onClick = {
                        onSectionChange(NoteSection.ACTIVE)
                        onOnlyUnlocatedChange(false)
                        onFolderFilterChange(null)
                        onLabelFilterChange(null)
                    },
                    label = { Text("Notas") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NexoOrange.copy(alpha = 0.16f),
                        selectedLabelColor = NexoOrange
                    ),
                    modifier = Modifier.testTag("notes_tab_active")
                )
                FilterChip(
                    selected = uiState.onlyUnlocated,
                    onClick = {
                        onSectionChange(NoteSection.ACTIVE)
                        onOnlyUnlocatedChange(!uiState.onlyUnlocated)
                    },
                    label = {
                        val suffix = if (uiState.unlocatedCount > 0) " (${uiState.unlocatedCount})" else ""
                        Text("Sin ubicar$suffix")
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NexoOrange.copy(alpha = 0.16f),
                        selectedLabelColor = NexoOrange
                    ),
                    modifier = Modifier.testTag("notes_tab_unlocated")
                )
                FilterChip(
                    selected = uiState.section == NoteSection.ARCHIVED,
                    onClick = {
                        onOnlyUnlocatedChange(false)
                        onSectionChange(NoteSection.ARCHIVED)
                    },
                    label = {
                        val suffix = if (uiState.archivedCount > 0) " (${uiState.archivedCount})" else ""
                        Text("Archivadas$suffix")
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NexoOrange.copy(alpha = 0.16f),
                        selectedLabelColor = NexoOrange
                    ),
                    modifier = Modifier.testTag("notes_tab_archived")
                )
                FilterChip(
                    selected = uiState.section == NoteSection.TRASH,
                    onClick = {
                        onOnlyUnlocatedChange(false)
                        onFolderFilterChange(null)
                        onLabelFilterChange(null)
                        onSectionChange(NoteSection.TRASH)
                    },
                    label = {
                        val suffix = if (uiState.trashedCount > 0) " (${uiState.trashedCount})" else ""
                        Text("Papelera$suffix")
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("notes_tab_trash")
                )
            }

            // Carpetas y etiquetas (solo de Notas)
            if (uiState.allFolders.isNotEmpty() || uiState.allLabels.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.allFolders.forEach { folder ->
                        val isSelected = uiState.selectedFolderId == folder.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                onFolderFilterChange(if (isSelected) null else folder.id)
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Folder,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(folder.name) }
                        )
                    }
                    uiState.allLabels.forEach { label ->
                        val isSelected = uiState.selectedLabelId == label.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                onLabelFilterChange(if (isSelected) null else label.id)
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.AutoMirrored.Filled.Label,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(label.name) }
                        )
                    }
                }
            }

            if (uiState.section == NoteSection.TRASH) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Las notas en Papelera se borran definitivamente a los 7 días.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        if (uiState.visibleNotes.isNotEmpty()) {
                            TextButton(onClick = { showEmptyTrashConfirm = true }) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Vaciar")
                            }
                        }
                    }
                }
            }

            if (uiState.visibleNotes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_nexo_note),
                            contentDescription = null,
                            tint = NexoOrange.copy(alpha = 0.7f),
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = when {
                                uiState.searchQuery.isNotBlank() -> "No hay notas que coincidan con tu búsqueda"
                                uiState.section == NoteSection.TRASH -> "La papelera de notas está vacía"
                                uiState.section == NoteSection.ARCHIVED -> "No hay notas archivadas"
                                uiState.onlyUnlocated -> "No hay notas en «Sin ubicar»"
                                else -> "Aún no tienes notas"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (uiState.section == NoteSection.ACTIVE && uiState.searchQuery.isBlank() && !uiState.onlyUnlocated) {
                            Button(
                                onClick = {
                                    editorTarget = null
                                    isCreatingNew = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Crear nota")
                            }
                        }
                    }
                }
            } else if (uiState.viewMode == NoteViewMode.GRID) {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalItemSpacing = 10.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("notes_grid_view")
                ) {
                    items(uiState.visibleNotes, key = { it.id }) { note ->
                        NoteCardItem(
                            note = note,
                            folders = uiState.allFolders,
                            labels = uiState.allLabels,
                            isDarkTheme = isDarkTheme,
                            onClick = {
                                if (!note.isTrashed) {
                                    editorTarget = note
                                    isCreatingNew = false
                                }
                            },
                            onRestore = { onRestoreNote(note.id) },
                            onDeleteForever = { onDeleteNotePermanently(note.id) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("notes_list_view")
                ) {
                    items(uiState.visibleNotes, key = { it.id }) { note ->
                        NoteCardItem(
                            note = note,
                            folders = uiState.allFolders,
                            labels = uiState.allLabels,
                            isDarkTheme = isDarkTheme,
                            onClick = {
                                if (!note.isTrashed) {
                                    editorTarget = note
                                    isCreatingNew = false
                                }
                            },
                            onRestore = { onRestoreNote(note.id) },
                            onDeleteForever = { onDeleteNotePermanently(note.id) }
                        )
                    }
                }
            }
        }
    }

    if (isCreatingNew || editorTarget != null) {
        val current = editorTarget
        NotePhase1QuickDialog(
            initialNote = current,
            folders = uiState.allFolders,
            labels = uiState.allLabels,
            onDismiss = {
                isCreatingNew = false
                editorTarget = null
            },
            onSave = { title, body, color, folderId, labelIds ->
                onSaveNote(current, title, body, color, folderId, labelIds)
                isCreatingNew = false
                editorTarget = null
            },
            onTogglePin = current?.let { note ->
                {
                    onTogglePin(note.id)
                    editorTarget = null
                }
            },
            onToggleArchive = current?.let { note ->
                {
                    onToggleArchive(note.id)
                    editorTarget = null
                }
            },
            onMoveToTrash = current?.let { note ->
                {
                    onTrashNote(note.id)
                    editorTarget = null
                }
            }
        )
    }

    if (showFoldersDialog) {
        ManageNoteFoldersDialog(
            folders = uiState.allFolders,
            onDismiss = { showFoldersDialog = false },
            onCreateFolder = onCreateFolder,
            onRenameFolder = onRenameFolder,
            onDeleteFolder = onDeleteFolder
        )
    }

    if (showLabelsDialog) {
        ManageNoteLabelsDialog(
            labels = uiState.allLabels,
            onDismiss = { showLabelsDialog = false },
            onCreateLabel = onCreateLabel,
            onRenameLabel = onRenameLabel,
            onDeleteLabel = onDeleteLabel
        )
    }

    if (showEmptyTrashConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashConfirm = false },
            title = { Text("Vaciar papelera de Notas") },
            text = { Text("Se borrarán definitivamente todas las notas de la papelera y sus archivos locales vinculados.") },
            confirmButton = {
                Button(
                    onClick = {
                        showEmptyTrashConfirm = false
                        onEmptyTrash()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Vaciar") }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyTrashConfirm = false }) { Text("Cancelar") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteCardItem(
    note: NoteModel,
    folders: List<NoteFolder>,
    labels: List<NoteLabel>,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val bgArgb = if (isDarkTheme) note.color.darkColorArgb else note.color.lightColorArgb
    val folderName = remember(folders, note.folderId) {
        note.folderId?.let { id -> folders.firstOrNull { it.id == id }?.name }
    }
    val noteLabels = remember(labels, note.labelIds) {
        note.labelIds.mapNotNull { id -> labels.firstOrNull { it.id == id } }
    }
    val snippet = note.previewSnippet(maxLines = 6)

    // Tarjeta limpia sin botón de tres puntos
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(bgArgb)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("note_card_${note.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (note.title.isNotBlank() || note.isPinned) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = note.title.ifBlank { note.effectiveTitle() },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (note.isPinned && !note.isTrashed && !note.isArchived) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Anclada",
                            tint = NexoOrange,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (snippet.isNotBlank()) {
                Text(
                    text = snippet,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (folderName != null || noteLabels.isNotEmpty() || note.isUnlocated) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (folderName != null) {
                        NoteMetaTag(text = folderName, isAccent = true)
                    }
                    if (note.isUnlocated) {
                        NoteMetaTag(text = "Sin ubicar", isAccent = false)
                    }
                    noteLabels.take(3).forEach { lbl ->
                        NoteMetaTag(text = lbl.name, isAccent = false)
                    }
                }
            }

            if (note.isTrashed) {
                val daysLeft = NotesRepository.daysRemainingInTrash(note.trashedAt)
                HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                Text(
                    text = if (daysLeft == 1) "Queda 1 día en papelera" else "Quedan $daysLeft días en papelera",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onRestore) {
                        Icon(Icons.Filled.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restaurar")
                    }
                    TextButton(onClick = onDeleteForever) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Eliminar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteMetaTag(text: String, isAccent: Boolean) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isAccent) NexoOrange.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (isAccent) NexoOrange else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotePhase1QuickDialog(
    initialNote: NoteModel?,
    folders: List<NoteFolder>,
    labels: List<NoteLabel>,
    onDismiss: () -> Unit,
    onSave: (String, String, NoteColorOption, String?, List<String>) -> Unit,
    onTogglePin: (() -> Unit)?,
    onToggleArchive: (() -> Unit)?,
    onMoveToTrash: (() -> Unit)?
) {
    var title by remember(initialNote?.id) { mutableStateOf(initialNote?.title.orEmpty()) }
    var body by remember(initialNote?.id) { mutableStateOf(initialNote?.body.orEmpty()) }
    var color by remember(initialNote?.id) { mutableStateOf(initialNote?.color ?: NoteColorOption.DEFAULT) }
    var folderId by remember(initialNote?.id) { mutableStateOf(initialNote?.folderId) }
    var labelIds by remember(initialNote?.id) { mutableStateOf(initialNote?.labelIds ?: emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(if (initialNote == null) "Nueva nota" else "Editar nota")
                if (initialNote != null) {
                    Row {
                        if (onTogglePin != null) {
                            IconButton(onClick = onTogglePin) {
                                Icon(
                                    Icons.Filled.PushPin,
                                    contentDescription = if (initialNote.isPinned) "Desanclar" else "Anclar",
                                    tint = if (initialNote.isPinned) NexoOrange else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (onToggleArchive != null) {
                            IconButton(onClick = onToggleArchive) {
                                Icon(
                                    if (initialNote.isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                    contentDescription = if (initialNote.isArchived) "Desarchivar" else "Archivar"
                                )
                            }
                        }
                        if (onMoveToTrash != null) {
                            IconButton(onClick = onMoveToTrash) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Mover a papelera",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Escribe tu nota…") },
                    minLines = 3,
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Color", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NoteColorOption.entries.forEach { option ->
                        val selected = option == color
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(option.lightColorArgb))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) NexoOrange else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { color = option },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(Icons.Filled.Check, null, tint = NexoOrange, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                if (folders.isNotEmpty()) {
                    Text("Carpeta", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = folderId == null,
                            onClick = { folderId = null },
                            label = { Text("Sin carpeta") }
                        )
                        folders.forEach { folder ->
                            FilterChip(
                                selected = folderId == folder.id,
                                onClick = { folderId = folder.id },
                                label = { Text(folder.name) }
                            )
                        }
                    }
                }
                if (labels.isNotEmpty()) {
                    Text("Etiquetas", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        labels.forEach { lbl ->
                            val selected = lbl.id in labelIds
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    labelIds = if (selected) labelIds - lbl.id else labelIds + lbl.id
                                },
                                label = { Text(lbl.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, body, color, folderId, labelIds) },
                enabled = title.isNotBlank() || body.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun ManageNoteFoldersDialog(
    folders: List<NoteFolder>,
    onDismiss: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var renamingFolder by remember { mutableStateOf<NoteFolder?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deletingFolder by remember { mutableStateOf<NoteFolder?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Carpetas de Notas") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Nueva carpeta") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onCreateFolder(newName)
                            newName = ""
                        },
                        enabled = newName.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                    ) { Text("Crear") }
                }
                if (folders.isEmpty()) {
                    Text(
                        text = "Aún no hay carpetas de notas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    folders.forEach { folder ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Folder, null, tint = NexoOrange, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = folder.name,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(onClick = {
                                renamingFolder = folder
                                renameText = folder.name
                            }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Renombrar carpeta")
                            }
                            IconButton(onClick = { deletingFolder = folder }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Borrar carpeta",
                                    tint = MaterialTheme.colorScheme.error
                                )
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

    renamingFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { renamingFolder = null },
            title = { Text("Renombrar carpeta") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Nuevo nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameFolder(folder.id, renameText)
                        renamingFolder = null
                    },
                    enabled = renameText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                ) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { renamingFolder = null }) { Text("Cancelar") }
            }
        )
    }

    deletingFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { deletingFolder = null },
            title = { Text("Borrar carpeta «${folder.name}»") },
            text = { Text("Se borrará solo la carpeta. Todas sus notas se conservarán intactas sin carpeta.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteFolder(folder.id)
                        deletingFolder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Borrar carpeta") }
            },
            dismissButton = {
                TextButton(onClick = { deletingFolder = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun ManageNoteLabelsDialog(
    labels: List<NoteLabel>,
    onDismiss: () -> Unit,
    onCreateLabel: (String) -> Unit,
    onRenameLabel: (String, String) -> Unit,
    onDeleteLabel: (String) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var renamingLabel by remember { mutableStateOf<NoteLabel?>(null) }
    var renameText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Etiquetas de Notas") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Nueva etiqueta") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onCreateLabel(newName)
                            newName = ""
                        },
                        enabled = newName.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                    ) { Text("Crear") }
                }
                if (labels.isEmpty()) {
                    Text(
                        text = "Aún no hay etiquetas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    labels.forEach { lbl ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Label,
                                null,
                                tint = NexoOrange,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = lbl.name,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(onClick = {
                                renamingLabel = lbl
                                renameText = lbl.name
                            }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Renombrar etiqueta")
                            }
                            IconButton(onClick = { onDeleteLabel(lbl.id) }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Borrar etiqueta",
                                    tint = MaterialTheme.colorScheme.error
                                )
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

    renamingLabel?.let { lbl ->
        AlertDialog(
            onDismissRequest = { renamingLabel = null },
            title = { Text("Renombrar etiqueta") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Nuevo nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameLabel(lbl.id, renameText)
                        renamingLabel = null
                    },
                    enabled = renameText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                ) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { renamingLabel = null }) { Text("Cancelar") }
            }
        )
    }
}
