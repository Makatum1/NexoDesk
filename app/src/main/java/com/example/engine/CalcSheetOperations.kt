package com.example.engine

import com.example.model.CalcCell
import com.example.model.CalcSheet
import com.example.model.CellCoord

/**
 * Análisis previo al eliminar una fila o columna en Calc.
 */
data class CalcDeleteImpact(
    val canDelete: Boolean,
    val hasData: Boolean,
    val adjustedFormulaCells: List<CellCoord>,
    val brokenOrUnsafeFormulaCells: List<CellCoord>
)

/**
 * Resultado de una operación estructural sobre filas o columnas de [CalcSheet].
 */
data class CalcStructuralEditResult(
    val sheet: CalcSheet,
    val newSelectedCoord: CellCoord,
    val adjustedFormulasCount: Int = 0,
    val brokenFormulasCount: Int = 0
)

/**
 * Motor puro de inserción y eliminación de filas y columnas en Calc,
 * con desplazamiento compacto de celdas y actualización segura de referencias en fórmulas.
 */
object CalcSheetOperations {

    private val RANGE_OR_CELL_TOKEN_REGEX = Regex(
        """("([^"\\]|\\.)*")|([A-Za-zÁÉÍÓÚÜÑáéíóúüñ0-9_]+!)?(\$?[A-Za-z]{1,3}\$?[1-9][0-9]*)(:\$?[A-Za-z]{1,3}\$?[1-9][0-9]*)?"""
    )
    private val CELL_REF_REGEX = Regex("""^(\$?)([A-Za-z]{1,3})(\$?)([1-9][0-9]*)$""")
    private val UNSAFE_DYNAMIC_FORMULA_REGEX = Regex("""\b(INDIRECTO|INDIRECT|DESREF|OFFSET)\b""", RegexOption.IGNORE_CASE)

    fun hasRowData(sheet: CalcSheet, rowIndex: Int): Boolean {
        return sheet.cells.any { (coord, cell) ->
            coord.row == rowIndex && (!cell.rawInput.isBlank() || !cell.comment.isNullOrBlank())
        }
    }

    fun hasColumnData(sheet: CalcSheet, colIndex: Int): Boolean {
        return sheet.cells.any { (coord, cell) ->
            coord.col == colIndex && (!cell.rawInput.isBlank() || !cell.comment.isNullOrBlank())
        }
    }

    fun insertRowAbove(sheet: CalcSheet, rowIndex: Int, selectedCol: Int): CalcStructuralEditResult {
        val targetRow = rowIndex.coerceIn(0, sheet.rowCount)
        return insertRowAt(sheet, targetRow, selectedCoord = CellCoord(targetRow, selectedCol))
    }

    fun insertRowBelow(sheet: CalcSheet, rowIndex: Int, selectedCol: Int): CalcStructuralEditResult {
        val targetRow = (rowIndex + 1).coerceIn(0, sheet.rowCount)
        return insertRowAt(sheet, targetRow, selectedCoord = CellCoord(targetRow, selectedCol))
    }

    fun insertColumnLeft(sheet: CalcSheet, colIndex: Int, selectedRow: Int): CalcStructuralEditResult {
        val targetCol = colIndex.coerceIn(0, sheet.colCount)
        return insertColumnAt(sheet, targetCol, selectedCoord = CellCoord(selectedRow, targetCol))
    }

    fun insertColumnRight(sheet: CalcSheet, colIndex: Int, selectedRow: Int): CalcStructuralEditResult {
        val targetCol = (colIndex + 1).coerceIn(0, sheet.colCount)
        return insertColumnAt(sheet, targetCol, selectedCoord = CellCoord(selectedRow, targetCol))
    }

    fun analyzeDeleteRow(sheet: CalcSheet, rowIndex: Int): CalcDeleteImpact {
        if (sheet.rowCount <= 1 || rowIndex !in 0 until sheet.rowCount) {
            return CalcDeleteImpact(
                canDelete = false,
                hasData = false,
                adjustedFormulaCells = emptyList(),
                brokenOrUnsafeFormulaCells = emptyList()
            )
        }
        val adjusted = mutableListOf<CellCoord>()
        val broken = mutableListOf<CellCoord>()
        sheet.cells.forEach { (coord, cell) ->
            if (coord.row != rowIndex && cell.rawInput.trimStart().startsWith("=")) {
                val res = rewriteFormulaOnRowDelete(cell.rawInput, rowIndex)
                if (res.hasUnsafeOrBroken) {
                    broken += coord
                } else if (res.changed) {
                    adjusted += coord
                }
            }
        }
        return CalcDeleteImpact(
            canDelete = true,
            hasData = hasRowData(sheet, rowIndex),
            adjustedFormulaCells = adjusted.sortedWith(compareBy({ it.row }, { it.col })),
            brokenOrUnsafeFormulaCells = broken.sortedWith(compareBy({ it.row }, { it.col }))
        )
    }

