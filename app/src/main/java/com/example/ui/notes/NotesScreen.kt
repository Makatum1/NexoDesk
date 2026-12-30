package com.example.ui.notes

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.notes.NotesRepository
import com.example.model.notes.NoteAttachmentKind
import com.example.model.notes.NoteBackgroundOption
import com.example.model.notes.NoteColorOption
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteLabel
import com.example.model.notes.NoteModel
import com.example.model.notes.NoteSection
import com.example.model.notes.NoteSortOrder
import com.example.model.notes.NoteType
import com.example.model.notes.NoteViewMode
import com.example.ui.theme.NexoOrange
import com.example.viewmodel.NotesUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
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
    onDeleteFolder: (String, Boolean) -> Unit,
    onCreateLabel: (String) -> Unit,
    onRenameLabel: (String, String) -> Unit,
    onDeleteLabel: (String) -> Unit,
    onOpenFolderContextMenu: (String) -> Unit = {},
    onDismissFolderContextMenu: () -> Unit = {},
    onReorderNotes: (List<String>) -> Unit = {},
    onSetPinnedBatch: (Set<String>, Boolean) -> Unit = { _, _ -> },
    onSetArchivedBatch: (Set<String>, Boolean) -> Unit = { _, _ -> },
    onMoveNotesToFolderBatch: (Set<String>, String?) -> Unit = { _, _ -> },
    onTrashNotesBatch: (Set<String>) -> Unit = {},
    onApplyAppearanceBatch: (Set<String>, NoteColorOption, NoteBackgroundOption) -> Unit = { _, _, _ -> },
    onApplyLabelsBatch: (Set<String>, List<String>) -> Unit = { _, _ -> },
    onDuplicateNotesBatch: (Set<String>) -> Unit = {},
    onRelocateSingleNote: (NoteModel) -> Unit = {},
    onSendSingleNote: (NoteModel) -> Unit = {},
    onEditNoteReminder: (NoteModel) -> Unit = {},
    onOpenFullEditor: ((NoteModel?, NoteType) -> Unit)? = null,
    onExportNotesBackup: () -> Unit = {},
    onImportNotesBackup: () -> Unit = {},
    recentDocuments: List<com.example.data.RecentDocumentEntry> = emptyList(),
    onSelectRecent: (com.example.data.RecentDocumentEntry) -> Unit = {},
    hasPrivatePin: Boolean = false,
    isPrivateUnlocked: Boolean = false,
    onSetupPrivatePinAndUnlock: (String) -> Unit = {},
    onVerifyPrivatePinAndUnlock: (String) -> Boolean = { false },
    onUnlockPrivateBiometric: () -> Unit = {}
) {
    var selectedIds by remember(uiState.section) { mutableStateOf<Set<String>>(emptySet()) }
    BackHandler(enabled = selectedIds.isNotEmpty()) { selectedIds = emptySet() }
    BackHandler(enabled = selectedIds.isEmpty() && uiState.selectedFolderId != null) {
        onFolderFilterChange(null)
    }
    BackHandler(enabled = selectedIds.isEmpty() && uiState.selectedFolderId == null, onBack = onBack)

    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showPrivatePinSetupDialog by remember { mutableStateOf(false) }
    var showPrivatePinUnlockDialog by remember { mutableStateOf(false) }

    val openFolderWithAuth: (NoteFolder) -> Unit = { folder ->
        if (!com.example.data.notes.NotesRepository.isPrivateFolder(folder) || isPrivateUnlocked) {
            onFolderFilterChange(folder.id)
        } else if (!hasPrivatePin) {
            showPrivatePinSetupDialog = true
        } else {
            com.example.ui.components.launchSystemBiometricPrompt(
                context = context,
                title = "Carpeta «Privadas»",
                subtitle = "Usa tu cara o huella para acceder",
                negativeLabel = "Usar PIN",
                onSuccess = onUnlockPrivateBiometric,
                onUsePin = { showPrivatePinUnlockDialog = true }
            )
        }
    }

    var showSearchBar by remember { mutableStateOf(false) }
    var showFoldersDialog by remember { mutableStateOf(false) }
    var showLabelsDialog by remember { mutableStateOf(false) }
    var showEmptyTrashConfirm by remember { mutableStateOf(false) }
    var showSelectionMenu by remember { mutableStateOf(false) }
    var showAppearanceDialog by remember { mutableStateOf(false) }
    var showMoveToFolderDialog by remember { mutableStateOf(false) }
    var showLabelsAssignDialog by remember { mutableStateOf(false) }
    var showBackupMenu by remember { mutableStateOf(false) }
    var localContextFolder by remember { mutableStateOf<NoteFolder?>(null) }
    var folderRenameTarget by remember { mutableStateOf<NoteFolder?>(null) }
    var folderDeleteTarget by remember { mutableStateOf<NoteFolder?>(null) }
    var editorTarget by remember { mutableStateOf<NoteModel?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }
    BackHandler(enabled = fabExpanded) { fabExpanded = false }

    val activeContextFolder = uiState.contextMenuFolder ?: localContextFolder
    val openFolderSheet: (NoteFolder) -> Unit = { folder ->
        localContextFolder = folder
        onOpenFolderContextMenu(folder.id)
    }
    val closeFolderSheet: () -> Unit = {
        localContextFolder = null
        onDismissFolderContextMenu()
    }

    // Estado de arrastrar y soltar (ordenar o mover a carpeta)
    var localNotesOrder by remember(uiState.visibleNotes) { mutableStateOf(uiState.visibleNotes) }
    var draggingNoteId by remember { mutableStateOf<String?>(null) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    var dragMoved by remember { mutableStateOf(false) }
    var didReorderDuringDrag by remember { mutableStateOf(false) }
    var hoveredFolderId by remember { mutableStateOf<String?>(null) }
    val folderChipBounds = remember { mutableMapOf<String, Rect>() }
    val noteCardBounds = remember { mutableMapOf<String, Rect>() }

    val selectedNotes = remember(uiState.visibleNotes, selectedIds) {
        uiState.visibleNotes.filter { it.id in selectedIds }
    }
    val selectionMode = selectedNotes.isNotEmpty()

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
        uiState.section != NoteSection.ACTIVE -> uiState.section.spanishLabel
        else -> "Notas Nexo"
    }
    val topSubtitle = when {
        selectedFolder != null -> "Notas Nexo / ${selectedFolder.name}"
        selectedLabel != null -> "Notas Nexo / ${selectedLabel.name}"
        uiState.onlyUnlocated -> "Notas Nexo / Sin ubicar"
        uiState.section != NoteSection.ACTIVE -> "Notas Nexo / ${uiState.section.spanishLabel}"
        else -> null
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            if (selectionMode) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = { selectedIds = emptySet() },
                            modifier = Modifier.testTag("notes_clear_selection_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancelar selección")
                        }
                    },
                    title = {
                        Text(
                            text = "${selectedNotes.size}",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("notes_selection_count")
                        )
                    },
                    actions = {
                        if (uiState.section == NoteSection.TRASH) {
                            IconButton(
                                onClick = {
                                    selectedNotes.forEach { onRestoreNote(it.id) }
                                    selectedIds = emptySet()
                                }
                            ) {
                                Icon(Icons.Filled.RestoreFromTrash, contentDescription = "Restaurar")
                            }
                            IconButton(
                                onClick = {
                                    selectedNotes.forEach { onDeleteNotePermanently(it.id) }
                                    selectedIds = emptySet()
                                }
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Eliminar definitivamente", tint = MaterialTheme.colorScheme.error)
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    onTrashNotesBatch(selectedIds)
                                    selectedIds = emptySet()
                                },
                                modifier = Modifier.size(40.dp).testTag("notes_sel_trash")
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Mover a papelera",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                            val allPinned = selectedNotes.all { it.isPinned }
                            IconButton(
                                onClick = {
                                    onSetPinnedBatch(selectedIds, !allPinned)
                                    selectedIds = emptySet()
                                },
                                modifier = Modifier.size(40.dp).testTag("notes_sel_pin")
                            ) {
                                Icon(
                                    Icons.Filled.PushPin,
                                    contentDescription = if (allPinned) "Desanclar" else "Anclar",
                                    tint = if (allPinned) NexoOrange else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (selectedNotes.size == 1) {
                                IconButton(
                                    onClick = {
                                        val single = selectedNotes.first()
                                        selectedIds = emptySet()
                                        onEditNoteReminder(single)
                                    },
                                    modifier = Modifier.size(40.dp).testTag("notes_sel_reminder")
                                ) {
                                    Icon(Icons.Filled.NotificationsNone, contentDescription = "Recordatorio")
                                }
                            }
                            IconButton(
                                onClick = { showAppearanceDialog = true },
                                modifier = Modifier.size(40.dp).testTag("notes_sel_color")
                            ) {
                                Icon(Icons.Filled.Palette, contentDescription = "Color y fondo")
                            }
                            IconButton(
                                onClick = { showLabelsAssignDialog = true },
                                modifier = Modifier.size(40.dp).testTag("notes_sel_labels")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Label, contentDescription = "Etiquetas")
                            }
                            Box {
                                IconButton(
                                    onClick = { showSelectionMenu = true },
                                    modifier = Modifier.size(40.dp).testTag("notes_sel_more")
                                ) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = "Más opciones")
                                }
                                DropdownMenu(
                                    expanded = showSelectionMenu,
                                    onDismissRequest = { showSelectionMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Mover a carpeta") },
                                        leadingIcon = { Icon(Icons.Filled.Folder, null) },
                                        onClick = {
                                            showSelectionMenu = false
                                            showMoveToFolderDialog = true
                                        }
                                    )
                                    if (selectedNotes.size == 1) {
                                        DropdownMenuItem(
                                            text = { Text("Cambiar ubicación") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, null) },
                                            onClick = {
                                                val single = selectedNotes.first()
                                                showSelectionMenu = false
                                                selectedIds = emptySet()
                                                onRelocateSingleNote(single)
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Hacer copia") },
                                        leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                                        onClick = {
                                            showSelectionMenu = false
                                            onDuplicateNotesBatch(selectedIds)
                                            selectedIds = emptySet()
                                        }
                                    )
                                    if (selectedNotes.size == 1) {
                                        DropdownMenuItem(
                                            text = { Text("Enviar") },
                                            leadingIcon = { Icon(Icons.Filled.Share, null) },
                                            onClick = {
                                                val single = selectedNotes.first()
                                                showSelectionMenu = false
                                                selectedIds = emptySet()
                                                onSendSingleNote(single)
                                            }
                                        )
                                    }
                                    val allArchived = selectedNotes.all { it.isArchived }
                                    DropdownMenuItem(
                                        text = { Text(if (allArchived) "Desarchivar" else "Archivar") },
                                        leadingIcon = {
                                            Icon(
                                                if (allArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                                null
                                            )
                                        },
                                        onClick = {
                                            showSelectionMenu = false
                                            onSetArchivedBatch(selectedIds, !allArchived)
                                            selectedIds = emptySet()
                                        }
                                    )
                                }
                            }
                        }
                    }
                )
            } else {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (uiState.selectedFolderId != null) {
                                    onFolderFilterChange(null)
                                } else {
                                    onBack()
                                }
                            },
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_nexo_note),
                                contentDescription = null,
                                tint = NexoOrange,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = topTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (topSubtitle != null) {
                                    Text(
                                        text = topSubtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        com.example.ui.components.RecentDocumentsActionButton(
                            recentDocuments = recentDocuments,
                            currentItemId = null,
                            currentItemKind = null,
                            accentColor = NexoOrange,
                            iconTint = MaterialTheme.colorScheme.onSurface,
                            testTag = "notes_recent_documents_button",
                            onSelectRecent = onSelectRecent
                        )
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
                        Box {
                            IconButton(
                                onClick = { showBackupMenu = true },
                                modifier = Modifier.testTag("notes_top_more_button")
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Más opciones de Notas")
                            }
                            DropdownMenu(
                                expanded = showBackupMenu,
                                onDismissRequest = { showBackupMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Carpetas de notas") },
                                    leadingIcon = { Icon(Icons.Filled.CreateNewFolder, null) },
                                    modifier = Modifier.testTag("notes_manage_folders_button"),
                                    onClick = {
                                        showBackupMenu = false
                                        showFoldersDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Etiquetas de notas") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Label, null) },
                                    modifier = Modifier.testTag("notes_manage_labels_button"),
                                    onClick = {
                                        showBackupMenu = false
                                        showLabelsDialog = true
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Exportar copia de seguridad (.nxbackup)") },
                                    leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                                    onClick = {
                                        showBackupMenu = false
                                        onExportNotesBackup()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Importar copia de seguridad (.nxbackup)") },
                                    leadingIcon = { Icon(Icons.Filled.FolderOpen, null) },
                                    onClick = {
                                        showBackupMenu = false
                                        onImportNotesBackup()
                                    }
                                )
                            }
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            if (uiState.section != NoteSection.TRASH && !selectionMode) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnimatedVisibility(visible = fabExpanded) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    fabExpanded = false
                                    if (onOpenFullEditor != null) {
                                        onOpenFullEditor(null, NoteType.CHECKLIST)
                                    } else {
                                        editorTarget = NoteModel(type = NoteType.CHECKLIST)
                                        isCreatingNew = true
                                    }
                                },
                                icon = { Icon(Icons.Filled.Checklist, contentDescription = null) },
                                text = { Text("Lista") },
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.testTag("notes_create_checklist")
                            )
                            ExtendedFloatingActionButton(
                                onClick = {
                                    fabExpanded = false
                                    if (onOpenFullEditor != null) {
                                        onOpenFullEditor(null, NoteType.TEXT)
                                    } else {
                                        editorTarget = null
                                        isCreatingNew = true
                                    }
                                },
                                icon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                text = { Text("Nota") },
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.testTag("notes_create_text")
                            )
                        }
                    }
                    FloatingActionButton(
                        onClick = { fabExpanded = !fabExpanded },
                        containerColor = NexoOrange,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("notes_create_fab")
                    ) {
                        Icon(
                            if (fabExpanded) Icons.Filled.Close else Icons.Filled.Add,
                            contentDescription = if (fabExpanded) "Cerrar menú" else "Nueva nota"
                        )
                    }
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

            // Breadcrumb navegable dentro de carpeta
            if (selectedFolder != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                        .testTag("notes_folder_breadcrumb")
                ) {
                    Text(
                        text = "Notas Nexo",
                        style = MaterialTheme.typography.labelLarge,
                        color = NexoOrange,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onFolderFilterChange(null) }
                    )
                    Text("/", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = selectedFolder.name,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Aviso al arrastrar sobre carpetas
            AnimatedVisibility(visible = draggingNoteId != null && dragMoved && uiState.allFolders.isNotEmpty()) {
                Surface(
                    color = NexoOrange.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (hoveredFolderId != null) {
                            val fname = uiState.allFolders.firstOrNull { it.id == hoveredFolderId }?.name.orEmpty()
                            "Suelta aquí para mover a «$fname»"
                        } else {
                            "Arrastra sobre una carpeta para mover o entre notas para ordenar"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = NexoOrange,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Etiquetas (solo filtros de etiqueta; las carpetas se muestran estilo Windows en el cuerpo)
            if (uiState.allLabels.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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

            if (uiState.searchQuery.isNotBlank() && uiState.selectedFolderId == null) {
                Text(
                    text = "Búsqueda en todas las notas (incluye notas dentro de carpetas)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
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

            val isRootActiveView = uiState.section == NoteSection.ACTIVE &&
                uiState.selectedFolderId == null &&
                uiState.selectedLabelId == null &&
                !uiState.onlyUnlocated &&
                uiState.searchQuery.isBlank()
            val pinnedRootNotes = remember(localNotesOrder, isRootActiveView) {
                if (isRootActiveView) localNotesOrder.filter { it.folderId == null && it.isPinned } else emptyList()
            }
            val unpinnedRootNotes = remember(localNotesOrder, isRootActiveView) {
                if (isRootActiveView) localNotesOrder.filter { it.folderId == null && !it.isPinned } else emptyList()
            }
            val showEmptyView = if (isRootActiveView) {
                pinnedRootNotes.isEmpty() && uiState.allFolders.isEmpty() && unpinnedRootNotes.isEmpty()
            } else {
                uiState.visibleNotes.isEmpty()
            }

            if (showEmptyView) {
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
                                uiState.selectedFolderId != null -> "Esta carpeta está vacía"
                                else -> "Aún no tienes notas"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (uiState.section == NoteSection.ACTIVE && uiState.searchQuery.isBlank() && !uiState.onlyUnlocated) {
                            Button(
                                onClick = {
                                    if (onOpenFullEditor != null) {
                                        onOpenFullEditor(null, NoteType.TEXT)
                                    } else {
                                        editorTarget = null
                                        isCreatingNew = true
                                    }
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
            } else {
                val canDragReorder = uiState.section == NoteSection.ACTIVE &&
                    uiState.sortOrder == NoteSortOrder.MANUAL &&
                    uiState.searchQuery.isBlank()

                val buildDraggableCard: @Composable (NoteModel, Float) -> Unit = { note, dragScale ->
                    val isBeingDragged = draggingNoteId == note.id
                    var cardCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    val openOrToggle: () -> Unit = {
                        if (selectionMode) {
                            selectedIds = if (note.id in selectedIds) {
                                selectedIds - note.id
                            } else {
                                selectedIds + note.id
                            }
                        } else if (!note.isTrashed) {
                            if (onOpenFullEditor != null) {
                                onOpenFullEditor(note, note.type)
                            } else {
                                editorTarget = note
                                isCreatingNew = false
                            }
                        }
                    }
                    val cardModifier = Modifier
                        .zIndex(if (isBeingDragged) 10f else 0f)
                        .graphicsLayer {
                            if (isBeingDragged && dragMoved) {
                                translationX = dragDelta.x
                                translationY = dragDelta.y
                                scaleX = dragScale
                                scaleY = dragScale
                                alpha = 0.94f
                            }
                        }
                        .onGloballyPositioned { coords ->
                            cardCoords = coords
                            noteCardBounds[note.id] = coords.boundsInRoot()
                        }
                        .keepCardGesture(
                            key1 = note.id,
                            key2 = Triple(localNotesOrder.size, canDragReorder, selectionMode),
                            enableDragAndLongPress = !note.isTrashed,
                            onTap = openOrToggle,
                            onDragStart = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                draggingNoteId = note.id
                                dragDelta = Offset.Zero
                                dragMoved = false
                                didReorderDuringDrag = false
                                hoveredFolderId = null
                            },
                            onDragMove = { localPos, amount, movedSlop ->
                                dragDelta += amount
                                dragMoved = movedSlop
                                if (movedSlop) {
                                    val c = cardCoords
                                    val fingerRoot = if (c != null && c.isAttached) {
                                        c.localToRoot(localPos)
                                    } else {
                                        Offset.Zero
                                    }
                                    val hitFolder = folderChipBounds.entries
                                        .firstOrNull { (_, r) -> r.contains(fingerRoot) }
                                        ?.key
                                    hoveredFolderId = hitFolder
                                    if (hitFolder == null && canDragReorder && !selectionMode) {
                                        val hitNoteId = noteCardBounds.entries
                                            .firstOrNull { (k, r) -> k != note.id && r.contains(fingerRoot) }
                                            ?.key
                                        if (hitNoteId != null) {
                                            val fromIdx = localNotesOrder.indexOfFirst { it.id == note.id }
                                            val toIdx = localNotesOrder.indexOfFirst { it.id == hitNoteId }
                                            if (fromIdx >= 0 && toIdx >= 0 &&
                                                localNotesOrder[fromIdx].isPinned == localNotesOrder[toIdx].isPinned
                                            ) {
                                                val updated = localNotesOrder.toMutableList()
                                                val itemMoved = updated.removeAt(fromIdx)
                                                updated.add(toIdx, itemMoved)
                                                localNotesOrder = updated
                                                didReorderDuringDrag = true
                                                dragDelta = Offset.Zero
                                            }
                                        }
                                    }
                                }
                            },
                            onDragEnd = { moved ->
                                val dropFolder = hoveredFolderId
                                val reordered = didReorderDuringDrag
                                val committedOrder = localNotesOrder.map { it.id }
                                draggingNoteId = null
                                dragDelta = Offset.Zero
                                dragMoved = false
                                didReorderDuringDrag = false
                                hoveredFolderId = null
                                when {
                                    !moved -> {
                                        selectedIds = if (note.id in selectedIds) {
                                            selectedIds - note.id
                                        } else {
                                            selectedIds + note.id
                                        }
                                    }
                                    dropFolder != null -> {
                                        localNotesOrder = uiState.visibleNotes
                                        onMoveNotesToFolderBatch(setOf(note.id), dropFolder)
                                    }
                                    reordered -> onReorderNotes(committedOrder)
                                }
                            },
                            onDragCancel = {
                                draggingNoteId = null
                                dragDelta = Offset.Zero
                                dragMoved = false
                                didReorderDuringDrag = false
                                hoveredFolderId = null
                                localNotesOrder = uiState.visibleNotes
                            }
                        )

                    NoteCardItem(
                        note = note,
                        folders = uiState.allFolders,
                        labels = uiState.allLabels,
                        isDarkTheme = isDarkTheme,
                        isSelected = note.id in selectedIds,
                        searchQuery = uiState.searchQuery,
                        externalModifier = cardModifier,
                        onRestore = { onRestoreNote(note.id) },
                        onDeleteForever = { onDeleteNotePermanently(note.id) }
                    )
                }

                if (uiState.viewMode == NoteViewMode.GRID) {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalItemSpacing = 10.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("notes_grid_view")
                    ) {
                        if (isRootActiveView) {
                            // 1. Notas ancladas sueltas
                            if (pinnedRootNotes.isNotEmpty()) {
                                item(key = "hdr_pinned_root", span = StaggeredGridItemSpan.FullLine) {
                                    NotesRootSectionHeader("Ancladas")
                                }
                                items(pinnedRootNotes, key = { it.id }) { note ->
                                    buildDraggableCard(note, 1.03f)
                                }
                            }
                            // 2. Carpetas estilo Windows (icono grande + nombre debajo)
                            if (uiState.allFolders.isNotEmpty()) {
                                item(key = "hdr_folders_root", span = StaggeredGridItemSpan.FullLine) {
                                    NotesRootSectionHeader("Carpetas")
                                }
                                item(key = "windows_folders_grid_block", span = StaggeredGridItemSpan.FullLine) {
                                    WindowsFoldersGridBlock(
                                        folders = uiState.allFolders,
                                        folderNoteCounts = uiState.folderNoteCounts,
                                        hoveredFolderId = hoveredFolderId,
                                        onFolderBoundsChanged = { id, rect -> folderChipBounds[id] = rect },
                                        onOpenFolder = openFolderWithAuth,
                                        onLongPressFolder = openFolderSheet
                                    )
                                }
                            }
                            // 3. Notas sin carpeta no ancladas
                            if (unpinnedRootNotes.isNotEmpty()) {
                                if (pinnedRootNotes.isNotEmpty() || uiState.allFolders.isNotEmpty()) {
                                    item(key = "hdr_other_root", span = StaggeredGridItemSpan.FullLine) {
                                        NotesRootSectionHeader("Otras notas")
                                    }
                                }
                                items(unpinnedRootNotes, key = { it.id }) { note ->
                                    buildDraggableCard(note, 1.03f)
                                }
                            }
                        } else {
                            items(localNotesOrder, key = { it.id }) { note ->
                                buildDraggableCard(note, 1.03f)
                            }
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
                        if (isRootActiveView) {
                            // 1. Notas ancladas sueltas
                            if (pinnedRootNotes.isNotEmpty()) {
                                item(key = "hdr_pinned_root_list") {
                                    NotesRootSectionHeader("Ancladas")
                                }
                                items(pinnedRootNotes, key = { it.id }) { note ->
                                    buildDraggableCard(note, 1.02f)
                                }
                            }
                            // 2. Carpetas estilo Windows en lista
                            if (uiState.allFolders.isNotEmpty()) {
                                item(key = "hdr_folders_root_list") {
                                    NotesRootSectionHeader("Carpetas")
                                }
                                items(uiState.allFolders, key = { "folder_${it.id}" }) { folder ->
                                    WindowsFolderListRow(
                                        folder = folder,
                                        noteCount = uiState.folderNoteCounts[folder.id] ?: 0,
                                        isDropHover = hoveredFolderId == folder.id,
                                        onBoundsChanged = { rect -> folderChipBounds[folder.id] = rect },
                                        onClick = { openFolderWithAuth(folder) },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            openFolderSheet(folder)
                                        }
                                    )
                                }
                            }
                            // 3. Notas sin carpeta no ancladas
                            if (unpinnedRootNotes.isNotEmpty()) {
                                if (pinnedRootNotes.isNotEmpty() || uiState.allFolders.isNotEmpty()) {
                                    item(key = "hdr_other_root_list") {
                                        NotesRootSectionHeader("Otras notas")
                                    }
                                }
                                items(unpinnedRootNotes, key = { it.id }) { note ->
                                    buildDraggableCard(note, 1.02f)
                                }
                            }
                        } else {
                            items(localNotesOrder, key = { it.id }) { note ->
                                buildDraggableCard(note, 1.02f)
                            }
                        }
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
            onDeleteFolder = { fid -> onDeleteFolder(fid, true) }
        )
    }

    activeContextFolder?.let { ctxFolder ->
        val noteCount = uiState.folderNoteCounts[ctxFolder.id] ?: 0
        val folderSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = closeFolderSheet,
            sheetState = folderSheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Folder,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(32.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ctxFolder.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (noteCount == 1) "1 nota" else "$noteCount notas",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            closeFolderSheet()
                            openFolderWithAuth(ctxFolder)
                        }
                        .padding(horizontal = 10.dp, vertical = 12.dp)
                        .testTag("folder_ctx_open")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = NexoOrange)
                    Text("Abrir carpeta", style = MaterialTheme.typography.bodyLarge)
                }
                if (com.example.data.notes.NotesRepository.isPrivateFolder(ctxFolder)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = NexoOrange)
                        Text(
                            "Carpeta protegida (no se puede renombrar ni borrar)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                closeFolderSheet()
                                folderRenameTarget = ctxFolder
                            }
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                            .testTag("folder_ctx_rename")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                        Text("Renombrar", style = MaterialTheme.typography.bodyLarge)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                closeFolderSheet()
                                folderDeleteTarget = ctxFolder
                            }
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                            .testTag("folder_ctx_delete")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text("Eliminar", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    folderRenameTarget?.let { target ->
        RenameNoteFolderDialog(
            folder = target,
            existingFolders = uiState.allFolders,
            onDismiss = { folderRenameTarget = null },
            onConfirm = { newName ->
                onRenameFolder(target.id, newName)
                folderRenameTarget = null
            }
        )
    }

    folderDeleteTarget?.let { target ->
        val count = uiState.folderNoteCounts[target.id] ?: 0
        DeleteNoteFolderConfirmDialog(
            folder = target,
            noteCount = count,
            onDismiss = { folderDeleteTarget = null },
            onMoveToRootAndDelete = {
                onDeleteFolder(target.id, true)
                folderDeleteTarget = null
            },
            onDeleteAll = {
                onDeleteFolder(target.id, false)
                folderDeleteTarget = null
            }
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

    if (showPrivatePinSetupDialog) {
        var pin1 by remember { mutableStateOf("") }
        var pin2 by remember { mutableStateOf("") }
        var setupError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPrivatePinSetupDialog = false },
            title = { Text("Crear PIN para «Privadas»") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Configura un PIN propio (mínimo 4 dígitos). La próxima vez podrás entrar con cara, huella o este PIN.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pin1,
                        onValueChange = {
                            if (it.length <= 8 && it.all(Char::isDigit)) {
                                pin1 = it
                                setupError = null
                            }
                        },
                        label = { Text("Nuevo PIN") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("private_pin_setup_1")
                    )
                    OutlinedTextField(
                        value = pin2,
                        onValueChange = {
                            if (it.length <= 8 && it.all(Char::isDigit)) {
                                pin2 = it
                                setupError = null
                            }
                        },
                        label = { Text("Repetir PIN") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("private_pin_setup_2")
                    )
                    setupError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            pin1.length < 4 -> setupError = "El PIN debe tener al menos 4 dígitos."
                            pin1 != pin2 -> setupError = "Los PIN no coinciden."
                            else -> {
                                showPrivatePinSetupDialog = false
                                onSetupPrivatePinAndUnlock(pin1)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                ) {
                    Text("Guardar y entrar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPrivatePinSetupDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showPrivatePinUnlockDialog) {
        var pinInput by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPrivatePinUnlockDialog = false },
            title = { Text("Desbloquear «Privadas»") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = {
                            if (it.length <= 8 && it.all(Char::isDigit)) {
                                pinInput = it
                                pinError = null
                            }
                        },
                        label = { Text("PIN de «Privadas»") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("private_pin_unlock_input")
                    )
                    pinError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(
                        onClick = {
                            showPrivatePinUnlockDialog = false
                            com.example.ui.components.launchSystemBiometricPrompt(
                                context = context,
                                title = "Carpeta «Privadas»",
                                subtitle = "Usa tu cara o huella para acceder",
                                negativeLabel = "Usar PIN",
                                onSuccess = onUnlockPrivateBiometric,
                                onUsePin = { showPrivatePinUnlockDialog = true }
                            )
                        }
                    ) {
                        Text("Usar cara o huella")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onVerifyPrivatePinAndUnlock(pinInput)) {
                            showPrivatePinUnlockDialog = false
                        } else {
                            pinError = "PIN incorrecto."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                ) {
                    Text("Desbloquear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPrivatePinUnlockDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showAppearanceDialog && selectedNotes.isNotEmpty()) {
        val seed = selectedNotes.first()
        NoteAppearancePickerDialog(
            initialColor = seed.color,
            initialBackground = seed.background,
            isDarkTheme = isDarkTheme,
            onDismiss = { showAppearanceDialog = false },
            onApply = { c, bg ->
                onApplyAppearanceBatch(selectedIds, c, bg)
                showAppearanceDialog = false
                selectedIds = emptySet()
            }
        )
    }

    if (showMoveToFolderDialog && selectedNotes.isNotEmpty()) {
        var inlineFolderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showMoveToFolderDialog = false },
            title = { Text("Mover a carpeta") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onMoveNotesToFolderBatch(selectedIds, null)
                                showMoveToFolderDialog = false
                                selectedIds = emptySet()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.FolderOpen, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Sin carpeta")
                        }
                    }
                    uiState.allFolders.forEach { folder ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onMoveNotesToFolderBatch(selectedIds, folder.id)
                                    showMoveToFolderDialog = false
                                    selectedIds = emptySet()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Folder, null, tint = NexoOrange)
                                Text(folder.name)
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = inlineFolderName,
                            onValueChange = { inlineFolderName = it },
                            label = { Text("Nueva carpeta") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onCreateFolder(inlineFolderName)
                                inlineFolderName = ""
                            },
                            enabled = inlineFolderName.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                        ) { Text("Crear") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoveToFolderDialog = false }) { Text("Cerrar") }
            }
        )
    }

    if (showLabelsAssignDialog && selectedNotes.isNotEmpty()) {
        val initialLabels = remember(selectedNotes) {
            selectedNotes.first().labelIds.toSet()
        }
        var workingLabels by remember(selectedNotes) { mutableStateOf(initialLabels) }
        AlertDialog(
            onDismissRequest = { showLabelsAssignDialog = false },
            title = { Text("Etiquetas de las notas seleccionadas") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (uiState.allLabels.isEmpty()) {
                        Text(
                            "Primero crea alguna etiqueta desde el icono superior.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.allLabels.forEach { lbl ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        workingLabels = if (lbl.id in workingLabels) {
                                            workingLabels - lbl.id
                                        } else {
                                            workingLabels + lbl.id
                                        }
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = lbl.id in workingLabels,
                                    onCheckedChange = { checked ->
                                        workingLabels = if (checked) {
                                            workingLabels + lbl.id
                                        } else {
                                            workingLabels - lbl.id
                                        }
                                    }
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(lbl.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onApplyLabelsBatch(selectedIds, workingLabels.toList())
                        showLabelsAssignDialog = false
                        selectedIds = emptySet()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                ) { Text("Aplicar") }
            },
            dismissButton = {
                TextButton(onClick = { showLabelsAssignDialog = false }) { Text("Cancelar") }
            }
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
    isSelected: Boolean = false,
    searchQuery: String = "",
    externalModifier: Modifier = Modifier,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val folderName = remember(folders, note.folderId) {
        note.folderId?.let { id -> folders.firstOrNull { it.id == id }?.name }
    }
    val noteLabels = remember(labels, note.labelIds) {
        note.labelIds.mapNotNull { id -> labels.firstOrNull { it.id == id } }
    }
    val snippet = note.previewSnippet(maxLines = 6)
    val photoCount = note.attachments.count {
        it.kind == NoteAttachmentKind.PHOTO || it.kind == NoteAttachmentKind.DRAWING
    }
    val audioCount = note.attachments.count { it.kind == NoteAttachmentKind.AUDIO }

    val borderStroke = if (isSelected) {
        BorderStroke(2.2.dp, NexoOrange)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    // Tarjeta limpia SIN botón de tres puntos
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = borderStroke,
        modifier = externalModifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .testTag("note_card_${note.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            NoteBackgroundSurfaceCanvas(
                colorOption = note.color,
                backgroundOption = note.background,
                isDarkTheme = isDarkTheme,
                modifier = Modifier.matchParentSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (note.title.isNotBlank() || note.isPinned || isSelected || note.type == NoteType.CHECKLIST) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (note.type == NoteType.CHECKLIST) {
                                Icon(
                                    imageVector = Icons.Filled.Checklist,
                                    contentDescription = null,
                                    tint = NexoOrange,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            val rawTitle = note.title.ifBlank { note.effectiveTitle() }
                            val highlightedTitle = remember(rawTitle, searchQuery) {
                                com.example.engine.notes.NotesSearchEngine.highlightMatches(rawTitle, searchQuery)
                            }
                            Text(
                                text = highlightedTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (note.isPinned && !note.isTrashed && !note.isArchived) {
                                Icon(
                                    imageVector = Icons.Filled.PushPin,
                                    contentDescription = "Anclada",
                                    tint = NexoOrange,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Seleccionada",
                                    tint = NexoOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (snippet.isNotBlank()) {
                    val contextualSnippet = remember(note, snippet, searchQuery) {
                        com.example.engine.notes.NotesSearchEngine.extractSnippetAroundFirstMatch(
                            note = note,
                            query = searchQuery,
                            defaultSnippet = snippet
                        )
                    }
                    val annotatedSnippet = remember(contextualSnippet, searchQuery) {
                        com.example.engine.notes.NotesSearchEngine.highlightMatches(contextualSnippet, searchQuery)
                    }
                    Text(
                        text = annotatedSnippet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (folderName != null || noteLabels.isNotEmpty() || note.isUnlocated ||
                    photoCount > 0 || audioCount > 0 || note.reminder?.enabled == true
                ) {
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
                        if (photoCount > 0) {
                            NoteMetaTag(text = "$photoCount img", isAccent = false)
                        }
                        if (audioCount > 0) {
                            NoteMetaTag(text = "$audioCount audio", isAccent = false)
                        }
                        if (note.reminder?.enabled == true) {
                            NoteMetaTag(text = "Recordatorio", isAccent = true)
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
                            if (com.example.data.notes.NotesRepository.isPrivateFolder(folder)) {
                                Icon(
                                    Icons.Filled.Lock,
                                    contentDescription = "Carpeta protegida",
                                    tint = NexoOrange,
                                    modifier = Modifier.padding(8.dp).size(18.dp)
                                )
                            } else {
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

@Composable
private fun NotesRootSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("notes_section_hdr_${title.lowercase()}")
    )
}

@Composable
private fun WindowsFoldersGridBlock(
    folders: List<NoteFolder>,
    folderNoteCounts: Map<String, Int>,
    hoveredFolderId: String?,
    onFolderBoundsChanged: (String, Rect) -> Unit,
    onOpenFolder: (NoteFolder) -> Unit,
    onLongPressFolder: (NoteFolder) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val rows = remember(folders) { folders.chunked(3) }
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        rows.forEach { rowFolders ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowFolders.forEach { folder ->
                    WindowsFolderGridItem(
                        folder = folder,
                        noteCount = folderNoteCounts[folder.id] ?: 0,
                        isDropHover = hoveredFolderId == folder.id,
                        onBoundsChanged = { rect -> onFolderBoundsChanged(folder.id, rect) },
                        onClick = { onOpenFolder(folder) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPressFolder(folder)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - rowFolders.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WindowsFolderGridItem(
    folder: NoteFolder,
    noteCount: Int,
    isDropHover: Boolean,
    onBoundsChanged: (Rect) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDropHover) {
            NexoOrange.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = if (isDropHover) {
            BorderStroke(2.dp, NexoOrange)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        },
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .onGloballyPositioned { coords -> onBoundsChanged(coords.boundsInRoot()) }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("notes_folder_item_${folder.id}")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = folder.name,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(64.dp)
                )
                if (com.example.data.notes.NotesRepository.isPrivateFolder(folder)) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Protegida",
                        tint = NexoOrange,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(22.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = folder.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            if (noteCount > 0) {
                Text(
                    text = if (noteCount == 1) "1 nota" else "$noteCount notas",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WindowsFolderListRow(
    folder: NoteFolder,
    noteCount: Int,
    isDropHover: Boolean,
    onBoundsChanged: (Rect) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDropHover) {
            NexoOrange.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            width = if (isDropHover) 2.dp else 1.dp,
            color = if (isDropHover) NexoOrange else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .onGloballyPositioned { coords -> onBoundsChanged(coords.boundsInRoot()) }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("notes_folder_item_${folder.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = folder.name,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(44.dp)
                )
                if (com.example.data.notes.NotesRepository.isPrivateFolder(folder)) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Protegida",
                        tint = NexoOrange,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(16.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (noteCount == 1) "1 nota" else "$noteCount notas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RenameNoteFolderDialog(
    folder: NoteFolder,
    existingFolders: List<NoteFolder>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var input by remember(folder.id) { mutableStateOf(folder.name) }
    val trimmed = input.trim()
    val hasInvalidChars = trimmed.contains(Regex("[\\\\/:*?\"<>|]"))
    val isDuplicate = existingFolders.any { it.id != folder.id && it.name.equals(trimmed, ignoreCase = true) }
    val errorMsg = when {
        trimmed.isEmpty() -> "El nombre no puede estar vacío"
        hasInvalidChars -> "No uses caracteres especiales (\\ / : * ? \" < > |)"
        isDuplicate -> "Ya existe una carpeta con ese nombre"
        else -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Renombrar carpeta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Nombre de la carpeta") },
                    singleLine = true,
                    isError = errorMsg != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_folder_input")
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(trimmed) },
                enabled = errorMsg == null,
                colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun DeleteNoteFolderConfirmDialog(
    folder: NoteFolder,
    noteCount: Int,
    onDismiss: () -> Unit,
    onMoveToRootAndDelete: () -> Unit,
    onDeleteAll: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Eliminar carpeta «${folder.name}»") },
        text = {
            Text(
                if (noteCount == 0) {
                    "¿Deseas eliminar esta carpeta vacía?"
                } else {
                    "Esta carpeta contiene $noteCount ${if (noteCount == 1) "nota" else "notas"}. ¿Quieres mover su contenido a la pantalla principal de Notas o eliminar todo?"
                }
            )
        },
        confirmButton = {
            if (noteCount == 0) {
                Button(
                    onClick = onMoveToRootAndDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Eliminar") }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDeleteAll) {
                        Text("Eliminar todo", color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = onMoveToRootAndDelete,
                        colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                    ) { Text("Mover a raíz") }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
