package com.example.ui.editors

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.CompareArrows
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DocumentEntity
import com.example.data.SavedSignature
import com.example.engine.OcrTextHelper
import com.example.engine.PdfComparisonReport
import com.example.engine.PdfCompressionLevel
import com.example.engine.PdfErrorKind
import com.example.engine.PdfImageExportFormat
import com.example.engine.PdfInkAnnotation
import com.example.engine.PdfSignaturePlacement
import com.example.engine.PdfSplitMode
import com.example.engine.PdfTextStampAnnotation
import com.example.engine.PdfToDocxConverter
import com.example.engine.PdfWatermarkOptions
import com.example.model.OfficeModule
import com.example.ui.components.NotebookbarRibbon
import com.example.ui.components.OfficeStatusBarWithZoom
import com.example.ui.components.OfficeToolbarButton
import com.example.ui.components.RenameDocumentDialog
import com.example.ui.components.RibbonActionButton
import com.example.ui.components.RibbonGroup
import com.example.ui.components.TextAiAssistantDialog
import com.example.ui.components.ZoomPercentageIndicatorOverlay
import com.example.ui.components.detectTwoFingerPinchZoom
import com.example.ui.components.rememberNexoDeskTtsController
import com.example.ui.pdf.AcroFormFillDialog
import com.example.ui.pdf.AddPdfTextOrStampDialog
import com.example.ui.pdf.ComparisonReportDialog
import com.example.ui.pdf.CompressPdfDialog
import com.example.ui.pdf.ExportPdfImagesDialog
import com.example.ui.pdf.MakePdfSearchableOcrDialog
import com.example.ui.pdf.MergePdfsDialog
import com.example.ui.pdf.OcrExtractedTextDialog
import com.example.ui.pdf.PickPdfDocumentDialog
import com.example.ui.pdf.ProtectPdfDialog
import com.example.ui.pdf.SignaturePickerAndPadDialog
import com.example.ui.pdf.SplitPdfDialog
import com.example.ui.pdf.UnlockPdfDialog
import com.example.ui.pdf.WatermarkPdfDialog
import com.example.ui.theme.CalcGreen
import com.example.ui.theme.CanvasBackdropDark
import com.example.ui.theme.CanvasBackdropLight
import com.example.ui.theme.ImpressAmber
import com.example.ui.theme.PdfRed
import com.example.ui.theme.WriterBlue
import com.example.viewmodel.PdfConversionUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private enum class PdfViewOrientation(val spanishLabel: String) {
    VERTICAL("Vertical"),
    HORIZONTAL("Horizontal")
}

private enum class PdfAnnotationTool {
    NONE,
    PEN,
    HIGHLIGHTER,
    TEXT_STAMP_PLACE,
    SIGNATURE_PLACE
}

private val PDF_RIBBON_TABS = listOf("Archivo", "Ver", "Organizar", "Anotar")

private val NIGHT_INVERT_COLOR_MATRIX = ColorMatrix(
    floatArrayOf(
        -1f, 0f, 0f, 0f, 255f,
        0f, -1f, 0f, 0f, 255f,
        0f, 0f, -1f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f
    )
)