    fun analyzeDeleteColumn(sheet: CalcSheet, colIndex: Int): CalcDeleteImpact {
        if (sheet.colCount <= 1 || colIndex !in 0 until sheet.colCount) {
            return CalcDeleteImpact(
                canDelete = false,
                hasData = false,
                adjustedFormulaCells = emptyList(),
                brokenOrUnsafeFormulaCells = emptyList()
            )
        }
        val adjusted = mutableListOf<CellCoord>()
        val broken = mutableListOf<CellCoord>()
        sheet.cells.forEach { (coord, cell) ->
            if (coord.col != colIndex && cell.rawInput.trimStart().startsWith("=")) {
                val res = rewriteFormulaOnColDelete(cell.rawInput, colIndex)
                if (res.hasUnsafeOrBroken) {
                    broken += coord
                } else if (res.changed) {
                    adjusted += coord
                }
            }
        }
        return CalcDeleteImpact(
            canDelete = true,
            hasData = hasColumnData(sheet, colIndex),
            adjustedFormulaCells = adjusted.sortedWith(compareBy({ it.row }, { it.col })),
            brokenOrUnsafeFormulaCells = broken.sortedWith(compareBy({ it.row }, { it.col }))
        )
    }

    fun deleteRow(sheet: CalcSheet, rowIndex: Int, selectedCol: Int): CalcStructuralEditResult? {
        if (sheet.rowCount <= 1 || rowIndex !in 0 until sheet.rowCount) return null

        val newCells = mutableMapOf<CellCoord, CalcCell>()
        var adjustedCount = 0
        var brokenCount = 0

        sheet.cells.forEach { (coord, cell) ->
            if (coord.row == rowIndex) return@forEach
            val destRow = if (coord.row > rowIndex) coord.row - 1 else coord.row
            val updatedCell = if (cell.rawInput.trimStart().startsWith("=")) {
                val rewrite = rewriteFormulaOnRowDelete(cell.rawInput, rowIndex)
                if (rewrite.hasUnsafeOrBroken) brokenCount++ else if (rewrite.changed) adjustedCount++
                cell.copy(rawInput = rewrite.formula)
            } else {
                cell
            }
            newCells[CellCoord(destRow, coord.col)] = updatedCell
        }

        val newRowCount = (sheet.rowCount - 1).coerceAtLeast(1)
        val newSelectedRow = rowIndex.coerceIn(0, newRowCount - 1)
        val newSelectedCol = selectedCol.coerceIn(0, (sheet.colCount - 1).coerceAtLeast(0))

        return CalcStructuralEditResult(
            sheet = sheet.copy(
                rowCount = newRowCount,
                cells = newCells
            ),
            newSelectedCoord = CellCoord(newSelectedRow, newSelectedCol),
            adjustedFormulasCount = adjustedCount,
            brokenFormulasCount = brokenCount
        )
    }

