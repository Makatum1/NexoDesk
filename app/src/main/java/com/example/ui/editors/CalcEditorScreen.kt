package com.example.ui.editors

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BorderAll
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Euro
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.PivotTableChart
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DocumentEntity
import com.example.engine.FormulaEngine
import com.example.model.CalcCell
import com.example.model.CalcChartSpec
import com.example.model.CalcChartType
import com.example.model.CalcSheet
import com.example.model.CalcWorkbook
import com.example.model.CellCoord
import com.example.model.CellNumberFormat
import com.example.model.CellStyle
import com.example.model.DocumentFormat
import com.example.model.OfficeModule
import com.example.model.TextAlignOption
import com.example.ui.components.CalcAiAssistantDialog
import com.example.ui.components.NexoDeskNotebookHeader
import com.example.ui.components.NotebookbarRibbon
import com.example.ui.components.OfficeColorToolbarButton
import com.example.ui.components.OfficeSidebarPanel
import com.example.ui.components.OfficeStatusBarWithZoom
import com.example.ui.components.OfficeToolbarButton
import com.example.ui.components.RibbonActionButton
import com.example.ui.components.RibbonGroup
import com.example.ui.components.RibbonPillButton
import com.example.ui.components.SidebarSectionHeader
import com.example.ui.components.ZoomPercentageIndicatorOverlay
import com.example.ui.components.detectTwoFingerPinchZoom
import com.example.ui.components.parseHexColor
import com.example.ui.theme.CalcGreen
import com.example.ui.theme.CellHeaderBgDark
import com.example.ui.theme.CellHeaderBgLight
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GridLineDark
import com.example.ui.theme.GridLineLight
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.max

private val CALC_TABS = listOf("Archivo", "Inicio", "Insertar", "Datos")
private val CALC_TEXT_COLORS = listOf("#171C24", "#107C41", "#0066CC", "#D24726", "#B91C1C", "#6D28D9")
private val CALC_FILL_COLORS = listOf(null, "#E0F5E9", "#E3F0FF", "#FEF08A", "#FFEDD5", "#FEE2E2", "#F3E8FF")
private val CHART_SERIES_COLORS = listOf(
    Color(0xFF107C41), Color(0xFF0066CC), Color(0xFFD24726), Color(0xFF7C3AED),
    Color(0xFF0891B2), Color(0xFFD97706), Color(0xFFDB2777)
)

