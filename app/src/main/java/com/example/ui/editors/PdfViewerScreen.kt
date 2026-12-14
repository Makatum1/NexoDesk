package com.example.ui.editors

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StayCurrentLandscape
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DocumentEntity
import com.example.engine.PdfErrorKind
import com.example.engine.PdfToDocxConverter
import com.example.model.OfficeModule
import com.example.ui.components.NotebookbarRibbon
import com.example.ui.components.OfficeStatusBarWithZoom
import com.example.ui.components.OfficeToolbarButton
import com.example.ui.components.RenameDocumentDialog
import com.example.ui.components.RibbonActionButton
import com.example.ui.components.RibbonGroup
import com.example.ui.theme.CalcGreen
import com.example.ui.theme.CanvasBackdropDark
import com.example.ui.theme.CanvasBackdropLight
import com.example.ui.theme.ImpressAmber
import com.example.ui.theme.PdfRed
import com.example.ui.theme.WriterBlue
import com.example.viewmodel.PdfConversionUiState
import kotlinx.coroutines.Dispatchers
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

private val PDF_RIBBON_TABS = listOf("Archivo", "Ver")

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
    isDarkTheme: Boolean,
    conversionState: PdfConversionUiState,
    onBack: () -> Unit,
    onSwitchModule: (OfficeModule) -> Unit,
    onOpenFromDevice: () -> Unit,
    onRename: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onExportToDocx: () -> Unit,
    onRetryExportToDocx: () -> Unit,
    onDismissConversionError: () -> Unit,
    onSaveAs: () -> Unit,
    onShare: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val renderMutex = remember { Mutex() }

    var selectedRibbonTab by remember { mutableIntStateOf(0) }
    var orientation by remember { mutableStateOf(PdfViewOrientation.VERTICAL) }
    var zoomPercent by remember { mutableFloatStateOf(100f) }

    var showViewMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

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
    LaunchedEffect(pdfFile.absolutePath, reloadNonce) {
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
                        icon = Icons.Filled.Search,
                        contentDescription = "Buscar en PDF",
                        accentColor = PdfRed,
                        active = showSearchBar,
                        testTag = "pdf_search_toggle_btn",
                        onClick = { showSearchBar = !showSearchBar }
                    )

                    // Menú rápido "Ver" (Vertical / Horizontal)
                    Box {
                        OfficeToolbarButton(
                            icon = Icons.Filled.Visibility,
                            contentDescription = "Menú Ver (orientación)",
                            accentColor = PdfRed,
                            active = showViewMenu,
                            testTag = "pdf_view_menu_btn",
                            onClick = { showViewMenu = true }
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
                            onClick = { showOverflowMenu = true },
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

        // 2. Cinta Notebookbar de PDF (Archivo / Ver)
        NotebookbarRibbon(
            tabs = PDF_RIBBON_TABS,
            selectedTabIndex = selectedRibbonTab,
            accentColor = PdfRed,
            onSelectTab = { selectedRibbonTab = it }
        ) {
            when (selectedRibbonTab) {
                0 -> { // ARCHIVO
                    RibbonGroup("Conversión") {
                        RibbonActionButton(
                            icon = Icons.Filled.SwapHoriz,
                            label = "Exportar a DOCX",
                            accentColor = WriterBlue,
                            active = true,
                            testTag = "pdf_export_docx_btn",
                            onClick = onExportToDocx
                        )
                    }
                    RibbonGroup("Archivo", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.FolderOpen,
                            label = "Abrir",
                            accentColor = PdfRed,
                            onClick = onOpenFromDevice
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.SaveAlt,
                            label = "Guardar como",
                            accentColor = PdfRed,
                            testTag = "pdf_save_as_btn",
                            onClick = onSaveAs
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Share,
                            label = "Compartir",
                            accentColor = PdfRed,
                            testTag = "pdf_share_btn",
                            onClick = onShare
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
                    }
                    RibbonGroup("Búsqueda y Zoom", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.Search,
                            label = "Buscar",
                            accentColor = PdfRed,
                            active = showSearchBar,
                            onClick = { showSearchBar = !showSearchBar }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Refresh,
                            label = "Zoom 100%",
                            accentColor = PdfRed,
                            onClick = { zoomPercent = 100f }
                        )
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

        // 4. Lienzo principal de páginas del PDF
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val availableWidth = maxWidth
            val zoomScale = zoomPercent / 100f
            val targetPageWidth: Dp = ((availableWidth.value - 24f).coerceAtLeast(240f) * zoomScale)
                .coerceIn(220f, 1100f)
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

                    if (orientation == PdfViewOrientation.VERTICAL) {
                        LazyColumn(
                            state = verticalListState,
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("pdf_vertical_pages_list")
                        ) {
                            items(handle.pageCount, key = { it }) { pageIdx ->
                                PdfRenderedPageCard(
                                    renderer = handle.renderer,
                                    mutex = renderMutex,
                                    pageIndex = pageIdx,
                                    totalPages = handle.pageCount,
                                    targetWidth = targetPageWidth,
                                    isMatched = pageIdx in matchedPageIndices
                                )
                            }
                        }
                    } else {
                        LazyRow(
                            state = horizontalListState,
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
                                    isMatched = pageIdx in matchedPageIndices
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Barra de estado inferior con zoom (50% - 200%)
        val totalPages = pdfHandle?.pageCount ?: 0
        val safePage = if (totalPages > 0) currentPageNumber.coerceIn(1, totalPages) else 0
        OfficeStatusBarWithZoom(
            statusText = "Página $safePage de $totalPages • ${orientation.spanishLabel} • PDF",
            accentColor = PdfRed,
            zoomPercent = zoomPercent,
            onZoomChange = { zoomPercent = it }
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
    isMatched: Boolean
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

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color.White,
        shadowElevation = 4.dp,
        border = BorderStroke(
            width = if (isMatched) 2.dp else 1.dp,
            color = if (isMatched) PdfRed else Color(0xFFD0D7DE)
        ),
        modifier = Modifier.width(targetWidth)
    ) {
        Column {
            val bmp = pageBitmapState.value
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Página ${pageIndex + 1} de $totalPages",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth()
                )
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
                    .background(Color(0xFFF6F8FA))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Página ${pageIndex + 1} de $totalPages",
                    fontSize = 11.sp,
                    color = Color(0xFF57606A)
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