    fun deleteColumn(sheet: CalcSheet, colIndex: Int, selectedRow: Int): CalcStructuralEditResult? {
        if (sheet.colCount <= 1 || colIndex !in 0 until sheet.colCount) return null

        val newCells = mutableMapOf<CellCoord, CalcCell>()
        var adjustedCount = 0
        var brokenCount = 0

        sheet.cells.forEach { (coord, cell) ->
            if (coord.col == colIndex) return@forEach
            val destCol = if (coord.col > colIndex) coord.col - 1 else coord.col
            val updatedCell = if (cell.rawInput.trimStart().startsWith("=")) {
                val rewrite = rewriteFormulaOnColDelete(cell.rawInput, colIndex)
                if (rewrite.hasUnsafeOrBroken) brokenCount++ else if (rewrite.changed) adjustedCount++
                cell.copy(rawInput = rewrite.formula)
            } else {
                cell
            }
            newCells[CellCoord(coord.row, destCol)] = updatedCell
        }

        val newWidths = mutableMapOf<Int, Int>()
        sheet.columnWidthsDp.forEach { (c, w) ->
            when {
                c < colIndex -> newWidths[c] = w
                c > colIndex -> newWidths[c - 1] = w
            }
        }
        val newValidationCol = when (val v = sheet.numericValidationCol) {
            null -> null
            colIndex -> null
            else -> if (v > colIndex) v - 1 else v
        }
        val newColCount = (sheet.colCount - 1).coerceAtLeast(1)
        val newChart = sheet.chart?.let { ch ->
            ch.copy(
                labelColumn = shiftColIndexOnDelete(ch.labelColumn, colIndex, newColCount),
                valueColumn = shiftColIndexOnDelete(ch.valueColumn, colIndex, newColCount)
            )
        }
        val newSelectedRow = selectedRow.coerceIn(0, (sheet.rowCount - 1).coerceAtLeast(0))
        val newSelectedCol = colIndex.coerceIn(0, newColCount - 1)

        return CalcStructuralEditResult(
            sheet = sheet.copy(
                colCount = newColCount,
                cells = newCells,
                columnWidthsDp = newWidths,
                numericValidationCol = newValidationCol,
                chart = newChart
            ),
            newSelectedCoord = CellCoord(newSelectedRow, newSelectedCol),
            adjustedFormulasCount = adjustedCount,
            brokenFormulasCount = brokenCount
        )
    }

    private fun insertRowAt(sheet: CalcSheet, insertAt: Int, selectedCoord: CellCoord): CalcStructuralEditResult {
        val newCells = mutableMapOf<CellCoord, CalcCell>()
        var adjustedCount = 0

        sheet.cells.forEach { (coord, cell) ->
            val destRow = if (coord.row >= insertAt) coord.row + 1 else coord.row
            val updatedCell = if (cell.rawInput.trimStart().startsWith("=")) {
                val rewrite = rewriteFormulaOnRowInsert(cell.rawInput, insertAt)
                if (rewrite.changed) adjustedCount++
                cell.copy(rawInput = rewrite.formula)
            } else {
                cell
            }
            newCells[CellCoord(destRow, coord.col)] = updatedCell
        }

        val newRowCount = sheet.rowCount + 1
        return CalcStructuralEditResult(
            sheet = sheet.copy(
                rowCount = newRowCount,
                cells = newCells
            ),
            newSelectedCoord = CellCoord(
                selectedCoord.row.coerceIn(0, newRowCount - 1),
                selectedCoord.col.coerceIn(0, (sheet.colCount - 1).coerceAtLeast(0))
            ),
            adjustedFormulasCount = adjustedCount
        )
    }

    private fun insertColumnAt(sheet: CalcSheet, insertAt: Int, selectedCoord: CellCoord): CalcStructuralEditResult {
        val newCells = mutableMapOf<CellCoord, CalcCell>()
        var adjustedCount = 0

        sheet.cells.forEach { (coord, cell) ->
            val destCol = if (coord.col >= insertAt) coord.col + 1 else coord.col
            val updatedCell = if (cell.rawInput.trimStart().startsWith("=")) {
                val rewrite = rewriteFormulaOnColInsert(cell.rawInput, insertAt)
                if (rewrite.changed) adjustedCount++
                cell.copy(rawInput = rewrite.formula)
            } else {
                cell
            }
            newCells[CellCoord(coord.row, destCol)] = updatedCell
        }

        val newWidths = sheet.columnWidthsDp.entries.associate { (c, w) ->
            (if (c >= insertAt) c + 1 else c) to w
        }
        val newValidationCol = sheet.numericValidationCol?.let { if (it >= insertAt) it + 1 else it }
        val newColCount = sheet.colCount + 1
        val newChart = sheet.chart?.let { ch ->
            ch.copy(
                labelColumn = if (ch.labelColumn >= insertAt) ch.labelColumn + 1 else ch.labelColumn,
                valueColumn = if (ch.valueColumn >= insertAt) ch.valueColumn + 1 else ch.valueColumn
            )
        }

        return CalcStructuralEditResult(
            sheet = sheet.copy(
                colCount = newColCount,
                cells = newCells,
                columnWidthsDp = newWidths,
                numericValidationCol = newValidationCol,
                chart = newChart
            ),
            newSelectedCoord = CellCoord(
                selectedCoord.row.coerceIn(0, (sheet.rowCount - 1).coerceAtLeast(0)),
                selectedCoord.col.coerceIn(0, newColCount - 1)
            ),
            adjustedFormulasCount = adjustedCount
        )
    }

