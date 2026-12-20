package com.example.ui.pdf

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.TextSnippet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.DynamicForm
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DocumentEntity
import com.example.engine.OcrTextHelper
import com.example.engine.PdfComparisonReport
import com.example.engine.PdfCompressionLevel
import com.example.engine.PdfImageExportFormat
import com.example.engine.PdfSplitMode
import com.example.engine.PdfToDocxConverter
import com.example.engine.PdfWatermarkOptions
import com.example.ui.components.TextAiAssistantDialog
import com.example.ui.components.formatFileSizeSpanish
import com.example.ui.theme.PdfRed
import com.example.ui.theme.ScannerTeal
import com.example.ui.theme.WriterBlue
import kotlinx.coroutines.launch
import java.io.File

private enum class PendingPdfTool {
    SPLIT,
    ORGANIZE,
    ANNOTATE,
    EDIT_PDF,
    ACRO_FORM,
    PDF_TO_DOCX,
    PDF_TO_IMAGES,
    SEARCHABLE_OCR,
    COPY_OCR_TEXT,
    COMPARE,
    AI_ASSIST,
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
    onOpenPdfEdit: (DocumentEntity) -> Unit = { onOpenPdfViewer(it, true) },
    onOpenPdfOrganizer: (DocumentEntity) -> Unit,
    onOpenScanner: () -> Unit,
    onMergePdfs: (sources: List<DocumentEntity>, outputTitle: String) -> Unit,
    onSplitPdf: (source: DocumentEntity, mode: PdfSplitMode, outputBaseTitle: String) -> Unit,
    onCreatePdfFromImages: (uris: List<Uri>, title: String, makeSearchable: Boolean) -> Unit,
    onExportPdfToImages: (source: DocumentEntity, pageIndices: List<Int>?, format: PdfImageExportFormat) -> Unit,
    onMakePdfSearchableOcr: (source: DocumentEntity, overwrite: Boolean, newTitle: String?) -> Unit,
    onFillAcroForm: (source: DocumentEntity, textValues: Map<String, String>, checkValues: Map<String, Boolean>, flatten: Boolean, overwrite: Boolean, newTitle: String?) -> Unit,
    onComparePdfs: (docA: DocumentEntity, docB: DocumentEntity, onResult: (PdfComparisonReport) -> Unit) -> Unit,
    onSaveAiTextAsDocument: (title: String, bodyText: String) -> Unit,
    onShowMessage: (String) -> Unit,
    onConvertPdfToDocx: (DocumentEntity) -> Unit,
    onConvertOfficeToPdf: (DocumentEntity) -> Unit,
    onApplyWatermark: (DocumentEntity, PdfWatermarkOptions, Boolean, String) -> Unit,
    onCompressPdf: (DocumentEntity, PdfCompressionLevel, String) -> Unit,
    onProtectPdf: (DocumentEntity, String, Boolean, Boolean, String) -> Unit,
    onUnlockPdf: (DocumentEntity, String, String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activePdf by remember(initialPdf?.id) {
        mutableStateOf(initialPdf ?: availablePdfs.firstOrNull())
    }
    var showMergeDialog by remember { mutableStateOf(false) }
    var splitTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var compressTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var watermarkTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var protectTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var unlockTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var exportImagesTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var searchableOcrTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var acroFormTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var compareTargetA by remember { mutableStateOf<DocumentEntity?>(null) }
    var compareTargetBTitle by remember { mutableStateOf("") }
    var comparisonReport by remember { mutableStateOf<PdfComparisonReport?>(null) }
    var ocrTextResult by remember { mutableStateOf<Pair<String, String>?>(null) }
    var aiTargetAndText by remember { mutableStateOf<Pair<DocumentEntity, String>?>(null) }
    var pendingImageUris by remember { mutableStateOf<List<Uri>?>(null) }
    var showOfficePicker by remember { mutableStateOf(false) }
    var pickForTool by remember { mutableStateOf<PendingPdfTool?>(null) }
    var pickSourceOnly by remember { mutableStateOf(false) }

    val pickImagesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            pendingImageUris = uris
        }
    }

    fun launchToolForPdf(tool: PendingPdfTool, target: DocumentEntity? = activePdf) {
        if (target == null) {
            pickForTool = tool
            return
        }
        when (tool) {
            PendingPdfTool.SPLIT -> splitTarget = target
            PendingPdfTool.ORGANIZE -> onOpenPdfOrganizer(target)
            PendingPdfTool.ANNOTATE -> onOpenPdfViewer(target, true)
            PendingPdfTool.EDIT_PDF -> onOpenPdfEdit(target)
            PendingPdfTool.ACRO_FORM -> acroFormTarget = target
            PendingPdfTool.PDF_TO_DOCX -> onConvertPdfToDocx(target)
            PendingPdfTool.PDF_TO_IMAGES -> exportImagesTarget = target
            PendingPdfTool.SEARCHABLE_OCR -> searchableOcrTarget = target
            PendingPdfTool.COPY_OCR_TEXT -> {
                onShowMessage("Extrayendo texto OCR de «${target.title}»…")
                scope.launch {
                    OcrTextHelper.extractOcrTextFromPdf(context, File(target.filePath))
                        .onSuccess { text -> ocrTextResult = "Texto OCR: ${target.title}" to text }
                        .onFailure { err -> onShowMessage(err.localizedMessage ?: "No se pudo extraer OCR.") }
                }
            }
            PendingPdfTool.COMPARE -> compareTargetA = target
            PendingPdfTool.AI_ASSIST -> {
                onShowMessage("Leyendo contenido del PDF para la IA…")
                scope.launch {
                    val directText = PdfToDocxConverter.extractPageTexts(context, File(target.filePath))
                        .getOrNull()
                        ?.joinToString("\n\n")
                        .orEmpty()
                        .trim()
                    val finalText = if (directText.length >= 20) {
                        directText
                    } else {
                        OcrTextHelper.extractOcrTextFromPdf(context, File(target.filePath)).getOrDefault("")
                    }
                    aiTargetAndText = target to finalText
                }
            }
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
                    subtitle = "Firma guardada en 1 toque, trazo libre, resaltador, textos y sellos.",
                    icon = Icons.Filled.Draw,
                    accent = PdfRed,
                    testTag = "tool_annotate_pdf",
                    onClick = { launchToolForPdf(PendingPdfTool.ANNOTATE) }
                )
            }
            item {
                PdfToolActionCard(
                    title = "Editar PDF (texto e información)",
                    subtitle = "Añade o modifica texto Unicode, inserta imágenes y edita propiedades del PDF.",
                    icon = Icons.Filled.EditNote,
                    accent = PdfRed,
                    testTag = "tool_edit_pdf",
                    onClick = { launchToolForPdf(PendingPdfTool.EDIT_PDF) }
                )
            }
            item {
                PdfToolActionCard(
                    title = "Rellenar formulario PDF",
                    subtitle = "Detecta y rellena campos de texto, casillas y opciones interactivas (AcroForm).",
                    icon = Icons.Filled.DynamicForm,
                    accent = PdfRed,
                    testTag = "tool_acroform_pdf",
                    onClick = { launchToolForPdf(PendingPdfTool.ACRO_FORM) }
                )
            }
            item {
                PdfToolActionCard(
                    title = "Asistente IA para PDF",
                    subtitle = "Resume documentos largos, extrae puntos clave o traduce el contenido con Gemini.",
                    icon = Icons.Filled.AutoAwesome,
                    accent = WriterBlue,
                    testTag = "tool_ai_pdf",
                    onClick = { launchToolForPdf(PendingPdfTool.AI_ASSIST) }
                )
            }
            item {
                PdfToolActionCard(
                    title = "Comparar dos PDFs",
                    subtitle = "Compara texto página por página entre dos versiones para detectar cambios.",
                    icon = Icons.AutoMirrored.Filled.CompareArrows,
                    accent = PdfRed,
                    testTag = "tool_compare_pdf",
                    onClick = { launchToolForPdf(PendingPdfTool.COMPARE) }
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
                    title = "Imágenes a PDF",
                    subtitle = "Convierte varias fotos de la galería directamente en un PDF (con opción de OCR buscable).",
                    icon = Icons.Filled.Image,
                    accent = PdfRed,
                    testTag = "tool_images_to_pdf",
                    onClick = { pickImagesLauncher.launch(arrayOf("image/*")) }
                )
            }
            item {
                PdfToolActionCard(
                    title = "PDF a Imágenes (JPG / PNG)",
                    subtitle = "Exporta todas las páginas o un rango del PDF como imágenes a tu galería.",
                    icon = Icons.Filled.Image,
                    accent = PdfRed,
                    testTag = "tool_pdf_to_images",
                    onClick = { launchToolForPdf(PendingPdfTool.PDF_TO_IMAGES) }
                )
            }
            item {
                PdfToolActionCard(
                    title = "Hacer PDF buscable (OCR)",
                    subtitle = "Añade una capa invisible de texto OCR para poder buscar en documentos escaneados.",
                    icon = Icons.Filled.DocumentScanner,
                    accent = ScannerTeal,
                    testTag = "tool_searchable_ocr_pdf",
                    onClick = { launchToolForPdf(PendingPdfTool.SEARCHABLE_OCR) }
                )
            }
            item {
                PdfToolActionCard(
                    title = "Copiar texto OCR de PDF",
                    subtitle = "Extrae rápidamente el texto de páginas escaneadas para copiarlo o enviarlo a Word.",
                    icon = Icons.AutoMirrored.Filled.TextSnippet,
                    accent = ScannerTeal,
                    testTag = "tool_copy_ocr_pdf",
                    onClick = { launchToolForPdf(PendingPdfTool.COPY_OCR_TEXT) }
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

    pendingImageUris?.let { uris ->
        ImagesToPdfOptionsDialog(
            imageCount = uris.size,
            onDismiss = { pendingImageUris = null },
            onConfirm = { title, withOcr ->
                pendingImageUris = null
                onCreatePdfFromImages(uris, title, withOcr)
            }
        )
    }

    exportImagesTarget?.let { target ->
        ExportPdfImagesDialog(
            sourcePdf = target,
            onDismiss = { exportImagesTarget = null },
            onConfirm = { indices, fmt ->
                exportImagesTarget = null
                onExportPdfToImages(target, indices, fmt)
            }
        )
    }

    searchableOcrTarget?.let { target ->
        MakePdfSearchableOcrDialog(
            sourcePdf = target,
            onDismiss = { searchableOcrTarget = null },
            onConfirm = { overwrite, outTitle ->
                searchableOcrTarget = null
                onMakePdfSearchableOcr(target, overwrite, if (overwrite) null else outTitle)
            }
        )
    }

    acroFormTarget?.let { target ->
        AcroFormFillDialog(
            sourcePdf = target,
            onDismiss = { acroFormTarget = null },
            onConfirm = { textMap, checkMap, flatten, overwrite, outTitle ->
                acroFormTarget = null
                onFillAcroForm(target, textMap, checkMap, flatten, overwrite, if (overwrite) null else outTitle)
            }
        )
    }

    compareTargetA?.let { docA ->
        PickPdfDocumentDialog(
            title = "Comparar «${docA.title}» con…",
            pdfs = availablePdfs,
            onImportFromDevice = onImportPdfFromDevice,
            onDismiss = { compareTargetA = null },
            onSelect = { docB ->
                compareTargetA = null
                compareTargetBTitle = docB.title
                onComparePdfs(docA, docB) { report ->
                    comparisonReport = report
                }
            }
        )
    }

    comparisonReport?.let { rep ->
        ComparisonReportDialog(
            titleA = activePdf?.title ?: "PDF A",
            titleB = compareTargetBTitle,
            report = rep,
            onDismiss = { comparisonReport = null }
        )
    }

    ocrTextResult?.let { (dlgTitle, text) ->
        OcrExtractedTextDialog(
            title = dlgTitle,
            extractedText = text,
            onSaveAsDocument = { body -> onSaveAiTextAsDocument(dlgTitle, body) },
            onCopiedMessage = onShowMessage,
            onDismiss = { ocrTextResult = null }
        )
    }

    aiTargetAndText?.let { (doc, text) ->
        TextAiAssistantDialog(
            title = "Asistente IA • ${doc.title}",
            sourceText = text,
            accentColor = PdfRed,
            canModifyDocument = false,
            onDismiss = { aiTargetAndText = null },
            onSaveAsDocument = { body -> onSaveAiTextAsDocument("${doc.title} (IA)", body) },
            onCopiedMessage = onShowMessage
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
