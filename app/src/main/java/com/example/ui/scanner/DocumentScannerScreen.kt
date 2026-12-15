package com.example.ui.scanner

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.engine.NormalizedQuad
import com.example.engine.ScannedPage
import com.example.engine.ScannerEngine
import com.example.engine.ScannerFilter
import com.example.model.EsFormat
import com.example.ui.pdf.OcrExtractedTextDialog
import com.example.ui.theme.CanvasBackdropDark
import com.example.ui.theme.CanvasBackdropLight
import com.example.ui.theme.PdfRed
import com.example.ui.theme.ScannerTeal
import com.example.ui.theme.WriterBlue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.min

@Composable
fun DocumentScannerScreen(
    isDarkTheme: Boolean,
    isSavingPdf: Boolean,
    savingProgressText: String,
    onBack: () -> Unit,
    onSaveScannedPdf: (
        title: String,
        pages: List<ScannedPage>,
        convertToDocxAfter: Boolean,
        makeSearchableWithOcr: Boolean
    ) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val defaultTitle = remember {
        val stamp = EsFormat.formatShortDateTime().replace("/", "-").replace(":", "-")
        "Escaneo $stamp"
    }
    var scanTitle by remember { mutableStateOf(defaultTitle) }
    var pages by remember { mutableStateOf<List<ScannedPage>>(emptyList()) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var isImportingImages by remember { mutableStateOf(false) }

    var showFilterStrip by remember { mutableStateOf(false) }
    var isCropping by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showCameraDeniedDialog by remember { mutableStateOf(false) }
    var makeSearchableOcr by remember { mutableStateOf(true) }
    var ocrPreviewText by remember { mutableStateOf<String?>(null) }
    var isRunningQuickOcr by remember { mutableStateOf(false) }

    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val requestExit: () -> Unit = {
        when {
            isCropping -> isCropping = false
            pages.isNotEmpty() -> showDiscardDialog = true
            else -> onBack()
        }
    }
    BackHandler { requestExit() }

    // Launcher de cámara con FileProvider
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        pendingCameraFile = null
        if (success && file != null) {
            scope.launch {
                isImportingImages = true
                val normalized = ScannerEngine.normalizeCameraCapture(file)
                isImportingImages = false
                if (normalized != null) {
                    val newPage = ScannedPage(
                        rawFilePath = normalized.absolutePath,
                        filter = ScannerFilter.MAGIC_COLOR
                    )
                    pages = pages + newPage
                    selectedIndex = pages.lastIndex
                } else {
                    onMessage("No se pudo procesar la fotografía capturada.")
                }
            }
        }
    }

    fun launchSystemCamera() {
        runCatching {
            val photoFile = ScannerEngine.createCameraCaptureFile(context)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            pendingCameraFile = photoFile
            takePictureLauncher.launch(uri)
        }.onFailure {
            pendingCameraFile = null
            onMessage("No se encontró una cámara disponible en este dispositivo.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchSystemCamera()
        } else {
            showCameraDeniedDialog = true
        }
    }

    fun openCameraWithPermissionCheck() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchSystemCamera()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Selector de imágenes del sistema con chooser para elegir con qué app buscar (sin permisos de almacenamiento)
    val galleryChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val data = result.data ?: return@rememberLauncherForActivityResult
        val uris = mutableListOf<Uri>()
        val clip = data.clipData
        if (clip != null) {
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i)?.uri?.let { uris.add(it) }
            }
        } else {
            data.data?.let { uris.add(it) }
        }
        if (uris.isNotEmpty()) {
            scope.launch {
                isImportingImages = true
                val imported = mutableListOf<ScannedPage>()
                for (uri in uris) {
                    val file = ScannerEngine.importUriToScanFile(context, uri)
                    if (file != null) {
                        imported.add(
                            ScannedPage(
                                rawFilePath = file.absolutePath,
                                filter = ScannerFilter.MAGIC_COLOR
                            )
                        )
                    }
                }
                isImportingImages = false
                if (imported.isNotEmpty()) {
                    pages = pages + imported
                    selectedIndex = pages.lastIndex
                    val msg = if (imported.size == 1) {
                        "1 página añadida al escáner"
                    } else {
                        "${imported.size} páginas añadidas al escáner"
                    }
                    onMessage(msg)
                } else {
                    onMessage("No se pudieron importar las imágenes seleccionadas.")
                }
            }
        }
    }

    fun openGalleryPicker() {
        val getContentIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        val chooser = Intent.createChooser(getContentIntent, "Seleccionar imágenes con…")
        galleryChooserLauncher.launch(chooser)
    }

    val safeIndex = selectedIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val activePage = pages.getOrNull(safeIndex)

    fun updateActivePage(transform: (ScannedPage) -> ScannedPage) {
        if (safeIndex !in pages.indices) return
        pages = pages.mapIndexed { idx, p -> if (idx == safeIndex) transform(p) else p }
    }

    fun moveActivePage(delta: Int) {
        val target = safeIndex + delta
        if (safeIndex !in pages.indices || target !in pages.indices) return
        val mutable = pages.toMutableList()
        val item = mutable.removeAt(safeIndex)
        mutable.add(target, item)
        pages = mutable
        selectedIndex = target
    }

    fun deleteActivePage() {
        if (safeIndex !in pages.indices) return
        val remaining = pages.filterIndexed { idx, _ -> idx != safeIndex }
        pages = remaining
        selectedIndex = safeIndex.coerceAtMost((remaining.size - 1).coerceAtLeast(0))
        isCropping = false
    }

    val backdropColor = if (isDarkTheme) CanvasBackdropDark else CanvasBackdropLight

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropColor)
    ) {
        // 1. Cabecera superior del Escáner
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ScannerTeal)
                        .statusBarsPadding()
                        .height(3.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = requestExit,
                        modifier = Modifier.testTag("scanner_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }

                    Icon(
                        imageVector = Icons.Filled.DocumentScanner,
                        contentDescription = null,
                        tint = ScannerTeal,
                        modifier = Modifier.size(22.dp)
                    )

                    if (pages.isEmpty()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Escáner NexoDesk",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Cámara o galería → PDF / DOCX",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Column(modifier = Modifier.weight(1f)) {
                            BasicTextField(
                                value = scanTitle,
                                onValueChange = { scanTitle = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                ),
                                cursorBrush = SolidColor(ScannerTeal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scanner_title_input")
                            )
                            Text(
                                text = if (pages.size == 1) "1 página escaneada" else "${pages.size} páginas escaneadas",
                                style = MaterialTheme.typography.labelSmall,
                                color = ScannerTeal,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        if (!isCropping) {
                            Button(
                                onClick = { showSaveDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = ScannerTeal),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("scanner_save_pdf_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PictureAsPdf,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Guardar", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // 2. Cuerpo principal: pantalla inicial vacía, editor de recorte manual o vista previa de escaneo
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                pages.isEmpty() -> {
                    ScannerEmptyLanding(
                        onOpenCamera = { openCameraWithPermissionCheck() },
                        onOpenGallery = { openGalleryPicker() }
                    )
                }

                isCropping && activePage != null -> {
                    ManualCornerCropStage(
                        page = activePage,
                        onCancel = { isCropping = false },
                        onApplyQuad = { newQuad ->
                            updateActivePage { it.copy(quad = newQuad) }
                            isCropping = false
                        }
                    )
                }

                activePage != null -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Vista previa de la página escaneada actual
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            ProcessedPagePreviewCard(
                                page = activePage,
                                pageNumber = safeIndex + 1,
                                totalPages = pages.size
                            )
                        }

                        // Tira de filtros desplegable
                        AnimatedVisibility(visible = showFilterStrip) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ScannerFilter.entries.forEach { filter ->
                                            val selected = activePage.filter == filter
                                            FilterChip(
                                                selected = selected,
                                                onClick = { updateActivePage { it.copy(filter = filter) } },
                                                label = { Text(filter.spanishLabel) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = ScannerTeal.copy(alpha = 0.16f),
                                                    selectedLabelColor = ScannerTeal
                                                ),
                                                modifier = Modifier.testTag("scanner_filter_${filter.name.lowercase()}")
                                            )
                                        }
                                        if (pages.size > 1) {
                                            OutlinedButton(
                                                onClick = {
                                                    val f = activePage.filter
                                                    pages = pages.map { it.copy(filter = f) }
                                                    onMessage("Filtro «${f.spanishLabel}» aplicado a todas las páginas")
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text("Aplicar a todas", fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Tira horizontal de miniaturas + botones rápidos + Cámara / + Galería
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    itemsIndexed(pages, key = { _, p -> p.id }) { idx, page ->
                                        PageThumbnailTile(
                                            page = page,
                                            index = idx,
                                            selected = idx == safeIndex,
                                            onClick = { selectedIndex = idx }
                                        )
                                    }

                                    item(key = "add_camera_tile") {
                                        AddPageQuickTile(
                                            icon = Icons.Filled.AddAPhoto,
                                            label = "+ Foto",
                                            accent = ScannerTeal,
                                            testTag = "scanner_strip_add_camera",
                                            onClick = { openCameraWithPermissionCheck() }
                                        )
                                    }

                                    item(key = "add_gallery_tile") {
                                        AddPageQuickTile(
                                            icon = Icons.Filled.AddPhotoAlternate,
                                            label = "+ Galería",
                                            accent = WriterBlue,
                                            testTag = "scanner_strip_add_gallery",
                                            onClick = { openGalleryPicker() }
                                        )
                                    }
                                }
                            }
                        }

                        // Barra de herramientas inferior del escáner
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                        ) {
                            Column {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ScannerBottomToolButton(
                                        icon = Icons.Filled.CameraAlt,
                                        label = "Cámara",
                                        accent = ScannerTeal,
                                        testTag = "scanner_tool_camera",
                                        onClick = { openCameraWithPermissionCheck() }
                                    )
                                    ScannerBottomToolButton(
                                        icon = Icons.Filled.PhotoLibrary,
                                        label = "Galería",
                                        accent = ScannerTeal,
                                        testTag = "scanner_tool_gallery",
                                        onClick = { openGalleryPicker() }
                                    )
                                    ScannerBottomToolButton(
                                        icon = Icons.Filled.Crop,
                                        label = "Recortar",
                                        accent = ScannerTeal,
                                        active = !activePage.quad.isFullImage(),
                                        testTag = "scanner_tool_crop",
                                        onClick = {
                                            showFilterStrip = false
                                            isCropping = true
                                        }
                                    )
                                    ScannerBottomToolButton(
                                        icon = Icons.Filled.AutoFixHigh,
                                        label = "Filtros",
                                        accent = ScannerTeal,
                                        active = showFilterStrip,
                                        testTag = "scanner_tool_filters",
                                        onClick = { showFilterStrip = !showFilterStrip }
                                    )
                                    ScannerBottomToolButton(
                                        icon = Icons.AutoMirrored.Filled.RotateRight,
                                        label = "Girar",
                                        accent = ScannerTeal,
                                        testTag = "scanner_tool_rotate",
                                        onClick = {
                                            updateActivePage { p ->
                                                p.copy(rotationDegrees = (p.rotationDegrees + 90) % 360)
                                            }
                                        }
                                    )
                                    ScannerBottomToolButton(
                                        icon = Icons.Filled.ContentCopy,
                                        label = "Copiar OCR",
                                        accent = ScannerTeal,
                                        testTag = "scanner_tool_ocr_copy",
                                        onClick = {
                                            if (!isRunningQuickOcr) {
                                                isRunningQuickOcr = true
                                                scope.launch {
                                                    val txt = ScannerEngine.extractOcrText(pages)
                                                    isRunningQuickOcr = false
                                                    ocrPreviewText = txt
                                                }
                                            }
                                        }
                                    )
                                    if (pages.size > 1) {
                                        ScannerBottomToolButton(
                                            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                            label = "Mover izq.",
                                            accent = ScannerTeal,
                                            enabled = safeIndex > 0,
                                            onClick = { moveActivePage(-1) }
                                        )
                                        ScannerBottomToolButton(
                                            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            label = "Mover der.",
                                            accent = ScannerTeal,
                                            enabled = safeIndex < pages.lastIndex,
                                            onClick = { moveActivePage(1) }
                                        )
                                    }
                                    ScannerBottomToolButton(
                                        icon = Icons.Filled.DeleteOutline,
                                        label = "Borrar",
                                        accent = MaterialTheme.colorScheme.error,
                                        testTag = "scanner_tool_delete",
                                        onClick = { deleteActivePage() }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isImportingImages) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp,
                                color = ScannerTeal
                            )
                            Text("Importando imágenes…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }

    // Diálogo de guardado final: PDF o PDF + DOCX editable (OCR)
    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            icon = { Icon(Icons.Filled.DocumentScanner, contentDescription = null, tint = ScannerTeal) },
            title = { Text("Guardar documento escaneado") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = scanTitle,
                        onValueChange = { scanTitle = it },
                        label = { Text("Nombre del documento") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scanner_save_name_input")
                    )
                    Text(
                        text = "Se generará un archivo PDF multipágina (${pages.size} ${if (pages.size == 1) "página" else "páginas"}) en tu biblioteca de NexoDesk.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PDF buscable (OCR)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Añade capa de texto invisible para buscar y copiar",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = makeSearchableOcr, onCheckedChange = { makeSearchableOcr = it })
                    }
                    OutlinedButton(
                        onClick = {
                            showSaveDialog = false
                            val finalTitle = scanTitle.trim().ifBlank { defaultTitle }
                            onSaveScannedPdf(finalTitle, pages, true, makeSearchableOcr)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scanner_save_and_ocr_docx_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = WriterBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Guardar PDF y exportar a DOCX (OCR)", color = WriterBlue)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSaveDialog = false
                        val finalTitle = scanTitle.trim().ifBlank { defaultTitle }
                        onSaveScannedPdf(finalTitle, pages, false, makeSearchableOcr)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ScannerTeal),
                    modifier = Modifier.testTag("scanner_confirm_save_pdf_btn")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Guardar PDF")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancelar") }
            }
        )
    }

    ocrPreviewText?.let { ocrText ->
        OcrExtractedTextDialog(
            title = "Texto reconocido (OCR)",
            extractedText = ocrText,
            onCopiedMessage = onMessage,
            onDismiss = { ocrPreviewText = null }
        )
    }

    if (isRunningQuickOcr) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Reconociendo texto (OCR)") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = ScannerTeal)
                    Text("Analizando ${pages.size} página(s)…")
                }
            },
            confirmButton = {}
        )
    }

    // Progreso de generación de PDF
    if (isSavingPdf) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Generando PDF escaneado") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = savingProgressText.ifBlank { "Procesando páginas escaneadas…" },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    LinearProgressIndicator(
                        color = ScannerTeal,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {}
        )
    }

    // Confirmación al salir si hay páginas pendientes
    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("¿Salir del escáner?") },
            text = { Text("Tienes ${pages.size} páginas escaneadas sin guardar. Si sales ahora se descartarán.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardDialog = false
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Salir sin guardar") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Seguir escaneando") }
            }
        )
    }

    // Aviso si se denegó el permiso de cámara
    if (showCameraDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showCameraDeniedDialog = false },
            title = { Text("Permiso de cámara necesario") },
            text = {
                Text("Para capturar documentos con la cámara concede el permiso de cámara, o importa imágenes desde tu galería.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCameraDeniedDialog = false
                        openGalleryPicker()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ScannerTeal)
                ) { Text("Elegir de galería") }
            },
            dismissButton = {
                TextButton(onClick = { showCameraDeniedDialog = false }) { Text("Cerrar") }
            }
        )
    }
}