    private fun shiftColIndexOnDelete(idx: Int, deletedCol: Int, newColCount: Int): Int {
        return when {
            idx == deletedCol -> idx.coerceIn(0, newColCount - 1)
            idx > deletedCol -> (idx - 1).coerceIn(0, newColCount - 1)
            else -> idx.coerceIn(0, newColCount - 1)
        }
    }

    private data class ParsedCellRef(
        val colAnchor: String,
        val col: Int,
        val rowAnchor: String,
        val row: Int
    ) {
        fun format(): String = "$colAnchor${CellCoord.colIndexToLetter(col)}$rowAnchor${row + 1}"
    }

    private data class FormulaRewriteResult(
        val formula: String,
        val changed: Boolean,
        val hasUnsafeOrBroken: Boolean
    )

    private fun parseCellRef(token: String): ParsedCellRef? {
        val m = CELL_REF_REGEX.matchEntire(token.trim()) ?: return null
        val colIdx = CellCoord.letterToColIndex(m.groupValues[2])
        val rowIdx = m.groupValues[4].toIntOrNull()?.minus(1) ?: return null
        if (colIdx < 0 || rowIdx < 0) return null
        return ParsedCellRef(
            colAnchor = m.groupValues[1],
            col = colIdx,
            rowAnchor = m.groupValues[3],
            row = rowIdx
        )
    }

    private fun rewriteFormulaOnRowInsert(formula: String, insertAt: Int): FormulaRewriteResult {
        var changed = false
        val rewritten = RANGE_OR_CELL_TOKEN_REGEX.replace(formula) { match ->
            val stringLit = match.groupValues[1]
            val crossSheetPrefix = match.groupValues[3]
            if (stringLit.isNotEmpty() || crossSheetPrefix.isNotEmpty()) return@replace match.value

            val leftRef = parseCellRef(match.groupValues[4]) ?: return@replace match.value
            val rightRaw = match.groupValues[5].removePrefix(":")
            if (rightRaw.isEmpty()) {
                if (leftRef.row >= insertAt) {
                    changed = true
                    leftRef.copy(row = leftRef.row + 1).format()
                } else match.value
            } else {
                val rightRef = parseCellRef(rightRaw) ?: return@replace match.value
                val newLeft = if (leftRef.row >= insertAt) leftRef.copy(row = leftRef.row + 1) else leftRef
                val newRight = if (rightRef.row >= insertAt) rightRef.copy(row = rightRef.row + 1) else rightRef
                if (newLeft != leftRef || newRight != rightRef) changed = true
                "${newLeft.format()}:${newRight.format()}"
            }
        }
        return FormulaRewriteResult(rewritten, changed, hasUnsafeOrBroken = false)
    }

    private fun rewriteFormulaOnColInsert(formula: String, insertAt: Int): FormulaRewriteResult {
        var changed = false
        val rewritten = RANGE_OR_CELL_TOKEN_REGEX.replace(formula) { match ->
            val stringLit = match.groupValues[1]
            val crossSheetPrefix = match.groupValues[3]
            if (stringLit.isNotEmpty() || crossSheetPrefix.isNotEmpty()) return@replace match.value

            val leftRef = parseCellRef(match.groupValues[4]) ?: return@replace match.value
            val rightRaw = match.groupValues[5].removePrefix(":")
            if (rightRaw.isEmpty()) {
                if (leftRef.col >= insertAt) {
                    changed = true
                    leftRef.copy(col = leftRef.col + 1).format()
                } else match.value
            } else {
                val rightRef = parseCellRef(rightRaw) ?: return@replace match.value
                val newLeft = if (leftRef.col >= insertAt) leftRef.copy(col = leftRef.col + 1) else leftRef
                val newRight = if (rightRef.col >= insertAt) rightRef.copy(col = rightRef.col + 1) else rightRef
                if (newLeft != leftRef || newRight != rightRef) changed = true
                "${newLeft.format()}:${newRight.format()}"
            }
        }
        return FormulaRewriteResult(rewritten, changed, hasUnsafeOrBroken = false)
    }

