package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.DocumentEntity
import com.example.model.DocumentFormat
import com.example.model.EsFormat
import com.example.model.OfficeModule
import com.example.ui.theme.CalcGreen
import com.example.ui.theme.CalcGreenContainer
import com.example.ui.theme.ImpressAmber
import com.example.ui.theme.ImpressAmberContainer
import com.example.ui.theme.NexoOrange
import com.example.ui.theme.WriterBlue
import com.example.ui.theme.WriterBlueContainer

fun modulePrimaryColor(module: OfficeModule): Color = when (module) {
    OfficeModule.WRITER -> WriterBlue
    OfficeModule.CALC -> CalcGreen
    OfficeModule.IMPRESS -> ImpressAmber
}

fun moduleContainerColor(module: OfficeModule): Color = when (module) {
    OfficeModule.WRITER -> WriterBlueContainer
    OfficeModule.CALC -> CalcGreenContainer
    OfficeModule.IMPRESS -> ImpressAmberContainer
}

fun moduleIcon(module: OfficeModule): ImageVector = when (module) {
    OfficeModule.WRITER -> Icons.Filled.Description
    OfficeModule.CALC -> Icons.Filled.TableChart
    OfficeModule.IMPRESS -> Icons.Filled.Slideshow
}

fun parseHexColor(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching {
        Color(android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex"))
    }.getOrDefault(fallback)
}

fun formatFileSizeSpanish(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${EsFormat.formatNumber(kb, decimals = 1, fixedDecimals = true)} KB"
    val mb = kb / 1024.0
    return "${EsFormat.formatNumber(mb, decimals = 2, fixedDecimals = true)} MB"
}

/**
 * Formato compacto de tamaño para las tarjetas de cuadrícula (p. ej. "10,1 MB", "2,2 MB", "500 KB")
 * manteniendo la coma decimal española y el espacio antes de la unidad.
 */
fun formatCompactGridFileSizeSpanish(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${EsFormat.formatNumber(kb, decimals = 0, fixedDecimals = false)} KB"
    val mb = kb / 1024.0
    if (mb < 1024.0) return "${EsFormat.formatNumber(mb, decimals = 1, fixedDecimals = false)} MB"
    val gb = mb / 1024.0
    return "${EsFormat.formatNumber(gb, decimals = 1, fixedDecimals = false)} GB"
}

fun formatRelativeDateSpanish(timestamp: Long): String {
    val diff = System.currentTimeMillis() - timestamp
    val minutes = diff / 60_000L
    return when {
        minutes < 1 -> "Ahora mismo"
        minutes < 60 -> "Hace $minutes min"
        minutes < 24 * 60 -> "Hace ${minutes / 60} h"
        else -> EsFormat.formatShortDateTime(timestamp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateDocumentDialog(
    initialModule: OfficeModule,
    preferOdf: Boolean,
    initialTemplateId: String? = null,
    initialTitleSuggestion: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (module: OfficeModule, title: String, format: DocumentFormat) -> Unit
) {
    val defaultTitle = initialTitleSuggestion ?: when (initialModule) {
        OfficeModule.WRITER -> "Nuevo documento"
        OfficeModule.CALC -> "Nueva hoja de cálculo"
        OfficeModule.IMPRESS -> "Nueva presentación"
    }
    var title by remember { mutableStateOf(defaultTitle) }
    val availableFormats = remember(initialModule) {
        DocumentFormat.creatableFormatsFor(initialModule)
    }
    var selectedFormat by remember(initialModule, preferOdf) {
        mutableStateOf(
            if (preferOdf) initialModule.defaultOdfFormat else initialModule.defaultMsFormat
        )
    }
    val accent = modulePrimaryColor(initialModule)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = moduleIcon(initialModule),
                    contentDescription = null,
                    tint = accent
                )
            }
        },
        title = {
            Text(
                text = if (initialTemplateId != null) "Crear desde plantilla" else "Crear ${initialModule.spanishName.lowercase()}",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nombre del archivo") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_doc_name_input")
                )
                Text(
                    text = "Formato del archivo",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    availableFormats.forEach { fmt ->
                        FilterChip(
                            selected = selectedFormat == fmt,
                            onClick = { selectedFormat = fmt },
                            label = { Text(".${fmt.extension.uppercase()}") },
                            modifier = Modifier.testTag("format_chip_${fmt.extension}")
                        )
                    }
                }
                Text(
                    text = selectedFormat.spanishDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(initialModule, title.ifBlank { defaultTitle }, selectedFormat) },
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                modifier = Modifier.testTag("confirm_create_doc_button")
            ) {
                Text("Crear")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun RenameDocumentDialog(
    entity: DocumentEntity,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(entity.id) { mutableStateOf(entity.title) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Renombrar documento") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nuevo nombre") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_doc_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                modifier = Modifier.testTag("confirm_rename_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun DocumentDetailsDialog(
    entity: DocumentEntity,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Propiedades del documento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow("Título", entity.title)
                DetailRow("Tipo", entity.module.spanishName)
                DetailRow("Formato", entity.format.spanishDescription)
                DetailRow("Estándar", if (entity.format.isOdf) "OpenDocument (ODF 1.3)" else "Microsoft Office / Texto")
                DetailRow("Tamaño", formatFileSizeSpanish(entity.sizeBytes))
                DetailRow("Modificado", formatRelativeDateSpanish(entity.lastModified))
                DetailRow("Archivo local", entity.fileName)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun AboutNexoDeskDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_nexodesk_logo),
                    contentDescription = stringResource(id = R.string.cd_nexodesk_logo),
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Column {
                    Text("NexoDesk", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Versión ${BuildConfig.VERSION_NAME} • Suite Ofimática",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexoOrange
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Suite ofimática nativa para Android diseñada íntegramente en español. Edita documentos de texto, hojas de cálculo con fórmulas y presentaciones directamente en tu dispositivo.",
                    style = MaterialTheme.typography.bodyMedium
                )
                HorizontalDivider()
                Text(
                    "Formatos compatibles:",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = "• Writer (Word): DOCX, DOCM, DOTX, DOC, DOT, RTF, TXT, ODT, OTT, MD, HTML, XML\n• Cálculo (Excel): XLSX, XLSM, XLTX, XLSB, XLS, XLT, ODS, OTS, CSV, TSV\n• Presentaciones (PowerPoint): PPTX, PPTM, POTX, PPSX, PPT, POT, PPS, ODP, OTP\n• PDF: Visor, búsqueda, firmas, unión/división y conversión a DOCX",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "Motor OOXML y OpenDocument 1.3 desarrollado para Android con privacidad local.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Aceptar") }
        }
    )
}

/**
 * Contrato reutilizable para abrir la aplicación de Archivos del sistema (SAF)
 * solicitando nombre sugerido y MIME exacto.
 */
class DynamicMimeCreateDocumentContract : ActivityResultContract<Pair<String, String>, Uri?>() {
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
