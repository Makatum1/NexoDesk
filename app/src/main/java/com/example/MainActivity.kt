package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DocumentEntity
import com.example.engine.PdfToDocxConverter
import com.example.model.DocumentFormat
import com.example.model.OfficeModule
import com.example.ui.browser.DocumentBrowserScreen
import com.example.ui.browser.SettingsScreen
import com.example.ui.browser.TemplatesScreen
import com.example.ui.components.AppLockScreen
import com.example.ui.editors.CalcEditorScreen
import com.example.ui.editors.ImpressEditorScreen
import com.example.ui.editors.PdfViewerScreen
import com.example.ui.editors.WriterEditorScreen
import com.example.ui.notes.NoteDrawingCanvasScreen
import com.example.ui.notes.NoteEditorScreen
import com.example.ui.notes.NoteReminderDialog
import com.example.ui.notes.NotesScreen
import com.example.ui.pdf.PdfOrganizerScreen
import com.example.ui.pdf.PdfToolsScreen
import com.example.ui.scanner.DocumentScannerScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.NexoDeskTheme
import com.example.ui.theme.PdfRed
import com.example.ui.theme.WriterBlue
import com.example.viewmodel.ActiveScreen
import com.example.viewmodel.NexoDeskViewModel
import com.example.viewmodel.PdfConversionUiState
import com.example.viewmodel.PdfOperationUiState
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: NexoDeskViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PdfToDocxConverter.ensureInitialized(applicationContext)
        handleIncomingIntent(intent)

        setContent {
            val settings by viewModel.settingsFlow.collectAsStateWithLifecycle()
            NexoDeskTheme(themeMode = settings.themeMode) {
                NexoDeskAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val openNoteIdExtra = intent?.getStringExtra(com.example.notes.NoteReminderReceiver.EXTRA_OPEN_NOTE_ID)
        if (!openNoteIdExtra.isNullOrBlank()) {
            viewModel.openNoteById(openNoteIdExtra)
            return
        }
        val widgetAction = intent?.getStringExtra(com.example.notes.widgets.NexoNotesWidgetContract.EXTRA_WIDGET_ACTION)
        if (!widgetAction.isNullOrBlank()) {
            val widgetNoteId = intent.getStringExtra(com.example.notes.widgets.NexoNotesWidgetContract.EXTRA_WIDGET_NOTE_ID)
            viewModel.handleNoteWidgetAction(widgetAction, widgetNoteId)
            return
        }
        when (intent?.action) {
            Intent.ACTION_VIEW -> {
                val uri: Uri = intent.data ?: return
                val name = resolveSafDisplayName(this, uri)
                when {
                    name?.endsWith(".nxn", ignoreCase = true) == true ->
                        viewModel.importAndOpenNxnUri(uri, name)
                    name?.endsWith(".nxbackup", ignoreCase = true) == true ->
                        viewModel.importNotesBackupFromUri(uri)
                    else ->
                        viewModel.importExternalUri(uri)
                }
            }

            "com.example.SHORTCUT_SCANNER" -> viewModel.navigateToScanner()
            "com.example.SHORTCUT_PDF_TOOLS" -> viewModel.navigateToPdfTools(null)
            "com.example.SHORTCUT_NEW_WRITER" -> {
                val preferOdf = viewModel.browserState.value.settings.preferOdfFormat
                val fmt = if (preferOdf) DocumentFormat.ODT else DocumentFormat.DOCX
                viewModel.createNewDocument(OfficeModule.WRITER, "Nota rápida", fmt)
            }
        }
    }
}

