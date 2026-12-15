package com.example.engine

import com.example.model.CalcSheet
import com.example.model.CellCoord
import com.example.model.CellNumberFormat
import com.example.model.EsFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.round

object FormulaEngine {

    data class EvalResult(
        val displayValue: String,
        val numericValue: Double? = null,
        val isError: Boolean = false
    )

    fun evaluateCell(
        sheet: CalcSheet,
        coord: CellCoord,
        visited: Set<CellCoord> = emptySet()
    ): EvalResult {
        val cell = sheet.cells[coord] ?: return EvalResult("")
        val raw = cell.rawInput.trim()
        if (raw.isEmpty()) return EvalResult("")

        if (!raw.startsWith("=")) {
            val num = parseNumber(raw)
            return if (num != null) {
                EvalResult(formatNumber(num, cell.style.numberFormat, cell.style.decimals), num)
            } else {
                EvalResult(raw, null)
            }
        }

        if (coord in visited) {
            return EvalResult("#REF!", null, isError = true)
        }

        return try {
            val expr = raw.substring(1).trim()
            val value = evaluateExpression(expr, sheet, visited + coord)
            when (value) {
                is Double -> {
                    if (value.isNaN() || value.isInfinite()) {
                        EvalResult("#¡DIV/0!", null, isError = true)
                    } else {
                        EvalResult(formatNumber(value, cell.style.numberFormat, cell.style.decimals), value)
                    }
                }
                is String -> EvalResult(value, parseNumber(value))
                is Boolean -> EvalResult(if (value) "VERDADERO" else "FALSO", if (value) 1.0 else 0.0)
                else -> EvalResult("", null)
            }
        } catch (_: ArithmeticException) {
            EvalResult("#¡DIV/0!", null, isError = true)
        } catch (_: Exception) {
            EvalResult("#¡ERROR!", null, isError = true)
        }
    }

    fun formatNumber(value: Double, format: CellNumberFormat, decimals: Int = 2): String {
        val clean = if (abs(value) < 1e-12) 0.0 else value
        val dec = decimals.coerceIn(0, 6)
        return when (format) {
            CellNumberFormat.GENERAL -> {
                if (clean == clean.toLong().toDouble() && abs(clean) < 1e12) {
                    EsFormat.formatNumber(clean, decimals = 0, fixedDecimals = false)
                } else {
                    EsFormat.formatNumber(clean, decimals = 2, fixedDecimals = false)
                }
            }
            CellNumberFormat.NUMBER -> EsFormat.formatNumber(clean, decimals = dec, fixedDecimals = true)
            CellNumberFormat.CURRENCY -> EsFormat.formatCurrency(clean, decimals = dec)
            CellNumberFormat.PERCENT -> EsFormat.formatPercent(clean, decimals = dec.coerceAtMost(3), fixedDecimals = false)
        }
    }

    fun parseNumber(raw: String): Double? = EsFormat.parseNumber(raw)

    private fun evaluateExpression(
        expr: String,
        sheet: CalcSheet,
        visited: Set<CellCoord>
    ): Any {
        val parser = ExprParser(expr, sheet, visited)
        return parser.parseComparison()
    }

    private fun expandRange(rangeStr: String, sheet: CalcSheet, visited: Set<CellCoord>): List<Double> {
        val parts = rangeStr.split(":")
        if (parts.size != 2) return emptyList()
        val start = CellCoord.parseA1(parts[0]) ?: return emptyList()
        val end = CellCoord.parseA1(parts[1]) ?: return emptyList()
        val rMin = minOf(start.row, end.row)
        val rMax = maxOf(start.row, end.row)
        val cMin = minOf(start.col, end.col)
        val cMax = maxOf(start.col, end.col)
        val nums = mutableListOf<Double>()
        for (r in rMin..rMax) {
            for (c in cMin..cMax) {
                val res = evaluateCell(sheet, CellCoord(r, c), visited)
                if (res.numericValue != null) {
                    nums.add(res.numericValue)
                }
            }
        }
        return nums
    }

