package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.isSystemInDarkTheme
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
        when (intent?.action) {
            Intent.ACTION_VIEW -> {
                val uri: Uri = intent.data ?: return
                viewModel.importExternalUri(uri)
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
    val activeScreen by viewModel.activeScreen.collectAsStateWithLifecycle()
    val writerDoc by viewModel.writerDoc.collectAsStateWithLifecycle()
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

    val snackbarHostState = remember { SnackbarHostState() }
    var pendingPdfImportCallback by remember { mutableStateOf<((DocumentEntity) -> Unit)?>(null) }
    val lockActive = browserState.settings.appLockEnabled && browserState.settings.appLockPinHash.isNotBlank()
    var isSessionUnlocked by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importExternalUri(uri)
        }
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
            val ext = if (req.asPdf) "pdf" else req.entity.formatExtension
            val mimeType = if (req.asPdf) "application/pdf" else req.entity.format.mimeType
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
                        openDocumentLauncher.launch(DocumentFormat.supportedMimeTypes())
                    },
                    onOpenScanner = viewModel::navigateToScanner,
                    onOpenPdfTools = viewModel::navigateToPdfTools,
                    onOpenPdfOrganizer = viewModel::navigateToPdfOrganizer,
                    onOpenPdfAnnotate = viewModel::openPdfInAnnotateMode,
                    onOpenTemplates = viewModel::navigateToTemplates,
                    onOpenSettings = viewModel::navigateToSettings,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onRenameDocument = viewModel::renameDocument,
                    onDuplicateDocument = viewModel::duplicateDocument,
                    onConvertFormat = { doc, target ->
                        viewModel.convertActiveOrSelectedDocument(doc, target, openConverted = false)
                    },
                    onExportDocument = { doc, asPdf ->
                        viewModel.requestExport(doc, asPdf)
                    },
                    onShareDocument = { doc, asPdf ->
                        viewModel.buildShareIntent(doc, asPdf) { chooser ->
                            context.startActivity(chooser)
                        }
                    },
                    onDeleteDocument = viewModel::deleteDocument,
                    onFolderSelect = viewModel::setSelectedFolder,
                    onCreateFolder = viewModel::createCustomFolder,
                    onDeleteFolder = viewModel::deleteCustomFolder,
                    onMoveToFolder = viewModel::moveDocumentToFolder,
                    onRestoreFromTrash = viewModel::restoreFromTrash,
                    onEmptyTrash = viewModel::emptyTrash
                )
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
                    }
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
                            openDocumentLauncher.launch(DocumentFormat.supportedMimeTypes())
                        },
                        onToggleTheme = toggleTheme,
                        onUpdateDocument = { updated -> viewModel.updateWriterDocument { updated } },
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onSave = { viewModel.saveActiveDocument() },
                        onExportFile = { viewModel.requestExport(screen.entity, asPdf = false) },
                        onExportPdf = { viewModel.requestExport(screen.entity, asPdf = true) },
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
                            openDocumentLauncher.launch(DocumentFormat.supportedMimeTypes())
                        },
                        onToggleTheme = toggleTheme,
                        onUpdateWorkbook = { updated -> viewModel.updateCalcWorkbook { updated } },
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onSave = { viewModel.saveActiveDocument() },
                        onConvertFormat = { fmt ->
                            viewModel.convertActiveOrSelectedDocument(screen.entity, fmt, openConverted = true)
                        },
                        onExportFile = { viewModel.requestExport(screen.entity, asPdf = false) },
                        onExportPdf = { viewModel.requestExport(screen.entity, asPdf = true) },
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
                            openDocumentLauncher.launch(DocumentFormat.supportedMimeTypes())
                        },
                        onToggleTheme = toggleTheme,
                        onUpdatePresentation = { updated -> viewModel.updateImpressPresentation { updated } },
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onSave = { viewModel.saveActiveDocument() },
                        onExportFile = { viewModel.requestExport(screen.entity, asPdf = false) },
                        onExportPdf = { viewModel.requestExport(screen.entity, asPdf = true) },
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
                    isDarkTheme = isDark,
                    zoomPercent = editorZoomPercent,
                    onZoomChange = viewModel::setEditorZoomPercent,
                    openMenuIndex = openRibbonMenuIndex,
                    onToggleMenu = viewModel::toggleRibbonMenu,
                    onCloseMenu = viewModel::closeRibbonMenu,
                    conversionState = pdfConversionState,
                    onBack = viewModel::navigateToBrowser,
                    onSwitchModule = viewModel::switchToModule,
                    onOpenFromDevice = {
                        openDocumentLauncher.launch(DocumentFormat.supportedMimeTypes())
                    },
                    onImportPdfFromDevice = launchExternalPdfPicker,
                    onRename = { newName ->
                        viewModel.renameActivePdf(screen.entity, newName)
                    },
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