    private fun rewriteFormulaOnRowDelete(formula: String, deleteRow: Int): FormulaRewriteResult {
        var changed = false
        var unsafe = UNSAFE_DYNAMIC_FORMULA_REGEX.containsMatchIn(formula)
        val rewritten = RANGE_OR_CELL_TOKEN_REGEX.replace(formula) { match ->
            val stringLit = match.groupValues[1]
            val crossSheetPrefix = match.groupValues[3]
            if (stringLit.isNotEmpty() || crossSheetPrefix.isNotEmpty()) return@replace match.value

            val leftRef = parseCellRef(match.groupValues[4]) ?: return@replace match.value
            val rightRaw = match.groupValues[5].removePrefix(":")
            if (rightRaw.isEmpty()) {
                when {
                    leftRef.row == deleteRow -> {
                        changed = true
                        unsafe = true
                        "#¡REF!"
                    }
                    leftRef.row > deleteRow -> {
                        changed = true
                        leftRef.copy(row = leftRef.row - 1).format()
                    }
                    else -> match.value
                }
            } else {
                val rightRef = parseCellRef(rightRaw) ?: return@replace match.value
                val minR = minOf(leftRef.row, rightRef.row)
                val maxR = maxOf(leftRef.row, rightRef.row)
                when {
                    minR == deleteRow && maxR == deleteRow -> {
                        changed = true
                        unsafe = true
                        "#¡REF!"
                    }
                    maxR < deleteRow -> match.value
                    minR > deleteRow -> {
                        changed = true
                        "${leftRef.copy(row = leftRef.row - 1).format()}:${rightRef.copy(row = rightRef.row - 1).format()}"
                    }
                    else -> {
                        // La fila eliminada forma parte de un rango multi-fila; el rango se contrae
                        changed = true
                        val newLeftRow = if (leftRef.row > deleteRow) leftRef.row - 1 else leftRef.row
                        val newRightRow = when {
                            rightRef.row == deleteRow -> (deleteRow - 1).coerceAtLeast(minR)
                            rightRef.row > deleteRow -> rightRef.row - 1
                            else -> rightRef.row
                        }
                        val adjustedLeftRow = if (leftRef.row == deleteRow) deleteRow.coerceAtMost(maxR - 1) else newLeftRow
                        "${leftRef.copy(row = adjustedLeftRow).format()}:${rightRef.copy(row = newRightRow).format()}"
                    }
                }
            }
        }
        return FormulaRewriteResult(rewritten, changed, unsafe)
    }

    private fun rewriteFormulaOnColDelete(formula: String, deleteCol: Int): FormulaRewriteResult {
        var changed = false
        var unsafe = UNSAFE_DYNAMIC_FORMULA_REGEX.containsMatchIn(formula)
        val rewritten = RANGE_OR_CELL_TOKEN_REGEX.replace(formula) { match ->
            val stringLit = match.groupValues[1]
            val crossSheetPrefix = match.groupValues[3]
            if (stringLit.isNotEmpty() || crossSheetPrefix.isNotEmpty()) return@replace match.value

            val leftRef = parseCellRef(match.groupValues[4]) ?: return@replace match.value
            val rightRaw = match.groupValues[5].removePrefix(":")
            if (rightRaw.isEmpty()) {
                when {
                    leftRef.col == deleteCol -> {
                        changed = true
                        unsafe = true
                        "#¡REF!"
                    }
                    leftRef.col > deleteCol -> {
                        changed = true
                        leftRef.copy(col = leftRef.col - 1).format()
                    }
                    else -> match.value
                }
            } else {
                val rightRef = parseCellRef(rightRaw) ?: return@replace match.value
                val minC = minOf(leftRef.col, rightRef.col)
                val maxC = maxOf(leftRef.col, rightRef.col)
                when {
                    minC == deleteCol && maxC == deleteCol -> {
                        changed = true
                        unsafe = true
                        "#¡REF!"
                    }
                    maxC < deleteCol -> match.value
                    minC > deleteCol -> {
                        changed = true
                        "${leftRef.copy(col = leftRef.col - 1).format()}:${rightRef.copy(col = rightRef.col - 1).format()}"
                    }
                    else -> {
                        changed = true
                        val newLeftCol = if (leftRef.col > deleteCol) leftRef.col - 1 else leftRef.col
                        val newRightCol = when {
                            rightRef.col == deleteCol -> (deleteCol - 1).coerceAtLeast(minC)
                            rightRef.col > deleteCol -> rightRef.col - 1
                            else -> rightRef.col
                        }
                        val adjustedLeftCol = if (leftRef.col == deleteCol) deleteCol.coerceAtMost(maxC - 1) else newLeftCol
                        "${leftRef.copy(col = adjustedLeftCol).format()}:${rightRef.copy(col = newRightCol).format()}"
                    }
                }
            }
        }
        return FormulaRewriteResult(rewritten, changed, unsafe)
    }
}