    private fun toDouble(v: Any): Double = when (v) {
        is Double -> v
        is Boolean -> if (v) 1.0 else 0.0
        is String -> parseNumber(v) ?: 0.0
        else -> 0.0
    }

    private fun toBoolean(v: Any): Boolean = when (v) {
        is Boolean -> v
        is Double -> abs(v) > 1e-12
        is String -> v.equals("VERDADERO", ignoreCase = true) || v.equals("TRUE", ignoreCase = true)
        else -> false
    }

    private class ExprParser(
        private val input: String,
        private val sheet: CalcSheet,
        private val visited: Set<CellCoord>
    ) {
        private var pos = 0

        private fun skipWs() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }

        private fun peek(): Char? = input.getOrNull(pos)

        fun parseComparison(): Any {
            val left = parseAddSub()
            skipWs()
            val op = when {
                input.startsWith(">=", pos) -> { pos += 2; ">=" }
                input.startsWith("<=", pos) -> { pos += 2; "<=" }
                input.startsWith("<>", pos) -> { pos += 2; "<>" }
                input.startsWith("!=", pos) -> { pos += 2; "<>" }
                peek() == '=' -> { pos++; "=" }
                peek() == '>' -> { pos++; ">" }
                peek() == '<' -> { pos++; "<" }
                else -> return left
            }
            val right = parseAddSub()
            val ln = toDouble(left)
            val rn = toDouble(right)
            return when (op) {
                "=" -> if (left is String && right is String) left.equals(right, ignoreCase = true) else abs(ln - rn) < 1e-9
                "<>" -> if (left is String && right is String) !left.equals(right, ignoreCase = true) else abs(ln - rn) >= 1e-9
                ">" -> ln > rn
                "<" -> ln < rn
                ">=" -> ln >= rn
                "<=" -> ln <= rn
                else -> false
            }
        }

        private fun parseAddSub(): Any {
            var left = parseMulDiv()
            while (true) {
                skipWs()
                when (peek()) {
                    '+' -> {
                        pos++
                        val right = parseMulDiv()
                        left = toDouble(left) + toDouble(right)
                    }
                    '-' -> {
                        pos++
                        val right = parseMulDiv()
                        left = toDouble(left) - toDouble(right)
                    }
                    '&' -> {
                        pos++
                        val right = parseMulDiv()
                        left = left.toString() + right.toString()
                    }
                    else -> return left
                }
            }
        }

        private fun parseMulDiv(): Any {
            var left = parsePower()
            while (true) {
                skipWs()
                when (peek()) {
                    '*' -> {
                        pos++
                        val right = parsePower()
                        left = toDouble(left) * toDouble(right)
                    }
                    '/' -> {
                        pos++
                        val right = parsePower()
                        val d = toDouble(right)
                        if (abs(d) < 1e-12) throw ArithmeticException("Division by zero")
                        left = toDouble(left) / d
                    }
                    else -> return left
                }
            }
        }

        private fun parsePower(): Any {
            var base = parseUnary()
            skipWs()
            if (peek() == '^') {
                pos++
                val exp = parseUnary()
                base = toDouble(base).pow(toDouble(exp))
            }
            return base
        }

        private fun parseUnary(): Any {
            skipWs()
            return when (peek()) {
                '+' -> { pos++; toDouble(parseUnary()) }
                '-' -> { pos++; -toDouble(parseUnary()) }
                else -> parsePrimary()
            }
        }

