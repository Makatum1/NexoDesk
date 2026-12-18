package com.example.ui.editors

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StayCurrentLandscape
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DocumentEntity
import com.example.data.SavedSignature
import com.example.engine.OcrTextHelper
import com.example.engine.PdfComparisonReport
import com.example.engine.PdfCompressionLevel
import com.example.engine.PdfImageExportFormat
import com.example.engine.PdfInkAnnotation
import com.example.engine.PdfNormalizedRect
import com.example.engine.PdfSignaturePlacement
import com.example.engine.PdfSplitMode
import com.example.engine.PdfTextStampAnnotation
import com.example.engine.PdfToDocxConverter
import com.example.engine.PdfWatermarkOptions
import com.example.model.OfficeModule
import com.example.ui.components.FocalZoomMath
import com.example.ui.components.NotebookbarRibbon
import com.example.ui.components.OfficeStatusBarWithZoom
import com.example.ui.components.OfficeToolbarButton
import com.example.ui.components.RibbonActionButton
import com.example.ui.components.RibbonGroup
import com.example.ui.components.ZoomPercentageIndicatorOverlay
import com.example.ui.components.commitFocalPosition
import com.example.ui.components.commitFocalScroll
import com.example.ui.components.detectTwoFingerPinchZoom
import com.example.ui.components.findLazyListFocalAnchor
import com.example.ui.components.rememberFocalPinchZoomState
import com.example.ui.components.rememberNexoDeskTtsController
import com.example.ui.theme.CalcGreen
import com.example.ui.theme.CanvasBackdropDark
import com.example.ui.theme.CanvasBackdropLight
import com.example.ui.theme.ImpressAmber
import com.example.ui.theme.PdfRed
import com.example.ui.theme.WriterBlue
import com.example.viewmodel.PdfConversionUiState
import com.example.viewmodel.PdfViewerSearchState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private val PDF_RIBBON_TABS = listOf("Archivo", "Ver", "Organizar", "Anotar")

private data class PdfZoomCommit(
    val orientation: PdfViewOrientation,
    val targetOrthoScroll: Int,
    val anchorIdx: Int,
    val anchorFraction: Float,
    val targetScreenMain: Float,
    val scaleRatio: Float,
    val capturedItemSizes: Map<Int, Int>,
    val fallbackItemSizeNew: Float
)

private data class PdfDocumentHandle(
    val pfd: ParcelFileDescriptor,
    val renderer: PdfRenderer,
    val pageCount: Int
) {
    fun closeQuietly() {
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }
}

