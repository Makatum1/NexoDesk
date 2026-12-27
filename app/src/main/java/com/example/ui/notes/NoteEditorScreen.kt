package com.example.ui.notes

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.model.EsFormat
import com.example.model.notes.Note
import com.example.model.notes.NoteChecklistItem
import com.example.model.notes.NoteColor
import com.example.model.notes.NoteDrawingPoint
import com.example.model.notes.NoteDrawingStroke
import com.example.model.notes.NoteExternalFormat
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteLabel
import com.example.model.notes.NoteType
import com.example.model.notes.NotesDomainRules
import com.example.ui.components.DynamicMimeCreateDocumentContract
import com.example.ui.theme.NexoOrange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Composable
fun NoteEditorScreen(
    note: Note,
    folders: List<NoteFolder>,
    labels: List<NoteLabel>,
    isDarkTheme: Boolean,
    onSave: (Note, Boolean) -> Unit,
    onDiscardBlank: (Note) -> Unit,
    onBack: () -> Unit,
    onTogglePin: (Note) -> Unit,
    onToggleArchive: (Note, Boolean) -> Unit,
    onShare: (Note, Boolean, Boolean) -> Unit,
    onMoveToFolder: (Note, String?) -> Unit,
    onDuplicate: (Note) -> Unit,
    onMoveToTrash: (Note) -> Unit,
    onRestore: (Note) -> Unit,
    onDeletePermanently: (Note) -> Unit,
    onCreateLabel: (String, NoteColor) -> Unit,
    onDeleteLabel: (String) -> Unit,
    onCreateFolder: (String, String?) -> Unit,
    onLinkExternalUri: (Note, Uri, NoteExternalFormat) -> Unit = { _, _, _ -> },
    onUnlinkExternalUri: (Note) -> Unit = {},
    onRenderDrawingPng: suspend (List<NoteDrawingStroke>, String?) -> String?,
    onImportImageUri: suspend (Uri) -> Unit,
    allocateCameraTempFile: () -> File,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var draftTitle by remember(note.id) { mutableStateOf(note.title) }
    var draftBody by remember(note.id) { mutableStateOf(note.body) }
    var draftChecklist by remember(note.id) { mutableStateOf(note.checklistItems) }
    var draftType by remember(note.id) { mutableStateOf(note.noteType) }
    var draftColor by remember(note.id) { mutableStateOf(note.color) }
    var draftLabelIds by remember(note.id) { mutableStateOf(note.labelIds) }
    var draftFolderId by remember(note.id) { mutableStateOf(note.folderId) }
    var draftStrokes by remember(note.id) { mutableStateOf(note.drawingStrokes) }
    var draftAttachmentPath by remember(note.id, note.attachmentPath) { mutableStateOf(note.attachmentPath) }
    var draftExternalUri by remember(note.id, note.externalUri) { mutableStateOf(note.externalUri) }
    var draftExternalFormat by remember(note.id, note.externalFormat) { mutableStateOf(note.externalFormat) }
    var draftExternalDisplayName by remember(note.id, note.externalDisplayName) { mutableStateOf(note.externalDisplayName) }
    var draftPinned by remember(note.id, note.isPinned) { mutableStateOf(note.isPinned) }
    var draftArchived by remember(note.id, note.isArchived) { mutableStateOf(note.isArchived) }
    var isDirty by remember(note.id) { mutableStateOf(false) }
    var lastSavedAt by remember(note.id) { mutableStateOf(note.updatedAt) }

    var showUnsavedDialog by remember { mutableStateOf(false) }
    var showColorDialog by remember { mutableStateOf(false) }
    var showLabelsDialog by remember { mutableStateOf(false) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var showExternalSaveDialog by remember { mutableStateOf(false) }
    var pendingExternalFormatForSaf by remember { mutableStateOf<NoteExternalFormat?>(null) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showImageSourceDialog by remember { mutableStateOf(false) }
    var showDrawingDialog by remember(note.id) {
        mutableStateOf(note.noteType == NoteType.DRAWING && note.drawingStrokes.isEmpty() && note.attachmentPath == null)
    }
    var showPermDeleteDialog by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    fun buildCurrentDraft(): Note = note.copy(
        title = draftTitle,
        body = draftBody,
        checklistItems = draftChecklist,
        noteType = draftType,
        color = draftColor,
        labelIds = draftLabelIds,
        folderId = draftFolderId,
        attachmentPath = draftAttachmentPath,
        drawingStrokes = draftStrokes,
        externalUri = draftExternalUri,
        externalFormat = draftExternalFormat,
        externalDisplayName = draftExternalDisplayName,
        isPinned = draftPinned,
        isArchived = draftArchived
    )

    fun commitSave(silent: Boolean) {
        val current = buildCurrentDraft()
        onSave(current, silent)
        isDirty = false
        lastSavedAt = System.currentTimeMillis()
    }

    val linkExternalSafLauncher = rememberLauncherForActivityResult(
        contract = DynamicMimeCreateDocumentContract()
    ) { pickedUri ->
        val fmt = pendingExternalFormatForSaf
        pendingExternalFormatForSaf = null
        if (pickedUri != null && fmt != null) {
            val snapshot = buildCurrentDraft()
            draftExternalUri = pickedUri.toString()
            draftExternalFormat = fmt.extension
            draftExternalDisplayName = NotesDomainRules.buildSuggestedExternalFileName(draftType, draftTitle, fmt)
            isDirty = false
            onLinkExternalUri(snapshot, pickedUri, fmt)
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
            val dictated = matches.firstOrNull()?.trim().orEmpty()
            if (dictated.isNotEmpty()) {
                draftBody = if (draftBody.isBlank()) dictated else "${draftBody.trimEnd()}\n$dictated"
                isDirty = true
            }
        }
    }

    fun launchVoiceDictation() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Dicta tu nota en español…")
        }
        runCatching { voiceLauncher.launch(intent) }.onFailure {
            onShowMessage("El dictado por voz no está disponible en este dispositivo; puedes escribir directamente.")
        }
    }

    LaunchedEffect(note.id) {
        if (note.noteType == NoteType.VOICE && note.body.isBlank() && note.title.isBlank()) {
            launchVoiceDictation()
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onImportImageUri(uri)
                isDirty = false
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        val f = pendingCameraFile
        pendingCameraFile = null
        if (ok && f != null && f.exists()) {
            scope.launch {
                onImportImageUri(Uri.fromFile(f))
                isDirty = false
            }
        }
    }

    // Autoguardado automático tras ~1,5 s sin escribir si la nota tiene contenido
    LaunchedEffect(
        draftTitle, draftBody, draftChecklist, draftColor,
        draftLabelIds, draftFolderId, draftStrokes, draftAttachmentPath, isDirty
    ) {
        if (!isDirty) return@LaunchedEffect
        val snapshot = buildCurrentDraft()
        if (!snapshot.hasContent()) return@LaunchedEffect
        delay(1500)
        onSave(snapshot, true)
        isDirty = false
        lastSavedAt = System.currentTimeMillis()
    }

    fun handleBackAction() {
        val current = buildCurrentDraft()
        when {
            !current.hasContent() -> onDiscardBlank(current)
            isDirty -> showUnsavedDialog = true
            else -> onBack()
        }
    }

    BackHandler { handleBackAction() }

    val bgColor = Color(draftColor.backgroundColorLong(isDarkTheme))
    val primaryInk = if (draftColor != NoteColor.DEFAULT && !isDarkTheme) Color(0xFF171C24) else MaterialTheme.colorScheme.onSurface
    val mutedInk = if (draftColor != NoteColor.DEFAULT && !isDarkTheme) Color(0xFF334155) else MaterialTheme.colorScheme.onSurfaceVariant

    Scaffold(
        containerColor = bgColor,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            NoteEditorTopBar(
                isDirty = isDirty,
                isPinned = draftPinned,
                isArchived = draftArchived,
                isTrashed = note.isTrashed,
                ink = primaryInk,
                onBack = { handleBackAction() },
                onSaveClick = { commitSave(silent = false) },
                onTogglePin = {
                    val snapshot = buildCurrentDraft()
                    draftPinned = !snapshot.isPinned
                    onTogglePin(snapshot)
                    isDirty = false
                },
                onShareClick = {
                    if (isDirty) commitSave(silent = true)
                    showShareDialog = true
                },
                onToggleArchive = {
                    val snapshot = buildCurrentDraft()
                    val nextArch = !draftArchived
                    draftArchived = nextArch
                    onToggleArchive(snapshot, nextArch)
                    isDirty = false
                    onBack()
                }
            )
        },
        bottomBar = {
            NoteEditorBottomBar(
                isDirty = isDirty,
                lastSavedAt = lastSavedAt,
                isTrashed = note.isTrashed,
                ink = mutedInk,
                hasChecklist = draftChecklist.isNotEmpty() || draftType == NoteType.CHECKLIST,
                onAddChecklistItem = {
                    draftType = NoteType.CHECKLIST
                    draftChecklist = draftChecklist + NoteChecklistItem(text = "")
                    isDirty = true
                },
                onOpenDrawing = { showDrawingDialog = true },
                onOpenImage = { showImageSourceDialog = true },
                onVoiceDictate = { launchVoiceDictation() },
                onOpenColor = { showColorDialog = true },
                onSaveToFiles = { showExternalSaveDialog = true },
                onDuplicate = {
                    if (isDirty) commitSave(silent = true)
                    onDuplicate(buildCurrentDraft())
                },
                onTrash = {
                    onMoveToTrash(note)
                    onBack()
                },
                onRestore = {
                    onRestore(note)
                    onBack()
                },
                onDeletePermanent = { showPermDeleteDialog = true }
            )
        }
    ) { innerPadding ->
        NoteEditorBodyContent(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            draftTitle = draftTitle,
            draftBody = draftBody,
            draftChecklist = draftChecklist,
            draftAttachmentPath = draftAttachmentPath,
            draftFolderId = draftFolderId,
            draftLabelIds = draftLabelIds,
            externalDisplayName = if (!draftExternalUri.isNullOrBlank()) draftExternalDisplayName ?: "Archivo en disco" else null,
            folders = folders,
            labels = labels,
            primaryInk = primaryInk,
            mutedInk = mutedInk,
            readOnly = note.isTrashed,
            onTitleChange = { draftTitle = it; isDirty = true },
            onBodyChange = { draftBody = it; isDirty = true },
            onChecklistChange = { draftChecklist = it; isDirty = true },
            onAttachmentClick = {
                if (draftStrokes.isNotEmpty() || draftType == NoteType.DRAWING) {
                    showDrawingDialog = true
                }
            },
            onRemoveAttachment = {
                draftAttachmentPath = null
                draftStrokes = emptyList()
                isDirty = true
            },
            onOpenFolderPicker = { showFolderDialog = true },
            onOpenLabelsPicker = { showLabelsDialog = true },
            onOpenExternalSave = { showExternalSaveDialog = true }
        )
    }

    if (showUnsavedDialog) {
        NoteUnsavedChangesDialog(
            onSaveAndExit = {
                showUnsavedDialog = false
                commitSave(silent = false)
                onBack()
            },
            onDiscardAndExit = {
                showUnsavedDialog = false
                isDirty = false
                onBack()
            },
            onCancel = { showUnsavedDialog = false }
        )
    }

    if (showColorDialog) {
        NoteColorPickerDialog(
            currentColor = draftColor,
            isDarkTheme = isDarkTheme,
            onDismiss = { showColorDialog = false },
            onSelectColor = { picked ->
                draftColor = picked
                isDirty = true
            }
        )
    }

    if (showLabelsDialog) {
        NoteLabelsDialog(
            allLabels = labels,
            selectedLabelIds = draftLabelIds,
            onToggleLabel = { lid ->
                draftLabelIds = if (lid in draftLabelIds) draftLabelIds - lid else draftLabelIds + lid
                isDirty = true
            },
            onCreateLabel = onCreateLabel,
            onDeleteLabel = onDeleteLabel,
            onDismiss = { showLabelsDialog = false }
        )
    }

    if (showFolderDialog) {
        NoteFolderPickerDialog(
            title = "Carpeta de la nota",
            subtitle = "Elige en qué carpeta guardar esta nota:",
            confirmLabel = "Guardar aquí",
            folders = folders,
            initialSelectedFolderId = draftFolderId,
            onDismiss = { showFolderDialog = false },
            onCreateInlineFolder = onCreateFolder,
            onConfirm = { chosenFolder ->
                showFolderDialog = false
                draftFolderId = chosenFolder
                onMoveToFolder(buildCurrentDraft(), chosenFolder)
                isDirty = false
            }
        )
    }

    if (showExternalSaveDialog) {
        NoteExternalSaveOptionsDialog(
            noteType = draftType,
            initialTitle = draftTitle,
            alreadyLinkedName = if (!draftExternalUri.isNullOrBlank()) draftExternalDisplayName else null,
            onDismiss = { showExternalSaveDialog = false },
            onConfirmSafPick = { format, suggestedName ->
                showExternalSaveDialog = false
                pendingExternalFormatForSaf = format
                runCatching {
                    linkExternalSafLauncher.launch(format.mimeType to suggestedName)
                }.onFailure {
                    pendingExternalFormatForSaf = null
                    onShowMessage("No se pudo abrir la aplicación de Archivos en este dispositivo.")
                }
            },
            onUnlink = {
                showExternalSaveDialog = false
                draftExternalUri = null
                draftExternalFormat = null
                draftExternalDisplayName = null
                onUnlinkExternalUri(buildCurrentDraft())
                isDirty = false
            }
        )
    }

    if (showShareDialog) {
        val current = buildCurrentDraft()
        NoteShareOptionsDialog(
            noteTitle = current.effectiveTitle(),
            onDismiss = { showShareDialog = false },
            onShareAsText = {
                showShareDialog = false
                onShare(current, false, false)
            },
            onShareAsTxtFile = {
                showShareDialog = false
                onShare(current, true, false)
            },
            onShareAsMarkdownFile = {
                showShareDialog = false
                onShare(current, true, true)
            }
        )
    }

    if (showImageSourceDialog) {
        NoteImageSourceDialog(
            onDismiss = { showImageSourceDialog = false },
            onPickFromCamera = {
                showImageSourceDialog = false
                runCatching {
                    val temp = allocateCameraTempFile()
                    pendingCameraFile = temp
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", temp)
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

    if (showDrawingDialog) {
        NoteDrawingCanvasDialog(
            initialStrokes = draftStrokes,
            onDismiss = { showDrawingDialog = false },
            onSaveDrawing = { updatedStrokes ->
                showDrawingDialog = false
                scope.launch {
                    val renderedPath = onRenderDrawingPng(updatedStrokes, draftAttachmentPath)
                    draftStrokes = updatedStrokes
                    draftAttachmentPath = renderedPath
                    isDirty = true
                }
            }
        )
    }

    if (showPermDeleteDialog) {
        NotePermanentDeleteDialog(
            noteTitle = buildCurrentDraft().effectiveTitle(),
            onConfirm = {
                showPermDeleteDialog = false
                onDeletePermanently(note)
                onBack()
            },
            onDismiss = { showPermDeleteDialog = false }
        )
    }
}

@Composable
private fun NoteEditorTopBar(
    isDirty: Boolean,
    isPinned: Boolean,
    isArchived: Boolean,
    isTrashed: Boolean,
    ink: Color,
    onBack: () -> Unit,
    onSaveClick: () -> Unit,
    onTogglePin: () -> Unit,
    onShareClick: () -> Unit,
    onToggleArchive: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("note_editor_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = ink)
        }
        // Orden exacto pedido: Guardar a la izquierda de Anclar, Compartir y Archivar
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onSaveClick,
                enabled = !isTrashed,
                modifier = Modifier.testTag("note_editor_save_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.Save,
                    contentDescription = "Guardar nota",
                    tint = if (isDirty) NexoOrange else ink
                )
            }
            IconButton(
                onClick = onTogglePin,
                enabled = !isTrashed,
                modifier = Modifier.testTag("note_editor_pin_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = if (isPinned) "Desanclar" else "Anclar",
                    tint = if (isPinned) NexoOrange else ink.copy(alpha = 0.72f)
                )
            }
            IconButton(
                onClick = onShareClick,
                modifier = Modifier.testTag("note_editor_share_btn")
            ) {
                Icon(Icons.Filled.Share, "Compartir nota", tint = ink)
            }
            IconButton(
                onClick = onToggleArchive,
                enabled = !isTrashed,
                modifier = Modifier.testTag("note_editor_archive_btn")
            ) {
                Icon(
                    imageVector = if (isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                    contentDescription = if (isArchived) "Desarchivar" else "Archivar",
                    tint = if (isArchived) NexoOrange else ink
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteEditorBodyContent(
    modifier: Modifier = Modifier,
    draftTitle: String,
    draftBody: String,
    draftChecklist: List<NoteChecklistItem>,
    draftAttachmentPath: String?,
    draftFolderId: String?,
    draftLabelIds: List<String>,
    externalDisplayName: String?,
    folders: List<NoteFolder>,
    labels: List<NoteLabel>,
    primaryInk: Color,
    mutedInk: Color,
    readOnly: Boolean,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onChecklistChange: (List<NoteChecklistItem>) -> Unit,
    onAttachmentClick: () -> Unit,
    onRemoveAttachment: () -> Unit,
    onOpenFolderPicker: () -> Unit,
    onOpenLabelsPicker: () -> Unit,
    onOpenExternalSave: () -> Unit
) {
    val labelsById = remember(labels) { labels.associateBy { it.id } }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NoteAttachmentEditorPreview(
            attachmentPath = draftAttachmentPath,
            readOnly = readOnly,
            onClick = onAttachmentClick,
            onRemove = onRemoveAttachment
        )

        NoteTransparentInput(
            value = draftTitle,
            onValueChange = onTitleChange,
            placeholder = "Título (opcional)",
            readOnly = readOnly,
            textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold, color = primaryInk),
            placeholderColor = mutedInk.copy(alpha = 0.7f),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("note_editor_title")
        )

        NoteTransparentInput(
            value = draftBody,
            onValueChange = onBodyChange,
            placeholder = "Escribe tu nota…",
            readOnly = readOnly,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = primaryInk, lineHeight = 24.sp),
            placeholderColor = mutedInk.copy(alpha = 0.7f),
            singleLine = false,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("note_editor_body")
        )

        if (draftChecklist.isNotEmpty()) {
            NoteChecklistSection(
                items = draftChecklist,
                readOnly = readOnly,
                primaryInk = primaryInk,
                mutedInk = mutedInk,
                onItemsChange = onChecklistChange
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EditorMetaChip(
                text = NotesDomainRules.formatFolderPath(draftFolderId, folders),
                icon = Icons.Filled.Folder,
                ink = primaryInk,
                onClick = { if (!readOnly) onOpenFolderPicker() }
            )
            if (externalDisplayName != null || !readOnly) {
                EditorMetaChip(
                    text = if (externalDisplayName != null) "Archivos: $externalDisplayName" else "Guardar en Archivos…",
                    icon = Icons.Filled.FolderOpen,
                    ink = if (externalDisplayName != null) NexoOrange else mutedInk,
                    onClick = { if (!readOnly) onOpenExternalSave() }
                )
            }
            draftLabelIds.forEach { lid ->
                labelsById[lid]?.let { label ->
                    EditorMetaChip(
                        text = label.name,
                        icon = Icons.AutoMirrored.Filled.Label,
                        ink = primaryInk,
                        onClick = { if (!readOnly) onOpenLabelsPicker() }
                    )
                }
            }
            if (!readOnly) {
                EditorMetaChip(
                    text = "+ Etiqueta",
                    icon = Icons.Filled.Add,
                    ink = mutedInk,
                    onClick = onOpenLabelsPicker
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun NoteAttachmentEditorPreview(
    attachmentPath: String?,
    readOnly: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    if (attachmentPath.isNullOrBlank()) return
    val bmp by produceState<Bitmap?>(initialValue = null, attachmentPath) {
        value = withContext(Dispatchers.IO) {
            val file = File(attachmentPath)
            if (file.exists()) runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull() else null
        }
    }
    val ready = bmp ?: return
    if (ready.isRecycled) return

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Image(
            bitmap = ready.asImageBitmap(),
            contentDescription = "Imagen o dibujo adjunto",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
        if (!readOnly) {
            Surface(
                onClick = onRemove,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Close, "Quitar adjunto", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun NoteTransparentInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    readOnly: Boolean,
    textStyle: TextStyle,
    placeholderColor: Color,
    singleLine: Boolean,
    modifier: Modifier = Modifier
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        readOnly = readOnly,
        singleLine = singleLine,
        textStyle = textStyle,
        cursorBrush = SolidColor(NexoOrange),
        modifier = modifier,
        decorationBox = { innerTextField ->
            Box {
                if (value.isEmpty()) {
                    Text(text = placeholder, style = textStyle.copy(color = placeholderColor))
                }
                innerTextField()
            }
        }
    )
}

@Composable
private fun NoteChecklistSection(
    items: List<NoteChecklistItem>,
    readOnly: Boolean,
    primaryInk: Color,
    mutedInk: Color,
    onItemsChange: (List<NoteChecklistItem>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEachIndexed { idx, item ->
            ChecklistItemRow(
                item = item,
                readOnly = readOnly,
                primaryInk = primaryInk,
                mutedInk = mutedInk,
                onToggle = { checked ->
                    val updated = items.toMutableList()
                    updated[idx] = item.copy(isChecked = checked)
                    onItemsChange(updated)
                },
                onTextChange = { text ->
                    val updated = items.toMutableList()
                    updated[idx] = item.copy(text = text)
                    onItemsChange(updated)
                },
                onRemove = {
                    onItemsChange(items.filterNot { it.id == item.id })
                }
            )
        }
        if (!readOnly) {
            TextButton(
                onClick = { onItemsChange(items + NoteChecklistItem(text = "")) }
            ) {
                Icon(Icons.Filled.Add, null, tint = NexoOrange, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Elemento de lista", color = NexoOrange)
            }
        }
    }
}

@Composable
private fun ChecklistItemRow(
    item: NoteChecklistItem,
    readOnly: Boolean,
    primaryInk: Color,
    mutedInk: Color,
    onToggle: (Boolean) -> Unit,
    onTextChange: (String) -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = item.isChecked,
            enabled = !readOnly,
            onCheckedChange = onToggle
        )
        NoteTransparentInput(
            value = item.text,
            onValueChange = onTextChange,
            placeholder = "Elemento…",
            readOnly = readOnly,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = if (item.isChecked) mutedInk else primaryInk,
                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
            ),
            placeholderColor = mutedInk.copy(alpha = 0.6f),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        if (!readOnly) {
            IconButton(onClick = onRemove, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Filled.Close, "Quitar elemento", tint = mutedInk, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun EditorMetaChip(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    ink: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = ink.copy(alpha = 0.10f),
        border = BorderStroke(0.5.dp, ink.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, null, tint = ink, modifier = Modifier.size(14.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, color = ink)
        }
    }
}

@Composable
private fun NoteEditorBottomBar(
    isDirty: Boolean,
    lastSavedAt: Long,
    isTrashed: Boolean,
    ink: Color,
    hasChecklist: Boolean,
    onAddChecklistItem: () -> Unit,
    onOpenDrawing: () -> Unit,
    onOpenImage: () -> Unit,
    onVoiceDictate: () -> Unit,
    onOpenColor: () -> Unit,
    onSaveToFiles: () -> Unit,
    onDuplicate: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeletePermanent: () -> Unit
) {
    var addMenuOpen by remember { mutableStateOf(false) }
    var moreMenuOpen by remember { mutableStateOf(false) }

    Column {
        HorizontalDivider(color = ink.copy(alpha = 0.18f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    IconButton(onClick = { addMenuOpen = true }, enabled = !isTrashed) {
                        Icon(Icons.Filled.AddBox, "Insertar elemento", tint = ink)
                    }
                    DropdownMenu(expanded = addMenuOpen, onDismissRequest = { addMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(if (hasChecklist) "Añadir casilla" else "Lista de casillas") },
                            leadingIcon = { Icon(Icons.Filled.CheckBox, null) },
                            onClick = { addMenuOpen = false; onAddChecklistItem() }
                        )
                        DropdownMenuItem(
                            text = { Text("Dibujo") },
                            leadingIcon = { Icon(Icons.Filled.Brush, null) },
                            onClick = { addMenuOpen = false; onOpenDrawing() }
                        )
                        DropdownMenuItem(
                            text = { Text("Imagen (cámara o galería)") },
                            leadingIcon = { Icon(Icons.Filled.Image, null) },
                            onClick = { addMenuOpen = false; onOpenImage() }
                        )
                        DropdownMenuItem(
                            text = { Text("Dictado por voz") },
                            leadingIcon = { Icon(Icons.Filled.Mic, null) },
                            onClick = { addMenuOpen = false; onVoiceDictate() }
                        )
                    }
                }
                IconButton(onClick = onOpenColor, enabled = !isTrashed) {
                    Icon(Icons.Filled.Palette, "Color de fondo", tint = ink)
                }
            }

            Text(
                text = if (isDirty) "Cambios sin guardar" else "Editado ${EsFormat.formatTime24h(lastSavedAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = ink
            )

            Box {
                IconButton(onClick = { moreMenuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, "Más opciones", tint = ink)
                }
                DropdownMenu(expanded = moreMenuOpen, onDismissRequest = { moreMenuOpen = false }) {
                    if (isTrashed) {
                        DropdownMenuItem(
                            text = { Text("Restaurar nota", color = NexoOrange) },
                            leadingIcon = { Icon(Icons.Filled.RestoreFromTrash, null, tint = NexoOrange) },
                            onClick = { moreMenuOpen = false; onRestore() }
                        )
                        DropdownMenuItem(
                            text = { Text("Eliminar definitivamente", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Filled.DeleteForever, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { moreMenuOpen = false; onDeletePermanent() }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("Guardar en Archivos…") },
                            leadingIcon = { Icon(Icons.Filled.FolderOpen, null) },
                            onClick = { moreMenuOpen = false; onSaveToFiles() }
                        )
                        DropdownMenuItem(
                            text = { Text("Crear una copia") },
                            leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                            onClick = { moreMenuOpen = false; onDuplicate() }
                        )
                        DropdownMenuItem(
                            text = { Text("Enviar a papelera", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { moreMenuOpen = false; onTrash() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteDrawingCanvasDialog(
    initialStrokes: List<NoteDrawingStroke>,
    onDismiss: () -> Unit,
    onSaveDrawing: (List<NoteDrawingStroke>) -> Unit
) {
    val strokes = remember(initialStrokes) {
        mutableStateListOf<NoteDrawingStroke>().apply { addAll(initialStrokes) }
    }
    val activePoints = remember { mutableStateListOf<NoteDrawingPoint>() }
    val palette = listOf(
        android.graphics.Color.rgb(23, 28, 36),
        android.graphics.Color.rgb(220, 38, 38),
        android.graphics.Color.rgb(37, 99, 235),
        android.graphics.Color.rgb(22, 163, 74),
        android.graphics.Color.rgb(232, 90, 27)
    )
    var selectedColorInt by remember { mutableIntStateOf(palette.first()) }
    var strokeWidthPx by remember { mutableFloatStateOf(6f) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dibujo a mano alzada") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DrawingColorRow(
                    palette = palette,
                    selectedColor = selectedColorInt,
                    strokeWidthPx = strokeWidthPx,
                    onSelectColor = { selectedColorInt = it },
                    onToggleWidth = { strokeWidthPx = if (strokeWidthPx < 10f) 11f else 5f },
                    onUndo = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                    onClear = { strokes.clear() }
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        .pointerInput(selectedColorInt, strokeWidthPx) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    activePoints.clear()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    activePoints.add(
                                        NoteDrawingPoint((start.x / w).coerceIn(0f, 1f), (start.y / h).coerceIn(0f, 1f))
                                    )
                                },
                                onDragEnd = {
                                    if (activePoints.isNotEmpty()) {
                                        strokes.add(
                                            NoteDrawingStroke(
                                                colorArgb = selectedColorInt,
                                                strokeWidthPx = strokeWidthPx,
                                                points = activePoints.toList()
                                            )
                                        )
                                        activePoints.clear()
                                    }
                                },
                                onDragCancel = { activePoints.clear() },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    val p = change.position
                                    activePoints.add(
                                        NoteDrawingPoint((p.x / w).coerceIn(0f, 1f), (p.y / h).coerceIn(0f, 1f))
                                    )
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        fun drawStroke(pts: List<NoteDrawingPoint>, color: Color, width: Float) {
                            if (pts.isEmpty()) return
                            if (pts.size == 1) {
                                val p = pts.first()
                                drawCircle(color, width / 2f, Offset(p.x * size.width, p.y * size.height))
                                return
                            }
                            val path = Path().apply {
                                moveTo(pts.first().x * size.width, pts.first().y * size.height)
                                for (i in 1 until pts.size) {
                                    lineTo(pts[i].x * size.width, pts[i].y * size.height)
                                }
                            }
                            drawPath(
                                path = path,
                                color = color,
                                style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        strokes.forEach { st -> drawStroke(st.points, Color(st.colorArgb), st.strokeWidthPx) }
                        if (activePoints.isNotEmpty()) {
                            drawStroke(activePoints, Color(selectedColorInt), strokeWidthPx)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveDrawing(strokes.toList()) },
                colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
            ) { Text("Guardar dibujo") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun DrawingColorRow(
    palette: List<Int>,
    selectedColor: Int,
    strokeWidthPx: Float,
    onSelectColor: (Int) -> Unit,
    onToggleWidth: () -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            palette.forEach { col ->
                val active = col == selectedColor
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(col))
                        .border(if (active) 2.5.dp else 1.dp, if (active) NexoOrange else Color.LightGray, CircleShape)
                        .clickable { onSelectColor(col) },
                    contentAlignment = Alignment.Center
                ) {
                    if (active) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onToggleWidth) {
                Text(if (strokeWidthPx < 10f) "Fino" else "Grueso")
            }
            IconButton(onClick = onUndo, modifier = Modifier.size(32.dp)) {
                Icon(Icons.AutoMirrored.Filled.Undo, "Deshacer trazo", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onClear, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.CleaningServices, "Limpiar lienzo", modifier = Modifier.size(18.dp))
            }
        }
    }
}