        private fun parsePrimary(): Any {
            skipWs()
            val ch = peek() ?: return 0.0

            // String literal
            if (ch == '"') {
                pos++
                val sb = StringBuilder()
                while (pos < input.length && input[pos] != '"') {
                    sb.append(input[pos++])
                }
                if (pos < input.length && input[pos] == '"') pos++
                return sb.toString()
            }

            // Parentheses
            if (ch == '(') {
                pos++
                val v = parseComparison()
                skipWs()
                if (peek() == ')') pos++
                return v
            }

            // Number literal (acepta formato español 1.500,50, 1,5 y 1.5)
            if (ch.isDigit() || ch == '.') {
                val start = pos
                while (pos < input.length) {
                    val cur = input[pos]
                    if (cur.isDigit()) {
                        pos++
                    } else if ((cur == '.' || cur == ',') && input.getOrNull(pos + 1)?.isDigit() == true) {
                        pos++
                    } else {
                        break
                    }
                }
                val token = input.substring(start, pos)
                var num = EsFormat.parseNumber(token) ?: 0.0
                if (peek() == '%') {
                    pos++
                    num /= 100.0
                }
                return num
            }

            // Identifier: Function call or Cell reference or Boolean
            if (ch.isLetter() || ch == '$' || ch == '_') {
                val start = pos
                while (pos < input.length && (input[pos].isLetterOrDigit() || input[pos] == '_' || input[pos] == '$' || input[pos] == '.')) {
                    pos++
                }
                val ident = input.substring(start, pos)
                skipWs()

                if (peek() == '(') {
                    pos++ // consume '('
                    return parseFunctionCall(ident.uppercase(Locale.ROOT))
                }

                if (ident.equals("VERDADERO", ignoreCase = true) || ident.equals("TRUE", ignoreCase = true)) {
                    return true
                }
                if (ident.equals("FALSO", ignoreCase = true) || ident.equals("FALSE", ignoreCase = true)) {
                    return false
                }

                val coord = CellCoord.parseA1(ident) ?: throw IllegalArgumentException("Referencia inválida: $ident")
                val evaluated = evaluateCell(sheet, coord, visited)
                if (evaluated.isError) throw IllegalStateException(evaluated.displayValue)
                return evaluated.numericValue ?: evaluated.displayValue
            }

            throw IllegalArgumentException("Carácter inesperado: $ch")
        }

        private fun hasTopLevelSemicolon(): Boolean {
            var scan = pos
            var depth = 0
            var inQ = false
            while (scan < input.length) {
                val c = input[scan++]
                if (c == '"') {
                    inQ = !inQ
                } else if (!inQ) {
                    when (c) {
                        '(' -> depth++
                        ')' -> if (depth == 0) return false else depth--
                        ';' -> if (depth == 0) return true
                    }
                }
            }
            return false
        }

        private fun parseRawArguments(): List<String> {
            val args = mutableListOf<String>()
            val current = StringBuilder()
            val usesSemicolon = hasTopLevelSemicolon()
            var depth = 0
            var inQuotes = false
            while (pos < input.length) {
                val c = input[pos++]
                if (c == '"') {
                    inQuotes = !inQuotes
                    current.append(c)
                } else if (!inQuotes) {
                    when (c) {
                        '(' -> { depth++; current.append(c) }
                        ')' -> {
                            if (depth == 0) {
                                val trimmed = current.toString().trim()
                                if (trimmed.isNotEmpty() || args.isNotEmpty()) args.add(trimmed)
                                return args
                            } else {
                                depth--
                                current.append(c)
                            }
                        }
                        ';' -> {
                            if (depth == 0) {
                                args.add(current.toString().trim())
                                current.clear()
                            } else {
                                current.append(c)
                            }
                        }
                        ',' -> {
                            val prevCh = input.getOrNull(pos - 2)
                            val nextCh = input.getOrNull(pos)
                            val isDecimalComma = prevCh?.isDigit() == true && nextCh?.isDigit() == true
                            if (depth == 0 && !usesSemicolon && !isDecimalComma) {
                                args.add(current.toString().trim())
                                current.clear()
                            } else {
                                current.append(c)
                            }
                        }
                        else -> current.append(c)
                    }
                } else {
                    current.append(c)
                }
            }
            val leftover = current.toString().trim()
            if (leftover.isNotEmpty()) args.add(leftover)
            return args
        }

        private fun collectNumericArgs(rawArgs: List<String>): List<Double> {
            val nums = mutableListOf<Double>()
            for (arg in rawArgs) {
                if (arg.isEmpty()) continue
                if (arg.contains(":") && !arg.startsWith("\"")) {
                    nums.addAll(expandRange(arg, sheet, visited))
                } else {
                    val v = evaluateExpression(arg, sheet, visited)
                    nums.add(toDouble(v))
                }
            }
            return nums
        }