@Composable
private fun ScannerEmptyLanding(
    onOpenCamera: () -> Unit,
    onOpenGallery: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ScannerTeal.copy(alpha = 0.14f),
            modifier = Modifier.size(82.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.DocumentScanner,
                    contentDescription = null,
                    tint = ScannerTeal,
                    modifier = Modifier.size(44.dp)
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Escanea documentos en segundos",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Captura páginas con la cámara o elige varias fotos de tu dispositivo. Recorta las esquinas manualmente, aplica filtros nítidos y guarda como PDF o DOCX con OCR.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 420.dp)
        )
        Spacer(Modifier.height(26.dp))

        Row(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Tarjeta primaria: Abrir Cámara
            Surface(
                onClick = onOpenCamera,
                shape = RoundedCornerShape(16.dp),
                color = ScannerTeal,
                shadowElevation = 3.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(128.dp)
                    .testTag("scanner_camera_button")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = "Abrir cámara",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Abrir cámara",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Capturar página",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            // Tarjeta secundaria: Imágenes del dispositivo
            Surface(
                onClick = onOpenGallery,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.5.dp, ScannerTeal.copy(alpha = 0.55f)),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(128.dp)
                    .testTag("scanner_gallery_button")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = "Imágenes del dispositivo",
                        tint = ScannerTeal,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Galería",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Elegir varias fotos",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ScannerFeatureChip("Recorte 4 esquinas")
            ScannerFeatureChip("Filtros HD")
            ScannerFeatureChip("PDF multipágina")
            ScannerFeatureChip("DOCX + OCR")
        }
    }
}

