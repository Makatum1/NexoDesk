package com.example.ui.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DocumentEntity
import com.example.engine.PdfPageSpec
import com.example.engine.PdfToolboxEngine
import com.example.ui.theme.PdfRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

private data class OrganizerPageItem(
    val uid: String = UUID.randomUUID().toString(),
    val sourceFile: File,
    val sourceTitle: String,
    val sourcePageIndex: Int,
    val extraRotationDegrees: Int = 0,
    val isInsertedFromOtherPdf: Boolean = false
)

private class RendererHolder(
    val pfd: ParcelFileDescriptor,
    val renderer: PdfRenderer,
    val mutex: Mutex = Mutex()
) {
    fun closeQuietly() {
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfOrganizerScreen(
    entity: DocumentEntity,
    availablePdfs: List<DocumentEntity>,
    onBack: () -> Unit,
    onImportPdfFromDevice: (onImported: (DocumentEntity) -> Unit) -> Unit,
    onSaveOrganized: (specs: List<PdfPageSpec>, overwrite: Boolean, newTitle: String?) -> Unit,
    onExtractPagesToNewPdf: (specs: List<PdfPageSpec>, title: String) -> Unit
) {
    val context = LocalContext.current
    val items = remember(entity.id, entity.lastModified) { mutableStateListOf<OrganizerPageItem>() }
    var selectedUids by remember(entity.id) { mutableStateOf<Set<String>>(emptySet()) }
    var hasChanges by remember(entity.id) { mutableStateOf(false) }
    var loadError by remember(entity.id) { mutableStateOf<String?>(null) }
    var isLoading by remember(entity.id) { mutableStateOf(true) }

    var showInsertDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showExtractDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val rendererCache = remember { mutableStateMapOf<String, RendererHolder>() }

    fun getOrOpenRenderer(file: File): RendererHolder? {
        val key = file.absolutePath
        rendererCache[key]?.let { return it }
        return runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            RendererHolder(pfd, renderer).also { rendererCache[key] = it }
        }.getOrNull()
    }

    LaunchedEffect(entity.id, entity.filePath, entity.lastModified) {
        isLoading = true
        loadError = null
        items.clear()
        val srcFile = File(entity.filePath)
        val info = PdfToolboxEngine.probePdfSummary(context, srcFile)
        info.onSuccess { summary ->
            if (summary.isEncrypted) {
                loadError = "Este PDF está protegido con contraseña. Desbloquéalo desde Centro PDF antes de organizarlo."
            } else if (summary.pageCount <= 0) {
                loadError = "El archivo PDF no tiene páginas visibles."
            } else {
                for (idx in 0 until summary.pageCount) {
                    items.add(
                        OrganizerPageItem(
                            sourceFile = srcFile,
                            sourceTitle = entity.title,
                            sourcePageIndex = idx
                        )
                    )
                }
            }
            isLoading = false
        }.onFailure { err ->
            loadError = err.localizedMessage ?: "No se pudo abrir el PDF."
            isLoading = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            rendererCache.values.forEach { it.closeQuietly() }
            rendererCache.clear()
        }
    }

    fun handleBack() {
        if (hasChanges) showDiscardDialog = true else onBack()
    }

    BackHandler { handleBack() }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
                navigationIcon = {
                    IconButton(onClick = { handleBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Organizar páginas",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${entity.title} • ${items.size} págs.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = { showSaveDialog = true },
                        enabled = items.isNotEmpty() && loadError == null,
                        colors = ButtonDefaults.buttonColors(containerColor = PdfRed),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("organizer_save_button")
                    ) {
                        Icon(Icons.Filled.Save, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Guardar")
                    }
                }
            )
        },
        bottomBar = {
            if (loadError == null && !isLoading) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OrganizerBottomAction(
                            icon = Icons.Filled.SelectAll,
                            label = if (selectedUids.size == items.size && items.isNotEmpty()) "Ninguna" else "Todas",
                            enabled = items.isNotEmpty(),
                            onClick = {
                                selectedUids = if (selectedUids.size == items.size) emptySet() else items.map { it.uid }.toSet()
                            }
                        )
                        OrganizerBottomAction(
                            icon = Icons.AutoMirrored.Filled.RotateRight,
                            label = "Rotar",
                            enabled = selectedUids.isNotEmpty(),
                            onClick = {
                                for (i in items.indices) {
                                    if (items[i].uid in selectedUids) {
                                        items[i] = items[i].copy(
                                            extraRotationDegrees = (items[i].extraRotationDegrees + 90) % 360
                                        )
                                    }
                                }
                                hasChanges = true
                            }
                        )
                        OrganizerBottomAction(
                            icon = Icons.Filled.AddCircleOutline,
                            label = "Insertar PDF",
                            enabled = true,
                            onClick = { showInsertDialog = true }
                        )
                        OrganizerBottomAction(
                            icon = Icons.Filled.ContentCut,
                            label = "Extraer",
                            enabled = selectedUids.isNotEmpty(),
                            onClick = { showExtractDialog = true }
                        )
                        OrganizerBottomAction(
                            icon = Icons.Filled.DeleteOutline,
                            label = "Eliminar",
                            enabled = selectedUids.isNotEmpty() && items.size - selectedUids.size >= 1,
                            onClick = {
                                items.removeAll { it.uid in selectedUids }
                                selectedUids = emptySet()
                                hasChanges = true
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            when {
                isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PdfRed)
                    }
                }

                loadError != null -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(loadError!!, color = MaterialTheme.colorScheme.error)
                    }
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 148.dp),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(items, key = { _, it -> it.uid }) { idx, item ->
                            val isSelected = item.uid in selectedUids
                            OrganizerPageCard(
                                item = item,
                                displayNumber = idx + 1,
                                totalCount = items.size,
                                selected = isSelected,
                                openRenderer = { getOrOpenRenderer(item.sourceFile) },
                                onToggleSelect = {
                                    selectedUids = if (isSelected) selectedUids - item.uid else selectedUids + item.uid
                                },
                                onRotateLeft = {
                                    items[idx] = item.copy(extraRotationDegrees = (item.extraRotationDegrees + 270) % 360)
                                    hasChanges = true
                                },
                                onRotateRight = {
                                    items[idx] = item.copy(extraRotationDegrees = (item.extraRotationDegrees + 90) % 360)
                                    hasChanges = true
                                },
                                onMoveLeft = {
                                    if (idx > 0) {
                                        val removed = items.removeAt(idx)
                                        items.add(idx - 1, removed)
                                        hasChanges = true
                                    }
                                },
                                onMoveRight = {
                                    if (idx < items.lastIndex) {
                                        val removed = items.removeAt(idx)
                                        items.add(idx + 1, removed)
                                        hasChanges = true
                                    }
                                },
                                onDuplicate = {
                                    items.add(idx + 1, item.copy(uid = UUID.randomUUID().toString()))
                                    hasChanges = true
                                },
                                onDelete = {
                                    if (items.size > 1) {
                                        items.removeAt(idx)
                                        selectedUids = selectedUids - item.uid
                                        hasChanges = true
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showInsertDialog) {
        PickPdfDocumentDialog(
            title = "Insertar páginas de otro PDF",
            pdfs = availablePdfs,
            onImportFromDevice = onImportPdfFromDevice,
            onDismiss = { showInsertDialog = false },
            onSelect = { chosen ->
                showInsertDialog = false
                val file = File(chosen.filePath)
                val holder = getOrOpenRenderer(file)
                val count = holder?.renderer?.pageCount ?: 0
                if (count > 0) {
                    val lastSelIdx = items.indexOfLast { it.uid in selectedUids }
                    val insertAt = if (lastSelIdx >= 0) lastSelIdx + 1 else items.size
                    val newItems = (0 until count).map { pIdx ->
                        OrganizerPageItem(
                            sourceFile = file,
                            sourceTitle = chosen.title,
                            sourcePageIndex = pIdx,
                            isInsertedFromOtherPdf = true
                        )
                    }
                    items.addAll(insertAt, newItems)
                    hasChanges = true
                }
            }
        )
    }

    if (showSaveDialog) {
        var overwrite by remember { mutableStateOf(true) }
        var newTitle by remember(entity.id) { mutableStateOf("${entity.title}_organizado") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Guardar PDF organizado") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "El documento final tendrá ${items.size} página(s).",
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
                            value = newTitle,
                            onValueChange = { newTitle = it },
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
                        showSaveDialog = false
                        val specs = items.map {
                            PdfPageSpec(
                                sourceFile = it.sourceFile,
                                sourcePageIndex = it.sourcePageIndex,
                                extraRotationDegrees = it.extraRotationDegrees
                            )
                        }
                        onSaveOrganized(specs, overwrite, if (overwrite) null else newTitle)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PdfRed)
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showExtractDialog) {
        var extractTitle by remember(entity.id) { mutableStateOf("${entity.title}_extracto") }
        val selectedSpecs = items.filter { it.uid in selectedUids }.map {
            PdfPageSpec(it.sourceFile, it.sourcePageIndex, it.extraRotationDegrees)
        }
        AlertDialog(
            onDismissRequest = { showExtractDialog = false },
            title = { Text("Extraer ${selectedSpecs.size} página(s) a nuevo PDF") },
            text = {
                OutlinedTextField(
                    value = extractTitle,
                    onValueChange = { extractTitle = it },
                    label = { Text("Nombre del PDF extraído") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExtractDialog = false
                        onExtractPagesToNewPdf(selectedSpecs, extractTitle)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PdfRed)
                ) {
                    Text("Extraer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExtractDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("¿Descartar cambios de páginas?") },
            text = { Text("Has reordenado, rotado o modificado páginas sin guardar.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardDialog = false
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Descartar") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Seguir editando") }
            }
        )
    }
}

@Composable
private fun OrganizerPageCard(
    item: OrganizerPageItem,
    displayNumber: Int,
    totalCount: Int,
    selected: Boolean,
    openRenderer: () -> RendererHolder?,
    onToggleSelect: () -> Unit,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val thumbState = produceState<Bitmap?>(
        initialValue = null,
        item.sourceFile.absolutePath,
        item.sourcePageIndex
    ) {
        value = withContext(Dispatchers.IO) {
            val holder = openRenderer() ?: return@withContext null
            holder.mutex.withLock {
                runCatching {
                    holder.renderer.openPage(item.sourcePageIndex).use { page ->
                        val w = 300
                        val h = (page.height * (w.toFloat() / page.width.coerceAtLeast(1)))
                            .roundToInt().coerceIn(140, 480)
                        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                            Canvas(this).drawColor(AndroidColor.WHITE)
                            page.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                }.getOrNull()
            }
        }
    }

    DisposableEffect(thumbState.value) {
        val bmp = thumbState.value
        onDispose {
            if (bmp != null && !bmp.isRecycled) bmp.recycle()
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) PdfRed else MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (selected) 4.dp else 1.dp
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.75f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFF3F4F6))
                    .clickable(onClick = onToggleSelect),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumbState.value
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Página $displayNumber",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                            .graphicsLayer { rotationZ = item.extraRotationDegrees.toFloat() }
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = PdfRed)
                }

                Icon(
                    imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = "Seleccionar página $displayNumber",
                    tint = if (selected) PdfRed else Color(0xFF64748B),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(22.dp)
                        .background(Color.White.copy(alpha = 0.85f), CircleShape)
                )

                Surface(
                    color = if (item.isInsertedFromOtherPdf) Color(0xFF0369A1) else Color(0xCC0F172A),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    val rotTag = if (item.extraRotationDegrees != 0) " • ${item.extraRotationDegrees}°" else ""
                    Text(
                        text = "$displayNumber$rotTag",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onMoveLeft, enabled = displayNumber > 1, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mover antes", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRotateLeft, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.AutoMirrored.Filled.RotateLeft, "Rotar -90°", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onRotateRight, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.AutoMirrored.Filled.RotateRight, "Rotar +90°", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onDuplicate, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.ContentCopy, "Duplicar página", modifier = Modifier.size(15.dp))
                }
                IconButton(onClick = onDelete, enabled = totalCount > 1, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        "Eliminar página",
                        tint = if (totalCount > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onMoveRight, enabled = displayNumber < totalCount, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mover después", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun OrganizerBottomAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) PdfRed else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        )
    }
}