        private fun parseFunctionCall(name: String): Any {
            val rawArgs = parseRawArguments()
            return when (name) {
                "SUMA", "SUM" -> collectNumericArgs(rawArgs).sum()
                "PROMEDIO", "AVERAGE", "MEDIA" -> {
                    val nums = collectNumericArgs(rawArgs)
                    if (nums.isEmpty()) 0.0 else nums.average()
                }
                "MIN" -> collectNumericArgs(rawArgs).minOrNull() ?: 0.0
                "MAX" -> collectNumericArgs(rawArgs).maxOrNull() ?: 0.0
                "CONTAR", "COUNT" -> collectNumericArgs(rawArgs).size.toDouble()
                "PRODUCTO", "PRODUCT" -> {
                    val nums = collectNumericArgs(rawArgs)
                    if (nums.isEmpty()) 0.0 else nums.fold(1.0) { acc, d -> acc * d }
                }
                "ABS" -> abs(collectNumericArgs(rawArgs).firstOrNull() ?: 0.0)
                "REDONDEAR", "ROUND" -> {
                    val nums = collectNumericArgs(rawArgs)
                    val value = nums.getOrElse(0) { 0.0 }
                    val digits = nums.getOrElse(1) { 0.0 }.toInt()
                    val factor = 10.0.pow(digits)
                    round(value * factor) / factor
                }
                "SI", "IF" -> {
                    if (rawArgs.size < 2) throw IllegalArgumentException("SI requiere al menos 2 argumentos")
                    val cond = toBoolean(evaluateExpression(rawArgs[0], sheet, visited))
                    if (cond) {
                        evaluateExpression(rawArgs[1], sheet, visited)
                    } else if (rawArgs.size >= 3) {
                        evaluateExpression(rawArgs[2], sheet, visited)
                    } else {
                        false
                    }
                }
                "CONCATENAR", "CONCAT" -> {
                    rawArgs.joinToString("") { arg ->
                        val v = evaluateExpression(arg, sheet, visited)
                        if (v is Double && v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
                    }
                }
                "HOY", "TODAY" -> EsFormat.formatShortDate()
                else -> throw IllegalArgumentException("Función desconocida: $name")
            }
        }
    }

    data class FormulaCatalogItem(
        val name: String,
        val syntax: String,
        val description: String,
        val template: String
    )

    val spanishFormulaCatalog: List<FormulaCatalogItem> = listOf(
        FormulaCatalogItem("SUMA", "SUMA(A1:A10)", "Suma todos los números de un rango o lista.", "=SUMA(A1:A5)"),
        FormulaCatalogItem("PROMEDIO", "PROMEDIO(A1:A10)", "Calcula la media aritmética de los valores.", "=PROMEDIO(A1:A5)"),
        FormulaCatalogItem("MIN", "MIN(A1:A10)", "Devuelve el valor mínimo de un conjunto.", "=MIN(A1:A5)"),
        FormulaCatalogItem("MAX", "MAX(A1:A10)", "Devuelve el valor máximo de un conjunto.", "=MAX(A1:A5)"),
        FormulaCatalogItem("CONTAR", "CONTAR(A1:A10)", "Cuenta cuántas celdas contienen números.", "=CONTAR(A1:A5)"),
        FormulaCatalogItem("SI", "SI(condición; sí; no)", "Evalúa una condición y devuelve un resultado.", "=SI(A1>100; \"Alto\"; \"Normal\")"),
        FormulaCatalogItem("PRODUCTO", "PRODUCTO(A1:A5)", "Multiplica todos los valores seleccionados.", "=PRODUCTO(A1:A3)"),
        FormulaCatalogItem("REDONDEAR", "REDONDEAR(número; decimales)", "Redondea un número a la precisión indicada.", "=REDONDEAR(A1; 2)"),
        FormulaCatalogItem("CONCATENAR", "CONCATENAR(texto1; texto2)", "Une varias cadenas de texto en una sola.", "=CONCATENAR(A1; \" \"; B1)"),
        FormulaCatalogItem("HOY", "HOY()", "Inserta la fecha actual en formato español.", "=HOY()")
    )
}