private data class PdfSearchMatch(
    val pageIndex: Int,
    val snippet: String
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
        if (openMenuIndex != null) onCloseMenu() else onBack()
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val renderMutex = remember { Mutex() }
    val ttsController = rememberNexoDeskTtsController()

    var orientation by remember { mutableStateOf(PdfViewOrientation.VERTICAL) }
    var nightReadingMode by remember { mutableStateOf(false) }
    var isPinchingZoom by remember { mutableStateOf(false) }
    var showZoomHud by remember { mutableStateOf(false) }
    val latestZoom by rememberUpdatedState(zoomPercent)

    LaunchedEffect(zoomPercent, isPinchingZoom) {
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

    // Estado de búsqueda dentro del PDF
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var pageTexts by remember { mutableStateOf<List<String>?>(null) }
    var isIndexingText by remember { mutableStateOf(false) }
    var currentMatchCursor by remember { mutableIntStateOf(0) }

    val verticalListState = rememberLazyListState()
    val horizontalListState = rememberLazyListState()

    // Abrir PdfRenderer en Dispatchers.IO y cerrarlo automáticamente al salir
    LaunchedEffect(pdfFile.absolutePath, entity.lastModified, reloadNonce) {
        isLoadingPdf = true
        loadError = null
        pageTexts = null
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

    // Extraer texto por página bajo demanda cuando el usuario abre el buscador
    LaunchedEffect(showSearchBar, pdfFile.absolutePath) {
        if (showSearchBar && pageTexts == null && !isIndexingText) {
            isIndexingText = true
            val res = PdfToDocxConverter.extractPageTexts(context, pdfFile)
            pageTexts = res.getOrNull() ?: emptyList()
            isIndexingText = false
        }
    }

    val searchMatches = remember(searchQuery, pageTexts) {
        val q = searchQuery.trim()
        val texts = pageTexts
        if (q.length < 2 || texts.isNullOrEmpty()) {
            emptyList()
        } else {
            val found = mutableListOf<PdfSearchMatch>()
            texts.forEachIndexed { pageIdx, content ->
                val matchIdx = content.indexOf(q, ignoreCase = true)
                if (matchIdx >= 0) {
                    val start = (matchIdx - 24).coerceAtLeast(0)
                    val end = (matchIdx + q.length + 36).coerceAtMost(content.length)
                    val snippet = content.substring(start, end).replace('\n', ' ').trim()
                    found.add(PdfSearchMatch(pageIndex = pageIdx, snippet = snippet))
                }
            }
            found
        }
    }

    LaunchedEffect(searchMatches) {
        currentMatchCursor = 0
        val first = searchMatches.firstOrNull()
        if (first != null) {
            if (orientation == PdfViewOrientation.VERTICAL) {
                verticalListState.animateScrollToItem(first.pageIndex)
            } else {
                horizontalListState.animateScrollToItem(first.pageIndex)
            }
        }
    }

    fun jumpToMatch(index: Int) {
        if (searchMatches.isEmpty()) return
        val wrapped = ((index % searchMatches.size) + searchMatches.size) % searchMatches.size
        currentMatchCursor = wrapped
        val targetPage = searchMatches[wrapped].pageIndex
        scope.launch {
            if (orientation == PdfViewOrientation.VERTICAL) {
                verticalListState.animateScrollToItem(targetPage)
            } else {
                horizontalListState.animateScrollToItem(targetPage)
            }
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
                        active = showSearchBar,
                        testTag = "pdf_search_toggle_btn",
                        onClick = { onCloseMenu(); showSearchBar = !showSearchBar }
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
                            onClick = { onCloseMenu(); onExportToDocx() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Image,
                            label = "A imágenes",
                            accentColor = PdfRed,
                            onClick = { showExportImagesDialog = true; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.DocumentScanner,
                            label = "OCR PDF",
                            accentColor = PdfRed,
                            onClick = { showSearchableOcrDialog = true; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.ContentCopy,
                            label = "Copiar OCR",
                            accentColor = PdfRed,
                            onClick = {
                                onCloseMenu()
                                loadFullTextForPdfTool { txt -> ocrExtractedText = txt }
                            }
                        )
                    }
                    RibbonGroup("Optimizar y Seguridad") {
                        RibbonActionButton(
                            icon = Icons.Filled.Compress,
                            label = "Comprimir",
                            accentColor = PdfRed,
                            onClick = { showCompressDialog = true; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Lock,
                            label = "Proteger",
                            accentColor = PdfRed,
                            onClick = { showProtectDialog = true; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.LockOpen,
                            label = "Desbloquear",
                            accentColor = PdfRed,
                            onClick = { showUnlockDialog = true; onCloseMenu() }
                        )
                    }
                    RibbonGroup("Archivo", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.FolderOpen,
                            label = "Abrir",
                            accentColor = PdfRed,
                            onClick = { onCloseMenu(); onOpenFromDevice() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.SaveAlt,
                            label = "Guardar como",
                            accentColor = PdfRed,
                            testTag = "pdf_save_as_btn",
                            onClick = { onCloseMenu(); onSaveAs() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Share,
                            label = "Compartir",
                            accentColor = PdfRed,
                            testTag = "pdf_share_btn",
                            onClick = { onCloseMenu(); onShare() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.DriveFileRenameOutline,
                            label = "Renombrar",
                            accentColor = PdfRed,
                            onClick = { showRenameDialog = true; onCloseMenu() }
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
                            onClick = { orientation = PdfViewOrientation.VERTICAL; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.StayCurrentLandscape,
                            label = "Horizontal",
                            accentColor = PdfRed,
                            active = orientation == PdfViewOrientation.HORIZONTAL,
                            testTag = "pdf_orientation_horizontal_btn",
                            onClick = { orientation = PdfViewOrientation.HORIZONTAL; onCloseMenu() }
                        )
                    }
                    RibbonGroup("Búsqueda y Lectura") {
                        RibbonActionButton(
                            icon = Icons.Filled.Search,
                            label = "Buscar",
                            accentColor = PdfRed,
                            active = showSearchBar,
                            onClick = { showSearchBar = !showSearchBar; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.NightlightRound,
                            label = "Nocturno",
                            accentColor = PdfRed,
                            active = nightReadingMode,
                            testTag = "pdf_night_mode_btn",
                            onClick = { nightReadingMode = !nightReadingMode; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Refresh,
                            label = "Zoom 100%",
                            accentColor = PdfRed,
                            onClick = { onZoomChange(100f); onCloseMenu() }
                        )
                    }
                    RibbonGroup("Voz e IA", showEndDivider = false) {
                        RibbonActionButton(
                            icon = if (ttsController.isSpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            label = if (ttsController.isSpeaking) "Detener" else "Escuchar",
                            accentColor = PdfRed,
                            active = ttsController.isSpeaking,
                            onClick = {
                                onCloseMenu()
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
                                onCloseMenu()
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
                            onClick = { onCloseMenu(); onOpenOrganizer() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.ContentCut,
                            label = "Dividir",
                            accentColor = PdfRed,
                            testTag = "pdf_ribbon_split_btn",
                            onClick = { showSplitDialog = true; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.AutoMirrored.Filled.CallMerge,
                            label = "Unir PDFs",
                            accentColor = PdfRed,
                            testTag = "pdf_ribbon_merge_btn",
                            onClick = { showMergeDialog = true; onCloseMenu() }
                        )
                    }
                    RibbonGroup("Formularios y Revisión") {
                        RibbonActionButton(
                            icon = Icons.AutoMirrored.Filled.Assignment,
                            label = "Formulario",
                            accentColor = PdfRed,
                            onClick = { showAcroFormDialog = true; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.AutoMirrored.Filled.CompareArrows,
                            label = "Comparar",
                            accentColor = PdfRed,
                            onClick = { showComparePickerDialog = true; onCloseMenu() }
                        )
                    }
                    RibbonGroup("Marcas", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.WaterDrop,
                            label = "Marca agua",
                            accentColor = PdfRed,
                            onClick = { showWatermarkDialog = true; onCloseMenu() }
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
                            onClick = { activeTool = PdfAnnotationTool.NONE; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Verified,
                            label = "Firma rápida",
                            accentColor = PdfRed,
                            active = activeTool == PdfAnnotationTool.SIGNATURE_PLACE,
                            testTag = "pdf_saved_signature_btn",
                            onClick = { showSignatureDialog = true; onCloseMenu() }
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
                                onCloseMenu()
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
                                onCloseMenu()
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.TextFields,
                            label = "Texto/Sello",
                            accentColor = PdfRed,
                            active = activeTool == PdfAnnotationTool.TEXT_STAMP_PLACE,
                            onClick = { showTextStampDialog = true; onCloseMenu() }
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
                                    onClick = { activeInkColor = argb; onCloseMenu() },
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
                                onCloseMenu()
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
                                onCloseMenu()
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Save,
                            label = "Guardar PDF",
                            accentColor = PdfRed,
                            active = inkStrokes.isNotEmpty() || textStamps.isNotEmpty() || signaturePlacements.isNotEmpty(),
                            onClick = {
                                onCloseMenu()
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
        AnimatedVisibility(visible = showSearchBar) {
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
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Buscar texto en el PDF…") },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Limpiar búsqueda")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pdf_search_input")
                        )
                        if (isIndexingText) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = PdfRed
                            )
                        } else if (searchQuery.trim().length >= 2) {
                            Text(
                                text = if (searchMatches.isEmpty()) "0" else "${currentMatchCursor + 1}/${searchMatches.size}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (searchMatches.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else PdfRed
                            )
                            IconButton(
                                onClick = { jumpToMatch(currentMatchCursor - 1) },
                                enabled = searchMatches.isNotEmpty(),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Coincidencia anterior")
                            }
                            IconButton(
                                onClick = { jumpToMatch(currentMatchCursor + 1) },
                                enabled = searchMatches.isNotEmpty(),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Siguiente coincidencia")
                            }
                        }
                    }
                    if (searchMatches.isNotEmpty()) {
                        val activeMatch = searchMatches[currentMatchCursor.coerceIn(0, searchMatches.lastIndex)]
                        Text(
                            text = "Pág. ${activeMatch.pageIndex + 1}: «…${activeMatch.snippet}…»",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 6.dp)
                        )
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
                .detectTwoFingerPinchZoom(
                    currentZoomProvider = { latestZoom },
                    minZoom = 50f,
                    maxZoom = 300f,
                    onZoomChange = onZoomChange,
                    onPinchActiveChange = { isPinchingZoom = it }
                )
        ) {
            val availableWidth = maxWidth
            val zoomScale = zoomPercent / 100f
            val targetPageWidth: Dp = ((availableWidth.value - 24f).coerceAtLeast(240f) * zoomScale)
                .coerceIn(180f, 1800f)
                .dp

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
                    val matchedPageIndices = remember(searchMatches) {
                        searchMatches.map { it.pageIndex }.toSet()
                    }

                    val scrollEnabled = activeTool == PdfAnnotationTool.NONE ||
                        activeTool == PdfAnnotationTool.TEXT_STAMP_PLACE ||
                        activeTool == PdfAnnotationTool.SIGNATURE_PLACE
                    val useHorizontalPan = zoomPercent > 105f
                    val verticalHorizScroll = rememberScrollState()
                    if (orientation == PdfViewOrientation.VERTICAL) {
                        LazyColumn(
                            state = verticalListState,
                            userScrollEnabled = scrollEnabled,
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (useHorizontalPan && scrollEnabled) Modifier.horizontalScroll(verticalHorizScroll) else Modifier)
                                .testTag("pdf_vertical_pages_list")
                        ) {
                            items(handle.pageCount, key = { it }) { pageIdx ->
                                PdfRenderedPageCard(
                                    renderer = handle.renderer,
                                    mutex = renderMutex,
                                    pageIndex = pageIdx,
                                    totalPages = handle.pageCount,
                                    targetWidth = targetPageWidth,
                                    nightReadingMode = nightReadingMode,
                                    isMatched = pageIdx in matchedPageIndices,
                                    activeTool = activeTool,
                                    activeInkColor = activeInkColor,
                                    pageInkStrokes = inkStrokes.filter { it.pageIndex == pageIdx },
                                    pageTextStamps = textStamps.filter { it.pageIndex == pageIdx },
                                    pageSignatures = signaturePlacements.filter { it.pageIndex == pageIdx },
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
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("pdf_horizontal_pages_list")
                        ) {
                            items(handle.pageCount, key = { it }) { pageIdx ->
                                PdfRenderedPageCard(
                                    renderer = handle.renderer,
                                    mutex = renderMutex,
                                    pageIndex = pageIdx,
                                    totalPages = handle.pageCount,
                                    targetWidth = targetPageWidth.coerceAtMost(availableWidth - 28.dp),
                                    nightReadingMode = nightReadingMode,
                                    isMatched = pageIdx in matchedPageIndices,
                                    activeTool = activeTool,
                                    activeInkColor = activeInkColor,
                                    pageInkStrokes = inkStrokes.filter { it.pageIndex == pageIdx },
                                    pageTextStamps = textStamps.filter { it.pageIndex == pageIdx },
                                    pageSignatures = signaturePlacements.filter { it.pageIndex == pageIdx },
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

            if (openMenuIndex != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onCloseMenu() }
                )
            }

            ZoomPercentageIndicatorOverlay(
                zoomPercent = zoomPercent,
                visible = showZoomHud,
                accentColor = PdfRed,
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
            zoomPercent = zoomPercent,
            onZoomChange = {
                showZoomHud = true
                onZoomChange(it)
            }
        )
    }

    // Diálogo de renombrado
    if (showRenameDialog) {
        RenameDocumentDialog(
            entity = entity,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                showRenameDialog = false
                onRename(newName)
            }
        )
    }

    // Diálogo de progreso de conversión PDF -> DOCX
    if (conversionState is PdfConversionUiState.InProgress) {
        val fraction = if (conversionState.totalPages > 0) {
            (conversionState.currentPage.toFloat() / conversionState.totalPages.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        AlertDialog(
            onDismissRequest = {},
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Description, contentDescription = null, tint = WriterBlue)
                    Text("Exportando PDF a DOCX")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = conversionState.message,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (conversionState.totalPages > 0) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            color = WriterBlue,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Página ${conversionState.currentPage} de ${conversionState.totalPages} • Extrayendo texto, imágenes y OCR si aplica",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

    // Diálogo de error en conversión PDF -> DOCX con Reintentar / Cancelar
    if (conversionState is PdfConversionUiState.Error) {
        val errorTitle = when (conversionState.kind) {
            PdfErrorKind.PASSWORD_PROTECTED -> "PDF protegido con contraseña"
            PdfErrorKind.CORRUPT_FILE -> "Archivo PDF dañado"
            PdfErrorKind.NO_CONTENT -> "Sin contenido extraíble"
            PdfErrorKind.UNKNOWN -> "Error al exportar a DOCX"
        }
        AlertDialog(
            onDismissRequest = onDismissConversionError,
            icon = {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = PdfRed
                )
            },
            title = { Text(errorTitle) },
            text = { Text(conversionState.message) },
            confirmButton = {
                Button(
                    onClick = onRetryExportToDocx,
                    colors = ButtonDefaults.buttonColors(containerColor = WriterBlue),
                    modifier = Modifier.testTag("pdf_conversion_retry_btn")
                ) {
                    Text("Reintentar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissConversionError,
                    modifier = Modifier.testTag("pdf_conversion_cancel_btn")
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showMergeDialog) {
        MergePdfsDialog(
            availablePdfs = availablePdfs,
            initialSelected = listOf(entity),
            onImportPdfFromDevice = onImportPdfFromDevice,
            onDismiss = { showMergeDialog = false },
            onConfirm = { sources, title ->
                showMergeDialog = false
                onMergePdfs(sources, title)
            }
        )
    }

    if (showSplitDialog) {
        SplitPdfDialog(
            sourcePdf = entity,
            onDismiss = { showSplitDialog = false },
            onConfirm = { mode, baseTitle ->
                showSplitDialog = false
                onSplitPdf(mode, baseTitle)
            }
        )
    }

    if (showWatermarkDialog) {
        WatermarkPdfDialog(
            sourcePdf = entity,
            onDismiss = { showWatermarkDialog = false },
            onConfirm = { opts, overwrite, outTitle ->
                showWatermarkDialog = false
                onSaveAnnotations(emptyList(), emptyList(), emptyList(), opts, overwrite, if (overwrite) null else outTitle)
            }
        )
    }

    if (showCompressDialog) {
        CompressPdfDialog(
            sourcePdf = entity,
            onDismiss = { showCompressDialog = false },
            onConfirm = { level, outTitle ->
                showCompressDialog = false
                onCompressPdf(level, outTitle)
            }
        )
    }

    if (showProtectDialog) {
        ProtectPdfDialog(
            sourcePdf = entity,
            onDismiss = { showProtectDialog = false },
            onConfirm = { pwd, print, copy, outTitle ->
                showProtectDialog = false
                onProtectPdf(pwd, print, copy, outTitle)
            }
        )
    }

    if (showUnlockDialog) {
        UnlockPdfDialog(
            sourcePdf = entity,
            onDismiss = { showUnlockDialog = false },
            onConfirm = { pwd, outTitle ->
                showUnlockDialog = false
                onUnlockPdf(pwd, outTitle)
            }
        )
    }

    if (showTextStampDialog) {
        AddPdfTextOrStampDialog(
            onDismiss = { showTextStampDialog = false },
            onConfirm = { text, boxed, colorArgb ->
                showTextStampDialog = false
                pendingStampDraft = Triple(text, boxed, colorArgb)
                activeTool = PdfAnnotationTool.TEXT_STAMP_PLACE
            }
        )
    }

    if (showSaveAnnotationsDialog) {
        var overwrite by remember { mutableStateOf(true) }
        var copyTitle by remember(entity.id) { mutableStateOf("${entity.title}_firmado") }
        AlertDialog(
            onDismissRequest = { showSaveAnnotationsDialog = false },
            title = { Text("Guardar anotaciones en el PDF") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Se incrustarán ${inkStrokes.size} trazo(s), ${textStamps.size} texto(s)/sello(s) y ${signaturePlacements.size} firma(s) de forma vectorial.",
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
                            label = { Text("Nombre de la nueva copia") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSaveAnnotationsDialog = false
                        val inks = inkStrokes.toList()
                        val stamps = textStamps.toList()
                        val sigs = signaturePlacements.toList()
                        inkStrokes.clear()
                        textStamps.clear()
                        signaturePlacements.clear()
                        annotationHistory.clear()
                        activeTool = PdfAnnotationTool.NONE
                        onSaveAnnotations(inks, stamps, sigs, null, overwrite, if (overwrite) null else copyTitle)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PdfRed)
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveAnnotationsDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showSignatureDialog) {
        SignaturePickerAndPadDialog(
            savedSignatures = savedSignatures,
            onDeleteSaved = onDeleteReusableSignature,
            onSaveAndUseSignature = { name, strokes, colorArgb, saveForFuture ->
                if (saveForFuture) {
                    onSaveReusableSignature(name, strokes, colorArgb)
                }
                pendingSignature = SavedSignature(name = name.ifBlank { "Firma" }, strokes = strokes, colorArgb = colorArgb)
                showSignatureDialog = false
                onCloseMenu()
                activeTool = PdfAnnotationTool.SIGNATURE_PLACE
            },
            onSelectSavedSignature = { sig ->
                pendingSignature = sig
                showSignatureDialog = false
                onCloseMenu()
                activeTool = PdfAnnotationTool.SIGNATURE_PLACE
            },
            onDismiss = { showSignatureDialog = false }
        )
    }

    if (showExportImagesDialog) {
        ExportPdfImagesDialog(
            sourcePdf = entity,
            onDismiss = { showExportImagesDialog = false },
            onConfirm = { pageIndices, format ->
                showExportImagesDialog = false
                onExportPdfToImages(pageIndices, format)
            }
        )
    }

    if (showSearchableOcrDialog) {
        MakePdfSearchableOcrDialog(
            sourcePdf = entity,
            onDismiss = { showSearchableOcrDialog = false },
            onConfirm = { overwrite, outTitle ->
                showSearchableOcrDialog = false
                onMakePdfSearchableOcr(overwrite, if (overwrite) null else outTitle)
            }
        )
    }

    if (showAcroFormDialog) {
        AcroFormFillDialog(
            sourcePdf = entity,
            onDismiss = { showAcroFormDialog = false },
            onConfirm = { textValues, checkValues, flatten, overwrite, outTitle ->
                showAcroFormDialog = false
                onFillAcroForm(textValues, checkValues, flatten, overwrite, if (overwrite) null else outTitle)
            }
        )
    }

    if (showComparePickerDialog) {
        PickPdfDocumentDialog(
            title = "Comparar «${entity.title}» con otro PDF",
            pdfs = availablePdfs.filter { it.id != entity.id },
            onImportFromDevice = onImportPdfFromDevice,
            onDismiss = { showComparePickerDialog = false },
            onSelect = { other ->
                showComparePickerDialog = false
                onCompareWithPdf(other) { report ->
                    comparisonResult = other.title to report
                }
            }
        )
    }

    comparisonResult?.let { (otherTitle, report) ->
        ComparisonReportDialog(
            titleA = entity.title,
            titleB = otherTitle,
            report = report,
            onDismiss = { comparisonResult = null }
        )
    }

    ocrExtractedText?.let { ocrTxt ->
        OcrExtractedTextDialog(
            title = "Texto extraído de «${entity.title}»",
            extractedText = ocrTxt,
            onSaveAsDocument = { cleanText ->
                onSaveAiTextAsDocument("${entity.title} - OCR", cleanText)
            },
            onCopiedMessage = onShowMessage,
            onDismiss = { ocrExtractedText = null }
        )
    }

    if (showAiAssistantDialog) {
        TextAiAssistantDialog(
            title = "Asistente IA sobre «${entity.title}»",
            sourceText = aiSourceText,
            accentColor = PdfRed,
            canModifyDocument = false,
            onDismiss = { showAiAssistantDialog = false },
            onSaveAsDocument = { aiText ->
                showAiAssistantDialog = false
                onSaveAiTextAsDocument("${entity.title} - Resumen IA", aiText)
            },
            onCopiedMessage = onShowMessage
        )
    }

    if (isExtractingTextTool) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Analizando páginas del PDF") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = PdfRed)
                    Text("Extrayendo texto y aplicando OCR si es necesario…")
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
private fun PdfHeaderPill(
    label: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(7.dp),
        color = if (selected) color else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (selected) color else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

/**
 * Renderiza una página individual del PdfRenderer bajo demanda en Dispatchers.IO protegiendo el
 * acceso concurrente con un Mutex y liberando el Bitmap cuando la página sale de pantalla.
 */
@Composable
private fun PdfRenderedPageCard(
    renderer: PdfRenderer,
    mutex: Mutex,
    pageIndex: Int,
    totalPages: Int,
    targetWidth: Dp,
    nightReadingMode: Boolean,
    isMatched: Boolean,
    activeTool: PdfAnnotationTool,
    activeInkColor: Int,
    pageInkStrokes: List<PdfInkAnnotation>,
    pageTextStamps: List<PdfTextStampAnnotation>,
    pageSignatures: List<PdfSignaturePlacement>,
    onAddInkStroke: (PdfInkAnnotation) -> Unit,
    onTapPlaceStamp: (fx: Float, fy: Float) -> Unit,
    onTapPlaceSignature: (fx: Float, fy: Float) -> Unit
) {
    val pageBitmapState = produceState<Bitmap?>(initialValue = null, renderer, pageIndex) {
        value = withContext(Dispatchers.IO) {
            mutex.withLock {
                runCatching {
                    renderer.openPage(pageIndex).use { page ->
                        val maxRenderWidth = 1240
                        val scale = (maxRenderWidth.toFloat() / page.width.coerceAtLeast(1)).coerceIn(1f, 2.2f)
                        val bmpW = (page.width * scale).roundToInt().coerceIn(240, 1440)
                        val bmpH = (page.height * scale).roundToInt().coerceIn(240, 2200)
                        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(AndroidColor.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }.getOrNull()
            }
        }
    }

    DisposableEffect(pageBitmapState.value) {
        val current = pageBitmapState.value
        onDispose {
            if (current != null && !current.isRecycled) {
                current.recycle()
            }
        }
    }

    var pageBoxSize by remember { mutableStateOf(IntSize.Zero) }
    val liveStrokePoints = remember { mutableStateListOf<Pair<Float, Float>>() }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (nightReadingMode) Color(0xFF0F172A) else Color.White,
        shadowElevation = 4.dp,
        border = BorderStroke(
            width = if (isMatched) 2.dp else 1.dp,
            color = if (isMatched) PdfRed else if (nightReadingMode) Color(0xFF334155) else Color(0xFFD0D7DE)
        ),
        modifier = Modifier.width(targetWidth)
    ) {
        Column {
            val bmp = pageBitmapState.value
            if (bmp != null && !bmp.isRecycled) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { pageBoxSize = it }
                        .then(
                            when (activeTool) {
                                PdfAnnotationTool.PEN, PdfAnnotationTool.HIGHLIGHTER -> {
                                    Modifier.pointerInput(activeTool, activeInkColor, pageBoxSize) {
                                        detectDragGestures(
                                            onDragStart = { offset ->
                                                if (pageBoxSize.width > 0 && pageBoxSize.height > 0) {
                                                    liveStrokePoints.clear()
                                                    liveStrokePoints.add(
                                                        (offset.x / pageBoxSize.width).coerceIn(0f, 1f) to
                                                            (offset.y / pageBoxSize.height).coerceIn(0f, 1f)
                                                    )
                                                }
                                            },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                if (pageBoxSize.width > 0 && pageBoxSize.height > 0) {
                                                    liveStrokePoints.add(
                                                        (change.position.x / pageBoxSize.width).coerceIn(0f, 1f) to
                                                            (change.position.y / pageBoxSize.height).coerceIn(0f, 1f)
                                                    )
                                                }
                                            },
                                            onDragEnd = {
                                                if (liveStrokePoints.size >= 2) {
                                                    val isHighlighter = activeTool == PdfAnnotationTool.HIGHLIGHTER
                                                    onAddInkStroke(
                                                        PdfInkAnnotation(
                                                            pageIndex = pageIndex,
                                                            points = liveStrokePoints.toList(),
                                                            colorArgb = activeInkColor,
                                                            strokeWidthFraction = if (isHighlighter) 0.024f else 0.0045f,
                                                            isHighlighter = isHighlighter
                                                        )
                                                    )
                                                }
                                                liveStrokePoints.clear()
                                            },
                                            onDragCancel = { liveStrokePoints.clear() }
                                        )
                                    }
                                }

                                PdfAnnotationTool.TEXT_STAMP_PLACE -> {
                                    Modifier.pointerInput(activeTool, pageBoxSize) {
                                        detectTapGestures { offset ->
                                            if (pageBoxSize.width > 0 && pageBoxSize.height > 0) {
                                                onTapPlaceStamp(
                                                    (offset.x / pageBoxSize.width).coerceIn(0.03f, 0.88f),
                                                    (offset.y / pageBoxSize.height).coerceIn(0.03f, 0.94f)
                                                )
                                            }
                                        }
                                    }
                                }

                                PdfAnnotationTool.SIGNATURE_PLACE -> {
                                    Modifier.pointerInput(activeTool, pageBoxSize) {
                                        detectTapGestures { offset ->
                                            if (pageBoxSize.width > 0 && pageBoxSize.height > 0) {
                                                onTapPlaceSignature(
                                                    (offset.x / pageBoxSize.width).coerceIn(0.05f, 0.95f),
                                                    (offset.y / pageBoxSize.height).coerceIn(0.05f, 0.95f)
                                                )
                                            }
                                        }
                                    }
                                }

                                PdfAnnotationTool.NONE -> Modifier
                            }
                        )
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Página ${pageIndex + 1} de $totalPages",
                        contentScale = ContentScale.FillWidth,
                        colorFilter = if (nightReadingMode) ColorFilter.colorMatrix(NIGHT_INVERT_COLOR_MATRIX) else null,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Capa de previsualización de trazos de tinta, resaltador y firmas colocadas
                    if (pageInkStrokes.isNotEmpty() || liveStrokePoints.isNotEmpty() || pageSignatures.isNotEmpty()) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            fun drawNormalizedStroke(
                                pts: List<Pair<Float, Float>>,
                                colorArgb: Int,
                                widthRatio: Float,
                                isHighlighter: Boolean
                            ) {
                                if (pts.size < 2) return
                                val path = Path().apply {
                                    pts.forEachIndexed { idx, (fx, fy) ->
                                        val px = fx * size.width
                                        val py = fy * size.height
                                        if (idx == 0) moveTo(px, py) else lineTo(px, py)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = Color(colorArgb).copy(alpha = if (isHighlighter) 0.35f else 1f),
                                    style = Stroke(
                                        width = (widthRatio * size.width).coerceIn(2f, 44f),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }

                            pageInkStrokes.forEach { st ->
                                drawNormalizedStroke(st.points, st.colorArgb, st.strokeWidthFraction, st.isHighlighter)
                            }
                            pageSignatures.forEach { sig ->
                                sig.strokes.forEach { st ->
                                    val mapped = st.map { (sx, sy) ->
                                        (sig.xFraction + sx * sig.widthFraction) to (sig.yFraction + sy * sig.heightFraction)
                                    }
                                    drawNormalizedStroke(mapped, sig.colorArgb, 0.0042f, false)
                                }
                            }
                            if (liveStrokePoints.size >= 2) {
                                val isHi = activeTool == PdfAnnotationTool.HIGHLIGHTER
                                drawNormalizedStroke(
                                    liveStrokePoints,
                                    activeInkColor,
                                    if (isHi) 0.024f else 0.0045f,
                                    isHi
                                )
                            }
                        }
                    }

                    // Previsualización de sellos y textos colocados
                    if (pageBoxSize.width > 0 && pageBoxSize.height > 0) {
                        val density = LocalDensity.current
                        pageTextStamps.forEach { stamp ->
                            val xPx = (stamp.xFraction * pageBoxSize.width).roundToInt()
                            val yPx = (stamp.yFraction * pageBoxSize.height).roundToInt()
                            val color = Color(stamp.colorArgb)
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(xPx, yPx) }
                                    .then(
                                        if (stamp.isBoxedStamp) {
                                            Modifier
                                                .background(color.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                                                .border(1.5.dp, color, RoundedCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                Text(
                                    text = stamp.text,
                                    color = color,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = with(density) { (stamp.fontSizePt * 0.9f).sp }
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                        color = PdfRed
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (nightReadingMode) Color(0xFF1E293B) else Color(0xFFF6F8FA))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Página ${pageIndex + 1} de $totalPages",
                    fontSize = 11.sp,
                    color = if (nightReadingMode) Color(0xFFCBD5E1) else Color(0xFF57606A)
                )
                if (isMatched) {
                    Text(
                        text = "Coincidencia encontrada",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PdfRed
                    )
                }
            }
        }
    }
}
