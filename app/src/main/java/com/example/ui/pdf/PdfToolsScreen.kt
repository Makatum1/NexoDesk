package com.example.ui.pdf

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DocumentEntity
import com.example.engine.PdfCompressionLevel
import com.example.engine.PdfSplitMode
import com.example.engine.PdfWatermarkOptions
import com.example.ui.components.formatFileSizeSpanish
import com.example.ui.theme.PdfRed
import com.example.ui.theme.ScannerTeal
import com.example.ui.theme.WriterBlue

private enum class PendingPdfTool {
    SPLIT,
    ORGANIZE,
    ANNOTATE,
    PDF_TO_DOCX,
    COMPRESS,
    WATERMARK,
    PROTECT,
    UNLOCK
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfToolsScreen(
    initialPdf: DocumentEntity?,
    availablePdfs: List<DocumentEntity>,
    availableOfficeDocs: List<DocumentEntity>,
    onBack: () -> Unit,
    onImportPdfFromDevice: (onImported: (DocumentEntity) -> Unit) -> Unit,
    onOpenPdfViewer: (DocumentEntity, Boolean) -> Unit,
    onOpenPdfOrganizer: (DocumentEntity) -> Unit,
    onOpenScanner: () -> Unit,
    onMergePdfs: (sources: List<DocumentEntity>, outputTitle: String) -> Unit,
    onSplitPdf: (source: DocumentEntity, mode: PdfSplitMode, outputBaseTitle: String) -> Unit,
    onConvertPdfToDocx: (DocumentEntity) -> Unit,
    onConvertOfficeToPdf: (DocumentEntity) -> Unit,
    onApplyWatermark: (DocumentEntity, PdfWatermarkOptions, Boolean, String) -> Unit,
    onCompressPdf: (DocumentEntity, PdfCompressionLevel, String) -> Unit,
    onProtectPdf: (DocumentEntity, String, Boolean, Boolean, String) -> Unit,
    onUnlockPdf: (DocumentEntity, String, String) -> Unit
) {
    BackHandler(onBack = onBack)

    var activePdf by remember(initialPdf?.id) {
        mutableStateOf(initialPdf ?: availablePdfs.firstOrNull())
    }
    var showMergeDialog by remember { mutableStateOf(false) }
    var splitTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var compressTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var watermarkTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var protectTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var unlockTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var showOfficePicker by remember { mutableStateOf(false) }
    var pickForTool by remember { mutableStateOf<PendingPdfTool?>(null) }
    var pickSourceOnly by remember { mutableStateOf(false) }

    fun launchToolForPdf(tool: PendingPdfTool, target: DocumentEntity? = activePdf) {
        if (target == null) {
            pickForTool = tool
            return
        }
        when (tool) {
            PendingPdfTool.SPLIT -> splitTarget = target
            PendingPdfTool.ORGANIZE -> onOpenPdfOrganizer(target)
            PendingPdfTool.ANNOTATE -> onOpenPdfViewer(target, true)
            PendingPdfTool.PDF_TO_DOCX -> onConvertPdfToDocx(target)
            PendingPdfTool.COMPRESS -> compressTarget = target
            PendingPdfTool.WATERMARK -> watermarkTarget = target
            PendingPdfTool.PROTECT -> protectTarget = target
            PendingPdfTool.UNLOCK -> unlockTarget = target
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("pdf_tools_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, null, tint = PdfRed)
                        Column {
                            Text("Centro PDF", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                "Gestión completa estilo Adobe",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    TextButton(onClick = {
                        onImportPdfFromDevice { imported -> activePdf = imported }
                    }) {
                        Icon(Icons.Filled.FolderOpen, null, modifier = Modifier.size(18.dp), tint = PdfRed)
                        Spacer(Modifier.width(4.dp))
                        Text("Importar", color = PdfRed)
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Tarjeta de documento PDF activo
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PdfRed.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, PdfRed.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(PdfRed.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, null, tint = PdfRed)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activePdf?.title ?: "Ningún PDF seleccionado",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activePdf?.let {
                                        it.previewSnippet.ifBlank { formatFileSizeSpanish(it.sizeBytes) }
                                    } ?: "Elige o importa un PDF para trabajar sobre él, o une varios PDFs.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { pickSourceOnly = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (activePdf == null) "Elegir PDF" else "Cambiar PDF")
                            }
                            if (activePdf != null) {
                                OutlinedButton(
                                    onClick = { onOpenPdfViewer(activePdf!!, false) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Abrir visor")
                                }
                            }
                        }
                    }
                }
            }

            item { SectionTitle("Organizar y combinar") }

            item {
                PdfToolActionCard(
                    title = "Unir PDFs",
                    subtitle = "Combina dos o más archivos PDF y reordena su secuencia antes de generar el documento final.",
                    icon = Icons.AutoMirrored.Filled.CallMerge,
                    accent = PdfRed,
                    testTag = "tool_merge_pdf",
                    onClick = { showMergeDialog = true }
                )
            }
            item {
                PdfToolActionCard(
                    title = "Dividir y extraer páginas",
                    subtitle = "Extrae rangos personalizados (ej. 1-3, 5), divide cada N páginas o separa hoja por hoja.",
                    icon = Icons.Filled.ContentCut,
                    accent = PdfRed,
                    testTag = "tool_split_pdf",
                    onClick = { launchToolForPdf(PendingPdfTool.SPLIT) }
                )
            }
            item {
                PdfToolActionCard(
                    title = "Organizar páginas",
                    subtitle = "Vista en cuadrícula estilo Adobe para rotar, mover, duplicar, eliminar o insertar páginas de otro PDF.",
                    icon = Icons.Filled.GridView,
                    accent = PdfRed,
                    testTag = "tool_organize_pdf",
                    onClick = { launchToolForPdf(PendingPdfTool.ORGANIZE) }
                )
            }

            item { SectionTitle("Editar, firmar y convertir") }

            item {
                PdfToolActionCard(
                    title = "Rellenar, firmar y anotar",
                    subtitle = "Firma a mano alzada, resalta párrafos, añade texto libre y estampa sellos (Aprobado, Confidencial).",
                    icon = Icons.Filled.Draw,
                    accent = PdfRed,
                    testTag = "tool_annotate_pdf",
                    onClick = { launchToolForPdf(PendingPdfTool.ANNOTATE) }
                )
            }
            item {
                PdfToolActionCard(
                    title = "PDF a Word (.docx)",
                    subtitle = "Convierte páginas PDF e imágenes escaneadas (OCR) a documento Word editable.",
                    icon = Icons.Filled.SwapHoriz,
                    accent = WriterBlue,
                    testTag = "tool_pdf_to_docx",
                    onClick = { launchToolForPdf(PendingPdfTool.PDF_TO_DOCX) }
                )
            }
            item {
                PdfToolActionCard(
                    title = "Documento Office a PDF",
                    subtitle = "Convierte cualquier .docx, .odt, .xlsx, .ods, .pptx u .odp de NexoDesk a formato PDF.",
                    icon = Icons.Filled.Description,
                    accent = WriterBlue,
                    testTag = "tool_office_to_pdf",
                    onClick = { showOfficePicker = true }
                )
            }
            item {
                PdfToolActionCard(
                    title = "Escáner a PDF",
                    subtitle = "Digitaliza documentos desde cámara o galería con recorte de perspectiva y filtros.",
                    icon = Icons.Filled.DocumentScanner,
                    accent = ScannerTeal,
                    testTag = "tool_scanner_pdf",
                    onClick = onOpenScanner
                )
            }

            item { SectionTitle("Optimizar y seguridad") }

            item {
                PdfToolActionCard(
                    title = "Comprimir PDF",
                    subtitle = "Reduce el tamaño optimizando imágenes pesadas mientras conserva todo el texto vectorial.",
                    icon = Icons.Filled.Compress,
                    accent = PdfRed,
                    testTag = "tool_compress_pdf",
                    onClick = { launchToolForPdf(PendingPdfTool.COMPRESS) }
                )
            }
            item {
                PdfToolActionCard(
                    title = "Marca de agua y numeración",
                    subtitle = "Estampa texto diagonal personalizado (Confidencial, Borrador…) y numera las páginas.",
                    icon = Icons.Filled.WaterDrop,
                    accent = PdfRed,
                    testTag = "tool_watermark_pdf",
                    onClick = { launchToolForPdf(PendingPdfTool.WATERMARK) }
                )
            }
            item {
                PdfToolActionCard(
                    title = "Proteger con contraseña",
                    subtitle = "Cifra el PDF con contraseña AES-128 y controla permisos de impresión y copia.",
                    icon = Icons.Filled.Lock,
                    accent = PdfRed,
                    testTag = "tool_protect_pdf",
                    onClick = { launchToolForPdf(PendingPdfTool.PROTECT) }
                )
            }
            item {
                PdfToolActionCard(
                    title = "Desbloquear PDF",
                    subtitle = "Introduce la contraseña de un PDF protegido para guardar una copia editable sin cifrado.",
                    icon = Icons.Filled.LockOpen,
                    accent = PdfRed,
                    testTag = "tool_unlock_pdf",
                    onClick = { launchToolForPdf(PendingPdfTool.UNLOCK) }
                )
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showMergeDialog) {
        MergePdfsDialog(
            availablePdfs = availablePdfs,
            initialSelected = listOfNotNull(activePdf),
            onImportPdfFromDevice = onImportPdfFromDevice,
            onDismiss = { showMergeDialog = false },
            onConfirm = { ordered, title ->
                showMergeDialog = false
                onMergePdfs(ordered, title)
            }
        )
    }

    splitTarget?.let { target ->
        SplitPdfDialog(
            sourcePdf = target,
            onDismiss = { splitTarget = null },
            onConfirm = { mode, baseTitle ->
                splitTarget = null
                onSplitPdf(target, mode, baseTitle)
            }
        )
    }

    compressTarget?.let { target ->
        CompressPdfDialog(
            sourcePdf = target,
            onDismiss = { compressTarget = null },
            onConfirm = { level, outTitle ->
                compressTarget = null
                onCompressPdf(target, level, outTitle)
            }
        )
    }

    watermarkTarget?.let { target ->
        WatermarkPdfDialog(
            sourcePdf = target,
            onDismiss = { watermarkTarget = null },
            onConfirm = { options, overwrite, outTitle ->
                watermarkTarget = null
                onApplyWatermark(target, options, overwrite, outTitle)
            }
        )
    }

    protectTarget?.let { target ->
        ProtectPdfDialog(
            sourcePdf = target,
            onDismiss = { protectTarget = null },
            onConfirm = { pwd, print, copy, outTitle ->
                protectTarget = null
                onProtectPdf(target, pwd, print, copy, outTitle)
            }
        )
    }

    unlockTarget?.let { target ->
        UnlockPdfDialog(
            sourcePdf = target,
            onDismiss = { unlockTarget = null },
            onConfirm = { pwd, outTitle ->
                unlockTarget = null
                onUnlockPdf(target, pwd, outTitle)
            }
        )
    }

    if (showOfficePicker) {
        PickOfficeToPdfDialog(
            officeDocs = availableOfficeDocs,
            onDismiss = { showOfficePicker = false },
            onSelect = { doc ->
                showOfficePicker = false
                onConvertOfficeToPdf(doc)
            }
        )
    }

    if (pickSourceOnly) {
        PickPdfDocumentDialog(
            title = "Seleccionar documento PDF",
            pdfs = availablePdfs,
            onImportFromDevice = onImportPdfFromDevice,
            onDismiss = { pickSourceOnly = false },
            onSelect = { doc ->
                pickSourceOnly = false
                activePdf = doc
            }
        )
    }

    pickForTool?.let { pending ->
        PickPdfDocumentDialog(
            title = "Elige el PDF a procesar",
            pdfs = availablePdfs,
            onImportFromDevice = onImportPdfFromDevice,
            onDismiss = { pickForTool = null },
            onSelect = { doc ->
                pickForTool = null
                activePdf = doc
                launchToolForPdf(pending, doc)
            }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = PdfRed,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
    )
}

@Composable
private fun PdfToolActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
