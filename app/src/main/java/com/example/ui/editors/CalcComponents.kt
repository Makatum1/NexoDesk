package com.example.ui.editors

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.CalcDeleteImpact
import com.example.engine.CalcSheetOperations
import com.example.engine.CalcStructuralEditResult
import com.example.engine.FormulaEngine
import com.example.model.CalcCell
import com.example.model.CalcChartSpec
import com.example.model.CalcChartType
import com.example.model.CalcSheet
import com.example.model.CalcWorkbook
import com.example.model.CellCoord
import com.example.model.CellStyle
import com.example.model.EsFormat
import com.example.ui.components.CalcAiAssistantDialog
import com.example.ui.components.RibbonPillButton
import com.example.ui.theme.CalcGreen
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.JetBrainsMonoFontFamily

internal sealed interface CalcHeaderContext {
    data class Row(val index: Int) : CalcHeaderContext
    data class Column(val index: Int) : CalcHeaderContext
}

private val CHART_SERIES_COLORS = listOf(
    Color(0xFF107C41), Color(0xFF0066CC), Color(0xFFD24726), Color(0xFF7C3AED),
    Color(0xFF0891B2), Color(0xFFD97706), Color(0xFFDB2777)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CalcDialogsAndSheets(
    workbook: CalcWorkbook,
    activeSheetIdx: Int,
    activeSheet: CalcSheet,
    selectedCoord: CellCoord,
    selectedCell: CalcCell,
    rowCount: Int,
    colCount: Int,
    showFunctionDialog: Boolean,
    onDismissFunctionDialog: () -> Unit,
    showCommentDialog: Boolean,
    onDismissCommentDialog: () -> Unit,
    showLinkDialog: Boolean,
    onDismissLinkDialog: () -> Unit,
    showCalcAiDialog: Boolean,
    onDismissCalcAiDialog: () -> Unit,
    showRenameSheetDialog: Boolean,
    onDismissRenameSheetDialog: () -> Unit,
    headerContextTarget: CalcHeaderContext?,
    onDismissHeaderContext: () -> Unit,
    pendingHeaderDeleteConfirm: Pair<CalcHeaderContext, CalcDeleteImpact>?,
    onDismissHeaderDeleteConfirm: () -> Unit,
    onSetFormulaDraft: (String) -> Unit,
    onCommitCellInput: (String) -> Unit,
    onUpdateActiveSheet: ((CalcSheet) -> CalcSheet) -> Unit,
    onUpdateSelectedCellStyle: ((CellStyle) -> CellStyle) -> Unit,
    onUpdateWorkbook: (CalcWorkbook) -> Unit,
    onBuildSheetSummaryForAi: () -> String,
    onApplyStructuralEdit: (CalcStructuralEditResult, String) -> Unit,
    onRequestDeleteHeader: (CalcHeaderContext) -> Unit,
    onMessage: (String) -> Unit
) {
    if (showFunctionDialog) {
        val functions = listOf(
            "=SUMA(B2:B10)" to "Suma un rango de celdas",
            "=PROMEDIO(B2:B10)" to "Media aritmética de un rango",
            "=MIN(B2:B10)" to "Valor mínimo del rango",
            "=MAX(B2:B10)" to "Valor máximo del rango",
            "=CONTAR(B2:B10)" to "Cuenta celdas con números",
            "=SI(B2>100;\"Alto\";\"Normal\")" to "Evaluación condicional",
            "=PRODUCTO(B2:C2)" to "Multiplica valores",
            "=REDONDEAR(B2;2)" to "Redondea a decimales",
            "=HOY()" to "Inserta la fecha actual"
        )
        AlertDialog(
            onDismissRequest = onDismissFunctionDialog,
            title = { Text("Insertar función (fx)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    functions.forEach { (tpl, desc) ->
                        Surface(
                            onClick = {
                                onSetFormulaDraft(tpl)
                                onCommitCellInput(tpl)
                                onDismissFunctionDialog()
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(tpl, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CalcGreen)
                                Text(desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = onDismissFunctionDialog) { Text("Cerrar") } }
        )
    }

    if (showCommentDialog) {
        var note by remember(selectedCell.comment) { mutableStateOf(selectedCell.comment.orEmpty()) }
        AlertDialog(
            onDismissRequest = onDismissCommentDialog,
            title = { Text("Comentario en ${selectedCoord.toA1()}") },
            text = {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Nota de celda") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateActiveSheet { sheet ->
                            val current = sheet.cells[selectedCoord] ?: CalcCell()
                            val updated = sheet.cells.toMutableMap()
                            updated[selectedCoord] = current.copy(comment = note.trim().ifEmpty { null })
                            sheet.copy(cells = updated)
                        }
                        onDismissCommentDialog()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CalcGreen)
                ) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = onDismissCommentDialog) { Text("Cancelar") } }
        )
    }

    if (showLinkDialog) {
        var url by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = onDismissLinkDialog,
            title = { Text("Insertar enlace en ${selectedCoord.toA1()}") },
            text = {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetFormulaDraft(url)
                        onCommitCellInput(url)
                        onUpdateSelectedCellStyle { it.copy(textColorHex = "#0066CC", underline = true) }
                        onDismissLinkDialog()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CalcGreen)
                ) { Text("Insertar") }
            },
            dismissButton = { TextButton(onClick = onDismissLinkDialog) { Text("Cancelar") } }
        )
    }

    if (showCalcAiDialog) {
        CalcAiAssistantDialog(
            selectedCellRef = selectedCoord.toA1(),
            sheetSummary = onBuildSheetSummaryForAi(),
            onDismiss = onDismissCalcAiDialog,
            onInsertFormula = { formula ->
                onDismissCalcAiDialog()
                onSetFormulaDraft(formula)
                onCommitCellInput(formula)
                onMessage("Fórmula insertada en ${selectedCoord.toA1()}")
            }
        )
    }

    if (showRenameSheetDialog) {
        var name by remember(activeSheet.name) { mutableStateOf(activeSheet.name) }
        AlertDialog(
            onDismissRequest = onDismissRenameSheetDialog,
            title = { Text("Renombrar hoja") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre de la hoja") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onUpdateActiveSheet { it.copy(name = name.trim()) }
                        }
                        onDismissRenameSheetDialog()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CalcGreen)
                ) { Text("Guardar") }
            },
            dismissButton = {
                if (workbook.sheets.size > 1) {
                    TextButton(
                        onClick = {
                            val remaining = workbook.sheets.filterIndexed { i, _ -> i != activeSheetIdx }
                            onUpdateWorkbook(
                                workbook.copy(
                                    sheets = remaining,
                                    activeSheetIndex = (activeSheetIdx - 1).coerceAtLeast(0)
                                )
                            )
                            onDismissRenameSheetDialog()
                        }
                    ) { Text("Eliminar hoja", color = ErrorRed) }
                } else {
                    TextButton(onClick = onDismissRenameSheetDialog) { Text("Cancelar") }
                }
            }
        )
    }

    headerContextTarget?.let { ctx ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val targetRow = (ctx as? CalcHeaderContext.Row)?.index ?: selectedCoord.row.coerceIn(0, rowCount - 1)
        val targetCol = (ctx as? CalcHeaderContext.Column)?.index ?: selectedCoord.col.coerceIn(0, colCount - 1)
        val headerTitle = when (ctx) {
            is CalcHeaderContext.Row -> "Fila ${ctx.index + 1}"
            is CalcHeaderContext.Column -> "Columna ${CellCoord.colIndexToLetter(ctx.index)}"
        }
        ModalBottomSheet(
            onDismissRequest = onDismissHeaderContext,
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "$headerTitle • Opciones de fila y columna",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = CalcGreen,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("Insertar fila arriba") },
                    leadingContent = { Icon(Icons.Filled.KeyboardArrowUp, null, tint = CalcGreen) },
                    modifier = Modifier.clickable {
                        onDismissHeaderContext()
                        val res = CalcSheetOperations.insertRowAbove(activeSheet, targetRow, targetCol)
                        onApplyStructuralEdit(res, "Fila insertada encima de ${targetRow + 1}")
                    }
                )
                ListItem(
                    headlineContent = { Text("Insertar fila abajo") },
                    leadingContent = { Icon(Icons.Filled.KeyboardArrowDown, null, tint = CalcGreen) },
                    modifier = Modifier.clickable {
                        onDismissHeaderContext()
                        val res = CalcSheetOperations.insertRowBelow(activeSheet, targetRow, targetCol)
                        onApplyStructuralEdit(res, "Fila insertada debajo de ${targetRow + 1}")
                    }
                )
                ListItem(
                    headlineContent = { Text("Insertar columna izquierda") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, tint = CalcGreen) },
                    modifier = Modifier.clickable {
                        onDismissHeaderContext()
                        val res = CalcSheetOperations.insertColumnLeft(activeSheet, targetCol, targetRow)
                        onApplyStructuralEdit(
                            res,
                            "Columna insertada a la izquierda de ${CellCoord.colIndexToLetter(targetCol)}"
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Insertar columna derecha") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = CalcGreen) },
                    modifier = Modifier.clickable {
                        onDismissHeaderContext()
                        val res = CalcSheetOperations.insertColumnRight(activeSheet, targetCol, targetRow)
                        onApplyStructuralEdit(
                            res,
                            "Columna insertada a la derecha de ${CellCoord.colIndexToLetter(targetCol)}"
                        )
                    }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                ListItem(
                    headlineContent = {
                        Text(
                            "Eliminar fila",
                            color = if (rowCount > 1) ErrorRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    leadingContent = {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            null,
                            tint = if (rowCount > 1) ErrorRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    modifier = Modifier.clickable {
                        onDismissHeaderContext()
                        onRequestDeleteHeader(CalcHeaderContext.Row(targetRow))
                    }
                )
                ListItem(
                    headlineContent = {
                        Text(
                            "Eliminar columna",
                            color = if (colCount > 1) ErrorRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    leadingContent = {
                        Icon(
                            Icons.Filled.DeleteSweep,
                            null,
                            tint = if (colCount > 1) ErrorRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    modifier = Modifier.clickable {
                        onDismissHeaderContext()
                        onRequestDeleteHeader(CalcHeaderContext.Column(targetCol))
                    }
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    pendingHeaderDeleteConfirm?.let { (target, impact) ->
        val title = when (target) {
            is CalcHeaderContext.Row -> "Eliminar fila ${target.index + 1}"
            is CalcHeaderContext.Column -> "Eliminar columna ${CellCoord.colIndexToLetter(target.index)}"
        }
        val body = buildString {
            when (target) {
                is CalcHeaderContext.Row -> append("¿Eliminar la fila ${target.index + 1} y desplazar las celdas inferiores hacia arriba?")
                is CalcHeaderContext.Column -> append("¿Eliminar la columna ${CellCoord.colIndexToLetter(target.index)} y desplazar las columnas derechas hacia la izquierda?")
            }
            if (impact.hasData) {
                append("\n\nContiene datos que se perderán.")
            }
            if (impact.brokenOrUnsafeFormulaCells.isNotEmpty()) {
                val refs = impact.brokenOrUnsafeFormulaCells.take(6).joinToString(", ") { it.toA1() }
                append("\n\nAtención: no es posible ajustar con seguridad todas las fórmulas afectadas ($refs); pasarán a mostrar #¡REF!.")
            } else if (impact.adjustedFormulaCells.isNotEmpty()) {
                append("\n\nSe actualizarán automáticamente ${impact.adjustedFormulaCells.size} fórmula(s) afectada(s).")
            }
        }
        AlertDialog(
            onDismissRequest = onDismissHeaderDeleteConfirm,
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                Button(
                    onClick = {
                        onDismissHeaderDeleteConfirm()
                        when (target) {
                            is CalcHeaderContext.Row -> {
                                CalcSheetOperations.deleteRow(activeSheet, target.index, selectedCoord.col)?.let {
                                    onApplyStructuralEdit(it, "Fila ${target.index + 1} eliminada")
                                }
                            }
                            is CalcHeaderContext.Column -> {
                                CalcSheetOperations.deleteColumn(activeSheet, target.index, selectedCoord.row)?.let {
                                    onApplyStructuralEdit(
                                        it,
                                        "Columna ${CellCoord.colIndexToLetter(target.index)} eliminada"
                                    )
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = onDismissHeaderDeleteConfirm) {
                    Text("Cancelar")
                }
            }
        )
    }
}

/**
 * Tarjeta interactiva con gráfico nativo en Canvas (Barras, Líneas o Circular) alimentado en vivo por la hoja.
 */
@Composable
internal fun CalcLiveChartCard(
    sheet: CalcSheet,
    chartSpec: CalcChartSpec,
    onChangeType: (CalcChartType) -> Unit,
    onClose: () -> Unit
) {
    val points = remember(sheet.cells, chartSpec) {
        val list = mutableListOf<Pair<String, Double>>()
        for (r in 1 until sheet.rowCount.coerceAtMost(25)) {
            val label = FormulaEngine.evaluateCell(sheet, CellCoord(r, chartSpec.labelColumn)).displayValue.trim()
            val value = FormulaEngine.evaluateCell(sheet, CellCoord(r, chartSpec.valueColumn)).numericValue
            if (value != null && value > 0.0) {
                list.add((label.ifEmpty { "F${r + 1}" }) to value)
            }
        }
        if (list.isEmpty()) listOf("Ene" to 42.0, "Feb" to 65.0, "Mar" to 53.0, "Abr" to 88.0) else list.take(8)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, CalcGreen.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("calc_live_chart_card")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = chartSpec.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = CalcGreen,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                CalcChartType.entries.forEach { t ->
                    RibbonPillButton(
                        label = t.spanishLabel,
                        accentColor = CalcGreen,
                        active = chartSpec.type == t,
                        onClick = { onChangeType(t) }
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Cerrar gráfico", modifier = Modifier.size(16.dp))
                }
            }

            val axisColor = MaterialTheme.colorScheme.outlineVariant
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(115.dp)
            ) {
                val maxVal = points.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0
                when (chartSpec.type) {
                    CalcChartType.BAR -> {
                        val barAreaW = size.width / points.size
                        val barW = barAreaW * 0.58f
                        points.forEachIndexed { idx, (_, value) ->
                            val ratio = (value / maxVal).toFloat()
                            val barH = (size.height - 12f) * ratio
                            val left = idx * barAreaW + (barAreaW - barW) / 2f
                            drawRect(
                                color = CHART_SERIES_COLORS[idx % CHART_SERIES_COLORS.size],
                                topLeft = Offset(left, size.height - barH),
                                size = Size(barW, barH)
                            )
                        }
                        drawLine(axisColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2f)
                    }

                    CalcChartType.LINE -> {
                        drawLine(axisColor, Offset(0f, size.height - 2f), Offset(size.width, size.height - 2f), strokeWidth = 2f)
                        val stepX = if (points.size > 1) size.width / (points.size - 1) else size.width
                        val path = Path()
                        points.forEachIndexed { idx, (_, value) ->
                            val x = idx * stepX
                            val y = size.height - 8f - ((value / maxVal).toFloat() * (size.height - 20f))
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path = path, color = CalcGreen, style = Stroke(width = 5f))
                        points.forEachIndexed { idx, (_, value) ->
                            val x = idx * stepX
                            val y = size.height - 8f - ((value / maxVal).toFloat() * (size.height - 20f))
                            drawCircle(color = CalcGreen, radius = 6f, center = Offset(x, y))
                        }
                    }

                    CalcChartType.PIE -> {
                        val total = points.sumOf { it.second }.coerceAtLeast(1.0)
                        val diameter = minOf(size.width, size.height) - 8f
                        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                        var startAngle = -90f
                        points.forEachIndexed { idx, (_, value) ->
                            val sweep = ((value / total) * 360.0).toFloat()
                            drawArc(
                                color = CHART_SERIES_COLORS[idx % CHART_SERIES_COLORS.size],
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = true,
                                topLeft = topLeft,
                                size = Size(diameter, diameter)
                            )
                            startAngle += sweep
                        }
                    }
                }
            }

            // Leyenda compacta
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                points.forEachIndexed { idx, (label, value) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(CHART_SERIES_COLORS[idx % CHART_SERIES_COLORS.size])
                        )
                        Text(
                            text = "$label (${EsFormat.formatNumber(value, decimals = 0)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
