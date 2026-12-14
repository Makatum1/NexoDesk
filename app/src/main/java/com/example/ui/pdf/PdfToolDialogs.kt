package com.example.ui.pdf

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DocumentEntity
import com.example.engine.PdfCompressionLevel
import com.example.engine.PdfFileSummary
import com.example.engine.PdfSplitMode
import com.example.engine.PdfToolboxEngine
import com.example.engine.PdfWatermarkOptions
import com.example.ui.components.formatFileSizeSpanish
import com.example.ui.components.moduleIcon
import com.example.ui.components.modulePrimaryColor
import com.example.ui.theme.PdfRed
import java.io.File

@Composable
fun MergePdfsDialog(
    availablePdfs: List<DocumentEntity>,
    initialSelected: List<DocumentEntity> = emptyList(),
    onImportPdfFromDevice: (onImported: (DocumentEntity) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (orderedSources: List<DocumentEntity>, outputTitle: String) -> Unit
) {
    val selectedOrder = remember {
        mutableStateListOf<DocumentEntity>().apply {
            addAll(initialSelected.distinctBy { it.id })
        }
    }
    var outputTitle by remember {
        val base = initialSelected.firstOrNull()?.title?.let { "${it}_unido" } ?: "PDF_Unido"
        mutableStateOf(base)
    }

    val selectedIds = selectedOrder.map { it.id }.toSet()

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.AutoMirrored.Filled.CallMerge, null, tint = PdfRed) },
        title = { Text("Unir archivos PDF") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = outputTitle,
                    onValueChange = { outputTitle = it },
                    label = { Text("Nombre del PDF unido") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("merge_pdf_title_input")
                )

                OutlinedButton(
                    onClick = {
                        onImportPdfFromDevice { imported ->
                            if (selectedOrder.none { it.id == imported.id }) {
                                selectedOrder.add(imported)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.FolderOpen, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Añadir PDF del dispositivo")
                }

                if (selectedOrder.isNotEmpty()) {
                    Text(
                        text = "Orden de unión (${selectedOrder.size} seleccionados):",
                        style = MaterialTheme.typography.labelLarge,
                        color = PdfRed,
                        fontWeight = FontWeight.SemiBold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        selectedOrder.forEachIndexed { idx, doc ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PdfRed.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, PdfRed.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${idx + 1}.",
                                        fontWeight = FontWeight.Bold,
                                        color = PdfRed,
                                        modifier = Modifier.width(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = doc.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatFileSizeSpanish(doc.sizeBytes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (idx > 0) {
                                                val item = selectedOrder.removeAt(idx)
                                                selectedOrder.add(idx - 1, item)
                                            }
                                        },
                                        enabled = idx > 0,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Filled.ArrowUpward, "Subir", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            if (idx < selectedOrder.lastIndex) {
                                                val item = selectedOrder.removeAt(idx)
                                                selectedOrder.add(idx + 1, item)
                                            }
                                        },
                                        enabled = idx < selectedOrder.lastIndex,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Filled.ArrowDownward, "Bajar", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { selectedOrder.removeAt(idx) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Filled.Close, "Quitar", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()
                Text(
                    text = "PDFs disponibles en NexoDesk",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (availablePdfs.isEmpty()) {
                    Text(
                        text = "No hay PDFs en tu biblioteca todavía. Usa «Añadir PDF del dispositivo».",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        availablePdfs.forEach { pdf ->
                            val isSelected = pdf.id in selectedIds
                            Surface(
                                onClick = {
                                    if (isSelected) {
                                        selectedOrder.removeAll { it.id == pdf.id }
                                    } else {
                                        selectedOrder.add(pdf)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) PdfRed else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (isSelected) PdfRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pdf.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = pdf.previewSnippet.ifBlank { formatFileSizeSpanish(pdf.sizeBytes) },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedOrder.toList(), outputTitle) },
                enabled = selectedOrder.size >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = PdfRed),
                modifier = Modifier.testTag("confirm_merge_pdf_button")
            ) {
                Text("Unir (${selectedOrder.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

private enum class SplitDialogTab(val label: String) {
    EXTRACT_SINGLE("Extraer en 1 PDF"),
    EVERY_N_PAGES("Cada N páginas"),
    SEPARATE_RANGES("Rangos separados")
}

@Composable
fun SplitPdfDialog(
    sourcePdf: DocumentEntity,
    onDismiss: () -> Unit,
    onConfirm: (mode: PdfSplitMode, outputBaseTitle: String) -> Unit
) {
    val context = LocalContext.current
    var summary by remember(sourcePdf.id) { mutableStateOf<PdfFileSummary?>(null) }
    var probeError by remember(sourcePdf.id) { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableStateOf(SplitDialogTab.EXTRACT_SINGLE) }
    var rangeText by remember { mutableStateOf("1") }
    var pagesPerFileText by remember { mutableStateOf("1") }
    var outputBaseTitle by remember(sourcePdf.id) { mutableStateOf(sourcePdf.title) }

    LaunchedEffect(sourcePdf.id, sourcePdf.filePath) {
        PdfToolboxEngine.probePdfSummary(context, File(sourcePdf.filePath))
            .onSuccess { info ->
                summary = info
                if (info.isEncrypted) {
                    probeError = "Este PDF está protegido con contraseña. Desbloquéalo antes de dividirlo."
                } else if (info.pageCount > 1) {
                    rangeText = "1-${(info.pageCount / 2).coerceAtLeast(1)}"
                } else {
                    rangeText = "1"
                }
            }
            .onFailure { err ->
                probeError = err.localizedMessage ?: "No se pudo leer el PDF."
            }
    }

    val totalPages = summary?.pageCount ?: 0
    val previewValidation = remember(selectedTab, rangeText, pagesPerFileText, totalPages) {
        if (totalPages <= 0) null
        else {
            val mode = when (selectedTab) {
                SplitDialogTab.EXTRACT_SINGLE -> PdfSplitMode.ExtractRangesSingle(rangeText)
                SplitDialogTab.SEPARATE_RANGES -> PdfSplitMode.ExtractRangesSeparate(rangeText)
                SplitDialogTab.EVERY_N_PAGES -> PdfSplitMode.EveryNPages(pagesPerFileText.toIntOrNull() ?: 0)
            }
            PdfToolboxEngine.buildSplitChunks(mode, totalPages)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.ContentCut, null, tint = PdfRed) },
        title = { Text("Dividir / Extraer PDF") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, null, tint = PdfRed)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sourcePdf.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = when {
                                    probeError != null -> probeError!!
                                    summary == null -> "Analizando páginas…"
                                    else -> "$totalPages páginas • ${formatFileSizeSpanish(sourcePdf.sizeBytes)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (probeError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (summary == null && probeError == null) {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PdfRed, modifier = Modifier.size(28.dp))
                    }
                } else if (probeError == null && totalPages > 0) {
                    OutlinedTextField(
                        value = outputBaseTitle,
                        onValueChange = { outputBaseTitle = it },
                        label = { Text("Nombre base de salida") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SplitDialogTab.entries.forEach { tab ->
                            FilterChip(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                label = { Text(tab.label) }
                            )
                        }
                    }

                    when (selectedTab) {
                        SplitDialogTab.EXTRACT_SINGLE, SplitDialogTab.SEPARATE_RANGES -> {
                            OutlinedTextField(
                                value = rangeText,
                                onValueChange = { rangeText = it },
                                label = {
                                    Text(
                                        if (selectedTab == SplitDialogTab.EXTRACT_SINGLE) {
                                            "Páginas o rangos (ej. 1-3, 5)"
                                        } else {
                                            "Grupos separados por coma (ej. 1-2, 3-4)"
                                        }
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("split_pdf_range_input")
                            )
                            if (totalPages > 1) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val half = (totalPages / 2).coerceAtLeast(1)
                                    AssistPresetChip("1ª mitad (1-$half)") { rangeText = "1-$half" }
                                    AssistPresetChip("2ª mitad (${half + 1}-$totalPages)") {
                                        rangeText = "${(half + 1).coerceAtMost(totalPages)}-$totalPages"
                                    }
                                    AssistPresetChip("Solo pares") {
                                        rangeText = (2..totalPages step 2).joinToString(", ")
                                    }
                                    AssistPresetChip("Solo impares") {
                                        rangeText = (1..totalPages step 2).joinToString(", ")
                                    }
                                }
                            }
                        }

                        SplitDialogTab.EVERY_N_PAGES -> {
                            OutlinedTextField(
                                value = pagesPerFileText,
                                onValueChange = { txt -> pagesPerFileText = txt.filter { it.isDigit() } },
                                label = { Text("Páginas por cada PDF resultante") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("split_every_n_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AssistPresetChip("1 pág./archivo (separar todo)") { pagesPerFileText = "1" }
                                if (totalPages >= 4) {
                                    AssistPresetChip("Cada 2 págs.") { pagesPerFileText = "2" }
                                    AssistPresetChip("Cada 5 págs.") { pagesPerFileText = "5" }
                                }
                            }
                        }
                    }

                    previewValidation?.fold(
                        onSuccess = { chunks ->
                            val count = chunks.size
                            val totalExtracted = chunks.sumOf { it.pageIndices0Based.size }
                            val text = if (count == 1) {
                                "Se creará 1 archivo PDF con $totalExtracted página(s)."
                            } else {
                                "Se crearán $count archivos PDF ($totalExtracted páginas en total)."
                            }
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodySmall,
                                color = PdfRed,
                                fontWeight = FontWeight.Medium
                            )
                        },
                        onFailure = { err ->
                            Text(
                                text = err.localizedMessage ?: "Rango no válido",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    )
                }
            }
        },
        confirmButton = {
            val isReady = probeError == null && previewValidation?.isSuccess == true
            Button(
                onClick = {
                    val mode = when (selectedTab) {
                        SplitDialogTab.EXTRACT_SINGLE -> PdfSplitMode.ExtractRangesSingle(rangeText)
                        SplitDialogTab.SEPARATE_RANGES -> PdfSplitMode.ExtractRangesSeparate(rangeText)
                        SplitDialogTab.EVERY_N_PAGES -> PdfSplitMode.EveryNPages(pagesPerFileText.toIntOrNull() ?: 1)
                    }
                    onConfirm(mode, outputBaseTitle)
                },
                enabled = isReady,
                colors = ButtonDefaults.buttonColors(containerColor = PdfRed),
                modifier = Modifier.testTag("confirm_split_pdf_button")
            ) {
                val nOut = previewValidation?.getOrNull()?.size ?: 1
                Text(if (nOut > 1) "Dividir ($nOut PDFs)" else "Extraer PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun AssistPresetChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun WatermarkPdfDialog(
    sourcePdf: DocumentEntity,
    onDismiss: () -> Unit,
    onConfirm: (options: PdfWatermarkOptions, overwriteExisting: Boolean, outputTitle: String) -> Unit
) {
    var text by remember { mutableStateOf("CONFIDENCIAL") }
    var opacity by remember { mutableFloatStateOf(0.22f) }
    var diagonal by remember { mutableStateOf(true) }
    var addPageNumbers by remember { mutableStateOf(true) }
    var overwrite by remember { mutableStateOf(false) }
    var outputTitle by remember(sourcePdf.id) { mutableStateOf("${sourcePdf.title}_marcado") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.WaterDrop, null, tint = PdfRed) },
        title = { Text("Marca de agua y numeración") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Texto de marca de agua (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("CONFIDENCIAL", "BORRADOR", "APROBADO", "COPIA", "").forEach { preset ->
                        AssistPresetChip(if (preset.isEmpty()) "Sin texto" else preset) { text = preset }
                    }
                }
                if (text.isNotBlank()) {
                    Text(
                        text = "Opacidad: ${(opacity * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = opacity,
                        onValueChange = { opacity = it },
                        valueRange = 0.1f..0.6f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Orientación diagonal")
                        Switch(checked = diagonal, onCheckedChange = { diagonal = it })
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Numerar páginas (Página X de Y)")
                    Switch(checked = addPageNumbers, onCheckedChange = { addPageNumbers = it })
                }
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
                        value = outputTitle,
                        onValueChange = { outputTitle = it },
                        label = { Text("Nombre del nuevo PDF") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        PdfWatermarkOptions(
                            text = text.trim(),
                            opacity = opacity,
                            diagonal = diagonal,
                            addPageNumbers = addPageNumbers
                        ),
                        overwrite,
                        outputTitle
                    )
                },
                enabled = text.isNotBlank() || addPageNumbers,
                colors = ButtonDefaults.buttonColors(containerColor = PdfRed)
            ) {
                Text("Aplicar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun CompressPdfDialog(
    sourcePdf: DocumentEntity,
    onDismiss: () -> Unit,
    onConfirm: (level: PdfCompressionLevel, outputTitle: String) -> Unit
) {
    var selectedLevel by remember { mutableStateOf(PdfCompressionLevel.BALANCED) }
    var outputTitle by remember(sourcePdf.id) { mutableStateOf("${sourcePdf.title}_comprimido") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Compress, null, tint = PdfRed) },
        title = { Text("Comprimir PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Tamaño actual de «${sourcePdf.title}»: ${formatFileSizeSpanish(sourcePdf.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = outputTitle,
                    onValueChange = { outputTitle = it },
                    label = { Text("Nombre del archivo comprimido") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                PdfCompressionLevel.entries.forEach { level ->
                    Surface(
                        onClick = { selectedLevel = level },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedLevel == level) PdfRed.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (selectedLevel == level) PdfRed else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedLevel == level, onClick = { selectedLevel = level })
                            Column {
                                Text(level.spanishLabel, fontWeight = FontWeight.SemiBold)
                                Text(
                                    level.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedLevel, outputTitle) },
                colors = ButtonDefaults.buttonColors(containerColor = PdfRed)
            ) { Text("Comprimir") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun ProtectPdfDialog(
    sourcePdf: DocumentEntity,
    onDismiss: () -> Unit,
    onConfirm: (password: String, allowPrinting: Boolean, allowCopying: Boolean, outputTitle: String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var allowPrinting by remember { mutableStateOf(true) }
    var allowCopying by remember { mutableStateOf(false) }
    var outputTitle by remember(sourcePdf.id) { mutableStateOf("${sourcePdf.title}_protegido") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Lock, null, tint = PdfRed) },
        title = { Text("Proteger PDF con contraseña") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = outputTitle,
                    onValueChange = { outputTitle = it },
                    label = { Text("Nombre del PDF protegido") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Contraseña (mín. 3 caracteres)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allowPrinting, onCheckedChange = { allowPrinting = it })
                    Text("Permitir imprimir el PDF")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allowCopying, onCheckedChange = { allowCopying = it })
                    Text("Permitir copiar texto e imágenes")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(password, allowPrinting, allowCopying, outputTitle) },
                enabled = password.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = PdfRed)
            ) { Text("Cifrar PDF") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun UnlockPdfDialog(
    sourcePdf: DocumentEntity,
    onDismiss: () -> Unit,
    onConfirm: (password: String, outputTitle: String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var outputTitle by remember(sourcePdf.id) { mutableStateOf("${sourcePdf.title}_desbloqueado") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.LockOpen, null, tint = PdfRed) },
        title = { Text("Desbloquear PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Introduce la contraseña actual de «${sourcePdf.title}» para guardar una copia sin cifrado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = outputTitle,
                    onValueChange = { outputTitle = it },
                    label = { Text("Nombre del archivo desbloqueado") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Contraseña actual del PDF") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(password, outputTitle) },
                enabled = password.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = PdfRed)
            ) { Text("Desbloquear") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun PickPdfDocumentDialog(
    title: String,
    pdfs: List<DocumentEntity>,
    onImportFromDevice: (onImported: (DocumentEntity) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSelect: (DocumentEntity) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.PictureAsPdf, null, tint = PdfRed) },
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onImportFromDevice { imported ->
                            onSelect(imported)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.FolderOpen, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Abrir PDF del dispositivo")
                }

                if (pdfs.isEmpty()) {
                    Text(
                        text = "No hay archivos PDF en NexoDesk todavía.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(pdfs, key = { it.id }) { doc ->
                            Surface(
                                onClick = { onSelect(doc) },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Filled.PictureAsPdf, null, tint = PdfRed)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(doc.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            doc.previewSnippet.ifBlank { formatFileSizeSpanish(doc.sizeBytes) },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun PickOfficeToPdfDialog(
    officeDocs: List<DocumentEntity>,
    onDismiss: () -> Unit,
    onSelect: (DocumentEntity) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Description, null, tint = PdfRed) },
        title = { Text("Convertir documento a PDF") },
        text = {
            if (officeDocs.isEmpty()) {
                Text("No hay documentos de texto, hojas o presentaciones para convertir.")
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(officeDocs, key = { it.id }) { doc ->
                        val color = modulePrimaryColor(doc.module)
                        Surface(
                            onClick = { onSelect(doc) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(moduleIcon(doc.module), null, tint = color)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(doc.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        ".${doc.formatExtension.uppercase()} • ${formatFileSizeSpanish(doc.sizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun AddPdfTextOrStampDialog(
    onDismiss: () -> Unit,
    onConfirm: (text: String, isBoxedStamp: Boolean, colorArgb: Int) -> Unit
) {
    var text by remember { mutableStateOf("APROBADO") }
    var isStamp by remember { mutableStateOf(true) }
    val colorOptions = listOf(
        "Rojo" to android.graphics.Color.rgb(211, 47, 47),
        "Azul" to android.graphics.Color.rgb(26, 86, 219),
        "Verde" to android.graphics.Color.rgb(22, 163, 74),
        "Negro" to android.graphics.Color.rgb(15, 23, 42)
    )
    var selectedColor by remember { mutableIntStateOf(colorOptions.first().second) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insertar texto o sello en PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Texto o sello") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("APROBADO", "REVISADO", "CONFIDENCIAL", "BORRADOR", "Firmado").forEach { preset ->
                        AssistPresetChip(preset) {
                            text = preset
                            isStamp = preset != "Firmado"
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Estilo sello con recuadro")
                    Switch(checked = isStamp, onCheckedChange = { isStamp = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    colorOptions.forEach { (label, argb) ->
                        FilterChip(
                            selected = selectedColor == argb,
                            onClick = { selectedColor = argb },
                            label = { Text(label) }
                        )
                    }
                }
                Text(
                    text = "Después pulsa el lugar exacto de la página donde quieres colocarlo.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text.trim(), isStamp, selectedColor) },
                enabled = text.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = PdfRed)
            ) {
                Text("Colocar en página")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