@Composable
private fun NexoDeskAppRoot(viewModel: NexoDeskViewModel) {
    val context = LocalContext.current
    val browserState by viewModel.browserState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesUiState.collectAsStateWithLifecycle()
    val activeScreen by viewModel.activeScreen.collectAsStateWithLifecycle()
    val writerDoc by viewModel.writerDoc.collectAsStateWithLifecycle()
    val writerPagination by viewModel.writerPagination.collectAsStateWithLifecycle()
    val calcWorkbook by viewModel.calcWorkbook.collectAsStateWithLifecycle()
    val impressPres by viewModel.impressPresentation.collectAsStateWithLifecycle()
    val hasUnsaved by viewModel.hasUnsavedChanges.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val pendingExport by viewModel.pendingExport.collectAsStateWithLifecycle()
    val pdfConversionState by viewModel.pdfConversionState.collectAsStateWithLifecycle()
    val pdfOperationState by viewModel.pdfOperationState.collectAsStateWithLifecycle()
    val allPdfDocs by viewModel.allPdfDocuments.collectAsStateWithLifecycle()
    val allOfficeDocs by viewModel.allOfficeDocuments.collectAsStateWithLifecycle()
    val isSavingScanPdf by viewModel.isSavingScanPdf.collectAsStateWithLifecycle()
    val scanSaveProgressText by viewModel.scanSaveProgressText.collectAsStateWithLifecycle()
    val editorZoomPercent by viewModel.editorZoomPercent.collectAsStateWithLifecycle()
    val openRibbonMenuIndex by viewModel.openRibbonMenuIndex.collectAsStateWithLifecycle()
    val pdfSearchState by viewModel.pdfSearchState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var pendingPdfImportCallback by remember { mutableStateOf<((DocumentEntity) -> Unit)?>(null) }
    var pendingOpenExpectedModule by remember { mutableStateOf<OfficeModule?>(null) }
    var saveAsPickerEntity by remember { mutableStateOf<DocumentEntity?>(null) }
    var pendingNoteLocationRequest by remember { mutableStateOf<Pair<com.example.model.notes.NoteModel, Boolean>?>(null) }
    var noteDefaultLocationPrompt by remember { mutableStateOf<Pair<com.example.model.notes.NoteModel, Boolean>?>(null) }
    var activeDrawingTarget by remember { mutableStateOf<Pair<String, com.example.model.notes.NoteAttachment?>?>(null) }
    var reminderDialogTarget by remember { mutableStateOf<com.example.model.notes.NoteModel?>(null) }
    var pendingCameraPhotoFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraNoteId by remember { mutableStateOf<String?>(null) }
    var sendNoteDialogTarget by remember { mutableStateOf<com.example.model.notes.NoteModel?>(null) }
    val activeNote by viewModel.activeNote.collectAsStateWithLifecycle()
    val recentDocuments by viewModel.recentDocuments.collectAsStateWithLifecycle()
    val isPrivateUnlocked by viewModel.isPrivateFolderUnlocked.collectAsStateWithLifecycle()

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                viewModel.lockPrivateFolder()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val noteCanUndo by viewModel.noteCanUndo.collectAsStateWithLifecycle()
    val noteCanRedo by viewModel.noteCanRedo.collectAsStateWithLifecycle()
    val playingAudioId by viewModel.noteAudioController.playingAttachmentId.collectAsStateWithLifecycle()
    val audioPosMs by viewModel.noteAudioController.playbackPositionMs.collectAsStateWithLifecycle()
    val audioDurMs by viewModel.noteAudioController.playbackDurationMs.collectAsStateWithLifecycle()
    val isRecordingAudio by viewModel.noteAudioController.isRecording.collectAsStateWithLifecycle()
    val pendingWidgetQuickAction by viewModel.pendingWidgetQuickAction.collectAsStateWithLifecycle()
    val pendingEncryptedImport by viewModel.pendingEncryptedImport.collectAsStateWithLifecycle()
    var showExportBackupPwdDialog by remember { mutableStateOf(false) }
    var pendingBackupPassword by remember { mutableStateOf<String?>(null) }
    val lockActive = browserState.settings.appLockEnabled && browserState.settings.appLockPinHash.isNotBlank()
    var isSessionUnlocked by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraPhotoFile
        pendingCameraPhotoFile = null
        pendingCameraNoteId = null
        if (success && file != null) {
            viewModel.attachPhotoFileToActiveNote(file)
        } else {
            file?.delete()
        }
    }

    val startCameraCaptureForNote: (String) -> Unit = { noteId ->
        val (file, uri) = com.example.engine.notes.NoteMediaAndAudioEngine.createCameraPhotoTarget(context, noteId)
        pendingCameraPhotoFile = file
        pendingCameraNoteId = noteId
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val targetId = pendingCameraNoteId ?: activeNote?.id
        pendingCameraNoteId = null
        if (granted && targetId != null) {
            startCameraCaptureForNote(targetId)
        } else {
            viewModel.postMessage("Se necesita permiso de cámara para hacer fotos en la nota")
        }
    }

    val launchCameraPhotoForActiveNote: () -> Unit = {
        val targetId = activeNote?.id
        if (targetId != null) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                startCameraCaptureForNote(targetId)
            } else {
                pendingCameraNoteId = targetId
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    val pickNoteImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importImageUriToActiveNote(uri)
        }
    }

    val pickNoteAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importAudioUriToActiveNote(uri)
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.toggleActiveNoteVoiceRecording()
        } else {
            viewModel.postMessage("Se necesita permiso de micrófono para grabar voz")
        }
    }

    val launchVoiceRecordForActiveNote: () -> Unit = {
        if (viewModel.noteAudioController.isRecording.value ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        ) {
            viewModel.toggleActiveNoteVoiceRecording()
        } else {
            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val notificationAndLocationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    LaunchedEffect(activeScreen, pendingWidgetQuickAction, activeNote?.id) {
        val action = pendingWidgetQuickAction
        val currentNote = activeNote
        if (activeScreen is ActiveScreen.NoteEditor && currentNote != null && action != null) {
            viewModel.consumeWidgetQuickAction()
            when (action) {
                com.example.notes.widgets.NexoNotesWidgetContract.ACTION_NEW_DRAWING -> {
                    activeDrawingTarget = currentNote.id to null
                }
                com.example.notes.widgets.NexoNotesWidgetContract.ACTION_NEW_PHOTO -> {
                    launchCameraPhotoForActiveNote()
                }
                com.example.notes.widgets.NexoNotesWidgetContract.ACTION_NEW_AUDIO -> {
                    launchVoiceRecordForActiveNote()
                }
            }
        }
    }

    val noteLocationSafLauncher = rememberLauncherForActivityResult(
        contract = DynamicMimeCreateDocumentContract()
    ) { uri ->
        val req = pendingNoteLocationRequest
        pendingNoteLocationRequest = null
        if (req != null) {
            if (uri != null) {
                val displayName = resolveSafDisplayName(context, uri)
                viewModel.relocateNoteToSafUri(
                    noteId = req.first.id,
                    newUri = uri,
                    resolvedDisplayName = displayName,
                    exitEditorAfterSave = req.second
                )
            } else {
                viewModel.onNoteSafPickerCancelled(req.first.id, exitEditorAfterCancel = req.second)
            }
        }
    }

    val launchNoteSafPicker: (com.example.model.notes.NoteModel, Boolean) -> Unit = { noteTarget, exitAfter ->
        val safeName = noteTarget.effectiveTitle()
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .ifBlank { "Nota" }
            .take(40)
        pendingNoteLocationRequest = noteTarget to exitAfter
        noteLocationSafLauncher.launch(com.example.engine.notes.NoteNxnCodec.MIME_NXN to "$safeName.nxn")
    }

    val noteFolderTreeSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        val req = viewModel.consumePendingNoteLocationRequest()
        if (req != null) {
            if (treeUri != null) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        treeUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                }
                val folderName = resolveSafDisplayName(context, treeUri)
                    ?: treeUri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')
                    ?: "Carpeta de notas"
                viewModel.saveNoteToPickedTreeFolder(
                    noteId = req.first.id,
                    treeUri = treeUri,
                    folderDisplayName = folderName,
                    exitEditorAfterSave = req.second
                )
            } else {
                viewModel.onNoteSafPickerCancelled(req.first.id, exitEditorAfterCancel = req.second)
            }
        }
    }

    val launchNoteFolderTreePicker: (com.example.model.notes.NoteModel, Boolean) -> Unit = { noteTarget, exitAfter ->
        viewModel.setPendingNoteLocationRequest(noteTarget, exitAfter)
        noteFolderTreeSafLauncher.launch(null)
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val expectedMod = pendingOpenExpectedModule
        pendingOpenExpectedModule = null
        if (uri != null) {
            val displayName = resolveSafDisplayName(context, uri)
            when {
                displayName?.endsWith(".nxn", ignoreCase = true) == true ->
                    viewModel.importAndOpenNxnUri(uri, displayName)
                displayName?.endsWith(".nxbackup", ignoreCase = true) == true ->
                    viewModel.importNotesBackupFromUri(uri)
                else ->
                    viewModel.importExternalUri(uri, expectedMod)
            }
        }
    }

    val exportNotesBackupLauncher = rememberLauncherForActivityResult(
        contract = DynamicMimeCreateDocumentContract()
    ) { uri ->
        val pwd = pendingBackupPassword
        pendingBackupPassword = null
        if (uri != null) {
            viewModel.exportAllNotesBackupToUri(uri, pwd)
        }
    }

    val importNotesBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importNotesBackupFromUri(uri)
        }
    }

    val launchExportNotesBackup: () -> Unit = {
        showExportBackupPwdDialog = true
    }

    val launchImportNotesBackup: () -> Unit = {
        importNotesBackupLauncher.launch(arrayOf("*/*"))
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = DynamicMimeCreateDocumentContract()
    ) { uri ->
        if (uri != null) {
            viewModel.completeExportToUri(uri)
        } else {
            viewModel.clearPendingExport(userCancelled = true)
        }
    }

    val importPdfForToolLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val cb = pendingPdfImportCallback
        pendingPdfImportCallback = null
        if (uri != null && cb != null) {
            viewModel.importExternalPdfForToolbox(uri, cb)
        }
    }

    val launchExternalPdfPicker: ((DocumentEntity) -> Unit) -> Unit = { callback ->
        pendingPdfImportCallback = callback
        importPdfForToolLauncher.launch(arrayOf("application/pdf"))
    }

    LaunchedEffect(pendingExport) {
        pendingExport?.let { req ->
            val ext = if (req.asPdf) "pdf" else req.targetFormat.extension
            val mimeType = if (req.asPdf) "application/pdf" else req.targetFormat.mimeType
            val suggestedName = "${req.entity.title}.$ext"
            createDocumentLauncher.launch(mimeType to suggestedName)
        }
    }

    if (lockActive && !isSessionUnlocked) {
        AppLockScreen(
            useBiometric = browserState.settings.useBiometricUnlock,
            onVerifyPin = viewModel::verifyAppLockPin,
            onUnlocked = { isSessionUnlocked = true }
        )
    } else {
    Box(modifier = Modifier.fillMaxSize()) {
        when (val screen = activeScreen) {
            ActiveScreen.Browser -> {
                DocumentBrowserScreen(
                    uiState = browserState,
                    onSearchChange = viewModel::setSearchQuery,
                    onFilterChange = viewModel::setFilter,
                    onSortChange = viewModel::setSortOrder,
                    onToggleGridView = viewModel::toggleGridView,
                    onOpenDocument = viewModel::openDocument,
                    onCreateDocument = { mod, title, fmt ->
                        viewModel.createNewDocument(mod, title, fmt)
                    },
                    onOpenFromDevice = {
                        pendingOpenExpectedModule = null
                        openDocumentLauncher.launch(DocumentFormat.supportedMimeTypes())
                    },
                    onOpenScanner = viewModel::navigateToScanner,
                    onOpenPdfTools = viewModel::navigateToPdfTools,
                    onOpenPdfOrganizer = viewModel::navigateToPdfOrganizer,
                    onOpenPdfAnnotate = viewModel::openPdfInAnnotateMode,
                    onOpenPdfEdit = viewModel::openPdfInEditMode,
                    onOpenTemplates = viewModel::navigateToTemplates,
                    onOpenSettings = viewModel::navigateToSettings,
                    onOpenNotes = viewModel::navigateToNotes,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onRenameDocument = viewModel::renameDocument,
                    onDuplicateDocument = viewModel::duplicateDocument,
                    onConvertFormat = { doc, target ->
                        viewModel.convertActiveOrSelectedDocument(doc, target, openConverted = false)
                    },
                    onExportDocument = { doc, asPdf ->
                        if (asPdf || doc.format == DocumentFormat.PDF) {
                            viewModel.requestExport(doc, asPdf, if (asPdf) DocumentFormat.PDF else doc.format)
                        } else {
                            saveAsPickerEntity = doc
                        }
                    },
                    onShareDocument = { doc, asPdf ->
                        viewModel.buildShareIntent(doc, asPdf) { chooser ->
                            context.startActivity(chooser)
                        }
                    },
                    onDeleteDocument = viewModel::deleteDocument,
                    onRemoveFromPreview = viewModel::removeFromPreview,
                    onFolderSelect = viewModel::setSelectedFolder,
                    onCreateFolder = viewModel::createCustomFolder,
                    onDeleteFolder = viewModel::deleteCustomFolder,
                    onMoveToFolder = viewModel::moveDocumentToFolder,
                    onRestoreFromTrash = viewModel::restoreFromTrash,
                    onEmptyTrash = viewModel::emptyTrash,
                    onToggleDocumentPinInPreview = viewModel::toggleDocumentPinInPreview,
                    onToggleNotePinInPreview = viewModel::toggleNotePinInPreview,
                    onRemoveNoteFromPreview = viewModel::removeNoteFromPreview,
                    onOpenNoteFromPreview = { note ->
                        viewModel.openNoteEditor(
                            existingNote = note,
                            initialType = note.type,
                            searchQueryHighlight = "",
                            returnToBrowser = true
                        )
                    },
                    onMoveNoteToFolderFromPreview = { note, folderId ->
                        viewModel.moveNoteToFolder(note.id, folderId)
                    },
                    onRelocateNoteFromPreview = { note ->
                        launchNoteSafPicker(note, false)
                    },
                    onArchiveNoteFromPreview = { note ->
                        viewModel.toggleNoteArchive(note.id)
                    },
                    onTrashNoteFromPreview = { note ->
                        viewModel.trashNote(note.id)
                    },
                    onReorderPreviewPinned = viewModel::reorderPreviewPinnedItems,
                    noteFolders = notesState.allFolders,
                    isDarkTheme = when (browserState.settings.themeMode) {
                        AppThemeMode.DARK -> true
                        AppThemeMode.LIGHT -> false
                        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                    }
                )
            }

            ActiveScreen.Notes -> {
                val isDark = when (browserState.settings.themeMode) {
                    AppThemeMode.DARK -> true
                    AppThemeMode.LIGHT -> false
                    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                }
                NotesScreen(
                    uiState = notesState,
                    isDarkTheme = isDark,
                    onBack = viewModel::navigateToBrowser,
                    onSectionChange = viewModel::setNoteSection,
                    onFolderFilterChange = viewModel::setNoteFolderFilter,
                    onLabelFilterChange = viewModel::setNoteLabelFilter,
                    onOnlyUnlocatedChange = viewModel::setNoteOnlyUnlocated,
                    onSearchQueryChange = viewModel::setNoteSearchQuery,
                    onToggleViewMode = viewModel::toggleNoteViewMode,
                    onSaveNote = viewModel::savePhase1Note,
                    onTogglePin = viewModel::toggleNotePin,
                    onToggleArchive = viewModel::toggleNoteArchive,
                    onTrashNote = viewModel::trashNote,
                    onRestoreNote = viewModel::restoreNote,
                    onDeleteNotePermanently = viewModel::deleteNotePermanently,
                    onEmptyTrash = viewModel::emptyNotesTrash,
                    onCreateFolder = viewModel::createNoteFolder,
                    onRenameFolder = viewModel::renameNoteFolder,
                    onDeleteFolder = viewModel::deleteNoteFolder,
                    onOpenFolderContextMenu = viewModel::openNoteFolderContextMenu,
                    onDismissFolderContextMenu = viewModel::dismissNoteFolderContextMenu,
                    onCreateLabel = viewModel::createNoteLabel,
                    onRenameLabel = viewModel::renameNoteLabel,
                    onDeleteLabel = viewModel::deleteNoteLabel,
                    onReorderNotes = viewModel::reorderNotesInSection,
                    onSetPinnedBatch = viewModel::setNotesPinnedBatch,
                    onSetArchivedBatch = viewModel::setNotesArchivedBatch,
                    onMoveNotesToFolderBatch = viewModel::moveNotesToFolderBatch,
                    onTrashNotesBatch = viewModel::moveNotesToTrashBatch,
                    onApplyAppearanceBatch = viewModel::applyNoteColorAndBackgroundBatch,
                    onApplyLabelsBatch = viewModel::applyNoteLabelsBatch,
                    onDuplicateNotesBatch = viewModel::duplicateNotesBatch,
                    onRelocateSingleNote = { note ->
                        launchNoteSafPicker(note, false)
                    },
                    onSendSingleNote = { note ->
                        sendNoteDialogTarget = note
                    },
                    onEditNoteReminder = { note ->
                        reminderDialogTarget = note
                    },
                    onOpenFullEditor = { note, type ->
                        viewModel.openNoteEditor(
                            existingNote = note,
                            initialType = type,
                            searchQueryHighlight = if (note != null) notesState.searchQuery else "",
                            returnToBrowser = false
                        )
                    },
                    onExportNotesBackup = launchExportNotesBackup,
                    onImportNotesBackup = launchImportNotesBackup,
                    recentDocuments = recentDocuments,
                    onSelectRecent = viewModel::switchToRecentDocument,
                    hasPrivatePin = browserState.settings.privateNotesPinHash.isNotBlank(),
                    isPrivateUnlocked = isPrivateUnlocked,
                    onSetupPrivatePinAndUnlock = viewModel::configurePrivateNotesPinAndUnlock,
                    onVerifyPrivatePinAndUnlock = viewModel::unlockPrivateFolderWithPin,
                    onUnlockPrivateBiometric = viewModel::unlockPrivateFolderByBiometric
                )
            }

            is ActiveScreen.NoteEditor -> {
                val isDark = when (browserState.settings.themeMode) {
                    AppThemeMode.DARK -> true
                    AppThemeMode.LIGHT -> false
                    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                }
                val editingNote = activeNote
                if (editingNote != null) {
                    NoteEditorScreen(
                        note = editingNote,
                        folders = notesState.allFolders,
                        labels = notesState.allLabels,
                        canUndo = noteCanUndo,
                        canRedo = noteCanRedo,
                        isDarkTheme = isDark,
                        initialSearchQuery = screen.searchQueryHighlight,
                        playingAudioAttachmentId = playingAudioId,
                        audioPlaybackPositionMs = audioPosMs,
                        audioPlaybackDurationMs = audioDurMs,
                        isRecordingAudio = isRecordingAudio,
                        onUpdateNote = viewModel::updateActiveNote,
                        onUndo = viewModel::undoNoteEdit,
                        onRedo = viewModel::redoNoteEdit,
                        onFlushAutoSave = viewModel::flushActiveNoteAutoSave,
                        onRequestExit = {
                            viewModel.requestExitNoteEditor { noteNeedingPath ->
                                if (!browserState.settings.defaultNotesFolderUri.isNullOrBlank()) {
                                    noteDefaultLocationPrompt = noteNeedingPath to true
                                } else {
                                    launchNoteFolderTreePicker(noteNeedingPath, true)
                                }
                            }
                        },
                        onRelocateFile = {
                            launchNoteSafPicker(editingNote, false)
                        },
                        onDuplicate = {
                            viewModel.duplicateSingleNoteAndNotify(editingNote)
                        },
                        onSend = {
                            sendNoteDialogTarget = editingNote
                        },
                        onMoveToTrash = {
                            viewModel.moveActiveOrSelectedNoteToTrash(editingNote.id)
                        },
                        onCreateFolder = viewModel::createNoteFolder,
                        onCreateLabel = viewModel::createNoteLabel,
                        onOpenReminderDialog = {
                            reminderDialogTarget = editingNote
                        },
                        onTakePhoto = launchCameraPhotoForActiveNote,
                        onPickImage = {
                            pickNoteImageLauncher.launch(arrayOf("image/*"))
                        },
                        onOpenDrawing = { existingAtt ->
                            activeDrawingTarget = editingNote.id to existingAtt
                        },
                        onToggleRecordAudio = launchVoiceRecordForActiveNote,
                        onPickAudioFile = {
                            pickNoteAudioLauncher.launch(arrayOf("audio/*"))
                        },
                        onTogglePlayAudio = viewModel.noteAudioController::togglePlay,
                        recentDocuments = recentDocuments,
                        onSelectRecent = viewModel::switchToRecentDocument,
                        onSeekAudio = viewModel.noteAudioController::seekTo
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            ActiveScreen.Templates -> {
                TemplatesScreen(
                    preferOdf = browserState.settings.preferOdfFormat,
                    onBack = viewModel::navigateToBrowser,
                    onCreateFromTemplate = { mod, title, fmt, tplId ->
                        viewModel.createNewDocument(mod, title, fmt, tplId)
                    }
                )
            }

            ActiveScreen.Settings -> {
                SettingsScreen(
                    settings = browserState.settings,
                    onBack = viewModel::navigateToBrowser,
                    onThemeModeChange = viewModel::setThemeMode,
                    onPreferOdfChange = viewModel::setPreferOdf,
                    onAutoSaveChange = viewModel::setAutoSave,
                    onAuthorNameChange = viewModel::setAuthorName,
                    onShowFormattingMarksChange = viewModel::setShowFormattingMarks,
                    onConfigureAppLock = { enabled, newPin, useBio ->
                        if (enabled) isSessionUnlocked = true
                        viewModel.configureAppLock(enabled, newPin, useBio)
                    },
                    onExportNotesBackup = launchExportNotesBackup,
                    onImportNotesBackup = launchImportNotesBackup
                )
            }

            ActiveScreen.Scanner -> {
                val isDark = when (browserState.settings.themeMode) {
                    AppThemeMode.DARK -> true
                    AppThemeMode.LIGHT -> false
                    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                }
                DocumentScannerScreen(
                    isDarkTheme = isDark,
                    isSavingPdf = isSavingScanPdf,
                    savingProgressText = scanSaveProgressText,
                    onBack = viewModel::navigateToBrowser,
                    onSaveScannedPdf = viewModel::saveScannedPdf,
                    onMessage = viewModel::postMessage
                )
            }

            is ActiveScreen.PdfTools -> {
                PdfToolsScreen(
                    initialPdf = screen.initialPdf,
                    availablePdfs = allPdfDocs,
                    availableOfficeDocs = allOfficeDocs,
                    onBack = viewModel::navigateToBrowser,
                    onImportPdfFromDevice = launchExternalPdfPicker,
                    onOpenPdfViewer = { doc, annotate ->
                        if (annotate) viewModel.openPdfInAnnotateMode(doc) else viewModel.openDocument(doc)
                    },
                    onOpenPdfEdit = viewModel::openPdfInEditMode,
                    onOpenPdfOrganizer = viewModel::navigateToPdfOrganizer,
                    onOpenScanner = viewModel::navigateToScanner,
                    onMergePdfs = { sources, title ->
                        viewModel.mergePdfDocuments(sources, title)
                    },
                    onSplitPdf = { src, mode, baseTitle ->
                        viewModel.splitPdfDocument(src, mode, baseTitle)
                    },
                    onCreatePdfFromImages = { uris, title, searchable ->
                        viewModel.createPdfFromImages(uris, title, searchable)
                    },
                    onExportPdfToImages = { src, pageIndices, fmt ->
                        viewModel.exportPdfToImages(src, pageIndices, fmt) { chooser ->
                            context.startActivity(chooser)
                        }
                    },
                    onMakePdfSearchableOcr = { src, overwrite, newTitle ->
                        viewModel.makePdfSearchableWithOcr(src, overwrite, newTitle)
                    },
                    onFillAcroForm = { src, texts, checks, flatten, overwrite, newTitle ->
                        viewModel.fillPdfAcroForm(src, texts, checks, flatten, overwrite, newTitle)
                    },
                    onComparePdfs = { docA, docB, onResult ->
                        viewModel.comparePdfDocuments(docA, docB, onResult)
                    },
                    onSaveAiTextAsDocument = viewModel::saveAiTextAsWriterDocument,
                    onShowMessage = viewModel::postMessage,
                    onConvertPdfToDocx = viewModel::convertPdfToDocx,
                    onConvertOfficeToPdf = viewModel::convertOfficeToPdfInLibrary,
                    onApplyWatermark = { src, opts, overwrite, outTitle ->
                        viewModel.annotateOrMarkPdfDocument(
                            source = src,
                            inkStrokes = emptyList(),
                            textStamps = emptyList(),
                            watermark = opts,
                            overwriteExisting = overwrite,
                            newTitle = if (overwrite) null else outTitle
                        )
                    },
                    onCompressPdf = { src, level, outTitle ->
                        viewModel.compressPdfDocument(src, level, outTitle)
                    },
                    onProtectPdf = { src, pwd, print, copy, outTitle ->
                        viewModel.protectPdfDocument(src, pwd, print, copy, outTitle)
                    },
                    onUnlockPdf = { src, pwd, outTitle ->
                        viewModel.unlockPdfDocument(src, pwd, outTitle)
                    }
                )
            }

            is ActiveScreen.PdfOrganizer -> {
                PdfOrganizerScreen(
                    entity = screen.entity,
                    availablePdfs = allPdfDocs,
                    onBack = { viewModel.openDocument(screen.entity) },
                    onImportPdfFromDevice = launchExternalPdfPicker,
                    onSaveOrganized = { specs, overwrite, newTitle ->
                        viewModel.organizePdfDocument(screen.entity, specs, overwrite, newTitle)
                    },
                    onExtractPagesToNewPdf = { specs, title ->
                        viewModel.organizePdfDocument(screen.entity, specs, overwriteExisting = false, newTitle = title)
                    }
                )
            }

            is ActiveScreen.WriterEditor -> {
                val doc = writerDoc
                val isDark = when (browserState.settings.themeMode) {
                    AppThemeMode.DARK -> true
                    AppThemeMode.LIGHT -> false
                    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                }
                val toggleTheme = {
                    viewModel.setThemeMode(if (isDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
                }
                val createQuickDoc: (OfficeModule) -> Unit = { mod ->
                    val fmt = if (browserState.settings.preferOdfFormat) mod.defaultOdfFormat else mod.defaultMsFormat
                    val title = when (mod) {
                        OfficeModule.WRITER -> "Nuevo documento"
                        OfficeModule.CALC -> "Nueva hoja de cálculo"
                        OfficeModule.IMPRESS -> "Nueva presentación"
                    }
                    viewModel.createNewDocument(mod, title, fmt)
                }
                if (doc != null) {
                    WriterEditorScreen(
                        entity = screen.entity,
                        document = doc,
                        paginatedDocument = writerPagination,
                        hasUnsavedChanges = hasUnsaved,
                        canUndo = canUndo,
                        canRedo = canRedo,
                        showFormattingMarks = browserState.settings.showFormattingMarks,
                        isDarkTheme = isDark,
                        zoomPercent = editorZoomPercent,
                        onZoomChange = viewModel::setEditorZoomPercent,
                        openMenuIndex = openRibbonMenuIndex,
                        onToggleMenu = viewModel::toggleRibbonMenu,
                        onCloseMenu = viewModel::closeRibbonMenu,
                        onBack = viewModel::navigateToBrowser,
                        onSwitchModule = viewModel::switchToModule,
                        onTitleChange = viewModel::updateActiveTitle,
                        onNewDocument = createQuickDoc,
                        onOpenFromDevice = {
                            pendingOpenExpectedModule = OfficeModule.WRITER
                            openDocumentLauncher.launch(DocumentFormat.supportedMimeTypesFor(OfficeModule.WRITER))
                        },
                        onToggleTheme = toggleTheme,
                        recentDocuments = recentDocuments,
                        onSelectRecent = viewModel::switchToRecentDocument,
                        onUpdateDocument = { updated -> viewModel.updateWriterDocument { updated } },
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onSave = { viewModel.saveActiveDocument() },
                        onExportFile = { saveAsPickerEntity = screen.entity },
                        onExportPdf = { viewModel.requestExport(screen.entity, asPdf = true, targetFormat = DocumentFormat.PDF) },
                        onShare = {
                            viewModel.buildShareIntent(screen.entity, asPdf = false) { chooser ->
                                context.startActivity(chooser)
                            }
                        },
                        onDiscardAndBack = viewModel::discardAndNavigateToBrowser,
                        onMessage = viewModel::postMessage
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            is ActiveScreen.CalcEditor -> {
                val wb = calcWorkbook
                val isDark = when (browserState.settings.themeMode) {
                    AppThemeMode.DARK -> true
                    AppThemeMode.LIGHT -> false
                    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                }
                val toggleTheme = {
                    viewModel.setThemeMode(if (isDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
                }
                val createQuickDoc: (OfficeModule) -> Unit = { mod ->
                    val fmt = if (browserState.settings.preferOdfFormat) mod.defaultOdfFormat else mod.defaultMsFormat
                    val title = when (mod) {
                        OfficeModule.WRITER -> "Nuevo documento"
                        OfficeModule.CALC -> "Nueva hoja de cálculo"
                        OfficeModule.IMPRESS -> "Nueva presentación"
                    }
                    viewModel.createNewDocument(mod, title, fmt)
                }
                if (wb != null) {
                    CalcEditorScreen(
                        entity = screen.entity,
                        workbook = wb,
                        hasUnsavedChanges = hasUnsaved,
                        canUndo = canUndo,
                        canRedo = canRedo,
                        isDarkTheme = isDark,
                        zoomPercent = editorZoomPercent,
                        onZoomChange = viewModel::setEditorZoomPercent,
                        openMenuIndex = openRibbonMenuIndex,
                        onToggleMenu = viewModel::toggleRibbonMenu,
                        onCloseMenu = viewModel::closeRibbonMenu,
                        onBack = viewModel::navigateToBrowser,
                        onSwitchModule = viewModel::switchToModule,
                        onTitleChange = viewModel::updateActiveTitle,
                        onNewDocument = createQuickDoc,
                        onOpenFromDevice = {
                            pendingOpenExpectedModule = OfficeModule.CALC
                            openDocumentLauncher.launch(DocumentFormat.supportedMimeTypesFor(OfficeModule.CALC))
                        },
                        onToggleTheme = toggleTheme,
                        recentDocuments = recentDocuments,
                        onSelectRecent = viewModel::switchToRecentDocument,
                        onUpdateWorkbook = { updated -> viewModel.updateCalcWorkbook { updated } },
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onSave = { viewModel.saveActiveDocument() },
                        onConvertFormat = { fmt ->
                            viewModel.convertActiveOrSelectedDocument(screen.entity, fmt, openConverted = true)
                        },
                        onExportFile = { saveAsPickerEntity = screen.entity },
                        onExportPdf = { viewModel.requestExport(screen.entity, asPdf = true, targetFormat = DocumentFormat.PDF) },
                        onShare = {
                            viewModel.buildShareIntent(screen.entity, asPdf = false) { chooser ->
                                context.startActivity(chooser)
                            }
                        },
                        onMessage = viewModel::postMessage
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            is ActiveScreen.ImpressEditor -> {
                val pres = impressPres
                val isDark = when (browserState.settings.themeMode) {
                    AppThemeMode.DARK -> true
                    AppThemeMode.LIGHT -> false
                    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                }
                val toggleTheme = {
                    viewModel.setThemeMode(if (isDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
                }
                val createQuickDoc: (OfficeModule) -> Unit = { mod ->
                    val fmt = if (browserState.settings.preferOdfFormat) mod.defaultOdfFormat else mod.defaultMsFormat
                    val title = when (mod) {
                        OfficeModule.WRITER -> "Nuevo documento"
                        OfficeModule.CALC -> "Nueva hoja de cálculo"
                        OfficeModule.IMPRESS -> "Nueva presentación"
                    }
                    viewModel.createNewDocument(mod, title, fmt)
                }
                if (pres != null) {
                    ImpressEditorScreen(
                        entity = screen.entity,
                        presentation = pres,
                        hasUnsavedChanges = hasUnsaved,
                        canUndo = canUndo,
                        canRedo = canRedo,
                        isDarkTheme = isDark,
                        zoomPercent = editorZoomPercent,
                        onZoomChange = viewModel::setEditorZoomPercent,
                        openMenuIndex = openRibbonMenuIndex,
                        onToggleMenu = viewModel::toggleRibbonMenu,
                        onCloseMenu = viewModel::closeRibbonMenu,
                        onBack = viewModel::navigateToBrowser,
                        onSwitchModule = viewModel::switchToModule,
                        onTitleChange = viewModel::updateActiveTitle,
                        onNewDocument = createQuickDoc,
                        onOpenFromDevice = {
                            pendingOpenExpectedModule = OfficeModule.IMPRESS
                            openDocumentLauncher.launch(DocumentFormat.supportedMimeTypesFor(OfficeModule.IMPRESS))
                        },
                        onToggleTheme = toggleTheme,
                        recentDocuments = recentDocuments,
                        onSelectRecent = viewModel::switchToRecentDocument,
                        onUpdatePresentation = { updated -> viewModel.updateImpressPresentation { updated } },
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onSave = { viewModel.saveActiveDocument() },
                        onExportFile = { saveAsPickerEntity = screen.entity },
                        onExportPdf = { viewModel.requestExport(screen.entity, asPdf = true, targetFormat = DocumentFormat.PDF) },
                        onShare = {
                            viewModel.buildShareIntent(screen.entity, asPdf = false) { chooser ->
                                context.startActivity(chooser)
                            }
                        },
                        onMessage = viewModel::postMessage
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            is ActiveScreen.PdfViewer -> {
                val isDark = when (browserState.settings.themeMode) {
                    AppThemeMode.DARK -> true
                    AppThemeMode.LIGHT -> false
                    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                }
                val toggleTheme = {
                    viewModel.setThemeMode(if (isDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
                }
                PdfViewerScreen(
                    entity = screen.entity,
                    pdfFile = File(screen.entity.filePath),
                    availablePdfs = allPdfDocs,
                    savedSignatures = browserState.settings.savedSignatures,
                    startInAnnotateMode = screen.startInAnnotateMode,
                    startInEditMode = screen.startInEditMode,
                    isDarkTheme = isDark,
                    zoomPercent = editorZoomPercent,
                    onZoomChange = viewModel::setEditorZoomPercent,
                    openMenuIndex = openRibbonMenuIndex,
                    onToggleMenu = viewModel::toggleRibbonMenu,
                    onCloseMenu = viewModel::closeRibbonMenu,
                    pdfSearchState = pdfSearchState,
                    onTogglePdfSearch = { active ->
                        if (active) {
                            viewModel.openPdfSearch(File(screen.entity.filePath))
                        } else {
                            viewModel.closePdfSearch()
                        }
                    },
                    onPdfSearchQueryChange = viewModel::setPdfSearchQuery,
                    onNextPdfSearchMatch = viewModel::nextPdfSearchMatch,
                    onPreviousPdfSearchMatch = viewModel::previousPdfSearchMatch,
                    onEnsurePdfSearchIndexed = { force ->
                        viewModel.ensurePdfSearchIndexed(File(screen.entity.filePath), force)
                    },
                    conversionState = pdfConversionState,
                    onBack = viewModel::navigateToBrowser,
                    onSwitchModule = viewModel::switchToModule,
                    onOpenFromDevice = {
                        pendingOpenExpectedModule = null
                        openDocumentLauncher.launch(arrayOf(DocumentFormat.PDF.mimeType))
                    },
                    onImportPdfFromDevice = launchExternalPdfPicker,
                    onRename = { newName ->
                        viewModel.renameActivePdf(screen.entity, newName)
                    },
                    recentDocuments = recentDocuments,
                    onSelectRecent = viewModel::switchToRecentDocument,
                    onToggleTheme = toggleTheme,
                    onExportToDocx = {
                        viewModel.convertPdfToDocx(screen.entity)
                    },
                    onRetryExportToDocx = {
                        viewModel.convertPdfToDocx(screen.entity)
                    },
                    onDismissConversionError = viewModel::dismissPdfConversionError,
                    onOpenOrganizer = { viewModel.navigateToPdfOrganizer(screen.entity) },
                    onMergePdfs = { sources, title ->
                        viewModel.mergePdfDocuments(sources, title)
                    },
                    onSplitPdf = { mode, baseTitle ->
                        viewModel.splitPdfDocument(screen.entity, mode, baseTitle)
                    },
                    onSaveAnnotations = { inks, stamps, sigs, watermark, overwrite, newTitle ->
                        viewModel.annotateOrMarkPdfDocument(
                            source = screen.entity,
                            inkStrokes = inks,
                            textStamps = stamps,
                            signatures = sigs,
                            watermark = watermark,
                            overwriteExisting = overwrite,
                            newTitle = newTitle
                        )
                    },
                    onSavePdfEdits = { modifications, addedTexts, addedImages, metadataUpdate, overwrite, newTitle ->
                        viewModel.editPdfDocument(
                            source = screen.entity,
                            modifications = modifications,
                            addedTexts = addedTexts,
                            addedImages = addedImages,
                            metadataUpdate = metadataUpdate,
                            overwriteExisting = overwrite,
                            newTitle = newTitle
                        )
                    },
                    onSaveReusableSignature = viewModel::saveReusableSignature,
                    onDeleteReusableSignature = viewModel::deleteReusableSignature,
                    onCompressPdf = { level, outTitle ->
                        viewModel.compressPdfDocument(screen.entity, level, outTitle)
                    },
                    onProtectPdf = { pwd, print, copy, outTitle ->
                        viewModel.protectPdfDocument(screen.entity, pwd, print, copy, outTitle)
                    },
                    onUnlockPdf = { pwd, outTitle ->
                        viewModel.unlockPdfDocument(screen.entity, pwd, outTitle)
                    },
                    onExportPdfToImages = { pageIndices, fmt ->
                        viewModel.exportPdfToImages(screen.entity, pageIndices, fmt) { chooser ->
                            context.startActivity(chooser)
                        }
                    },
                    onMakePdfSearchableOcr = { overwrite, newTitle ->
                        viewModel.makePdfSearchableWithOcr(screen.entity, overwrite, newTitle)
                    },
                    onFillAcroForm = { texts, checks, flatten, overwrite, newTitle ->
                        viewModel.fillPdfAcroForm(screen.entity, texts, checks, flatten, overwrite, newTitle)
                    },
                    onCompareWithPdf = { otherPdf, onResult ->
                        viewModel.comparePdfDocuments(screen.entity, otherPdf, onResult)
                    },
                    onSaveAiTextAsDocument = viewModel::saveAiTextAsWriterDocument,
                    onShowMessage = viewModel::postMessage,
                    onSaveAs = {
                        viewModel.requestExport(screen.entity, asPdf = false)
                    },
                    onShare = {
                        viewModel.buildShareIntent(screen.entity, asPdf = false) { chooser ->
                            context.startActivity(chooser)
                        }
                    }
                )
            }
        }

        // Diálogos globales de conversión PDF -> DOCX cuando se invoca desde el explorador
        if (activeScreen !is ActiveScreen.PdfViewer) {
            when (val conv = pdfConversionState) {
                is PdfConversionUiState.InProgress -> {
                    val progress = if (conv.totalPages > 0) {
                        (conv.currentPage.toFloat() / conv.totalPages.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    AlertDialog(
                        onDismissRequest = {},
                        title = { Text("Exportando PDF a DOCX") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(conv.message, style = MaterialTheme.typography.bodyMedium)
                                if (conv.totalPages > 0) {
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        color = WriterBlue,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        color = WriterBlue,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        },
                        confirmButton = {}
                    )
                }

                is PdfConversionUiState.Error -> {
                    AlertDialog(
                        onDismissRequest = viewModel::dismissPdfConversionError,
                        title = { Text("Error al exportar PDF a DOCX") },
                        text = { Text(conv.message) },
                        confirmButton = {
                            Button(
                                onClick = { viewModel.convertPdfToDocx(conv.sourceEntity) },
                                colors = ButtonDefaults.buttonColors(containerColor = WriterBlue)
                            ) { Text("Reintentar") }
                        },
                        dismissButton = {
                            TextButton(onClick = viewModel::dismissPdfConversionError) {
                                Text("Cancelar")
                            }
                        }
                    )
                }

                PdfConversionUiState.Idle -> Unit
            }
        }

        // Diálogos globales de operaciones PDF (Unir, Dividir, Organizar, Comprimir, Proteger, Anotar)
        when (val op = pdfOperationState) {
            is PdfOperationUiState.InProgress -> {
                AlertDialog(
                    onDismissRequest = {},
                    title = { Text(op.title) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(op.message, style = MaterialTheme.typography.bodyMedium)
                            if (op.total > 0) {
                                val fraction = (op.current.toFloat() / op.total.toFloat()).coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    color = PdfRed,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = PdfRed,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    },
                    confirmButton = {}
                )
            }

            is PdfOperationUiState.Error -> {
                AlertDialog(
                    onDismissRequest = viewModel::dismissPdfOperationError,
                    title = { Text(op.title) },
                    text = { Text(op.message) },
                    confirmButton = {
                        Button(
                            onClick = viewModel::dismissPdfOperationError,
                            colors = ButtonDefaults.buttonColors(containerColor = PdfRed)
                        ) { Text("Entendido") }
                    }
                )
            }

            PdfOperationUiState.Idle -> Unit
        }

        saveAsPickerEntity?.let { doc ->
            SaveAsFormatPickerDialog(
                entity = doc,
                preferOdfByDefault = browserState.settings.preferOdfFormat,
                onDismiss = { saveAsPickerEntity = null },
                onConfirm = { chosenFormat ->
                    saveAsPickerEntity = null
                    viewModel.requestExport(doc, asPdf = false, targetFormat = chosenFormat)
                }
            )
        }

        activeDrawingTarget?.let { (noteId, existingAtt) ->
            NoteDrawingCanvasScreen(
                existingFilePath = existingAtt?.localPath,
                onBack = { activeDrawingTarget = null },
                onSaveBitmap = { bitmap ->
                    if (activeNote?.id == noteId) {
                        viewModel.saveDrawingBitmapToActiveNote(bitmap, existingAtt?.id)
                    }
                    activeDrawingTarget = null
                }
            )
        }

        reminderDialogTarget?.let { targetNote ->
            NoteReminderDialog(
                initialReminder = targetNote.reminder,
                onDismiss = { reminderDialogTarget = null },
                onRequestLocationPermission = {
                    val perms = arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                    notificationAndLocationPermissionLauncher.launch(perms)
                },
                onRequestPermissionsAndSave = { reminder ->
                    val needed = buildList {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        if (reminder.latitude != null &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                        ) {
                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                    }
                    if (needed.isNotEmpty()) {
                        notificationAndLocationPermissionLauncher.launch(needed.toTypedArray())
                    }
                    viewModel.saveReminderForNote(targetNote.id, reminder)
                    reminderDialogTarget = null
                },
                onRemoveReminder = {
                    viewModel.removeReminderForNote(targetNote.id)
                    reminderDialogTarget = null
                }
            )
        }

        sendNoteDialogTarget?.let { targetNote ->
            com.example.engine.notes.SendNoteFormatDialog(
                note = targetNote,
                onDismiss = { sendNoteDialogTarget = null },
                onConfirmSend = { chosenFormat ->
                    sendNoteDialogTarget = null
                    viewModel.buildNoteShareChooser(targetNote, chosenFormat) { chooser ->
                        context.startActivity(chooser)
                    }
                }
            )
        }

        noteDefaultLocationPrompt?.let { (targetNote, exitAfter) ->
            val defaultName = browserState.settings.defaultNotesFolderName ?: "Ubicación por defecto"
            AlertDialog(
                onDismissRequest = {
                    noteDefaultLocationPrompt = null
                    viewModel.onNoteSafPickerCancelled(targetNote.id, exitEditorAfterCancel = exitAfter)
                },
                title = { Text("Ubicar nota") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "¿Quieres guardar «${targetNote.effectiveTitle()}» en el mismo sitio por defecto ($defaultName) o elegir una nueva ubicación?"
                        )
                        TextButton(
                            onClick = {
                                noteDefaultLocationPrompt = null
                                viewModel.onNoteSafPickerCancelled(targetNote.id, exitEditorAfterCancel = exitAfter)
                            }
                        ) {
                            Text("Dejar en «Sin ubicar»")
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            noteDefaultLocationPrompt = null
                            viewModel.saveNoteToDefaultFolder(
                                noteId = targetNote.id,
                                exitEditorAfterSave = exitAfter
                            ) { fallbackNote ->
                                launchNoteFolderTreePicker(fallbackNote, exitAfter)
                            }
                        }
                    ) {
                        Text("Mismo sitio por defecto")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            noteDefaultLocationPrompt = null
                            launchNoteFolderTreePicker(targetNote, exitAfter)
                        }
                    ) {
                        Text("Nueva ubicación")
                    }
                }
            )
        }

        if (showExportBackupPwdDialog) {
            var pwdInput by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showExportBackupPwdDialog = false },
                title = { Text("Exportar copia de Notas") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Opcional: escribe una contraseña para cifrar con AES-256. Déjala vacía para exportar sin contraseña.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = pwdInput,
                            onValueChange = { pwdInput = it },
                            label = { Text("Contraseña (opcional)") },
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showExportBackupPwdDialog = false
                            pendingBackupPassword = pwdInput.ifEmpty { null }
                            val dateSuffix = java.text.SimpleDateFormat("yyMMdd_HHmm", java.util.Locale.forLanguageTag("es-ES"))
                                .format(java.util.Date())
                            exportNotesBackupLauncher.launch(
                                com.example.engine.notes.NotesBackupEngine.MIME_NXBACKUP to "NexoNotas_Copia_$dateSuffix.nxbackup"
                            )
                        }
                    ) { Text("Elegir archivo") }
                },
                dismissButton = {
                    TextButton(onClick = { showExportBackupPwdDialog = false }) { Text("Cancelar") }
                }
            )
        }

        pendingEncryptedImport?.let { (encUri, isBackup) ->
            var pwdInput by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = viewModel::dismissEncryptedImportPrompt,
                title = { Text("Archivo cifrado") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (isBackup) "Esta copia .nxbackup está cifrada. Introduce su contraseña:"
                            else "Esta nota .nxn está cifrada. Introduce su contraseña:",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = pwdInput,
                            onValueChange = { pwdInput = it },
                            label = { Text("Contraseña") },
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (isBackup) {
                                viewModel.importNotesBackupFromUri(encUri, pwdInput)
                            } else {
                                viewModel.importAndOpenNxnUri(encUri, resolveSafDisplayName(context, encUri), pwdInput)
                            }
                        },
                        enabled = pwdInput.isNotEmpty()
                    ) { Text("Desbloquear") }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissEncryptedImportPrompt) { Text("Cancelar") }
                }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        )
    }
    }
}

@Composable
private fun SaveAsFormatPickerDialog(
    entity: DocumentEntity,
    preferOdfByDefault: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (DocumentFormat) -> Unit
) {
    val availableFormats = remember(entity.module) {
        DocumentFormat.writableFormatsFor(entity.module)
    }
    val initialFormat = DocumentFormat.defaultFormatFor(entity.module, preferOdfByDefault)
        .takeIf { it in availableFormats } ?: availableFormats.first()
    var selectedFormat by remember(entity.id, preferOdfByDefault) { mutableStateOf(initialFormat) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Guardar copia como") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Elige el formato antes de seleccionar la ubicación de guardado:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                availableFormats.forEach { fmt ->
                    val isSelected = fmt == selectedFormat
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedFormat = fmt }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { selectedFormat = fmt }
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = fmt.spanishDescription,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selectedFormat) }) {
                Text("Continuar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

private fun resolveSafDisplayName(context: Context, uri: Uri): String? {
    runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val v = cursor.getString(idx)
                    if (!v.isNullOrBlank()) return v
                }
            }
        }
    }
    return uri.lastPathSegment
}

private class DynamicMimeCreateDocumentContract : ActivityResultContract<Pair<String, String>, Uri?>() {
    override fun createIntent(context: Context, input: Pair<String, String>): Intent {
        val (mimeType, suggestedName) = input
        return Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(mimeType)
            .putExtra(Intent.EXTRA_TITLE, suggestedName)
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        return if (resultCode == Activity.RESULT_OK) intent?.data else null
    }
}