@Composable
fun CalcEditorScreen(
    entity: DocumentEntity,
    workbook: CalcWorkbook,
    hasUnsavedChanges: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    isDarkTheme: Boolean,
    zoomPercent: Float = 100f,
    onZoomChange: (Float) -> Unit = {},
    openMenuIndex: Int? = null,
    onToggleMenu: (Int) -> Unit = {},
    onCloseMenu: () -> Unit = {},
    onBack: () -> Unit,
    onSwitchModule: (OfficeModule) -> Unit,
    onTitleChange: (String) -> Unit,
    onNewDocument: (OfficeModule) -> Unit,
    onOpenFromDevice: () -> Unit,
    onToggleTheme: () -> Unit,
    onUpdateWorkbook: (CalcWorkbook) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onConvertFormat: (DocumentFormat) -> Unit,
    onExportFile: () -> Unit,
    onExportPdf: () -> Unit,
    onShare: () -> Unit,
    onMessage: (String) -> Unit = {}
) {
    BackHandler {
        if (openMenuIndex != null) onCloseMenu() else onBack()
    }

    val activeSheetIdx = workbook.activeSheetIndex.coerceIn(0, (workbook.sheets.size - 1).coerceAtLeast(0))
    val activeSheet = workbook.sheets.getOrNull(activeSheetIdx) ?: CalcSheet(name = "Hoja 1")

    var sidebarOpen by remember { mutableStateOf(false) }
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

    var selectedCoord by remember(activeSheet.id) { mutableStateOf(CellCoord(0, 0)) }
    val selectedCell = activeSheet.cells[selectedCoord] ?: CalcCell()
    val selectedStyle = selectedCell.style
    var formulaDraft by remember(activeSheet.id, selectedCoord) {
        mutableStateOf(selectedCell.rawInput)
    }

    LaunchedEffect(selectedCell.rawInput) {
        if (formulaDraft != selectedCell.rawInput) {
            formulaDraft = selectedCell.rawInput
        }
    }

    var showTextColorMenu by remember { mutableStateOf(false) }
    var showFillColorMenu by remember { mutableStateOf(false) }
    var showFunctionDialog by remember { mutableStateOf(false) }
    var showCommentDialog by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showRenameSheetDialog by remember { mutableStateOf(false) }
    var showCalcAiDialog by remember { mutableStateOf(false) }

    fun buildSheetSummaryForAi(): String {
        val entries = activeSheet.cells.entries
            .filter { it.value.rawInput.isNotBlank() }
            .sortedWith(compareBy({ it.key.row }, { it.key.col }))
            .take(60)
        if (entries.isEmpty()) return "(Hoja vacía: ${activeSheet.name})"
        return "Hoja «${activeSheet.name}»:\n" + entries.joinToString("\n") { (coord, cell) ->
            val evaluated = FormulaEngine.evaluateCell(activeSheet, coord).displayValue
            "${coord.toA1()}: ${cell.rawInput}" + if (evaluated != cell.rawInput) " (= $evaluated)" else ""
        }
    }

    fun updateActiveSheet(transform: (CalcSheet) -> CalcSheet) {
        val updatedSheets = workbook.sheets.mapIndexed { idx, s ->
            if (idx == activeSheetIdx) transform(s) else s
        }
        onUpdateWorkbook(workbook.copy(sheets = updatedSheets))
    }

    fun commitCellInput(raw: String, coord: CellCoord = selectedCoord) {
        updateActiveSheet { sheet ->
            val current = sheet.cells[coord] ?: CalcCell()
            val updated = sheet.cells.toMutableMap()
            if (raw.isEmpty() && current.style == CellStyle() && current.comment == null) {
                updated.remove(coord)
            } else {
                updated[coord] = current.copy(rawInput = raw)
            }
            sheet.copy(cells = updated)
        }
    }

    fun updateSelectedCellStyle(transform: (CellStyle) -> CellStyle) {
        updateActiveSheet { sheet ->
            val current = sheet.cells[selectedCoord] ?: CalcCell()
            val updated = sheet.cells.toMutableMap()
            updated[selectedCoord] = current.copy(style = transform(current.style))
            sheet.copy(cells = updated)
        }
    }

    fun sortActiveColumn(ascending: Boolean) {
        updateActiveSheet { sheet ->
            val col = selectedCoord.col
            // Encuentra filas con datos (dejando fila 0 como encabezado si tiene texto)
            val dataRows = (1 until sheet.rowCount).filter { r ->
                (0 until sheet.colCount).any { c ->
                    !sheet.cells[CellCoord(r, c)]?.rawInput.isNullOrBlank()
                }
            }
            if (dataRows.size <= 1) return@updateActiveSheet sheet

            val sortedRows = if (ascending) {
                dataRows.sortedBy { r ->
                    val eval = FormulaEngine.evaluateCell(sheet, CellCoord(r, col))
                    eval.numericValue?.let { String.format(Locale.US, "%020.4f", it + 1e12) }
                        ?: eval.displayValue.lowercase()
                }
            } else {
                dataRows.sortedByDescending { r ->
                    val eval = FormulaEngine.evaluateCell(sheet, CellCoord(r, col))
                    eval.numericValue?.let { String.format(Locale.US, "%020.4f", it + 1e12) }
                        ?: eval.displayValue.lowercase()
                }
            }

            val newCells = sheet.cells.toMutableMap()
            // Borrar posiciones originales de las filas ordenables
            dataRows.forEach { r ->
                for (c in 0 until sheet.colCount) {
                    newCells.remove(CellCoord(r, c))
                }
            }
            // Escribir en orden nuevo
            sortedRows.forEachIndexed { targetIdx, sourceRow ->
                val destRow = dataRows[targetIdx]
                for (c in 0 until sheet.colCount) {
                    sheet.cells[CellCoord(sourceRow, c)]?.let { cell ->
                        newCells[CellCoord(destRow, c)] = cell
                    }
                }
            }
            sheet.copy(cells = newCells)
        }
    }

    fun insertAutoSum() {
        val col = selectedCoord.col
        var topRow = selectedCoord.row - 1
        while (topRow >= 0) {
            val v = FormulaEngine.evaluateCell(activeSheet, CellCoord(topRow, col))
            if (v.numericValue != null) {
                topRow--
            } else break
        }
        val startRow = (topRow + 1).coerceAtMost(selectedCoord.row - 1).coerceAtLeast(0)
        val endRow = (selectedCoord.row - 1).coerceAtLeast(startRow)
        val colLetter = CellCoord.colIndexToLetter(col)
        val formula = "=SUMA($colLetter${startRow + 1}:$colLetter${endRow + 1})"
        formulaDraft = formula
        commitCellInput(formula)
    }

    fun generatePivotTableSheet() {
        // Agrupa columna 0 (etiquetas) y suma los valores numéricos de columna 1 (o columna seleccionada)
        val labelCol = 0
        val valueCol = if (selectedCoord.col > 0) selectedCoord.col else 1
        val totals = linkedMapOf<String, Double>()
        for (r in 1 until activeSheet.rowCount) {
            val label = FormulaEngine.evaluateCell(activeSheet, CellCoord(r, labelCol)).displayValue.trim()
            val num = FormulaEngine.evaluateCell(activeSheet, CellCoord(r, valueCol)).numericValue
            if (label.isNotEmpty() && num != null) {
                totals[label] = (totals[label] ?: 0.0) + num
            }
        }
        val cells = mutableMapOf<CellCoord, CalcCell>()
        val headerStyle = CellStyle(bold = true, backgroundColorHex = "#E0F5E9", textColorHex = "#107C41", hasBorder = true)
        cells[CellCoord(0, 0)] = CalcCell("Categoría (Tabla dinámica)", headerStyle)
        cells[CellCoord(0, 1)] = CalcCell("Suma total", headerStyle)
        var row = 1
        if (totals.isEmpty()) {
            cells[CellCoord(1, 0)] = CalcCell("Sin datos numéricos en B")
            cells[CellCoord(1, 1)] = CalcCell("0")
        } else {
            totals.forEach { (k, v) ->
                cells[CellCoord(row, 0)] = CalcCell(k, CellStyle(hasBorder = true))
                cells[CellCoord(row, 1)] = CalcCell(
                    String.format(Locale.US, "%.2f", v),
                    CellStyle(numberFormat = CellNumberFormat.NUMBER, align = TextAlignOption.RIGHT, hasBorder = true)
                )
                row++
            }
            cells[CellCoord(row, 0)] = CalcCell("Total general", headerStyle)
            cells[CellCoord(row, 1)] = CalcCell(
                "=SUMA(B2:B$row)",
                headerStyle.copy(numberFormat = CellNumberFormat.NUMBER, align = TextAlignOption.RIGHT)
            )
        }
        val pivotSheet = CalcSheet(
            name = "Dinámica ${workbook.sheets.size + 1}",
            rowCount = 50,
            colCount = 26,
            cells = cells,
            chart = CalcChartSpec(title = "Resumen tabla dinámica", type = CalcChartType.BAR, labelColumn = 0, valueColumn = 1)
        )
        onUpdateWorkbook(
            workbook.copy(
                sheets = workbook.sheets + pivotSheet,
                activeSheetIndex = workbook.sheets.size
            )
        )
    }

    val horizontalScrollState = rememberScrollState()
    val zoomScale = zoomPercent / 100f
    val rowCount = max(50, activeSheet.rowCount)
    val colCount = max(26, activeSheet.colCount)
    val gridLineColor = if (isDarkTheme) GridLineDark else GridLineLight
    val headerBg = if (isDarkTheme) CellHeaderBgDark else CellHeaderBgLight

    // Filas visibles según filtro automático y agrupación
    val visibleRowIndices = remember(activeSheet.cells, activeSheet.autoFilterEnabled, activeSheet.activeFilterQuery, activeSheet.groupedRowsCollapsed, rowCount) {
        val base = (0 until rowCount).toList()
        val afterGroup = if (activeSheet.groupedRowsCollapsed) {
            base.filter { it == 0 || it > 5 }
        } else base
        if (activeSheet.autoFilterEnabled && activeSheet.activeFilterQuery.isNotBlank()) {
            val q = activeSheet.activeFilterQuery.trim().lowercase()
            afterGroup.filter { r ->
                r == 0 || (0 until colCount).any { c ->
                    activeSheet.cells[CellCoord(r, c)]?.rawInput?.lowercase()?.contains(q) == true
                }
            }
        } else afterGroup
    }

    // Estadísticas contextuales de la columna seleccionada para la barra de estado
    val columnStats = remember(activeSheet.cells, selectedCoord.col) {
        val nums = (0 until rowCount).mapNotNull { r ->
            FormulaEngine.evaluateCell(activeSheet, CellCoord(r, selectedCoord.col)).numericValue
        }
        if (nums.isEmpty()) {
            "Columna ${CellCoord.colIndexToLetter(selectedCoord.col)} • Celda ${selectedCoord.toA1()}"
        } else {
            val sum = nums.sum()
            val avg = sum / nums.size
            String.format(Locale("es", "ES"), "Celda %s • Suma: %.2f • Prom: %.2f • Recuento: %d", selectedCoord.toA1(), sum, avg, nums.size)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // 1. Barra superior global
        NexoDeskNotebookHeader(
            activeModule = OfficeModule.CALC,
            documentTitle = workbook.title,
            formatExtension = entity.formatExtension,
            hasUnsavedChanges = hasUnsavedChanges,
            canUndo = canUndo,
            canRedo = canRedo,
            sidebarOpen = sidebarOpen,
            isDarkTheme = isDarkTheme,
            onBackToBrowser = onBack,
            onSwitchModule = onSwitchModule,
            onTitleChange = onTitleChange,
            onSave = onSave,
            onUndo = onUndo,
            onRedo = onRedo,
            onToggleSidebar = { sidebarOpen = !sidebarOpen },
            onToggleTheme = onToggleTheme
        )

        // 2. Barra Notebookbar (Ribbon) de Calc
        NotebookbarRibbon(
            tabs = CALC_TABS,
            selectedTabIndex = openMenuIndex,
            accentColor = CalcGreen,
            onSelectTab = onToggleMenu
        ) {
            when (openMenuIndex) {
                0 -> { // ARCHIVO
                    RibbonGroup("Libro") {
                        RibbonActionButton(
                            icon = Icons.Filled.NoteAdd,
                            label = "Nuevo",
                            accentColor = CalcGreen,
                            onClick = { onCloseMenu(); onNewDocument(OfficeModule.CALC) }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.FolderOpen,
                            label = "Abrir",
                            accentColor = CalcGreen,
                            onClick = { onCloseMenu(); onOpenFromDevice() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Save,
                            label = "Guardar",
                            accentColor = CalcGreen,
                            active = hasUnsavedChanges,
                            onClick = { onCloseMenu(); onSave() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.SaveAlt,
                            label = "Guardar como",
                            accentColor = CalcGreen,
                            testTag = "calc_ribbon_save_as",
                            onClick = { onCloseMenu(); onExportFile() }
                        )
                    }
                    RibbonGroup("Exportar", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.SwapHoriz,
                            label = "CSV",
                            accentColor = CalcGreen,
                            onClick = { onCloseMenu(); onConvertFormat(DocumentFormat.CSV) }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.SwapHoriz,
                            label = "XLSX",
                            accentColor = CalcGreen,
                            onClick = { onCloseMenu(); onConvertFormat(DocumentFormat.XLSX) }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.PictureAsPdf,
                            label = "PDF",
                            accentColor = CalcGreen,
                            onClick = { onCloseMenu(); onExportPdf() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Print,
                            label = "Imprimir",
                            accentColor = CalcGreen,
                            onClick = { onCloseMenu(); onShare() }
                        )
                    }
                }

                1 -> { // INICIO
                    RibbonGroup("Fuente") {
                        OfficeToolbarButton(
                            icon = Icons.Filled.Remove,
                            contentDescription = "Reducir fuente",
                            accentColor = CalcGreen,
                            onClick = {
                                updateSelectedCellStyle { it.copy(fontSizeSp = (it.fontSizeSp - 1f).coerceAtLeast(9f)) }
                                onCloseMenu()
                            }
                        )
                        Text(
                            text = "${selectedStyle.fontSizeSp.toInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.Add,
                            contentDescription = "Aumentar fuente",
                            accentColor = CalcGreen,
                            onClick = {
                                updateSelectedCellStyle { it.copy(fontSizeSp = (it.fontSizeSp + 1f).coerceAtMost(22f)) }
                                onCloseMenu()
                            }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatBold,
                            contentDescription = "Negrita",
                            accentColor = CalcGreen,
                            active = selectedStyle.bold,
                            testTag = "calc_bold_btn",
                            onClick = { updateSelectedCellStyle { it.copy(bold = !it.bold) }; onCloseMenu() }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatItalic,
                            contentDescription = "Cursiva",
                            accentColor = CalcGreen,
                            active = selectedStyle.italic,
                            onClick = { updateSelectedCellStyle { it.copy(italic = !it.italic) }; onCloseMenu() }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatUnderlined,
                            contentDescription = "Subrayado",
                            accentColor = CalcGreen,
                            active = selectedStyle.underline,
                            onClick = { updateSelectedCellStyle { it.copy(underline = !it.underline) }; onCloseMenu() }
                        )
                        Box {
                            OfficeColorToolbarButton(
                                icon = Icons.Filled.FormatColorText,
                                contentDescription = "Color de texto",
                                indicatorColor = parseHexColor(selectedStyle.textColorHex, Color.Black),
                                active = showTextColorMenu,
                                accentColor = CalcGreen,
                                onClick = { showTextColorMenu = true }
                            )
                            DropdownMenu(
                                expanded = showTextColorMenu,
                                onDismissRequest = { showTextColorMenu = false }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CALC_TEXT_COLORS.forEach { hex ->
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(parseHexColor(hex, Color.Black))
                                                .border(1.dp, Color.Gray, CircleShape)
                                                .clickable {
                                                    showTextColorMenu = false
                                                    updateSelectedCellStyle { it.copy(textColorHex = hex) }
                                                    onCloseMenu()
                                                }
                                        )
                                    }
                                }
                            }
                        }
                        Box {
                            OfficeColorToolbarButton(
                                icon = Icons.Filled.FormatColorFill,
                                contentDescription = "Color de relleno",
                                indicatorColor = parseHexColor(selectedStyle.backgroundColorHex, Color(0xFFE0F5E9)),
                                active = selectedStyle.backgroundColorHex != null,
                                accentColor = CalcGreen,
                                onClick = { showFillColorMenu = true }
                            )
                            DropdownMenu(
                                expanded = showFillColorMenu,
                                onDismissRequest = { showFillColorMenu = false }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CALC_FILL_COLORS.forEach { hex ->
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(if (hex == null) Color.White else parseHexColor(hex, Color.White))
                                                .border(1.dp, Color.Gray, CircleShape)
                                                .clickable {
                                                    showFillColorMenu = false
                                                    updateSelectedCellStyle { it.copy(backgroundColorHex = hex) }
                                                    onCloseMenu()
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (hex == null) {
                                                Icon(Icons.Filled.Close, contentDescription = "Sin relleno", modifier = Modifier.size(14.dp), tint = Color.Gray)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        OfficeToolbarButton(
                            icon = Icons.Filled.BorderAll,
                            contentDescription = "Bordes de celda",
                            accentColor = CalcGreen,
                            active = selectedStyle.hasBorder,
                            onClick = { updateSelectedCellStyle { it.copy(hasBorder = !it.hasBorder) }; onCloseMenu() }
                        )
                    }

                    RibbonGroup("Alineación") {
                        OfficeToolbarButton(
                            icon = Icons.AutoMirrored.Filled.FormatAlignLeft,
                            contentDescription = "Izquierda",
                            accentColor = CalcGreen,
                            active = selectedStyle.align == TextAlignOption.LEFT,
                            onClick = { updateSelectedCellStyle { it.copy(align = TextAlignOption.LEFT) }; onCloseMenu() }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatAlignCenter,
                            contentDescription = "Centrar",
                            accentColor = CalcGreen,
                            active = selectedStyle.align == TextAlignOption.CENTER,
                            onClick = { updateSelectedCellStyle { it.copy(align = TextAlignOption.CENTER) }; onCloseMenu() }
                        )
                        OfficeToolbarButton(
                            icon = Icons.AutoMirrored.Filled.FormatAlignRight,
                            contentDescription = "Derecha",
                            accentColor = CalcGreen,
                            active = selectedStyle.align == TextAlignOption.RIGHT,
                            onClick = { updateSelectedCellStyle { it.copy(align = TextAlignOption.RIGHT) }; onCloseMenu() }
                        )
                        OfficeToolbarButton(
                            icon = Icons.AutoMirrored.Filled.WrapText,
                            contentDescription = "Ajustar texto",
                            accentColor = CalcGreen,
                            active = selectedStyle.wrapText,
                            onClick = { updateSelectedCellStyle { it.copy(wrapText = !it.wrapText) }; onCloseMenu() }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.MergeType,
                            contentDescription = "Combinar celdas",
                            accentColor = CalcGreen,
                            active = selectedStyle.isMergedHighlight,
                            onClick = { updateSelectedCellStyle { it.copy(isMergedHighlight = !it.isMergedHighlight) }; onCloseMenu() }
                        )
                    }

                    RibbonGroup("Número") {
                        OfficeToolbarButton(
                            icon = Icons.Filled.Euro,
                            contentDescription = "Moneda €",
                            accentColor = CalcGreen,
                            active = selectedStyle.numberFormat == CellNumberFormat.CURRENCY,
                            onClick = {
                                updateSelectedCellStyle {
                                    it.copy(
                                        numberFormat = if (it.numberFormat == CellNumberFormat.CURRENCY) CellNumberFormat.GENERAL else CellNumberFormat.CURRENCY,
                                        align = TextAlignOption.RIGHT
                                    )
                                }
                                onCloseMenu()
                            }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.Percent,
                            contentDescription = "Porcentaje %",
                            accentColor = CalcGreen,
                            active = selectedStyle.numberFormat == CellNumberFormat.PERCENT,
                            onClick = {
                                updateSelectedCellStyle {
                                    it.copy(
                                        numberFormat = if (it.numberFormat == CellNumberFormat.PERCENT) CellNumberFormat.GENERAL else CellNumberFormat.PERCENT,
                                        align = TextAlignOption.RIGHT
                                    )
                                }
                                onCloseMenu()
                            }
                        )
                        RibbonPillButton(
                            label = ".0+",
                            accentColor = CalcGreen,
                            onClick = {
                                updateSelectedCellStyle {
                                    it.copy(
                                        numberFormat = if (it.numberFormat == CellNumberFormat.GENERAL) CellNumberFormat.NUMBER else it.numberFormat,
                                        decimals = (it.decimals + 1).coerceAtMost(6)
                                    )
                                }
                                onCloseMenu()
                            }
                        )
                        RibbonPillButton(
                            label = ".0-",
                            accentColor = CalcGreen,
                            onClick = {
                                updateSelectedCellStyle {
                                    it.copy(
                                        numberFormat = if (it.numberFormat == CellNumberFormat.GENERAL) CellNumberFormat.NUMBER else it.numberFormat,
                                        decimals = (it.decimals - 1).coerceAtLeast(0)
                                    )
                                }
                                onCloseMenu()
                            }
                        )
                    }

                    RibbonGroup("Cálculo y Orden", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.Functions,
                            label = "Autosuma",
                            accentColor = CalcGreen,
                            testTag = "calc_autosum_btn",
                            onClick = { insertAutoSum(); onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.AutoAwesome,
                            label = "Asistente IA",
                            accentColor = CalcGreen,
                            testTag = "calc_ai_ribbon_btn",
                            onClick = { showCalcAiDialog = true; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.ArrowUpward,
                            label = "A-Z",
                            accentColor = CalcGreen,
                            onClick = { sortActiveColumn(ascending = true); onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.ArrowDownward,
                            label = "Z-A",
                            accentColor = CalcGreen,
                            onClick = { sortActiveColumn(ascending = false); onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.FilterAlt,
                            label = "Filtro",
                            accentColor = CalcGreen,
                            active = activeSheet.autoFilterEnabled,
                            onClick = {
                                updateActiveSheet { it.copy(autoFilterEnabled = !it.autoFilterEnabled) }
                                onCloseMenu()
                            }
                        )
                    }
                }

                2 -> { // INSERTAR
                    RibbonGroup("Tablas y Gráficos") {
                        RibbonActionButton(
                            icon = Icons.Filled.PivotTableChart,
                            label = "Dinámica",
                            accentColor = CalcGreen,
                            testTag = "calc_insert_pivot",
                            onClick = { generatePivotTableSheet(); onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.BarChart,
                            label = "Barras",
                            accentColor = CalcGreen,
                            active = activeSheet.chart?.type == CalcChartType.BAR,
                            testTag = "calc_chart_bar",
                            onClick = {
                                updateActiveSheet {
                                    it.copy(
                                        chart = CalcChartSpec(
                                            title = "Gráfico de barras (${it.name})",
                                            type = CalcChartType.BAR,
                                            labelColumn = 0,
                                            valueColumn = if (selectedCoord.col > 0) selectedCoord.col else 1
                                        )
                                    )
                                }
                                onCloseMenu()
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.AutoMirrored.Filled.ShowChart,
                            label = "Líneas",
                            accentColor = CalcGreen,
                            active = activeSheet.chart?.type == CalcChartType.LINE,
                            onClick = {
                                updateActiveSheet {
                                    it.copy(
                                        chart = CalcChartSpec(
                                            title = "Tendencia (${it.name})",
                                            type = CalcChartType.LINE,
                                            labelColumn = 0,
                                            valueColumn = if (selectedCoord.col > 0) selectedCoord.col else 1
                                        )
                                    )
                                }
                                onCloseMenu()
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.PieChart,
                            label = "Circular",
                            accentColor = CalcGreen,
                            active = activeSheet.chart?.type == CalcChartType.PIE,
                            onClick = {
                                updateActiveSheet {
                                    it.copy(
                                        chart = CalcChartSpec(
                                            title = "Distribución (${it.name})",
                                            type = CalcChartType.PIE,
                                            labelColumn = 0,
                                            valueColumn = if (selectedCoord.col > 0) selectedCoord.col else 1
                                        )
                                    )
                                }
                                onCloseMenu()
                            }
                        )
                    }
                    RibbonGroup("Elementos y Funciones", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.AddPhotoAlternate,
                            label = "Imagen",
                            accentColor = CalcGreen,
                            onClick = {
                                formulaDraft = "[Imagen adjunta]"
                                commitCellInput("[Imagen adjunta]")
                                onCloseMenu()
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Link,
                            label = "Enlace",
                            accentColor = CalcGreen,
                            onClick = { showLinkDialog = true; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.AddComment,
                            label = "Comentario",
                            accentColor = CalcGreen,
                            active = !selectedCell.comment.isNullOrBlank(),
                            onClick = { showCommentDialog = true; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Functions,
                            label = "Función fx",
                            accentColor = CalcGreen,
                            onClick = { showFunctionDialog = true; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.AutoAwesome,
                            label = "IA Fórmulas",
                            accentColor = CalcGreen,
                            onClick = { showCalcAiDialog = true; onCloseMenu() }
                        )
                    }
                }

                3 -> { // DATOS
                    RibbonGroup("Ordenar y Filtrar") {
                        RibbonActionButton(
                            icon = Icons.Filled.ArrowUpward,
                            label = "Orden A-Z",
                            accentColor = CalcGreen,
                            onClick = { sortActiveColumn(ascending = true); onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.ArrowDownward,
                            label = "Orden Z-A",
                            accentColor = CalcGreen,
                            onClick = { sortActiveColumn(ascending = false); onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.FilterAlt,
                            label = "Filtro auto",
                            accentColor = CalcGreen,
                            active = activeSheet.autoFilterEnabled,
                            onClick = {
                                updateActiveSheet { it.copy(autoFilterEnabled = !it.autoFilterEnabled) }
                                onCloseMenu()
                            }
                        )
                    }
                    RibbonGroup("Herramientas de datos", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.Rule,
                            label = "Validación",
                            accentColor = CalcGreen,
                            active = activeSheet.numericValidationCol == selectedCoord.col,
                            onClick = {
                                updateActiveSheet {
                                    it.copy(
                                        numericValidationCol = if (it.numericValidationCol == selectedCoord.col) null else selectedCoord.col
                                    )
                                }
                                onCloseMenu()
                            }
                        )
                        RibbonActionButton(
                            icon = if (activeSheet.groupedRowsCollapsed) Icons.Filled.UnfoldMore else Icons.Filled.UnfoldLess,
                            label = if (activeSheet.groupedRowsCollapsed) "Desagrupar" else "Agrupar",
                            accentColor = CalcGreen,
                            active = activeSheet.groupedRowsCollapsed,
                            onClick = {
                                updateActiveSheet { it.copy(groupedRowsCollapsed = !it.groupedRowsCollapsed) }
                                onCloseMenu()
                            }
                        )
                    }
                }
            }
        }

        // 3. Barra de fórmulas (A1 + fx + Σ + input + cancelar/confirmar)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = CalcGreen.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, CalcGreen.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = selectedCoord.toA1(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = CalcGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        onClick = { showFunctionDialog = true },
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Text(
                            text = "fx",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Italic,
                            fontSize = 13.sp,
                            color = CalcGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        onClick = { showCalcAiDialog = true },
                        shape = RoundedCornerShape(6.dp),
                        color = CalcGreen.copy(alpha = 0.14f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "IA Calc",
                                tint = CalcGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "IA",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = CalcGreen
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        BasicTextField(
                            value = formulaDraft,
                            onValueChange = {
                                formulaDraft = it
                                commitCellInput(it)
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontFamily = if (formulaDraft.startsWith("=")) JetBrainsMonoFontFamily else MaterialTheme.typography.bodyMedium.fontFamily,
                                fontSize = 13.sp
                            ),
                            cursorBrush = SolidColor(CalcGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calc_formula_input"),
                            decorationBox = { inner ->
                                if (formulaDraft.isEmpty()) {
                                    Text(
                                        "Escribe un valor o fórmula (=SUMA(B2:B10))…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                }
                                inner()
                            }
                        )
                    }
                    IconButton(
                        onClick = {
                            formulaDraft = ""
                            commitCellInput("")
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Borrar celda", modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = {
                            commitCellInput(formulaDraft)
                            selectedCoord = CellCoord((selectedCoord.row + 1).coerceAtMost(rowCount - 1), selectedCoord.col)
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = "Confirmar celda", tint = CalcGreen, modifier = Modifier.size(18.dp))
                    }
                }

                // Barra opcional de Filtro Automático
                if (activeSheet.autoFilterEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CalcGreen.copy(alpha = 0.08f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.FilterAlt, contentDescription = null, tint = CalcGreen, modifier = Modifier.size(16.dp))
                        BasicTextField(
                            value = activeSheet.activeFilterQuery,
                            onValueChange = { q -> updateActiveSheet { it.copy(activeFilterQuery = q) } },
                            singleLine = true,
                            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp),
                            cursorBrush = SolidColor(CalcGreen),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (activeSheet.activeFilterQuery.isEmpty()) {
                                    Text(
                                        "Filtrar filas por texto o valor…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                inner()
                            }
                        )
                        if (activeSheet.activeFilterQuery.isNotEmpty()) {
                            Text(
                                "Limpiar",
                                style = MaterialTheme.typography.labelSmall,
                                color = CalcGreen,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { updateActiveSheet { it.copy(activeFilterQuery = "") } }
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // 4. Área principal: Gráfico opcional + Cuadrícula 50x26 + Panel lateral derecho colapsable
        Box(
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
            Column(modifier = Modifier.fillMaxSize()) {
                // Tarjeta interactiva de Gráfico en Canvas si está activo
                activeSheet.chart?.let { chartSpec ->
                    CalcLiveChartCard(
                        sheet = activeSheet,
                        chartSpec = chartSpec,
                        onChangeType = { newType ->
                            updateActiveSheet { it.copy(chart = chartSpec.copy(type = newType)) }
                        },
                        onClose = { updateActiveSheet { it.copy(chart = null) } }
                    )
                }

                val cellWidth = (92f * zoomScale.coerceIn(0.5f, 3.0f)).dp
                val cellHeight = (30f * zoomScale.coerceIn(0.5f, 3.0f)).dp
                val rowHeaderWidth = (42f * zoomScale.coerceIn(0.75f, 1.8f)).dp

                // Cabecera fija de columnas A - Z
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerBg)
                ) {
                    Box(
                        modifier = Modifier
                            .width(rowHeaderWidth)
                            .height(28.dp)
                            .border(0.5.dp, gridLineColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (activeSheet.numericValidationCol != null) "✓" else "",
                            fontSize = 10.sp,
                            color = CalcGreen
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(horizontalScrollState)
                    ) {
                        for (c in 0 until colCount) {
                            val isSelectedCol = selectedCoord.col == c
                            val isValidatedCol = activeSheet.numericValidationCol == c
                            Box(
                                modifier = Modifier
                                    .width(cellWidth)
                                    .height(28.dp)
                                    .background(if (isSelectedCol) CalcGreen.copy(alpha = 0.18f) else headerBg)
                                    .border(0.5.dp, gridLineColor)
                                    .clickable { selectedCoord = CellCoord(selectedCoord.row, c) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = CellCoord.colIndexToLetter(c) + if (isValidatedCol) " #" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelectedCol) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isSelectedCol) CalcGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Filas 1 - 50 renderizadas con LazyColumn para rendimiento fluido
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("calc_grid_lazy_column")
                ) {
                    items(visibleRowIndices, key = { it }) { r ->
                        val isSelectedRow = selectedCoord.row == r
                        Row(modifier = Modifier.fillMaxWidth()) {
                            // Cabecera de número de fila
                            Box(
                                modifier = Modifier
                                    .width(rowHeaderWidth)
                                    .height(cellHeight)
                                    .background(if (isSelectedRow) CalcGreen.copy(alpha = 0.18f) else headerBg)
                                    .border(0.5.dp, gridLineColor)
                                    .clickable { selectedCoord = CellCoord(r, selectedCoord.col) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${r + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelectedRow) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelectedRow) CalcGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Celdas de la fila (sincronizadas horizontalmente con A - Z)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(horizontalScrollState)
                            ) {
                                for (c in 0 until colCount) {
                                    val coord = CellCoord(r, c)
                                    val cell = activeSheet.cells[coord]
                                    val isSelected = selectedCoord == coord
                                    val evaluated = if (cell != null && cell.rawInput.isNotEmpty()) {
                                        FormulaEngine.evaluateCell(activeSheet, coord)
                                    } else null

                                    val style = cell?.style ?: CellStyle()
                                    val validationError = activeSheet.numericValidationCol == c &&
                                        r > 0 &&
                                        cell != null &&
                                        cell.rawInput.isNotBlank() &&
                                        evaluated?.numericValue == null

                                    val cellBg = when {
                                        validationError -> ErrorRed.copy(alpha = 0.14f)
                                        style.backgroundColorHex != null -> parseHexColor(style.backgroundColorHex, Color.Transparent)
                                        style.isMergedHighlight -> CalcGreen.copy(alpha = 0.10f)
                                        else -> MaterialTheme.colorScheme.surfaceContainerLowest
                                    }
                                    val defaultTextColor = MaterialTheme.colorScheme.onSurface
                                    val cellTextColor = when {
                                        validationError || evaluated?.isError == true -> ErrorRed
                                        isDarkTheme && style.textColorHex.equals("#171C24", ignoreCase = true) -> defaultTextColor
                                        else -> parseHexColor(style.textColorHex, defaultTextColor)
                                    }
                                    val textAlign = when {
                                        style.align == TextAlignOption.CENTER -> TextAlign.Center
                                        style.align == TextAlignOption.RIGHT -> TextAlign.End
                                        evaluated?.numericValue != null -> TextAlign.End
                                        else -> TextAlign.Start
                                    }
                                    val effectiveWidth = if (style.isMergedHighlight) cellWidth * 1.4f else cellWidth

                                    Box(
                                        modifier = Modifier
                                            .width(effectiveWidth)
                                            .height(if (style.wrapText) cellHeight * 1.5f else cellHeight)
                                            .background(cellBg)
                                            .border(
                                                width = when {
                                                    isSelected -> 2.dp
                                                    style.hasBorder -> 1.2.dp
                                                    else -> 0.5.dp
                                                },
                                                color = when {
                                                    isSelected -> CalcGreen
                                                    style.hasBorder -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                                    else -> gridLineColor
                                                }
                                            )
                                            .clickable { selectedCoord = coord }
                                            .padding(horizontal = 5.dp, vertical = 2.dp),
                                        contentAlignment = when (textAlign) {
                                            TextAlign.Center -> Alignment.Center
                                            TextAlign.End -> Alignment.CenterEnd
                                            else -> Alignment.CenterStart
                                        }
                                    ) {
                                        if (evaluated != null) {
                                            Text(
                                                text = evaluated.displayValue,
                                                fontSize = (style.fontSizeSp * zoomScale.coerceIn(0.5f, 3.0f)).sp,
                                                fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal,
                                                fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
                                                textDecoration = if (style.underline) TextDecoration.Underline else TextDecoration.None,
                                                color = cellTextColor,
                                                textAlign = textAlign,
                                                maxLines = if (style.wrapText) 3 else 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        // Triángulo verde en esquina superior derecha si tiene comentario
                                        if (!cell?.comment.isNullOrBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(6.dp)
                                                    .background(CalcGreen, RoundedCornerShape(1.dp))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Panel lateral derecho colapsable
            androidx.compose.animation.AnimatedVisibility(
                visible = sidebarOpen,
                enter = slideInHorizontally { it },
                exit = slideOutHorizontally { it },
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                OfficeSidebarPanel(
                    accentColor = CalcGreen,
                    onClose = { sidebarOpen = false },
                    propertiesContent = {
                        SidebarSectionHeader("Celda activa: ${selectedCoord.toA1()}", CalcGreen)
                        Text(
                            text = "Contenido: ${selectedCell.rawInput.ifBlank { "(vacía)" }}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (!selectedCell.comment.isNullOrBlank()) {
                            Text(
                                text = "Comentario: ${selectedCell.comment}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CalcGreen
                            )
                        }
                        HorizontalDivider()
                        SidebarSectionHeader("Formato numérico", CalcGreen)
                        CellNumberFormat.entries.forEach { fmt ->
                            RibbonPillButton(
                                label = fmt.spanishLabel,
                                accentColor = CalcGreen,
                                active = selectedStyle.numberFormat == fmt,
                                onClick = { updateSelectedCellStyle { it.copy(numberFormat = fmt) } }
                            )
                        }
                        HorizontalDivider()
                        SidebarSectionHeader("Validación y filtro", CalcGreen)
                        Text(
                            text = "Filtro automático: ${if (activeSheet.autoFilterEnabled) "Activo" else "Inactivo"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Columna validada: ${activeSheet.numericValidationCol?.let { CellCoord.colIndexToLetter(it) } ?: "Ninguna"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    stylesContent = {
                        SidebarSectionHeader("Estilos rápidos de celda", CalcGreen)
                        val presets = listOf(
                            "Encabezado verde" to CellStyle(bold = true, backgroundColorHex = "#E0F5E9", textColorHex = "#107C41", hasBorder = true),
                            "Total destacado" to CellStyle(bold = true, backgroundColorHex = "#E3F0FF", textColorHex = "#0066CC", align = TextAlignOption.RIGHT, hasBorder = true),
                            "Nota amarilla" to CellStyle(italic = true, backgroundColorHex = "#FEF08A", textColorHex = "#171C24"),
                            "Alerta roja" to CellStyle(bold = true, backgroundColorHex = "#FEE2E2", textColorHex = "#B91C1C"),
                            "Restablecer normal" to CellStyle()
                        )
                        presets.forEach { (name, presetStyle) ->
                            Surface(
                                onClick = { updateSelectedCellStyle { presetStyle } },
                                shape = RoundedCornerShape(8.dp),
                                color = parseHexColor(presetStyle.backgroundColorHex, MaterialTheme.colorScheme.surfaceContainerLow),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = name,
                                    color = parseHexColor(presetStyle.textColorHex, MaterialTheme.colorScheme.onSurface),
                                    fontWeight = if (presetStyle.bold) FontWeight.Bold else FontWeight.Medium,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    },
                    navigatorContent = {
                        SidebarSectionHeader("Hojas (${workbook.sheets.size})", CalcGreen)
                        workbook.sheets.forEachIndexed { idx, s ->
                            Surface(
                                onClick = { onUpdateWorkbook(workbook.copy(activeSheetIndex = idx)) },
                                shape = RoundedCornerShape(6.dp),
                                color = if (idx == activeSheetIdx) CalcGreen.copy(alpha = 0.14f) else Color.Transparent,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "• ${s.name} (${s.cells.size} celdas)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (idx == activeSheetIdx) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                        HorizontalDivider()
                        val formulas = activeSheet.cells.entries.filter { it.value.rawInput.startsWith("=") }
                        SidebarSectionHeader("Fórmulas (${formulas.size})", CalcGreen)
                        if (formulas.isEmpty()) {
                            Text("Sin fórmulas en esta hoja.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            formulas.take(12).forEach { (coord, cell) ->
                                Text(
                                    text = "${coord.toA1()}: ${cell.rawInput}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedCoord = coord }
                                        .padding(vertical = 3.dp)
                                )
                            }
                        }
                    }
                )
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
                accentColor = CalcGreen,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )
        }

        // 5. Pestañas de hojas abajo (Hoja 1, Hoja 2, +)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    workbook.sheets.forEachIndexed { idx, sheet ->
                        val active = idx == activeSheetIdx
                        Surface(
                            onClick = {
                                if (active) showRenameSheetDialog = true
                                else onUpdateWorkbook(workbook.copy(activeSheetIndex = idx))
                            },
                            shape = RoundedCornerShape(6.dp),
                            color = if (active) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent,
                            border = BorderStroke(
                                1.dp,
                                if (active) CalcGreen else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("calc_sheet_tab_$idx")
                        ) {
                            Text(
                                text = sheet.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) CalcGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            val nextIdx = workbook.sheets.size + 1
                            val newSheet = CalcSheet(name = "Hoja $nextIdx", rowCount = 50, colCount = 26)
                            onUpdateWorkbook(
                                workbook.copy(
                                    sheets = workbook.sheets + newSheet,
                                    activeSheetIndex = workbook.sheets.size
                                )
                            )
                        },
                        shape = RoundedCornerShape(6.dp),
                        color = CalcGreen.copy(alpha = 0.14f),
                        modifier = Modifier.testTag("calc_add_sheet_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Añadir hoja", tint = CalcGreen, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }

        // 6. Barra de estado inferior con zoom (50% - 300%)
        OfficeStatusBarWithZoom(
            statusText = "$columnStats • ${activeSheet.name} • .${entity.formatExtension.uppercase()}",
            accentColor = CalcGreen,
            zoomPercent = zoomPercent,
            onZoomChange = {
                showZoomHud = true
                onZoomChange(it)
            }
        )
    }

    // ==================== DIÁLOGOS DE CALC ====================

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
            onDismissRequest = { showFunctionDialog = false },
            title = { Text("Insertar función (fx)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    functions.forEach { (tpl, desc) ->
                        Surface(
                            onClick = {
                                formulaDraft = tpl
                                commitCellInput(tpl)
                                showFunctionDialog = false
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
            confirmButton = { TextButton(onClick = { showFunctionDialog = false }) { Text("Cerrar") } }
        )
    }

    if (showCommentDialog) {
        var note by remember(selectedCell.comment) { mutableStateOf(selectedCell.comment.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showCommentDialog = false },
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
                        updateActiveSheet { sheet ->
                            val current = sheet.cells[selectedCoord] ?: CalcCell()
                            val updated = sheet.cells.toMutableMap()
                            updated[selectedCoord] = current.copy(comment = note.trim().ifEmpty { null })
                            sheet.copy(cells = updated)
                        }
                        showCommentDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CalcGreen)
                ) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { showCommentDialog = false }) { Text("Cancelar") } }
        )
    }

    if (showLinkDialog) {
        var url by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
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
                        formulaDraft = url
                        commitCellInput(url)
                        updateSelectedCellStyle { it.copy(textColorHex = "#0066CC", underline = true) }
                        showLinkDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CalcGreen)
                ) { Text("Insertar") }
            },
            dismissButton = { TextButton(onClick = { showLinkDialog = false }) { Text("Cancelar") } }
        )
    }

    if (showCalcAiDialog) {
        CalcAiAssistantDialog(
            selectedCellRef = selectedCoord.toA1(),
            sheetSummary = buildSheetSummaryForAi(),
            onDismiss = { showCalcAiDialog = false },
            onInsertFormula = { formula ->
                showCalcAiDialog = false
                formulaDraft = formula
                commitCellInput(formula)
                onMessage("Fórmula insertada en ${selectedCoord.toA1()}")
            }
        )
    }

    if (showRenameSheetDialog) {
        var name by remember(activeSheet.name) { mutableStateOf(activeSheet.name) }
        AlertDialog(
            onDismissRequest = { showRenameSheetDialog = false },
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
                            updateActiveSheet { it.copy(name = name.trim()) }
                        }
                        showRenameSheetDialog = false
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
                            showRenameSheetDialog = false
                        }
                    ) { Text("Eliminar hoja", color = ErrorRed) }
                } else {
                    TextButton(onClick = { showRenameSheetDialog = false }) { Text("Cancelar") }
                }
            }
        )
    }
}

/**
 * Tarjeta interactiva con gráfico nativo en Canvas (Barras, Líneas o Circular) alimentado en vivo por la hoja.
 */
@Composable
private fun CalcLiveChartCard(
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
                            text = "$label (${String.format(Locale("es", "ES"), "%.0f", value)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
