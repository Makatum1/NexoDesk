package com.example.ui.editors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DocumentEntity
import com.example.data.SavedSignature
import com.example.engine.PdfComparisonReport
import com.example.engine.PdfCompressionLevel
import com.example.engine.PdfErrorKind
import com.example.engine.PdfImageExportFormat
import com.example.engine.PdfSplitMode
import com.example.engine.PdfWatermarkOptions
import com.example.ui.components.RenameDocumentDialog
import com.example.ui.components.TextAiAssistantDialog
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
import com.example.ui.theme.PdfRed
import com.example.ui.theme.WriterBlue
import com.example.viewmodel.PdfConversionUiState

@Composable
internal fun PdfViewerDialogsHost(
    entity: DocumentEntity,
    availablePdfs: List<DocumentEntity>,
    savedSignatures: List<SavedSignature>,
    conversionState: PdfConversionUiState,
    showRenameDialog: Boolean,
    onDismissRename: () -> Unit,
    onRename: (String) -> Unit,
    onRetryExportToDocx: () -> Unit,
    onDismissConversionError: () -> Unit,
    showMergeDialog: Boolean,
    onDismissMerge: () -> Unit,
    onImportPdfFromDevice: (onImported: (DocumentEntity) -> Unit) -> Unit,
    onMergePdfs: (sources: List<DocumentEntity>, outputTitle: String) -> Unit,
    showSplitDialog: Boolean,
    onDismissSplit: () -> Unit,
    onSplitPdf: (mode: PdfSplitMode, outputBaseTitle: String) -> Unit,
    showWatermarkDialog: Boolean,
    onDismissWatermark: () -> Unit,
    onSaveWatermark: (opts: PdfWatermarkOptions, overwrite: Boolean, copyTitle: String?) -> Unit,
    showCompressDialog: Boolean,
    onDismissCompress: () -> Unit,
    onCompressPdf: (level: PdfCompressionLevel, outputTitle: String) -> Unit,
    showProtectDialog: Boolean,
    onDismissProtect: () -> Unit,
    onProtectPdf: (password: String, allowPrinting: Boolean, allowCopying: Boolean, outputTitle: String) -> Unit,
    showUnlockDialog: Boolean,
    onDismissUnlock: () -> Unit,
    onUnlockPdf: (password: String, outputTitle: String) -> Unit,
    showTextStampDialog: Boolean,
    onDismissTextStamp: () -> Unit,
    onConfirmTextStamp: (text: String, boxed: Boolean, colorArgb: Int) -> Unit,
    showSaveAnnotationsDialog: Boolean,
    onDismissSaveAnnotations: () -> Unit,
    inkStrokesCount: Int,
    textStampsCount: Int,
    signaturePlacementsCount: Int,
    onConfirmSaveAnnotations: (overwrite: Boolean, copyTitle: String?) -> Unit,
    showSignatureDialog: Boolean,
    onDismissSignature: () -> Unit,
    onSaveReusableSignature: (name: String, strokes: List<List<Pair<Float, Float>>>, colorArgb: Int) -> Unit,
    onDeleteReusableSignature: (String) -> Unit,
    onConfirmNewSignature: (name: String, strokes: List<List<Pair<Float, Float>>>, colorArgb: Int) -> Unit,
    onSelectSavedSignature: (SavedSignature) -> Unit,
    showExportImagesDialog: Boolean,
    onDismissExportImages: () -> Unit,
    onExportPdfToImages: (pageIndices: List<Int>?, format: PdfImageExportFormat) -> Unit,
    showSearchableOcrDialog: Boolean,
    onDismissSearchableOcr: () -> Unit,
    onMakePdfSearchableOcr: (overwrite: Boolean, newTitle: String?) -> Unit,
    showAcroFormDialog: Boolean,
    onDismissAcroForm: () -> Unit,
    onFillAcroForm: (
        textValues: Map<String, String>,
        checkValues: Map<String, Boolean>,
        flatten: Boolean,
        overwrite: Boolean,
        newTitle: String?
    ) -> Unit,
    showComparePickerDialog: Boolean,
    onDismissComparePicker: () -> Unit,
    onCompareWithPdf: (otherPdf: DocumentEntity, onResult: (PdfComparisonReport) -> Unit) -> Unit,
    comparisonResult: Pair<String, PdfComparisonReport>?,
    onComparisonResultReady: (otherTitle: String, report: PdfComparisonReport) -> Unit,
    onDismissComparisonResult: () -> Unit,
    ocrExtractedText: String?,
    onDismissOcrText: () -> Unit,
    showAiAssistantDialog: Boolean,
    aiSourceText: String,
    onDismissAiAssistant: () -> Unit,
    onSaveAiTextAsDocument: (title: String, bodyText: String) -> Unit,
    onShowMessage: (String) -> Unit,
    isExtractingTextTool: Boolean
) {
    if (showRenameDialog) {
        RenameDocumentDialog(
            entity = entity,
            onDismiss = onDismissRename,
            onConfirm = { newName ->
                onDismissRename()
                onRename(newName)
            }
        )
    }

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
            onDismiss = onDismissMerge,
            onConfirm = { sources, title ->
                onDismissMerge()
                onMergePdfs(sources, title)
            }
        )
    }

    if (showSplitDialog) {
        SplitPdfDialog(
            sourcePdf = entity,
            onDismiss = onDismissSplit,
            onConfirm = { mode, baseTitle ->
                onDismissSplit()
                onSplitPdf(mode, baseTitle)
            }
        )
    }

    if (showWatermarkDialog) {
        WatermarkPdfDialog(
            sourcePdf = entity,
            onDismiss = onDismissWatermark,
            onConfirm = { opts, overwrite, outTitle ->
                onDismissWatermark()
                onSaveWatermark(opts, overwrite, if (overwrite) null else outTitle)
            }
        )
    }

    if (showCompressDialog) {
        CompressPdfDialog(
            sourcePdf = entity,
            onDismiss = onDismissCompress,
            onConfirm = { level, outTitle ->
                onDismissCompress()
                onCompressPdf(level, outTitle)
            }
        )
    }

    if (showProtectDialog) {
        ProtectPdfDialog(
            sourcePdf = entity,
            onDismiss = onDismissProtect,
            onConfirm = { pwd, print, copy, outTitle ->
                onDismissProtect()
                onProtectPdf(pwd, print, copy, outTitle)
            }
        )
    }

    if (showUnlockDialog) {
        UnlockPdfDialog(
            sourcePdf = entity,
            onDismiss = onDismissUnlock,
            onConfirm = { pwd, outTitle ->
                onDismissUnlock()
                onUnlockPdf(pwd, outTitle)
            }
        )
    }

    if (showTextStampDialog) {
        AddPdfTextOrStampDialog(
            onDismiss = onDismissTextStamp,
            onConfirm = { text, boxed, colorArgb ->
                onDismissTextStamp()
                onConfirmTextStamp(text, boxed, colorArgb)
            }
        )
    }

    if (showSaveAnnotationsDialog) {
        var overwrite by remember { mutableStateOf(true) }
        var copyTitle by remember(entity.id) { mutableStateOf("${entity.title}_firmado") }
        AlertDialog(
            onDismissRequest = onDismissSaveAnnotations,
            title = { Text("Guardar anotaciones en el PDF") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Se incrustarán $inkStrokesCount trazo(s), $textStampsCount texto(s)/sello(s) y $signaturePlacementsCount firma(s) de forma vectorial.",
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
                    onClick = { onConfirmSaveAnnotations(overwrite, if (overwrite) null else copyTitle) },
                    colors = ButtonDefaults.buttonColors(containerColor = PdfRed)
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissSaveAnnotations) { Text("Cancelar") }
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
                onDismissSignature()
                onConfirmNewSignature(name, strokes, colorArgb)
            },
            onSelectSavedSignature = { sig ->
                onDismissSignature()
                onSelectSavedSignature(sig)
            },
            onDismiss = onDismissSignature
        )
    }

    if (showExportImagesDialog) {
        ExportPdfImagesDialog(
            sourcePdf = entity,
            onDismiss = onDismissExportImages,
            onConfirm = { pageIndices, format ->
                onDismissExportImages()
                onExportPdfToImages(pageIndices, format)
            }
        )
    }

    if (showSearchableOcrDialog) {
        MakePdfSearchableOcrDialog(
            sourcePdf = entity,
            onDismiss = onDismissSearchableOcr,
            onConfirm = { overwrite, outTitle ->
                onDismissSearchableOcr()
                onMakePdfSearchableOcr(overwrite, if (overwrite) null else outTitle)
            }
        )
    }

    if (showAcroFormDialog) {
        AcroFormFillDialog(
            sourcePdf = entity,
            onDismiss = onDismissAcroForm,
            onConfirm = { textValues, checkValues, flatten, overwrite, outTitle ->
                onDismissAcroForm()
                onFillAcroForm(textValues, checkValues, flatten, overwrite, if (overwrite) null else outTitle)
            }
        )
    }

    if (showComparePickerDialog) {
        PickPdfDocumentDialog(
            title = "Comparar «${entity.title}» con otro PDF",
            pdfs = availablePdfs.filter { it.id != entity.id },
            onImportFromDevice = onImportPdfFromDevice,
            onDismiss = onDismissComparePicker,
            onSelect = { other ->
                onDismissComparePicker()
                onCompareWithPdf(other) { report ->
                    onComparisonResultReady(other.title, report)
                }
            }
        )
    }

    comparisonResult?.let { (otherTitle, report) ->
        ComparisonReportDialog(
            titleA = entity.title,
            titleB = otherTitle,
            report = report,
            onDismiss = onDismissComparisonResult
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
            onDismiss = onDismissOcrText
        )
    }

    if (showAiAssistantDialog) {
        TextAiAssistantDialog(
            title = "Asistente IA sobre «${entity.title}»",
            sourceText = aiSourceText,
            accentColor = PdfRed,
            canModifyDocument = false,
            onDismiss = onDismissAiAssistant,
            onSaveAsDocument = { aiText ->
                onDismissAiAssistant()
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
