package com.example.ui.notes

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.model.notes.Note
import com.example.model.notes.NoteColor
import com.example.model.notes.NoteExternalFormat
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteSection
import com.example.model.notes.NoteSortOrder
import com.example.model.notes.NoteType
import com.example.model.notes.NotesDomainRules
import com.example.ui.components.DynamicMimeCreateDocumentContract
import com.example.ui.theme.NexoOrange
import com.example.viewmodel.NotesUiState
import java.io.File

@Composable
fun NotesScreen(
    uiState: NotesUiState,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectSection: (NoteSection) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onToggleLabelFilter: (String) -> Unit,
    onSortChange: (NoteSortOrder) -> Unit,
    onToggleGridView: () -> Unit,
    onOpenNote: (Note) -> Unit,
    onCreateNote: (NoteType, String?, Uri?, NoteExternalFormat?) -> Unit,
    onCreateImageNoteFromUri: (Uri, String?, Uri?, NoteExternalFormat?) -> Unit,
    allocateCameraTempFile: () -> File,
    onTogglePin: (Note) -> Unit,
    onChangeColor: (Note, NoteColor) -> Unit,
    onToggleArchive: (Note, Boolean) -> Unit,
    onMoveNoteToFolder: (Note, String?) -> Unit,
    onDuplicateNote: (Note) -> Unit,
    onMoveNoteToTrash: (Note) -> Unit,
    onRestoreNote: (Note) -> Unit,
    onDeleteNotePermanently: (Note) -> Unit,
    onEmptyTrashedNotes: () -> Unit,
    onMoveNoteStep: (String, Int) -> Unit,
    onReorderNotes: (List<String>) -> Unit,
    onCreateFolder: (String, String?) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onInspectFolderContents: (String, (Int, Int) -> Unit) -> Unit,
    onDeleteFolder: (String, Boolean) -> Unit,
    onCreateLabel: (String, NoteColor) -> Unit,
    onToggleLabelOnNote: (Note, String) -> Unit,
    onDeleteLabel: (String) -> Unit,
    onShareNote: (Note, Boolean, Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showSearchBar by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }

    var pendingCreateType by remember { mutableStateOf<NoteType?>(null) }
    var pendingExternalCreate by remember { mutableStateOf<Triple<NoteType, String?, NoteExternalFormat>?>(null) }
    var pendingImageTargetFolderId by remember { mutableStateOf<String?>(null) }
    var pendingImageExternalTarget by remember { mutableStateOf<Pair<Uri, NoteExternalFormat>?>(null) }
    var showImageSourceDialog by remember { mutableStateOf(false) }
    var pendingCameraTempFile by remember { mutableStateOf<File?>(null) }

    var colorTarget by remember { mutableStateOf<Note?>(null) }
    var labelTargetNote by remember { mutableStateOf<Note?>(null) }
    var showLabelsManager by remember { mutableStateOf(false) }
    var moveFolderTarget by remember { mutableStateOf<Note?>(null) }
    var shareTarget by remember { mutableStateOf<Note?>(null) }
    var permDeleteTarget by remember { mutableStateOf<Note?>(null) }
    var showEmptyTrashConfirm by remember { mutableStateOf(false) }

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var renameFolderTarget by remember { mutableStateOf<NoteFolder?>(null) }
    var deleteFolderPrompt by remember { mutableStateOf<Triple<NoteFolder, Int, Int>?>(null) }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        val extTarget = pendingImageExternalTarget
        pendingImageExternalTarget = null
        if (uri != null) {
            onCreateImageNoteFromUri(uri, pendingImageTargetFolderId, extTarget?.first, extTarget?.second)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraTempFile
        pendingCameraTempFile = null
        val extTarget = pendingImageExternalTarget
        pendingImageExternalTarget = null
        if (success && file != null && file.exists() && file.length() > 0L) {
            onCreateImageNoteFromUri(Uri.fromFile(file), pendingImageTargetFolderId, extTarget?.first, extTarget?.second)
        }
    }

    val createExternalNoteLauncher = rememberLauncherForActivityResult(
        contract = DynamicMimeCreateDocumentContract()
    ) { pickedUri ->
        val pending = pendingExternalCreate
        pendingExternalCreate = null
        if (pending == null) return@rememberLauncherForActivityResult
        if (pickedUri == null) {
            onShowMessage("Selección en Archivos cancelada")
            return@rememberLauncherForActivityResult
        }
        val (noteType, folderId, chosenFormat) = pending
        if (noteType == NoteType.IMAGE) {
            pendingImageTargetFolderId = folderId
            pendingImageExternalTarget = pickedUri to chosenFormat
            showImageSourceDialog = true
        } else {
            onCreateNote(noteType, folderId, pickedUri, chosenFormat)
        }
    }

    BackHandler {
        when {
            fabExpanded -> fabExpanded = false
            showSearchBar -> {
                showSearchBar = false
                onSearchChange("")
            }
            else -> onBack()
        }
    }

    val headerTitle = when (uiState.section) {
        NoteSection.ARCHIVED -> NotesDomainRules.ARCHIVED_FOLDER_LABEL
        NoteSection.TRASH -> "Papelera de notas"
        NoteSection.ACTIVE -> {
            if (uiState.activeFolderId != null) {
                uiState.breadcrumb.lastOrNull()?.name ?: "Notas"
            } else {
                "Notas"
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            NotesTopBar(
                title = headerTitle,
                isGridView = uiState.isGridView,
                showSearchBar = showSearchBar,
                currentSortOrder = uiState.sortOrder,
                onBack = {
                    if (showSearchBar) {
                        showSearchBar = false
                        onSearchChange("")
                    } else {
                        onBack()
                    }
                },
                onToggleSearch = {
                    showSearchBar = !showSearchBar
                    if (!showSearchBar) onSearchChange("")
                },
                onToggleGridView = onToggleGridView,
                onSortChange = onSortChange,
                onManageLabels = { showLabelsManager = true }
            )
        },
        floatingActionButton = {
            if (uiState.section != NoteSection.TRASH) {
                NotesFabSpeedDial(
                    expanded = fabExpanded,
                    onToggleExpanded = { fabExpanded = !fabExpanded },
                    onSelectCreateType = { chosenType ->
                        fabExpanded = false
                        pendingCreateType = chosenType
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NotesMainContent(
                uiState = uiState,
                isDarkTheme = isDarkTheme,
                showSearchBar = showSearchBar,
                onSearchChange = onSearchChange,
                onSelectSection = onSelectSection,
                onSelectFolder = onSelectFolder,
                onToggleLabelFilter = onToggleLabelFilter,
                onOpenFolderCreate = { showCreateFolderDialog = true },
                onRenameFolder = { renameFolderTarget = it },
                onRequestDeleteFolder = { folder ->
                    onInspectFolderContents(folder.id) { notesCnt, subCnt ->
                        deleteFolderPrompt = Triple(folder, notesCnt, subCnt)
                    }
                },
                onRequestEmptyTrash = { showEmptyTrashConfirm = true },
                onOpenNote = onOpenNote,
                onTogglePin = onTogglePin,
                onChangeColor = { colorTarget = it },
                onEditLabels = { labelTargetNote = it },
                onMoveToFolder = { moveFolderTarget = it },
                onToggleArchive = onToggleArchive,
                onDuplicateNote = onDuplicateNote,
                onShareNote = { shareTarget = it },
                onMoveNoteStep = onMoveNoteStep,
                onReorderNotes = onReorderNotes,
                onMoveNoteToTrash = onMoveNoteToTrash,
                onRestoreNote = onRestoreNote,
                onPermDeleteNote = { permDeleteTarget = it }
            )

            if (fabExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f))
                        .clickable { fabExpanded = false }
                )
            }
        }
    }

    pendingCreateType?.let { chosenType ->
        NoteFolderPickerDialog(
            title = "Guardar «${chosenType.spanishLabel}» en…",
            subtitle = "Elige una carpeta de NexoDesk o guárdala en tu almacenamiento con la app de Archivos.",
            confirmLabel = "Crear en NexoDesk",
            folders = uiState.folders,
            initialSelectedFolderId = uiState.activeFolderId,
            externalSaveNoteType = chosenType,
            onDismiss = { pendingCreateType = null },
            onCreateInlineFolder = { name, parentId -> onCreateFolder(name, parentId) },
            onPickDeviceStorage = { chosenInternalFolderId, chosenFormat, suggestedName ->
                pendingCreateType = null
                pendingExternalCreate = Triple(chosenType, chosenInternalFolderId, chosenFormat)
                runCatching {
                    createExternalNoteLauncher.launch(chosenFormat.mimeType to suggestedName)
                }.onFailure {
                    pendingExternalCreate = null
                    onShowMessage("No se pudo abrir la aplicación de Archivos en este dispositivo.")
                }
            },
            onConfirm = { chosenFolderId ->
                pendingCreateType = null
                if (chosenType == NoteType.IMAGE) {
                    pendingImageTargetFolderId = chosenFolderId
                    pendingImageExternalTarget = null
                    showImageSourceDialog = true
                } else {
                    onCreateNote(chosenType, chosenFolderId, null, null)
                }
            }
        )
    }

    if (showImageSourceDialog) {
        NoteImageSourceDialog(
            onDismiss = {
                showImageSourceDialog = false
                pendingImageExternalTarget = null
            },
            onPickFromCamera = {
                showImageSourceDialog = false
                runCatching {
                    val tempFile = allocateCameraTempFile()
                    pendingCameraTempFile = tempFile
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
                    cameraLauncher.launch(uri)
                }.onFailure {
                    onShowMessage("No se pudo abrir la cámara en este dispositivo.")
                }
            },
            onPickFromGallery = {
                showImageSourceDialog = false
                galleryPicker.launch("image/*")
            }
        )
    }

    colorTarget?.let { target ->
        NoteColorPickerDialog(
            currentColor = target.color,
            isDarkTheme = isDarkTheme,
            onDismiss = { colorTarget = null },
            onSelectColor = { picked -> onChangeColor(target, picked) }
        )
    }

    val activeLabelDialogIds = labelTargetNote?.id?.let { tid ->
        uiState.visibleNotes.firstOrNull { it.id == tid }?.labelIds ?: labelTargetNote?.labelIds
    }
    if (labelTargetNote != null || showLabelsManager) {
        NoteLabelsDialog(
            allLabels = uiState.labels,
            selectedLabelIds = activeLabelDialogIds,
            onToggleLabel = labelTargetNote?.let { target ->
                { lid -> onToggleLabelOnNote(target, lid) }
            },
            onCreateLabel = onCreateLabel,
            onDeleteLabel = onDeleteLabel,
            onDismiss = {
                labelTargetNote = null
                showLabelsManager = false
            }
        )
    }

    moveFolderTarget?.let { note ->
        NoteFolderPickerDialog(
            title = "Mover nota a carpeta",
            subtitle = "Selecciona la nueva ubicación para «${note.effectiveTitle()}».",
            confirmLabel = "Mover aquí",
            folders = uiState.folders,
            initialSelectedFolderId = note.folderId,
            onDismiss = { moveFolderTarget = null },
            onCreateInlineFolder = { name, parentId -> onCreateFolder(name, parentId) },
            onConfirm = { targetFolderId ->
                moveFolderTarget = null
                onMoveNoteToFolder(note, targetFolderId)
            }
        )
    }

    shareTarget?.let { note ->
        NoteShareOptionsDialog(
            noteTitle = note.effectiveTitle(),
            onDismiss = { shareTarget = null },
            onShareAsText = {
                shareTarget = null
                onShareNote(note, false, false)
            },
            onShareAsTxtFile = {
                shareTarget = null
                onShareNote(note, true, false)
            },
            onShareAsMarkdownFile = {
                shareTarget = null
                onShareNote(note, true, true)
            }
        )
    }

    permDeleteTarget?.let { note ->
        NotePermanentDeleteDialog(
            noteTitle = note.effectiveTitle(),
            onConfirm = {
                permDeleteTarget = null
                onDeleteNotePermanently(note)
            },
            onDismiss = { permDeleteTarget = null }
        )
    }

    if (showEmptyTrashConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashConfirm = false },
            icon = { Icon(Icons.Filled.DeleteForever, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Vaciar papelera de notas") },
            text = { Text("Se eliminarán definitivamente ${uiState.trashedCount} notas de la papelera.") },
            confirmButton = {
                Button(
                    onClick = {
                        showEmptyTrashConfirm = false
                        onEmptyTrashedNotes()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Vaciar") }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyTrashConfirm = false }) { Text("Cancelar") }
            }
        )
    }

    if (showCreateFolderDialog) {
        val currentPath = if (uiState.activeFolderId == null) {
            NotesDomainRules.ROOT_FOLDER_LABEL
        } else {
            NotesDomainRules.formatFolderPath(uiState.activeFolderId, uiState.folders)
        }
        CreateOrRenameNoteFolderDialog(
            dialogTitle = "Nueva carpeta de notas",
            initialName = "",
            parentPath = currentPath,
            existingFolders = uiState.folders,
            parentId = uiState.activeFolderId,
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { cleanName ->
                showCreateFolderDialog = false
                onCreateFolder(cleanName, uiState.activeFolderId)
            }
        )
    }

    renameFolderTarget?.let { folder ->
        CreateOrRenameNoteFolderDialog(
            dialogTitle = "Renombrar carpeta",
            initialName = folder.name,
            parentPath = NotesDomainRules.formatFolderPath(folder.parentId, uiState.folders),
            existingFolders = uiState.folders,
            parentId = folder.parentId,
            ignoreFolderId = folder.id,
            onDismiss = { renameFolderTarget = null },
            onConfirm = { cleanName ->
                renameFolderTarget = null
                onRenameFolder(folder.id, cleanName)
            }
        )
    }

    deleteFolderPrompt?.let { (folder, nCount, sCount) ->
        DeleteNoteFolderConfirmDialog(
            folder = folder,
            notesCount = nCount,
            subfoldersCount = sCount,
            onDismiss = { deleteFolderPrompt = null },
            onDeleteMovingToRoot = {
                deleteFolderPrompt = null
                onDeleteFolder(folder.id, true)
            }
        )
    }
}

@Composable
private fun NotesMainContent(
    uiState: NotesUiState,
    isDarkTheme: Boolean,
    showSearchBar: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectSection: (NoteSection) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onToggleLabelFilter: (String) -> Unit,
    onOpenFolderCreate: () -> Unit,
    onRenameFolder: (NoteFolder) -> Unit,
    onRequestDeleteFolder: (NoteFolder) -> Unit,
    onRequestEmptyTrash: () -> Unit,
    onOpenNote: (Note) -> Unit,
    onTogglePin: (Note) -> Unit,
    onChangeColor: (Note) -> Unit,
    onEditLabels: (Note) -> Unit,
    onMoveToFolder: (Note) -> Unit,
    onToggleArchive: (Note, Boolean) -> Unit,
    onDuplicateNote: (Note) -> Unit,
    onShareNote: (Note) -> Unit,
    onMoveNoteStep: (String, Int) -> Unit,
    onReorderNotes: (List<String>) -> Unit,
    onMoveNoteToTrash: (Note) -> Unit,
    onRestoreNote: (Note) -> Unit,
    onPermDeleteNote: (Note) -> Unit
) {
    val labelsById = remember(uiState.labels) { uiState.labels.associateBy { it.id } }

    Column(modifier = Modifier.fillMaxSize()) {
        NotesSearchBar(
            query = uiState.searchQuery,
            visible = showSearchBar,
            onQueryChange = onSearchChange
        )
        NotesSectionAndLabelStrip(
            activeSection = uiState.section,
            activeLabelId = uiState.activeLabelId,
            allCount = uiState.allActiveNotesCount,
            archivedCount = uiState.archivedCount,
            trashedCount = uiState.trashedCount,
            labels = uiState.labels,
            onSelectSection = onSelectSection,
            onToggleLabelFilter = onToggleLabelFilter
        )
        if (uiState.section == NoteSection.ACTIVE) {
            NotesFolderBreadcrumbRow(
                breadcrumb = uiState.breadcrumb,
                onSelectFolder = onSelectFolder
            )
            if (uiState.searchQuery.isBlank() && uiState.activeLabelId == null) {
                NotesSubfoldersCarousel(
                    isAtRoot = uiState.activeFolderId == null,
                    archivedCount = uiState.archivedCount,
                    folders = uiState.childFoldersOfActive,
                    noteCountsByFolder = uiState.noteCountsByFolder,
                    onOpenArchived = { onSelectSection(NoteSection.ARCHIVED) },
                    onOpenFolder = { onSelectFolder(it.id) },
                    onRenameFolder = onRenameFolder,
                    onDeleteFolder = onRequestDeleteFolder,
                    onCreateFolder = onOpenFolderCreate
                )
            }
        }
        if (uiState.section == NoteSection.TRASH && uiState.visibleNotes.isNotEmpty()) {
            NotesTrashBanner(onEmptyTrash = onRequestEmptyTrash)
        }
        NotesItemsViewport(
            uiState = uiState,
            labelsById = labelsById,
            isDarkTheme = isDarkTheme,
            onOpenNote = onOpenNote,
            onTogglePin = onTogglePin,
            onChangeColor = onChangeColor,
            onEditLabels = onEditLabels,
            onMoveToFolder = onMoveToFolder,
            onToggleArchive = onToggleArchive,
            onDuplicateNote = onDuplicateNote,
            onShareNote = onShareNote,
            onMoveNoteStep = onMoveNoteStep,
            onReorderNotes = onReorderNotes,
            onMoveNoteToTrash = onMoveNoteToTrash,
            onRestoreNote = onRestoreNote,
            onPermDeleteNote = onPermDeleteNote
        )
    }
}

@Composable
private fun NotesSubfoldersCarousel(
    isAtRoot: Boolean,
    archivedCount: Int,
    folders: List<NoteFolder>,
    noteCountsByFolder: Map<String, Int>,
    onOpenArchived: () -> Unit,
    onOpenFolder: (NoteFolder) -> Unit,
    onRenameFolder: (NoteFolder) -> Unit,
    onDeleteFolder: (NoteFolder) -> Unit,
    onCreateFolder: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isAtRoot) {
            FixedArchivedNoteFolderCard(
                archivedCount = archivedCount,
                onOpen = onOpenArchived
            )
        }
        folders.forEach { folder ->
            NoteFolderCard(
                folder = folder,
                notesCount = noteCountsByFolder[folder.id] ?: 0,
                onOpen = { onOpenFolder(folder) },
                onRename = { onRenameFolder(folder) },
                onDelete = { onDeleteFolder(folder) }
            )
        }
        CreateNoteFolderTile(
            label = if (isAtRoot) "Nueva carpeta" else "Nueva subcarpeta",
            onClick = onCreateFolder
        )
    }
}

@Composable
private fun NotesTrashBanner(onEmptyTrash: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Mantén pulsada una nota para restaurarla o borrarla", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onEmptyTrash) {
                Text("Vaciar", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun NotesItemsViewport(
    uiState: NotesUiState,
    labelsById: Map<String, com.example.model.notes.NoteLabel>,
    isDarkTheme: Boolean,
    onOpenNote: (Note) -> Unit,
    onTogglePin: (Note) -> Unit,
    onChangeColor: (Note) -> Unit,
    onEditLabels: (Note) -> Unit,
    onMoveToFolder: (Note) -> Unit,
    onToggleArchive: (Note, Boolean) -> Unit,
    onDuplicateNote: (Note) -> Unit,
    onShareNote: (Note) -> Unit,
    onMoveNoteStep: (String, Int) -> Unit,
    onReorderNotes: (List<String>) -> Unit,
    onMoveNoteToTrash: (Note) -> Unit,
    onRestoreNote: (Note) -> Unit,
    onPermDeleteNote: (Note) -> Unit
) {
    if (uiState.visibleNotes.isEmpty()) {
        NotesEmptyState(uiState = uiState)
        return
    }
    val showReorder = uiState.sortOrder == NoteSortOrder.MANUAL

    if (uiState.isGridView) {
        NotesGridBody(
            notes = uiState.visibleNotes,
            labelsById = labelsById,
            folders = uiState.folders,
            isDarkTheme = isDarkTheme,
            showReorder = showReorder,
            onOpenNote = onOpenNote,
            onTogglePin = onTogglePin,
            onChangeColor = onChangeColor,
            onEditLabels = onEditLabels,
            onMoveToFolder = onMoveToFolder,
            onToggleArchive = onToggleArchive,
            onDuplicateNote = onDuplicateNote,
            onShareNote = onShareNote,
            onMoveNoteStep = onMoveNoteStep,
            onMoveNoteToTrash = onMoveNoteToTrash,
            onRestoreNote = onRestoreNote,
            onPermDeleteNote = onPermDeleteNote
        )
    } else {
        NotesListBody(
            notes = uiState.visibleNotes,
            labelsById = labelsById,
            folders = uiState.folders,
            isDarkTheme = isDarkTheme,
            showReorder = showReorder,
            onOpenNote = onOpenNote,
            onTogglePin = onTogglePin,
            onChangeColor = onChangeColor,
            onEditLabels = onEditLabels,
            onMoveToFolder = onMoveToFolder,
            onToggleArchive = onToggleArchive,
            onDuplicateNote = onDuplicateNote,
            onShareNote = onShareNote,
            onMoveNoteStep = onMoveNoteStep,
            onReorderNotes = onReorderNotes,
            onMoveNoteToTrash = onMoveNoteToTrash,
            onRestoreNote = onRestoreNote,
            onPermDeleteNote = onPermDeleteNote
        )
    }
}

@Composable
private fun NotesGridBody(
    notes: List<Note>,
    labelsById: Map<String, com.example.model.notes.NoteLabel>,
    folders: List<NoteFolder>,
    isDarkTheme: Boolean,
    showReorder: Boolean,
    onOpenNote: (Note) -> Unit,
    onTogglePin: (Note) -> Unit,
    onChangeColor: (Note) -> Unit,
    onEditLabels: (Note) -> Unit,
    onMoveToFolder: (Note) -> Unit,
    onToggleArchive: (Note, Boolean) -> Unit,
    onDuplicateNote: (Note) -> Unit,
    onShareNote: (Note) -> Unit,
    onMoveNoteStep: (String, Int) -> Unit,
    onMoveNoteToTrash: (Note) -> Unit,
    onRestoreNote: (Note) -> Unit,
    onPermDeleteNote: (Note) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("notes_grid_2col")
    ) {
        gridItemsIndexed(notes, key = { _, item -> item.id }) { _, note ->
            NoteGridCard(
                note = note,
                labelsById = labelsById,
                folders = folders,
                isDarkTheme = isDarkTheme,
                showReorderButtons = showReorder,
                onClick = { onOpenNote(note) },
                onTogglePin = { onTogglePin(note) },
                onChangeColor = { onChangeColor(note) },
                onEditLabels = { onEditLabels(note) },
                onMoveToFolder = { onMoveToFolder(note) },
                onToggleArchive = { onToggleArchive(note, !note.isArchived) },
                onDuplicate = { onDuplicateNote(note) },
                onShare = { onShareNote(note) },
                onMoveUp = { onMoveNoteStep(note.id, -1) },
                onMoveDown = { onMoveNoteStep(note.id, +1) },
                onTrashOrDelete = { if (note.isTrashed) onPermDeleteNote(note) else onMoveNoteToTrash(note) },
                onRestore = { onRestoreNote(note) }
            )
        }
    }
}

@Composable
private fun NotesListBody(
    notes: List<Note>,
    labelsById: Map<String, com.example.model.notes.NoteLabel>,
    folders: List<NoteFolder>,
    isDarkTheme: Boolean,
    showReorder: Boolean,
    onOpenNote: (Note) -> Unit,
    onTogglePin: (Note) -> Unit,
    onChangeColor: (Note) -> Unit,
    onEditLabels: (Note) -> Unit,
    onMoveToFolder: (Note) -> Unit,
    onToggleArchive: (Note, Boolean) -> Unit,
    onDuplicateNote: (Note) -> Unit,
    onShareNote: (Note) -> Unit,
    onMoveNoteStep: (String, Int) -> Unit,
    onReorderNotes: (List<String>) -> Unit,
    onMoveNoteToTrash: (Note) -> Unit,
    onRestoreNote: (Note) -> Unit,
    onPermDeleteNote: (Note) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("notes_list_column")
    ) {
        itemsIndexed(notes, key = { _, item -> item.id }) { idx, note ->
            val dragMod = if (showReorder) {
                Modifier
                    .graphicsLayer {
                        if (draggedId == note.id) {
                            translationY = dragOffsetY
                            scaleX = 1.02f
                            scaleY = 1.02f
                        }
                    }
                    .pointerInput(note.id, notes.size) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                draggedId = note.id
                                dragOffsetY = 0f
                            },
                            onDragCancel = {
                                draggedId = null
                                dragOffsetY = 0f
                            },
                            onDragEnd = {
                                val steps = (dragOffsetY / 150f).toInt()
                                if (steps != 0) {
                                    val target = (idx + steps).coerceIn(0, notes.lastIndex)
                                    val mutable = notes.map { it.id }.toMutableList()
                                    val moved = mutable.removeAt(idx)
                                    mutable.add(target, moved)
                                    onReorderNotes(mutable)
                                }
                                draggedId = null
                                dragOffsetY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetY += dragAmount.y
                            }
                        )
                    }
            } else Modifier

            Box(modifier = dragMod) {
                NoteListRow(
                    note = note,
                    labelsById = labelsById,
                    folders = folders,
                    isDarkTheme = isDarkTheme,
                    showReorderButtons = showReorder,
                    onClick = { onOpenNote(note) },
                    onTogglePin = { onTogglePin(note) },
                    onChangeColor = { onChangeColor(note) },
                    onEditLabels = { onEditLabels(note) },
                    onMoveToFolder = { onMoveToFolder(note) },
                    onToggleArchive = { onToggleArchive(note, !note.isArchived) },
                    onDuplicate = { onDuplicateNote(note) },
                    onShare = { onShareNote(note) },
                    onMoveUp = { onMoveNoteStep(note.id, -1) },
                    onMoveDown = { onMoveNoteStep(note.id, +1) },
                    onTrashOrDelete = { if (note.isTrashed) onPermDeleteNote(note) else onMoveNoteToTrash(note) },
                    onRestore = { onRestoreNote(note) }
                )
            }
        }
    }
}

@Composable
private fun NotesEmptyState(uiState: NotesUiState) {
    val msg = when {
        uiState.searchQuery.isNotBlank() -> "No hay notas que coincidan con tu búsqueda."
        uiState.section == NoteSection.ARCHIVED -> "Tu carpeta Archivadas está vacía."
        uiState.section == NoteSection.TRASH -> "No hay notas en la papelera."
        uiState.activeFolderId != null -> "No hay notas en esta carpeta. Pulsa + para crear una."
        else -> "Aún no tienes notas. Pulsa + para crear una nota de texto, lista, dibujo, imagen o voz."
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = NexoOrange.copy(alpha = 0.14f),
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.Notes, null, tint = NexoOrange, modifier = Modifier.size(34.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Vista de Notas",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = msg,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