@Composable
fun PdfViewerScreen(
    entity: DocumentEntity,
    pdfFile: File,
    availablePdfs: List<DocumentEntity>,
    savedSignatures: List<SavedSignature> = emptyList(),
    startInAnnotateMode: Boolean = false,
    isDarkTheme: Boolean,
    zoomPercent: Float = 100f,
    onZoomChange: (Float) -> Unit = {},
    openMenuIndex: Int? = null,
    onToggleMenu: (Int) -> Unit = {},
    onCloseMenu: () -> Unit = {},
    pdfSearchState: PdfViewerSearchState = PdfViewerSearchState(),
    onTogglePdfSearch: (Boolean) -> Unit = {},
    onPdfSearchQueryChange: (String) -> Unit = {},
    onNextPdfSearchMatch: () -> Unit = {},
    onPreviousPdfSearchMatch: () -> Unit = {},
    onEnsurePdfSearchIndexed: (Boolean) -> Unit = {},
    conversionState: PdfConversionUiState,
    onBack: () -> Unit,
    onSwitchModule: (OfficeModule) -> Unit,
    onOpenFromDevice: () -> Unit,
    onImportPdfFromDevice: (onImported: (DocumentEntity) -> Unit) -> Unit,
    onRename: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onExportToDocx: () -> Unit,
    onRetryExportToDocx: () -> Unit,
    onDismissConversionError: () -> Unit,
    onOpenOrganizer: () -> Unit,
    onMergePdfs: (sources: List<DocumentEntity>, outputTitle: String) -> Unit,
    onSplitPdf: (mode: PdfSplitMode, outputBaseTitle: String) -> Unit,
    onSaveAnnotations: (
        inkStrokes: List<PdfInkAnnotation>,
        textStamps: List<PdfTextStampAnnotation>,
        signatures: List<PdfSignaturePlacement>,
        watermark: PdfWatermarkOptions?,
        overwriteExisting: Boolean,
        newTitle: String?
    ) -> Unit,
    onSaveReusableSignature: (name: String, strokes: List<List<Pair<Float, Float>>>, colorArgb: Int) -> Unit = { _, _, _ -> },
    onDeleteReusableSignature: (String) -> Unit = {},
    onCompressPdf: (level: PdfCompressionLevel, outputTitle: String) -> Unit,
    onProtectPdf: (password: String, allowPrinting: Boolean, allowCopying: Boolean, outputTitle: String) -> Unit,
    onUnlockPdf: (password: String, outputTitle: String) -> Unit,
    onExportPdfToImages: (pageIndices: List<Int>?, format: PdfImageExportFormat) -> Unit = { _, _ -> },
    onMakePdfSearchableOcr: (overwrite: Boolean, newTitle: String?) -> Unit = { _, _ -> },
    onFillAcroForm: (
        textValues: Map<String, String>,
        checkValues: Map<String, Boolean>,
        flatten: Boolean,
        overwrite: Boolean,
        newTitle: String?
    ) -> Unit = { _, _, _, _, _ -> },
    onCompareWithPdf: (otherPdf: DocumentEntity, onResult: (PdfComparisonReport) -> Unit) -> Unit = { _, _ -> },
    onSaveAiTextAsDocument: (title: String, bodyText: String) -> Unit = { _, _ -> },
    onShowMessage: (String) -> Unit = {},
    onSaveAs: () -> Unit,
    onShare: () -> Unit
) {
    BackHandler {
        when {
            openMenuIndex != null -> onCloseMenu()
            pdfSearchState.isSearchActive -> onTogglePdfSearch(false)
            else -> onBack()
        }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val renderMutex = remember { Mutex() }
    val ttsController = rememberNexoDeskTtsController()

    var orientation by remember { mutableStateOf(PdfViewOrientation.VERTICAL) }
    var pageRotationDegrees by remember(entity.id) { mutableIntStateOf(0) }
    var nightReadingMode by remember { mutableStateOf(false) }
    val pinchZoomState = rememberFocalPinchZoomState(zoomPercent, minZoom = 50f, maxZoom = 300f)
    var isPinchingZoom by remember { mutableStateOf(false) }
    var showZoomHud by remember { mutableStateOf(false) }
    val displayZoomPercent = pinchZoomState.displayZoomPercent
    val latestSettledZoom by rememberUpdatedState(pinchZoomState.settledZoomPercent)

    LaunchedEffect(displayZoomPercent, isPinchingZoom) {
        if (isPinchingZoom) {
            showZoomHud = true
        } else if (showZoomHud) {
            delay(1200)
            showZoomHud = false
        }
    }

    var showViewMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    // Diálogos Adobe PDF y herramientas avanzadas
    var showMergeDialog by remember { mutableStateOf(false) }
    var showSplitDialog by remember { mutableStateOf(false) }
    var showWatermarkDialog by remember { mutableStateOf(false) }
    var showCompressDialog by remember { mutableStateOf(false) }
    var showProtectDialog by remember { mutableStateOf(false) }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var showTextStampDialog by remember { mutableStateOf(false) }
    var showSaveAnnotationsDialog by remember { mutableStateOf(false) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var showExportImagesDialog by remember { mutableStateOf(false) }
    var showSearchableOcrDialog by remember { mutableStateOf(false) }
    var showAcroFormDialog by remember { mutableStateOf(false) }
    var showComparePickerDialog by remember { mutableStateOf(false) }
    var comparisonResult by remember { mutableStateOf<Pair<String, PdfComparisonReport>?>(null) }
    var ocrExtractedText by remember { mutableStateOf<String?>(null) }
    var isExtractingTextTool by remember { mutableStateOf(false) }
    var showAiAssistantDialog by remember { mutableStateOf(false) }
    var aiSourceText by remember { mutableStateOf("") }

    // Estado de anotaciones / firma
    var activeTool by remember(entity.id, startInAnnotateMode) {
        mutableStateOf(if (startInAnnotateMode) PdfAnnotationTool.PEN else PdfAnnotationTool.NONE)
    }
    var activeInkColor by remember { mutableIntStateOf(android.graphics.Color.rgb(211, 47, 47)) }
    val inkStrokes = remember(entity.id, entity.lastModified) { mutableStateListOf<PdfInkAnnotation>() }
    val textStamps = remember(entity.id, entity.lastModified) { mutableStateListOf<PdfTextStampAnnotation>() }
    val signaturePlacements = remember(entity.id, entity.lastModified) { mutableStateListOf<PdfSignaturePlacement>() }
    val annotationHistory = remember(entity.id, entity.lastModified) { mutableStateListOf<Int>() } // 0=ink, 1=stamp, 2=sig
    var pendingStampDraft by remember { mutableStateOf<Triple<String, Boolean, Int>?>(null) }
    var pendingSignature by remember { mutableStateOf<SavedSignature?>(null) }

    fun loadFullTextForPdfTool(onLoaded: (String) -> Unit) {
        if (isExtractingTextTool) return
        isExtractingTextTool = true
        scope.launch {
            val extracted = PdfToDocxConverter.extractPageTexts(context, pdfFile)
                .getOrNull()
                ?.mapIndexedNotNull { idx, t -> t.trim().takeIf { it.isNotEmpty() }?.let { "Página ${idx + 1}: $it" } }
                ?.joinToString("\n\n")
                .orEmpty()
            val finalText = if (extracted.isNotBlank()) {
                extracted
            } else {
                OcrTextHelper.extractOcrTextFromPdf(context, pdfFile).getOrNull().orEmpty()
            }
            isExtractingTextTool = false
            onLoaded(finalText)
        }
    }

    // Estado del lector PDF
    var reloadNonce by remember { mutableIntStateOf(0) }
    var pdfHandle by remember { mutableStateOf<PdfDocumentHandle?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var isLoadingPdf by remember { mutableStateOf(true) }

    val verticalListState = rememberLazyListState()
    val horizontalListState = rememberLazyListState()
    val verticalHorizScroll = rememberScrollState()
    val horizontalVertScroll = rememberScrollState()

    // Abrir PdfRenderer en Dispatchers.IO y cerrarlo automáticamente al salir
    LaunchedEffect(pdfFile.absolutePath, entity.lastModified, reloadNonce) {
        isLoadingPdf = true
        loadError = null
        pdfHandle?.closeQuietly()
        pdfHandle = null

        val openResult = withContext(Dispatchers.IO) {
            try {
                if (!pdfFile.exists() || pdfFile.length() == 0L) {
                    Result.failure(IllegalStateException("El archivo PDF no se encuentra disponible o está vacío."))
                } else {
                    val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(pfd)
                    val count = renderer.pageCount
                    if (count <= 0) {
                        renderer.close()
                        pfd.close()
                        Result.failure(IllegalStateException("El documento PDF no contiene páginas visibles."))
                    } else {
                        Result.success(PdfDocumentHandle(pfd, renderer, count))
                    }
                }
            } catch (sec: SecurityException) {
                Result.failure(
                    SecurityException("Este archivo PDF está protegido con contraseña y no se puede abrir.")
                )
            } catch (t: Throwable) {
                Result.failure(
                    IllegalStateException("No se pudo leer el archivo PDF. Puede estar dañado o tener un formato incompatible.")
                )
            }
        }

        openResult
            .onSuccess { handle ->
                pdfHandle = handle
                isLoadingPdf = false
            }
            .onFailure { err ->
                loadError = err.localizedMessage ?: "Error al abrir el PDF."
                isLoadingPdf = false
            }
    }

    DisposableEffect(Unit) {
        onDispose {
            pdfHandle?.closeQuietly()
            pdfHandle = null
        }
    }

    // Re-indexar automáticamente cuando se abre el buscador o cambia el archivo tras OCR/organizar
    LaunchedEffect(pdfSearchState.isSearchActive, pdfFile.absolutePath, entity.lastModified, reloadNonce) {
        if (pdfSearchState.isSearchActive) {
            onEnsurePdfSearchIndexed(reloadNonce > 0)
        }
    }

    val currentPageNumber by remember(orientation) {
        derivedStateOf {
            val idx = if (orientation == PdfViewOrientation.VERTICAL) {
                verticalListState.firstVisibleItemIndex
            } else {
                horizontalListState.firstVisibleItemIndex
            }
            idx + 1
        }
    }

    val backdropColor = if (isDarkTheme) CanvasBackdropDark else CanvasBackdropLight

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropColor)
    ) {
        // 1. Cabecera estilo Notebookbar para PDF
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PdfRed)
                        .statusBarsPadding()
                        .height(3.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("pdf_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver a documentos",
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Image(
                        painter = painterResource(id = R.drawable.ic_nexodesk_logo),
                        contentDescription = "NexoDesk",
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PdfHeaderPill("PDF", selected = true, color = PdfRed, onClick = {})
                        PdfHeaderPill("Texto", selected = false, color = WriterBlue) {
                            onSwitchModule(OfficeModule.WRITER)
                        }
                        PdfHeaderPill("Cálculo", selected = false, color = CalcGreen) {
                            onSwitchModule(OfficeModule.CALC)
                        }
                        PdfHeaderPill("Presentación", selected = false, color = ImpressAmber) {
                            onSwitchModule(OfficeModule.IMPRESS)
                        }
                    }

                    OfficeToolbarButton(
                        icon = Icons.Filled.GridView,
                        contentDescription = "Organizar páginas",
                        accentColor = PdfRed,
                        testTag = "pdf_quick_organize_btn",
                        onClick = onOpenOrganizer
                    )

                    OfficeToolbarButton(
                        icon = Icons.Filled.Draw,
                        contentDescription = "Firmar y anotar",
                        accentColor = PdfRed,
                        active = openMenuIndex == 3 && activeTool != PdfAnnotationTool.NONE,
                        testTag = "pdf_quick_annotate_btn",
                        onClick = {
                            if (activeTool == PdfAnnotationTool.NONE) {
                                activeTool = PdfAnnotationTool.PEN
                                onToggleMenu(3)
                            } else {
                                activeTool = PdfAnnotationTool.NONE
                                onCloseMenu()
                            }
                        }
                    )

                    OfficeToolbarButton(
                        icon = Icons.Filled.Search,
                        contentDescription = "Buscar en PDF",
                        accentColor = PdfRed,
                        active = pdfSearchState.isSearchActive,
                        testTag = "pdf_search_toggle_btn",
                        onClick = {
                            onCloseMenu()
                            onTogglePdfSearch(!pdfSearchState.isSearchActive)
                        }
                    )

                    // Menú rápido "Ver" (Vertical / Horizontal)
                    Box {
                        OfficeToolbarButton(
                            icon = Icons.Filled.Visibility,
                            contentDescription = "Menú Ver (orientación)",
                            accentColor = PdfRed,
                            active = showViewMenu,
                            testTag = "pdf_view_menu_btn",
                            onClick = {
                                onCloseMenu()
                                showOverflowMenu = false
                                showViewMenu = true
                            }
                        )
                        DropdownMenu(
                            expanded = showViewMenu,
                            onDismissRequest = { showViewMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Orientación vertical") },
                                leadingIcon = { Icon(Icons.Filled.StayCurrentPortrait, null) },
                                trailingIcon = {
                                    if (orientation == PdfViewOrientation.VERTICAL) {
                                        Icon(Icons.Filled.Check, null, tint = PdfRed)
                                    }
                                },
                                onClick = {
                                    orientation = PdfViewOrientation.VERTICAL
                                    showViewMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Orientación horizontal") },
                                leadingIcon = { Icon(Icons.Filled.StayCurrentLandscape, null) },
                                trailingIcon = {
                                    if (orientation == PdfViewOrientation.HORIZONTAL) {
                                        Icon(Icons.Filled.Check, null, tint = PdfRed)
                                    }
                                },
                                onClick = {
                                    orientation = PdfViewOrientation.HORIZONTAL
                                    showViewMenu = false
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Rotar páginas 90°") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.RotateRight, null) },
                                onClick = {
                                    pageRotationDegrees = (pageRotationDegrees + 90) % 360
                                    showViewMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Modo lectura nocturna") },
                                leadingIcon = { Icon(Icons.Filled.NightlightRound, null) },
                                trailingIcon = {
                                    if (nightReadingMode) {
                                        Icon(Icons.Filled.Check, null, tint = PdfRed)
                                    }
                                },
                                onClick = {
                                    nightReadingMode = !nightReadingMode
                                    showViewMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (ttsController.isSpeaking) "Detener lectura en voz alta" else "Escuchar en voz alta") },
                                leadingIcon = {
                                    Icon(
                                        if (ttsController.isSpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        null
                                    )
                                },
                                onClick = {
                                    showViewMenu = false
                                    if (ttsController.isSpeaking) {
                                        ttsController.stop()
                                    } else {
                                        loadFullTextForPdfTool { txt ->
                                            ttsController.speak(txt, onUnavailable = onShowMessage)
                                        }
                                    }
                                }
                            )
                        }
                    }

                    OfficeToolbarButton(
                        icon = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                        contentDescription = "Cambiar tema",
                        accentColor = PdfRed,
                        onClick = onToggleTheme
                    )

                    // Menú de tres puntos con Exportar a DOCX, Guardar como, Compartir, Renombrar
                    Box {
                        IconButton(
                            onClick = {
                                onCloseMenu()
                                showViewMenu = false
                                showOverflowMenu = true
                            },
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("pdf_overflow_menu_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Más acciones de PDF"
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Organizar páginas", fontWeight = FontWeight.SemiBold, color = PdfRed) },
                                leadingIcon = { Icon(Icons.Filled.GridView, null, tint = PdfRed) },
                                onClick = { showOverflowMenu = false; onOpenOrganizer() }
                            )
                            DropdownMenuItem(
                                text = { Text("Dividir / Extraer páginas") },
                                leadingIcon = { Icon(Icons.Filled.ContentCut, null, tint = PdfRed) },
                                onClick = { showOverflowMenu = false; showSplitDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Unir con otros PDFs") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.CallMerge, null, tint = PdfRed) },
                                onClick = { showOverflowMenu = false; showMergeDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Marca de agua y numerar") },
                                leadingIcon = { Icon(Icons.Filled.WaterDrop, null) },
                                onClick = { showOverflowMenu = false; showWatermarkDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Comprimir PDF") },
                                leadingIcon = { Icon(Icons.Filled.Compress, null) },
                                onClick = { showOverflowMenu = false; showCompressDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Proteger con contraseña") },
                                leadingIcon = { Icon(Icons.Filled.Lock, null) },
                                onClick = { showOverflowMenu = false; showProtectDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Desbloquear PDF") },
                                leadingIcon = { Icon(Icons.Filled.LockOpen, null) },
                                onClick = { showOverflowMenu = false; showUnlockDialog = true }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Rellenar formulario") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Assignment, null, tint = PdfRed) },
                                onClick = { showOverflowMenu = false; showAcroFormDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Exportar a imágenes") },
                                leadingIcon = { Icon(Icons.Filled.Image, null) },
                                onClick = { showOverflowMenu = false; showExportImagesDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Hacer PDF buscable (OCR)") },
                                leadingIcon = { Icon(Icons.Filled.DocumentScanner, null, tint = PdfRed) },
                                onClick = { showOverflowMenu = false; showSearchableOcrDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Copiar texto OCR") },
                                leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    loadFullTextForPdfTool { txt -> ocrExtractedText = txt }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Comparar con otro PDF") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.CompareArrows, null) },
                                onClick = { showOverflowMenu = false; showComparePickerDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Asistente IA sobre el PDF", fontWeight = FontWeight.SemiBold, color = WriterBlue) },
                                leadingIcon = { Icon(Icons.Filled.AutoAwesome, null, tint = WriterBlue) },
                                onClick = {
                                    showOverflowMenu = false
                                    loadFullTextForPdfTool { txt ->
                                        aiSourceText = txt
                                        showAiAssistantDialog = true
                                    }
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Exportar a DOCX",
                                        fontWeight = FontWeight.SemiBold,
                                        color = WriterBlue
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.Description, null, tint = WriterBlue)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onExportToDocx()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Guardar como…") },
                                leadingIcon = { Icon(Icons.Filled.SaveAlt, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onSaveAs()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Compartir PDF") },
                                leadingIcon = { Icon(Icons.Filled.Share, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onShare()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Renombrar") },
                                leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showRenameDialog = true
                                }
                            )
                        }
                    }
                }

                // Fila 2: Título + extensión PDF + botón directo Exportar a DOCX
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PictureAsPdf,
                        contentDescription = null,
                        tint = PdfRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = entity.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = PdfRed.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = ".PDF",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = PdfRed,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // 2. Cinta Notebookbar de PDF (cerrada por defecto hasta que se pulsa un menú)
        NotebookbarRibbon(
            tabs = PDF_RIBBON_TABS,
            selectedTabIndex = openMenuIndex,
            accentColor = PdfRed,
            onSelectTab = { idx ->
                showViewMenu = false
                showOverflowMenu = false
                onToggleMenu(idx)
            }
        ) {
            when (openMenuIndex) {
                0 -> { // ARCHIVO
                    RibbonGroup("Conversión") {
                        RibbonActionButton(
                            icon = Icons.Filled.SwapHoriz,
                            label = "A DOCX",
                            accentColor = WriterBlue,
                            active = true,
                            testTag = "pdf_export_docx_btn",
                            onClick = { onExportToDocx() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Image,
                            label = "A imágenes",
                            accentColor = PdfRed,
                            onClick = { showExportImagesDialog = true }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.DocumentScanner,
                            label = "OCR PDF",
                            accentColor = PdfRed,
                            onClick = { showSearchableOcrDialog = true }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.ContentCopy,
                            label = "Copiar OCR",
                            accentColor = PdfRed,
                            onClick = {
                                loadFullTextForPdfTool { txt -> ocrExtractedText = txt }
                            }
                        )
                    }
                    RibbonGroup("Optimizar y Seguridad") {
                        RibbonActionButton(
                            icon = Icons.Filled.Compress,
                            label = "Comprimir",
                            accentColor = PdfRed,
                            onClick = { showCompressDialog = true }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Lock,
                            label = "Proteger",
                            accentColor = PdfRed,
                            onClick = { showProtectDialog = true }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.LockOpen,
                            label = "Desbloquear",
                            accentColor = PdfRed,
                            onClick = { showUnlockDialog = true }
                        )
                    }
                    RibbonGroup("Archivo", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.FolderOpen,
                            label = "Abrir",
                            accentColor = PdfRed,
                            onClick = { onOpenFromDevice() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.SaveAlt,
                            label = "Guardar como",
                            accentColor = PdfRed,
                            testTag = "pdf_save_as_btn",
                            onClick = { onSaveAs() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Share,
                            label = "Compartir",
                            accentColor = PdfRed,
                            testTag = "pdf_share_btn",
                            onClick = { onShare() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.DriveFileRenameOutline,
                            label = "Renombrar",
                            accentColor = PdfRed,
                            onClick = { showRenameDialog = true }
                        )
                    }
                }

                1 -> { // VER
                    RibbonGroup("Orientación") {
                        RibbonActionButton(
                            icon = Icons.Filled.StayCurrentPortrait,
                            label = "Vertical",
                            accentColor = PdfRed,
                            active = orientation == PdfViewOrientation.VERTICAL,
                            testTag = "pdf_orientation_vertical_btn",
                            onClick = { orientation = PdfViewOrientation.VERTICAL }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.StayCurrentLandscape,
                            label = "Horizontal",
                            accentColor = PdfRed,
                            active = orientation == PdfViewOrientation.HORIZONTAL,
                            testTag = "pdf_orientation_horizontal_btn",
                            onClick = { orientation = PdfViewOrientation.HORIZONTAL }
                        )
                        RibbonActionButton(
                            icon = Icons.AutoMirrored.Filled.RotateRight,
                            label = "Rotar 90°",
                            accentColor = PdfRed,
                            active = pageRotationDegrees != 0,
                            testTag = "pdf_rotate_page_btn",
                            onClick = { pageRotationDegrees = (pageRotationDegrees + 90) % 360 }
                        )
                    }
                    RibbonGroup("Búsqueda y Lectura") {
                        RibbonActionButton(
                            icon = Icons.Filled.Search,
                            label = "Buscar",
                            accentColor = PdfRed,
                            active = pdfSearchState.isSearchActive,
                            onClick = { onTogglePdfSearch(!pdfSearchState.isSearchActive) }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.NightlightRound,
                            label = "Nocturno",
                            accentColor = PdfRed,
                            active = nightReadingMode,
                            testTag = "pdf_night_mode_btn",
                            onClick = { nightReadingMode = !nightReadingMode }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Refresh,
                            label = "Zoom 100 %",
                            accentColor = PdfRed,
                            onClick = { onZoomChange(100f) }
                        )
                    }
                    RibbonGroup("Voz e IA", showEndDivider = false) {
                        RibbonActionButton(
                            icon = if (ttsController.isSpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            label = if (ttsController.isSpeaking) "Detener" else "Escuchar",
                            accentColor = PdfRed,
                            active = ttsController.isSpeaking,
                            onClick = {
                                if (ttsController.isSpeaking) {
                                    ttsController.stop()
                                } else {
                                    loadFullTextForPdfTool { txt ->
                                        ttsController.speak(txt, onUnavailable = onShowMessage)
                                    }
                                }
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.AutoAwesome,
                            label = "Asistente IA",
                            accentColor = WriterBlue,
                            onClick = {
                                loadFullTextForPdfTool { txt ->
                                    aiSourceText = txt
                                    showAiAssistantDialog = true
                                }
                            }
                        )
                    }
                }

                2 -> { // ORGANIZAR (Adobe-style)
                    RibbonGroup("Combinar y Dividir") {
                        RibbonActionButton(
                            icon = Icons.Filled.GridView,
                            label = "Organizar",
                            accentColor = PdfRed,
                            active = true,
                            testTag = "pdf_ribbon_organize_btn",
                            onClick = { onOpenOrganizer() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.ContentCut,
                            label = "Dividir",
                            accentColor = PdfRed,
                            testTag = "pdf_ribbon_split_btn",
                            onClick = { showSplitDialog = true }
                        )
                        RibbonActionButton(
                            icon = Icons.AutoMirrored.Filled.CallMerge,
                            label = "Unir PDFs",
                            accentColor = PdfRed,
                            testTag = "pdf_ribbon_merge_btn",
                            onClick = { showMergeDialog = true }
                        )
                    }
                    RibbonGroup("Formularios y Revisión") {
                        RibbonActionButton(
                            icon = Icons.AutoMirrored.Filled.Assignment,
                            label = "Formulario",
                            accentColor = PdfRed,
                            onClick = { showAcroFormDialog = true }
                        )
                        RibbonActionButton(
                            icon = Icons.AutoMirrored.Filled.CompareArrows,
                            label = "Comparar",
                            accentColor = PdfRed,
                            onClick = { showComparePickerDialog = true }
                        )
                    }
                    RibbonGroup("Marcas", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.WaterDrop,
                            label = "Marca agua",
                            accentColor = PdfRed,
                            onClick = { showWatermarkDialog = true }
                        )
                    }
                }

                3 -> { // ANOTAR Y FIRMAR
                    RibbonGroup("Herramientas") {
                        RibbonActionButton(
                            icon = Icons.Filled.PanTool,
                            label = "Navegar",
                            accentColor = PdfRed,
                            active = activeTool == PdfAnnotationTool.NONE,
                            onClick = { activeTool = PdfAnnotationTool.NONE }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Verified,
                            label = "Firma rápida",
                            accentColor = PdfRed,
                            active = activeTool == PdfAnnotationTool.SIGNATURE_PLACE,
                            testTag = "pdf_saved_signature_btn",
                            onClick = { showSignatureDialog = true }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Draw,
                            label = "Tinta libre",
                            accentColor = PdfRed,
                            active = activeTool == PdfAnnotationTool.PEN,
                            onClick = {
                                if (activeInkColor == android.graphics.Color.rgb(250, 204, 21)) {
                                    activeInkColor = android.graphics.Color.rgb(211, 47, 47)
                                }
                                activeTool = PdfAnnotationTool.PEN
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Brush,
                            label = "Resaltar",
                            accentColor = Color(0xFFCA8A04),
                            active = activeTool == PdfAnnotationTool.HIGHLIGHTER,
                            onClick = {
                                activeInkColor = android.graphics.Color.rgb(250, 204, 21)
                                activeTool = PdfAnnotationTool.HIGHLIGHTER
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.TextFields,
                            label = "Texto/Sello",
                            accentColor = PdfRed,
                            active = activeTool == PdfAnnotationTool.TEXT_STAMP_PLACE,
                            onClick = { showTextStampDialog = true }
                        )
                    }
                    RibbonGroup("Color") {
                        val palette = listOf(
                            android.graphics.Color.rgb(211, 47, 47),
                            android.graphics.Color.rgb(26, 86, 219),
                            android.graphics.Color.rgb(15, 23, 42),
                            android.graphics.Color.rgb(22, 163, 74),
                            android.graphics.Color.rgb(250, 204, 21)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            palette.forEach { argb ->
                                val selected = activeInkColor == argb
                                Surface(
                                    onClick = { activeInkColor = argb },
                                    shape = CircleShape,
                                    color = Color(argb),
                                    border = BorderStroke(
                                        if (selected) 2.5.dp else 1.dp,
                                        if (selected) Color.White else MaterialTheme.colorScheme.outline
                                    ),
                                    shadowElevation = if (selected) 3.dp else 0.dp,
                                    modifier = Modifier.size(22.dp)
                                ) {}
                            }
                        }
                    }
                    RibbonGroup("Guardar", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.AutoMirrored.Filled.Undo,
                            label = "Deshacer",
                            accentColor = PdfRed,
                            onClick = {
                                when (annotationHistory.removeLastOrNull()) {
                                    0 -> inkStrokes.removeLastOrNull()
                                    1 -> textStamps.removeLastOrNull()
                                    2 -> signaturePlacements.removeLastOrNull()
                                }
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.DeleteSweep,
                            label = "Limpiar",
                            accentColor = PdfRed,
                            onClick = {
                                inkStrokes.clear()
                                textStamps.clear()
                                signaturePlacements.clear()
                                annotationHistory.clear()
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Save,
                            label = "Guardar PDF",
                            accentColor = PdfRed,
                            active = inkStrokes.isNotEmpty() || textStamps.isNotEmpty() || signaturePlacements.isNotEmpty(),
                            onClick = {
                                if (inkStrokes.isNotEmpty() || textStamps.isNotEmpty() || signaturePlacements.isNotEmpty()) {
                                    showSaveAnnotationsDialog = true
                                }
                            }
                        )
                    }
                }
            }
        }

        // Aviso contextual de modo dibujo / colocación de sello o firma
        AnimatedVisibility(visible = activeTool != PdfAnnotationTool.NONE) {
            Surface(
                color = PdfRed.copy(alpha = 0.10f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when (activeTool) {
                            PdfAnnotationTool.PEN -> "Modo Tinta: dibuja sobre la página"
                            PdfAnnotationTool.HIGHLIGHTER -> "Modo Resaltador: desliza sobre el texto"
                            PdfAnnotationTool.TEXT_STAMP_PLACE -> "Toca la página donde colocar «${pendingStampDraft?.first.orEmpty()}»"
                            PdfAnnotationTool.SIGNATURE_PLACE -> "Toca la página donde estampar «${pendingSignature?.name.orEmpty()}»"
                            PdfAnnotationTool.NONE -> ""
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = PdfRed,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { activeTool = PdfAnnotationTool.NONE },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Navegar", color = PdfRed)
                    }
                }
            }
        }

        // 3. Barra de búsqueda dentro del PDF
        AnimatedVisibility(visible = pdfSearchState.isSearchActive) {
            val matches = pdfSearchState.matches
            val safeCursor = if (matches.isEmpty()) 0 else pdfSearchState.currentMatchIndex.coerceIn(0, matches.lastIndex)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = pdfSearchState.searchQuery,
                            onValueChange = onPdfSearchQueryChange,
                            placeholder = { Text("Buscar texto en el PDF…") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onNextPdfSearchMatch() }),
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (pdfSearchState.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onPdfSearchQueryChange("") }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Limpiar búsqueda")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pdf_search_input")
                        )
                        if (pdfSearchState.isIndexingText) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = PdfRed
                            )
                        } else if (pdfSearchState.searchQuery.trim().isNotEmpty()) {
                            Text(
                                text = if (matches.isEmpty()) "0 de 0" else "${safeCursor + 1} de ${matches.size}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (matches.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else PdfRed,
                                modifier = Modifier.testTag("pdf_search_counter")
                            )
                            IconButton(
                                onClick = onPreviousPdfSearchMatch,
                                enabled = matches.isNotEmpty(),
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("pdf_search_prev_btn")
                            ) {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Coincidencia anterior")
                            }
                            IconButton(
                                onClick = onNextPdfSearchMatch,
                                enabled = matches.isNotEmpty(),
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("pdf_search_next_btn")
                            ) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Siguiente coincidencia")
                            }
                        }
                        IconButton(
                            onClick = { onTogglePdfSearch(false) },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("pdf_search_close_btn")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Cerrar buscador")
                        }
                    }

                    when {
                        pdfSearchState.extractionError != null -> {
                            Text(
                                text = pdfSearchState.extractionError,
                                style = MaterialTheme.typography.labelSmall,
                                color = PdfRed,
                                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 6.dp)
                            )
                        }
                        !pdfSearchState.isIndexingText && pdfSearchState.hasIndexedDocument && !pdfSearchState.hasSearchableText -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "PDF escaneado sin capa de texto buscable.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { showSearchableOcrDialog = true },
                                    modifier = Modifier.testTag("pdf_search_offer_ocr_btn")
                                ) {
                                    Text("Aplicar OCR", color = PdfRed, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        matches.isNotEmpty() -> {
                            val activeMatch = matches[safeCursor]
                            Text(
                                text = "Pág. ${activeMatch.pageIndex + 1}: «…${activeMatch.snippet}…»",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 6.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        // 4. Lienzo principal de páginas del PDF con pinch-to-zoom de 2 dedos
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    enabled = openMenuIndex != null,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onCloseMenu() }
        ) {
            val availableWidth = maxWidth
            val availableHeight = maxHeight
            val density = LocalDensity.current
            val zoomScale = pinchZoomState.settledZoomPercent / 100f
            fun pageWidthForZoom(zoomPct: Float): Float =
                ((availableWidth.value - 24f).coerceAtLeast(240f) * (zoomPct / 100f)).coerceIn(180f, 1800f)

            val targetPageWidth: Dp = pageWidthForZoom(pinchZoomState.settledZoomPercent).dp
            var canvasSizePx by remember { mutableStateOf(IntSize.Zero) }
            var pendingPdfCommit by remember { mutableStateOf<PdfZoomCommit?>(null) }
            var lastHandledZoomPercent by remember { mutableFloatStateOf(pinchZoomState.settledZoomPercent) }

            LaunchedEffect(pendingPdfCommit) {
                val commit = pendingPdfCommit ?: return@LaunchedEffect
                withFrameNanos { }
                val handle = pdfHandle
                if (handle != null) {
                    if (commit.orientation == PdfViewOrientation.VERTICAL) {
                        verticalHorizScroll.commitFocalScroll(commit.targetOrthoScroll)
                        verticalListState.commitFocalPosition(
                            anchorItemIndex = commit.anchorIdx,
                            anchorFractionInItem = commit.anchorFraction,
                            targetViewportPosPx = commit.targetScreenMain,
                            estimatedItemSizeAfterZoom = { idx ->
                                val prev = commit.capturedItemSizes[idx]
                                if (prev != null) (prev * commit.scaleRatio).roundToInt().coerceAtLeast(1)
                                else commit.fallbackItemSizeNew.roundToInt().coerceAtLeast(1)
                            }
                        )
                    } else {
                        horizontalVertScroll.commitFocalScroll(commit.targetOrthoScroll)
                        horizontalListState.commitFocalPosition(
                            anchorItemIndex = commit.anchorIdx,
                            anchorFractionInItem = commit.anchorFraction,
                            targetViewportPosPx = commit.targetScreenMain,
                            estimatedItemSizeAfterZoom = { idx ->
                                val prev = commit.capturedItemSizes[idx]
                                if (prev != null) (prev * commit.scaleRatio).roundToInt().coerceAtLeast(1)
                                else commit.fallbackItemSizeNew.roundToInt().coerceAtLeast(1)
                            }
                        )
                    }
                }
                pendingPdfCommit = null
            }

            LaunchedEffect(zoomPercent) {
                val targetZoom = zoomPercent.coerceIn(50f, 300f)
                if (pinchZoomState.isPinching || pendingPdfCommit != null || abs(targetZoom - lastHandledZoomPercent) < 0.05f) {
                    return@LaunchedEffect
                }
                val oldZoom = lastHandledZoomPercent
                lastHandledZoomPercent = targetZoom
                val handle = pdfHandle ?: return@LaunchedEffect
                val vw = canvasSizePx.width.toFloat()
                val vh = canvasSizePx.height.toFloat()
                if (vw <= 0f || vh <= 0f) return@LaunchedEffect

                val wOldPx = with(density) { pageWidthForZoom(oldZoom).dp.toPx() }
                val wNewPx = with(density) { pageWidthForZoom(targetZoom).dp.toPx() }
                val ratio = if (wOldPx > 1f) wNewPx / wOldPx else 1f
                val cx = vw * 0.5f
                val cy = vh * 0.5f

                if (orientation == PdfViewOrientation.VERTICAL) {
                    val padX = with(density) { 12.dp.toPx() }
                    val captured = verticalListState.layoutInfo.visibleItemsInfo.associate { it.index to it.size }
                    val anchor = findLazyListFocalAnchor(verticalListState.layoutInfo, cy, handle.pageCount)
                    val targetScrollX = FocalZoomMath.computeCenteredContentTargetScroll(
                        viewportSizePx = vw,
                        scaledContentSizeOld = wOldPx,
                        symmetricPaddingPx = padX,
                        scrollOldPx = verticalHorizScroll.value.toFloat(),
                        scaledContentSizeNew = wNewPx,
                        viewportPosOld = cx,
                        viewportPosNew = cx
                    )
                    withFrameNanos { }
                    verticalHorizScroll.commitFocalScroll(targetScrollX)
                    if (anchor != null) {
                        verticalListState.commitFocalPosition(
                            anchorItemIndex = anchor.first,
                            anchorFractionInItem = anchor.second,
                            targetViewportPosPx = cy,
                            estimatedItemSizeAfterZoom = { idx ->
                                val prev = captured[idx]
                                if (prev != null) (prev * ratio).roundToInt().coerceAtLeast(1)
                                else (wNewPx * 1.414f).roundToInt().coerceAtLeast(1)
                            }
                        )
                    }
                } else {
                    val padY = with(density) { 16.dp.toPx() }
                    val hOldPx = wOldPx * 1.414f
                    val hNewPx = wNewPx * 1.414f
                    val captured = horizontalListState.layoutInfo.visibleItemsInfo.associate { it.index to it.size }
                    val anchor = findLazyListFocalAnchor(horizontalListState.layoutInfo, cx, handle.pageCount)
                    val targetScrollY = FocalZoomMath.computeCenteredContentTargetScroll(
                        viewportSizePx = vh,
                        scaledContentSizeOld = hOldPx,
                        symmetricPaddingPx = padY,
                        scrollOldPx = horizontalVertScroll.value.toFloat(),
                        scaledContentSizeNew = hNewPx,
                        viewportPosOld = cy,
                        viewportPosNew = cy
                    )
                    withFrameNanos { }
                    horizontalVertScroll.commitFocalScroll(targetScrollY)
                    if (anchor != null) {
                        horizontalListState.commitFocalPosition(
                            anchorItemIndex = anchor.first,
                            anchorFractionInItem = anchor.second,
                            targetViewportPosPx = cx,
                            estimatedItemSizeAfterZoom = { idx ->
                                val prev = captured[idx]
                                if (prev != null) (prev * ratio).roundToInt().coerceAtLeast(1)
                                else wNewPx.roundToInt().coerceAtLeast(1)
                            }
                        )
                    }
                }
            }

            LaunchedEffect(
                pdfSearchState.isSearchActive,
                pdfSearchState.matches,
                pdfSearchState.currentMatchIndex,
                orientation,
                pageRotationDegrees
            ) {
                val matches = pdfSearchState.matches
                if (!pdfSearchState.isSearchActive || matches.isEmpty()) return@LaunchedEffect
                val active = matches[pdfSearchState.currentMatchIndex.coerceIn(0, matches.lastIndex)]
                val rotatedAnchor = PdfNormalizedRect(
                    active.anchorXFraction,
                    active.anchorYFraction,
                    active.anchorXFraction,
                    active.anchorYFraction
                ).rotatedClockwise(pageRotationDegrees)

                if (orientation == PdfViewOrientation.VERTICAL) {
                    val visibleItem = verticalListState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.index == active.pageIndex }
                    val estPageH = visibleItem?.size ?: with(density) { (targetPageWidth.toPx() * 1.414f).roundToInt() }
                    val viewportH = verticalListState.layoutInfo.viewportSize.height.coerceAtLeast(300)
                    val targetYPx = (rotatedAnchor.centerY * estPageH).roundToInt()
                    val offsetInItem = (targetYPx - (viewportH * 0.35f)).roundToInt()
                        .coerceIn(0, (estPageH - 80).coerceAtLeast(0))
                    verticalListState.animateScrollToItem(active.pageIndex, offsetInItem)

                    val maxHoriz = verticalHorizScroll.maxValue
                    if (maxHoriz > 0) {
                        val targetHoriz = ((rotatedAnchor.centerX * (maxHoriz + verticalListState.layoutInfo.viewportSize.width)) -
                            verticalListState.layoutInfo.viewportSize.width * 0.5f)
                            .roundToInt()
                            .coerceIn(0, maxHoriz)
                        verticalHorizScroll.animateScrollTo(targetHoriz)
                    }
                } else {
                    horizontalListState.animateScrollToItem(active.pageIndex)
                }
            }

            when {
                isLoadingPdf -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = PdfRed)
                            Text(
                                text = "Cargando documento PDF…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                loadError != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.widthIn(max = 420.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = PdfRed,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "No se pudo mostrar el PDF",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = loadError ?: "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = onBack) {
                                        Text("Cancelar")
                                    }
                                    Button(
                                        onClick = { reloadNonce++ },
                                        colors = ButtonDefaults.buttonColors(containerColor = PdfRed)
                                    ) {
                                        Text("Reintentar")
                                    }
                                }
                            }
                        }
                    }
                }

                pdfHandle != null -> {
                    val handle = pdfHandle!!
                    val matches = pdfSearchState.matches
                    val activeGlobalIdx = if (matches.isEmpty()) -1 else pdfSearchState.currentMatchIndex.coerceIn(0, matches.lastIndex)
                    val matchesByPage = remember(matches, activeGlobalIdx) {
                        matches.groupBy { it.pageIndex }
                    }
                    val inkByPage = remember(inkStrokes.toList()) { inkStrokes.groupBy { it.pageIndex } }
                    val stampsByPage = remember(textStamps.toList()) { textStamps.groupBy { it.pageIndex } }
                    val sigsByPage = remember(signaturePlacements.toList()) { signaturePlacements.groupBy { it.pageIndex } }

                    val scrollEnabled = activeTool == PdfAnnotationTool.NONE ||
                        activeTool == PdfAnnotationTool.TEXT_STAMP_PLACE ||
                        activeTool == PdfAnnotationTool.SIGNATURE_PLACE
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { canvasSizePx = it }
                            .clipToBounds()
                            .detectTwoFingerPinchZoom(
                                onPinchStart = { initialCentroid ->
                                    pendingPdfCommit = null
                                    pinchZoomState.startPinch(initialCentroid, latestSettledZoom)
                                    isPinchingZoom = true
                                },
                                onTransform = { prevCentroid, currCentroid, zoomChange ->
                                    pinchZoomState.stepPinch(prevCentroid, currCentroid, zoomChange)
                                },
                                onPinchEnd = {
                                    val oldZoom = pinchZoomState.baseZoomPercent
                                    val finalZoom = pinchZoomState.displayZoomPercent
                                    val ref = pinchZoomState.lastCentroid
                                    val ratio = pinchZoomState.previewRatio.coerceAtLeast(1e-4f)
                                    val q = (ref - pinchZoomState.previewOffset) / ratio
                                    val wOldPx = with(density) { pageWidthForZoom(oldZoom).dp.toPx() }
                                    val wNewPx = with(density) { pageWidthForZoom(finalZoom).dp.toPx() }
                                    val widthScaleRatio = if (wOldPx > 1f) wNewPx / wOldPx else 1f
                                    val vw = canvasSizePx.width.toFloat()
                                    val vh = canvasSizePx.height.toFloat()

                                    if (orientation == PdfViewOrientation.VERTICAL) {
                                        val padX = with(density) { 12.dp.toPx() }
                                        val captured = verticalListState.layoutInfo.visibleItemsInfo.associate { it.index to it.size }
                                        val anchor = findLazyListFocalAnchor(
                                            verticalListState.layoutInfo,
                                            q.y,
                                            handle.pageCount
                                        ) ?: ((currentPageNumber - 1).coerceIn(0, (handle.pageCount - 1).coerceAtLeast(0)) to 0f)
                                        val targetScrollX = FocalZoomMath.computeCenteredContentTargetScroll(
                                            viewportSizePx = vw,
                                            scaledContentSizeOld = wOldPx,
                                            symmetricPaddingPx = padX,
                                            scrollOldPx = verticalHorizScroll.value.toFloat(),
                                            scaledContentSizeNew = wNewPx,
                                            viewportPosOld = q.x,
                                            viewportPosNew = ref.x
                                        )
                                        lastHandledZoomPercent = finalZoom
                                        pendingPdfCommit = PdfZoomCommit(
                                            orientation = PdfViewOrientation.VERTICAL,
                                            targetOrthoScroll = targetScrollX,
                                            anchorIdx = anchor.first,
                                            anchorFraction = anchor.second,
                                            targetScreenMain = ref.y,
                                            scaleRatio = widthScaleRatio,
                                            capturedItemSizes = captured,
                                            fallbackItemSizeNew = wNewPx * 1.414f
                                        )
                                    } else {
                                        val padY = with(density) { 16.dp.toPx() }
                                        val captured = horizontalListState.layoutInfo.visibleItemsInfo.associate { it.index to it.size }
                                        val anchor = findLazyListFocalAnchor(
                                            horizontalListState.layoutInfo,
                                            q.x,
                                            handle.pageCount
                                        ) ?: ((currentPageNumber - 1).coerceIn(0, (handle.pageCount - 1).coerceAtLeast(0)) to 0f)
                                        val hOldPx = wOldPx * 1.414f
                                        val hNewPx = wNewPx * 1.414f
                                        val targetScrollY = FocalZoomMath.computeCenteredContentTargetScroll(
                                            viewportSizePx = vh,
                                            scaledContentSizeOld = hOldPx,
                                            symmetricPaddingPx = padY,
                                            scrollOldPx = horizontalVertScroll.value.toFloat(),
                                            scaledContentSizeNew = hNewPx,
                                            viewportPosOld = q.y,
                                            viewportPosNew = ref.y
                                        )
                                        lastHandledZoomPercent = finalZoom
                                        pendingPdfCommit = PdfZoomCommit(
                                            orientation = PdfViewOrientation.HORIZONTAL,
                                            targetOrthoScroll = targetScrollY,
                                            anchorIdx = anchor.first,
                                            anchorFraction = anchor.second,
                                            targetScreenMain = ref.x,
                                            scaleRatio = widthScaleRatio,
                                            capturedItemSizes = captured,
                                            fallbackItemSizeNew = wNewPx
                                        )
                                    }
                                    pinchZoomState.isPinching = false
                                    pinchZoomState.previewRatio = 1f
                                    pinchZoomState.previewOffset = Offset.Zero
                                    isPinchingZoom = false
                                    onZoomChange(finalZoom)
                                }
                            )
                    ) {
                        val layerModifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (pinchZoomState.isPinching) {
                                    scaleX = pinchZoomState.previewRatio
                                    scaleY = pinchZoomState.previewRatio
                                    translationX = pinchZoomState.previewOffset.x
                                    translationY = pinchZoomState.previewOffset.y
                                    transformOrigin = TransformOrigin(0f, 0f)
                                } else {
                                    val commit = pendingPdfCommit
                                    if (commit != null) {
                                        if (commit.orientation == PdfViewOrientation.VERTICAL) {
                                            val clampedX = commit.targetOrthoScroll.coerceIn(0, verticalHorizScroll.maxValue.coerceAtLeast(0))
                                            translationX = (verticalHorizScroll.value - clampedX).toFloat()
                                            val info = verticalListState.layoutInfo
                                            val vis = info.visibleItemsInfo.firstOrNull { it.index == commit.anchorIdx }
                                            if (vis != null) {
                                                val (tIdx, tOff) = FocalZoomMath.computeLazyListTargetPosition(
                                                    layoutInfo = info,
                                                    anchorItemIndex = commit.anchorIdx,
                                                    anchorFractionInItem = commit.anchorFraction,
                                                    targetViewportPosPx = commit.targetScreenMain,
                                                    estimatedItemSizeAfterZoom = { idx ->
                                                        val prev = commit.capturedItemSizes[idx]
                                                        if (prev != null) (prev * commit.scaleRatio).roundToInt().coerceAtLeast(1)
                                                        else commit.fallbackItemSizeNew.roundToInt().coerceAtLeast(1)
                                                    }
                                                )
                                                if (tIdx > 0 || tOff > 0) {
                                                    val actualY = vis.offset.toFloat() + info.beforeContentPadding.toFloat() +
                                                        commit.anchorFraction * vis.size.toFloat()
                                                    translationY = commit.targetScreenMain - actualY
                                                }
                                            }
                                        } else {
                                            val clampedY = commit.targetOrthoScroll.coerceIn(0, horizontalVertScroll.maxValue.coerceAtLeast(0))
                                            translationY = (horizontalVertScroll.value - clampedY).toFloat()
                                            val info = horizontalListState.layoutInfo
                                            val vis = info.visibleItemsInfo.firstOrNull { it.index == commit.anchorIdx }
                                            if (vis != null) {
                                                val (tIdx, tOff) = FocalZoomMath.computeLazyListTargetPosition(
                                                    layoutInfo = info,
                                                    anchorItemIndex = commit.anchorIdx,
                                                    anchorFractionInItem = commit.anchorFraction,
                                                    targetViewportPosPx = commit.targetScreenMain,
                                                    estimatedItemSizeAfterZoom = { idx ->
                                                        val prev = commit.capturedItemSizes[idx]
                                                        if (prev != null) (prev * commit.scaleRatio).roundToInt().coerceAtLeast(1)
                                                        else commit.fallbackItemSizeNew.roundToInt().coerceAtLeast(1)
                                                    }
                                                )
                                                if (tIdx > 0 || tOff > 0) {
                                                    val actualX = vis.offset.toFloat() + info.beforeContentPadding.toFloat() +
                                                        commit.anchorFraction * vis.size.toFloat()
                                                    translationX = commit.targetScreenMain - actualX
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        if (orientation == PdfViewOrientation.VERTICAL) {
                            LazyColumn(
                                state = verticalListState,
                                userScrollEnabled = scrollEnabled,
                                contentPadding = PaddingValues(12.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = layerModifier
                                    .widthIn(min = availableWidth)
                                    .horizontalScroll(verticalHorizScroll, enabled = scrollEnabled)
                                    .testTag("pdf_vertical_pages_list")
                            ) {
                                items(handle.pageCount, key = { it }) { pageIdx ->
                                    val pageMatches = matchesByPage[pageIdx].orEmpty()
                                    PdfRenderedPageCard(
                                        renderer = handle.renderer,
                                        mutex = renderMutex,
                                        pageIndex = pageIdx,
                                        totalPages = handle.pageCount,
                                        targetWidth = targetPageWidth,
                                        rotationDegrees = pageRotationDegrees,
                                        nightReadingMode = nightReadingMode,
                                        pageMatches = pageMatches,
                                        activeMatchGlobalIndex = activeGlobalIdx,
                                        activeTool = activeTool,
                                        activeInkColor = activeInkColor,
                                        pageInkStrokes = inkByPage[pageIdx].orEmpty(),
                                        pageTextStamps = stampsByPage[pageIdx].orEmpty(),
                                        pageSignatures = sigsByPage[pageIdx].orEmpty(),
                                        onAddInkStroke = { stroke ->
                                            inkStrokes.add(stroke)
                                            annotationHistory.add(0)
                                        },
                                        onTapPlaceStamp = { fx, fy ->
                                            pendingStampDraft?.let { (txt, boxed, colorArgb) ->
                                                textStamps.add(
                                                    PdfTextStampAnnotation(
                                                        pageIndex = pageIdx,
                                                        xFraction = fx,
                                                        yFraction = fy,
                                                        text = txt,
                                                        colorArgb = colorArgb,
                                                        isBoxedStamp = boxed
                                                    )
                                                )
                                                annotationHistory.add(1)
                                                pendingStampDraft = null
                                                activeTool = PdfAnnotationTool.NONE
                                            }
                                        },
                                        onTapPlaceSignature = { fx, fy ->
                                            pendingSignature?.let { sig ->
                                                val boxW = 0.28f
                                                val boxH = 0.11f
                                                signaturePlacements.add(
                                                    PdfSignaturePlacement(
                                                        pageIndex = pageIdx,
                                                        strokes = sig.strokes,
                                                        xFraction = (fx - boxW / 2f).coerceIn(0.02f, 1f - boxW - 0.02f),
                                                        yFraction = (fy - boxH / 2f).coerceIn(0.02f, 1f - boxH - 0.02f),
                                                        widthFraction = boxW,
                                                        heightFraction = boxH,
                                                        colorArgb = sig.colorArgb
                                                    )
                                                )
                                                annotationHistory.add(2)
                                                pendingSignature = null
                                                activeTool = PdfAnnotationTool.NONE
                                            }
                                        }
                                    )
                                }
                            }
                        } else {
                            LazyRow(
                                state = horizontalListState,
                                userScrollEnabled = scrollEnabled,
                                contentPadding = PaddingValues(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = layerModifier
                                    .heightIn(min = availableHeight)
                                    .verticalScroll(horizontalVertScroll, enabled = scrollEnabled)
                                    .testTag("pdf_horizontal_pages_list")
                            ) {
                                items(handle.pageCount, key = { it }) { pageIdx ->
                                    val pageMatches = matchesByPage[pageIdx].orEmpty()
                                    PdfRenderedPageCard(
                                        renderer = handle.renderer,
                                        mutex = renderMutex,
                                        pageIndex = pageIdx,
                                        totalPages = handle.pageCount,
                                        targetWidth = targetPageWidth,
                                        rotationDegrees = pageRotationDegrees,
                                        nightReadingMode = nightReadingMode,
                                        pageMatches = pageMatches,
                                        activeMatchGlobalIndex = activeGlobalIdx,
                                        activeTool = activeTool,
                                        activeInkColor = activeInkColor,
                                        pageInkStrokes = inkByPage[pageIdx].orEmpty(),
                                        pageTextStamps = stampsByPage[pageIdx].orEmpty(),
                                        pageSignatures = sigsByPage[pageIdx].orEmpty(),
                                        onAddInkStroke = { stroke ->
                                            inkStrokes.add(stroke)
                                            annotationHistory.add(0)
                                        },
                                        onTapPlaceStamp = { fx, fy ->
                                            pendingStampDraft?.let { (txt, boxed, colorArgb) ->
                                                textStamps.add(
                                                    PdfTextStampAnnotation(
                                                        pageIndex = pageIdx,
                                                        xFraction = fx,
                                                        yFraction = fy,
                                                        text = txt,
                                                        colorArgb = colorArgb,
                                                        isBoxedStamp = boxed
                                                    )
                                                )
                                                annotationHistory.add(1)
                                                pendingStampDraft = null
                                                activeTool = PdfAnnotationTool.NONE
                                            }
                                        },
                                        onTapPlaceSignature = { fx, fy ->
                                            pendingSignature?.let { sig ->
                                                val boxW = 0.28f
                                                val boxH = 0.11f
                                                signaturePlacements.add(
                                                    PdfSignaturePlacement(
                                                        pageIndex = pageIdx,
                                                        strokes = sig.strokes,
                                                        xFraction = (fx - boxW / 2f).coerceIn(0.02f, 1f - boxW - 0.02f),
                                                        yFraction = (fy - boxH / 2f).coerceIn(0.02f, 1f - boxH - 0.02f),
                                                        widthFraction = boxW,
                                                        heightFraction = boxH,
                                                        colorArgb = sig.colorArgb
                                                    )
                                                )
                                                annotationHistory.add(2)
                                                pendingSignature = null
                                                activeTool = PdfAnnotationTool.NONE
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ZoomPercentageIndicatorOverlay(
                zoomPercent = displayZoomPercent,
                visible = showZoomHud,
                accentColor = PdfRed,
                onResetZoom = { onZoomChange(100f) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )
        }

        // 5. Barra de estado inferior con zoom (50% - 300%)
        val totalPages = pdfHandle?.pageCount ?: 0
        val safePage = if (totalPages > 0) currentPageNumber.coerceIn(1, totalPages) else 0
        OfficeStatusBarWithZoom(
            statusText = "Página $safePage de $totalPages • ${orientation.spanishLabel} • PDF",
            accentColor = PdfRed,
            zoomPercent = displayZoomPercent,
            onZoomChange = {
                showZoomHud = true
                onZoomChange(it)
            }
        )
    }

    PdfViewerDialogsHost(
        entity = entity,
        availablePdfs = availablePdfs,
        savedSignatures = savedSignatures,
        conversionState = conversionState,
        showRenameDialog = showRenameDialog,
        onDismissRename = { showRenameDialog = false },
        onRename = onRename,
        onRetryExportToDocx = onRetryExportToDocx,
        onDismissConversionError = onDismissConversionError,
        showMergeDialog = showMergeDialog,
        onDismissMerge = { showMergeDialog = false },
        onImportPdfFromDevice = onImportPdfFromDevice,
        onMergePdfs = onMergePdfs,
        showSplitDialog = showSplitDialog,
        onDismissSplit = { showSplitDialog = false },
        onSplitPdf = onSplitPdf,
        showWatermarkDialog = showWatermarkDialog,
        onDismissWatermark = { showWatermarkDialog = false },
        onSaveWatermark = { opts, overwrite, copyTitle ->
            onSaveAnnotations(emptyList(), emptyList(), emptyList(), opts, overwrite, copyTitle)
        },
        showCompressDialog = showCompressDialog,
        onDismissCompress = { showCompressDialog = false },
        onCompressPdf = onCompressPdf,
        showProtectDialog = showProtectDialog,
        onDismissProtect = { showProtectDialog = false },
        onProtectPdf = onProtectPdf,
        showUnlockDialog = showUnlockDialog,
        onDismissUnlock = { showUnlockDialog = false },
        onUnlockPdf = onUnlockPdf,
        showTextStampDialog = showTextStampDialog,
        onDismissTextStamp = { showTextStampDialog = false },
        onConfirmTextStamp = { text, boxed, colorArgb ->
            pendingStampDraft = Triple(text, boxed, colorArgb)
            activeTool = PdfAnnotationTool.TEXT_STAMP_PLACE
        },
        showSaveAnnotationsDialog = showSaveAnnotationsDialog,
        onDismissSaveAnnotations = { showSaveAnnotationsDialog = false },
        inkStrokesCount = inkStrokes.size,
        textStampsCount = textStamps.size,
        signaturePlacementsCount = signaturePlacements.size,
        onConfirmSaveAnnotations = { overwrite, copyTitle ->
            showSaveAnnotationsDialog = false
            val inks = inkStrokes.toList()
            val stamps = textStamps.toList()
            val sigs = signaturePlacements.toList()
            inkStrokes.clear()
            textStamps.clear()
            signaturePlacements.clear()
            annotationHistory.clear()
            activeTool = PdfAnnotationTool.NONE
            onSaveAnnotations(inks, stamps, sigs, null, overwrite, copyTitle)
        },
        showSignatureDialog = showSignatureDialog,
        onDismissSignature = { showSignatureDialog = false },
        onSaveReusableSignature = onSaveReusableSignature,
        onDeleteReusableSignature = onDeleteReusableSignature,
        onConfirmNewSignature = { name, strokes, colorArgb ->
            pendingSignature = SavedSignature(name = name.ifBlank { "Firma" }, strokes = strokes, colorArgb = colorArgb)
            activeTool = PdfAnnotationTool.SIGNATURE_PLACE
        },
        onSelectSavedSignature = { sig ->
            pendingSignature = sig
            activeTool = PdfAnnotationTool.SIGNATURE_PLACE
        },
        showExportImagesDialog = showExportImagesDialog,
        onDismissExportImages = { showExportImagesDialog = false },
        onExportPdfToImages = onExportPdfToImages,
        showSearchableOcrDialog = showSearchableOcrDialog,
        onDismissSearchableOcr = { showSearchableOcrDialog = false },
        onMakePdfSearchableOcr = onMakePdfSearchableOcr,
        showAcroFormDialog = showAcroFormDialog,
        onDismissAcroForm = { showAcroFormDialog = false },
        onFillAcroForm = onFillAcroForm,
        showComparePickerDialog = showComparePickerDialog,
        onDismissComparePicker = { showComparePickerDialog = false },
        onCompareWithPdf = onCompareWithPdf,
        comparisonResult = comparisonResult,
        onComparisonResultReady = { otherTitle, report ->
            comparisonResult = otherTitle to report
        },
        onDismissComparisonResult = { comparisonResult = null },
        ocrExtractedText = ocrExtractedText,
        onDismissOcrText = { ocrExtractedText = null },
        showAiAssistantDialog = showAiAssistantDialog,
        aiSourceText = aiSourceText,
        onDismissAiAssistant = { showAiAssistantDialog = false },
        onSaveAiTextAsDocument = onSaveAiTextAsDocument,
        onShowMessage = onShowMessage,
        isExtractingTextTool = isExtractingTextTool
    )
}