@Composable
private fun ScannerFeatureChip(label: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun ProcessedPagePreviewCard(
    page: ScannedPage,
    pageNumber: Int,
    totalPages: Int
) {
    val renderedState = produceState<Bitmap?>(initialValue = null, page) {
        value = withContext(Dispatchers.IO) {
            ScannerEngine.renderProcessedPage(page, maxDimension = 1280)
        }
    }

    DisposableEffect(renderedState.value) {
        val bmp = renderedState.value
        onDispose {
            if (bmp != null && !bmp.isRecycled) bmp.recycle()
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        shadowElevation = 5.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = 520.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val bmp = renderedState.value
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Página escaneada $pageNumber de $totalPages",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                )
            } else {
                CircularProgressIndicator(color = ScannerTeal)
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                Text(
                    text = "$pageNumber / $totalPages • ${page.filter.spanishLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * Editor interactivo de recorte manual por 4 esquinas con corrección de perspectiva real.
 */
@Composable
private fun ManualCornerCropStage(
    page: ScannedPage,
    onCancel: () -> Unit,
    onApplyQuad: (NormalizedQuad) -> Unit
) {
    val rawBitmapState = produceState<Bitmap?>(initialValue = null, page.rawFilePath) {
        value = withContext(Dispatchers.IO) {
            ScannerEngine.decodeRawPreview(page.rawFilePath, maxDimension = 1280)
        }
    }

    DisposableEffect(rawBitmapState.value) {
        val bmp = rawBitmapState.value
        onDispose {
            if (bmp != null && !bmp.isRecycled) bmp.recycle()
        }
    }

    var quad by remember(page.id) { mutableStateOf(page.quad) }
    var activeHandle by remember { mutableIntStateOf(-1) } // 0=TL, 1=TR, 2=BR, 3=BL
    val touchRadiusPx = with(LocalDensity.current) { 52.dp.toPx() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF10141A))
    ) {
        Text(
            text = "Arrastra las 4 esquinas para ajustar los bordes del documento",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.88f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = rawBitmapState.value
            if (bmp != null && !bmp.isRecycled) {
                val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                val scale = min(containerW / bmp.width.toFloat(), containerH / bmp.height.toFloat())
                val drawW = bmp.width * scale
                val drawH = bmp.height * scale
                val offsetX = (containerW - drawW) / 2f
                val offsetY = (containerH - drawH) / 2f

                fun toScreen(pt: Pair<Float, Float>): Offset = Offset(
                    x = offsetX + pt.first * drawW,
                    y = offsetY + pt.second * drawH
                )

                fun toNorm(pos: Offset): Pair<Float, Float> = Pair(
                    ((pos.x - offsetX) / drawW).coerceIn(0f, 1f),
                    ((pos.y - offsetY) / drawH).coerceIn(0f, 1f)
                )

                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Imagen para recorte manual",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(drawW, drawH, offsetX, offsetY) {
                                detectDragGestures(
                                    onDragStart = { startOffset ->
                                        val corners = listOf(
                                            toScreen(quad.topLeft),
                                            toScreen(quad.topRight),
                                            toScreen(quad.bottomRight),
                                            toScreen(quad.bottomLeft)
                                        )
                                        var bestIdx = -1
                                        var bestDist = Float.MAX_VALUE
                                        corners.forEachIndexed { idx, c ->
                                            val d = hypot(
                                                (startOffset.x - c.x).toDouble(),
                                                (startOffset.y - c.y).toDouble()
                                            ).toFloat()
                                            if (d < bestDist && d <= touchRadiusPx * 1.4f) {
                                                bestDist = d
                                                bestIdx = idx
                                            }
                                        }
                                        activeHandle = bestIdx
                                    },
                                    onDragEnd = { activeHandle = -1 },
                                    onDragCancel = { activeHandle = -1 },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        if (activeHandle < 0) return@detectDragGestures
                                        val norm = toNorm(change.position)
                                        quad = when (activeHandle) {
                                            0 -> quad.copy(topLeft = norm)
                                            1 -> quad.copy(topRight = norm)
                                            2 -> quad.copy(bottomRight = norm)
                                            3 -> quad.copy(bottomLeft = norm)
                                            else -> quad
                                        }
                                    }
                                )
                            }
                            .testTag("scanner_crop_canvas")
                    ) {
                        val tl = toScreen(quad.topLeft)
                        val tr = toScreen(quad.topRight)
                        val br = toScreen(quad.bottomRight)
                        val bl = toScreen(quad.bottomLeft)

                        val polyPath = Path().apply {
                            moveTo(tl.x, tl.y)
                            lineTo(tr.x, tr.y)
                            lineTo(br.x, br.y)
                            lineTo(bl.x, bl.y)
                            close()
                        }

                        // Oscurecer fuera del área seleccionada
                        clipPath(polyPath, clipOp = ClipOp.Difference) {
                            drawRect(Color.Black.copy(alpha = 0.56f))
                        }

                        // Borde principal del cuadrilátero
                        drawPath(
                            path = polyPath,
                            color = ScannerTeal,
                            style = Stroke(width = 3.dp.toPx())
                        )

                        // Guías sutiles de tercios
                        val guideColor = Color.White.copy(alpha = 0.4f)
                        for (t in listOf(0.333f, 0.666f)) {
                            val topP = Offset(tl.x + (tr.x - tl.x) * t, tl.y + (tr.y - tl.y) * t)
                            val botP = Offset(bl.x + (br.x - bl.x) * t, bl.y + (br.y - bl.y) * t)
                            drawLine(guideColor, topP, botP, strokeWidth = 1.dp.toPx())

                            val leftP = Offset(tl.x + (bl.x - tl.x) * t, tl.y + (bl.y - tl.y) * t)
                            val rightP = Offset(tr.x + (br.x - tr.x) * t, tr.y + (br.y - tr.y) * t)
                            drawLine(guideColor, leftP, rightP, strokeWidth = 1.dp.toPx())
                        }

                        // 4 tiradores grandes en las esquinas
                        listOf(tl, tr, br, bl).forEachIndexed { idx, center ->
                            val isDragging = idx == activeHandle
                            drawCircle(
                                color = if (isDragging) ScannerTeal else Color.White,
                                radius = if (isDragging) 17.dp.toPx() else 13.dp.toPx(),
                                center = center
                            )
                            drawCircle(
                                color = if (isDragging) Color.White else ScannerTeal,
                                radius = if (isDragging) 8.dp.toPx() else 6.5.dp.toPx(),
                                center = center
                            )
                        }
                    }
                }
            } else {
                CircularProgressIndicator(color = ScannerTeal)
            }
        }

        // Barra inferior de acciones del recorte manual
        Surface(
            color = Color(0xFF181E27),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onCancel) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(4.dp))
                    Text("Cancelar", color = Color.White)
                }
                TextButton(
                    onClick = { quad = NormalizedQuad.FULL }
                ) {
                    Icon(Icons.Filled.CropFree, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(4.dp))
                    Text("Página completa", color = Color.White)
                }
                Button(
                    onClick = { onApplyQuad(quad) },
                    colors = ButtonDefaults.buttonColors(containerColor = ScannerTeal),
                    modifier = Modifier.testTag("scanner_apply_crop_btn")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Aplicar")
                }
            }
        }
    }
}

@Composable
private fun PageThumbnailTile(
    page: ScannedPage,
    index: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val thumbState = produceState<Bitmap?>(initialValue = null, page) {
        value = withContext(Dispatchers.IO) {
            ScannerEngine.renderProcessedPage(page, maxDimension = 220)
        }
    }

    DisposableEffect(thumbState.value) {
        val bmp = thumbState.value
        onDispose {
            if (bmp != null && !bmp.isRecycled) bmp.recycle()
        }
    }

    Box(
        modifier = Modifier
            .size(width = 58.dp, height = 74.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) ScannerTeal else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .testTag("scanner_thumb_$index"),
        contentAlignment = Alignment.Center
    ) {
        val bmp = thumbState.value
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Miniatura página ${index + 1}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = ScannerTeal
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(3.dp)
                .clip(CircleShape)
                .background(if (selected) ScannerTeal else Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            Text(
                text = "${index + 1}",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun AddPageQuickTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .size(width = 62.dp, height = 74.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ScannerBottomToolButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    active: Boolean = false,
    enabled: Boolean = true,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
        active -> accent
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        modifier = Modifier
            .widthIn(min = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) accent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
