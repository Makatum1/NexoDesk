package com.example.model

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Constantes estándar de unidades métricas del Sistema Internacional y abreviaciones en español.
 */
object Units {
    // Longitud
    const val METER = "m"
    const val KILOMETER = "km"
    const val CENTIMETER = "cm"
    const val MILLIMETER = "mm"
    const val DECIMETER = "dm"
    const val DECAMETER = "dam"
    const val HECTOMETER = "hm"

    // Masa
    const val GRAM = "g"
    const val KILOGRAM = "kg"
    const val MILLIGRAM = "mg"
    const val TONNE = "t"

    // Volumen
    const val LITER = "L"
    const val MILLILITER = "ml"
    const val CENTILITER = "cl"
    const val DECILITER = "dl"
    const val HECTOLITER = "hl"

    // Superficie
    const val SQUARE_METER = "m²"
    const val SQUARE_KILOMETER = "km²"
    const val HECTARE = "ha"
    const val CENTIARE = "ca"

    // Temperatura
    const val CELSIUS = "°C"

    // Tiempo
    const val SECOND = "s"
    const val MINUTE = "min"
    const val HOUR = "h"
    const val DAY = "d"

    // Velocidad
    const val KM_PER_HOUR = "km/h"
    const val M_PER_SEC = "m/s"

    // Moneda y porcentaje
    const val EURO = "€"
    const val PERCENT = "%"
}

/**
 * Utilidades de formateo en español (locale es-ES): coma decimal, punto de miles,
 * fechas DD/MM/AAAA, hora 24h y unidades métricas con espacio estándar.
 */
object EsFormat {

    val spanishLocale: Locale = Locale.forLanguageTag("es-ES")

    val spanishDecimalSymbols: DecimalFormatSymbols
        get() = DecimalFormatSymbols(spanishLocale).apply {
            decimalSeparator = ','
            groupingSeparator = '.'
        }

    fun formatNumber(value: Double, decimals: Int = 2, fixedDecimals: Boolean = false): String {
        val clean = if (abs(value) < 1e-12) 0.0 else value
        val dec = decimals.coerceIn(0, 6)
        val pattern = when {
            dec == 0 -> "#,##0"
            fixedDecimals -> "#,##0.${"0".repeat(dec)}"
            else -> "#,##0.${"#".repeat(dec)}"
        }
        return DecimalFormat(pattern, spanishDecimalSymbols).format(clean)
    }

    fun formatCurrency(value: Double, decimals: Int = 2): String {
        return "${formatNumber(value, decimals = decimals, fixedDecimals = true)} ${Units.EURO}"
    }

    fun formatPercent(fractionValue: Double, decimals: Int = 2, fixedDecimals: Boolean = false): String {
        val cleanPct = fractionValue * 100.0
        val dec = decimals.coerceIn(0, 3)
        return "${formatNumber(cleanPct, decimals = dec, fixedDecimals = fixedDecimals)} ${Units.PERCENT}"
    }

    fun formatQuantity(value: Double, unit: String, decimals: Int = 2, fixedDecimals: Boolean = false): String {
        return "${formatNumber(value, decimals = decimals, fixedDecimals = fixedDecimals)} $unit"
    }

    fun formatShortDate(timestampMs: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("dd/MM/yyyy", spanishLocale).format(Date(timestampMs))
    }

    fun formatShortDateTwoDigitYear(timestampMs: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("dd/MM/yy", spanishLocale).format(Date(timestampMs))
    }

    fun formatLongDate(timestampMs: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("d 'de' MMMM 'de' yyyy", spanishLocale).format(Date(timestampMs))
    }

    fun formatTime24h(timestampMs: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("HH:mm", spanishLocale).format(Date(timestampMs))
    }

    fun formatShortDateTime(timestampMs: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("dd/MM/yyyy, HH:mm", spanishLocale).format(Date(timestampMs))
    }

    fun parseNumber(raw: String): Double? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val noSpaces = trimmed
            .replace("\u00A0", "")
            .replace(" ", "")
        if (noSpaces.endsWith("%")) {
            val baseStr = noSpaces.dropLast(1)
            val parsedBase = parsePlainNumberToken(baseStr)
            return parsedBase?.div(100.0)
        }
        val withoutCurrency = noSpaces
            .replace(Units.EURO, "")
            .replace("$", "")
        return parsePlainNumberToken(withoutCurrency)
    }

    private fun parsePlainNumberToken(token: String): Double? {
        if (token.isEmpty()) return null
        val hasComma = token.contains(',')
        val hasDot = token.contains('.')
        if (hasComma && (!hasDot || token.lastIndexOf(',') > token.lastIndexOf('.'))) {
            // Formato español: 1.500,50 ó 1,5
            val normalized = token.replace(".", "").replace(',', '.')
            normalized.toDoubleOrNull()?.let { return it }
        }
        if (hasComma && hasDot && token.lastIndexOf('.') > token.lastIndexOf(',')) {
            // Agrupación americana: 1,500.50
            val normalized = token.replace(",", "")
            normalized.toDoubleOrNull()?.let { return it }
        }
        if (hasDot && !hasComma) {
            // Si hay varios puntos (ej. 1.500.000), son separadores de miles
            if (token.count { it == '.' } > 1) {
                token.replace(".", "").toDoubleOrNull()?.let { return it }
            }
            return token.toDoubleOrNull()
        }
        return token.toDoubleOrNull()
    }

    private val metricUnitRegex = Regex(
        """(^|[\s(\u00A0])(\d+(?:[.,]\d+)?)\s*(km/h|m/s|km²|m²|dam|min|km|cm|mm|dm|hm|kg|mg|ml|cl|dl|hl|ha|ca|°C|€|%|[mglLt])(?=$|[\s.,;:!?)\]])"""
    )

    /**
     * Inserta el espacio reglamentario entre número y símbolo métrico/moneda/porcentaje
     * sin alterar el valor ni modificar unidades ya escritas por el usuario.
     */
    fun normalizeMetricUnitSpacing(text: String): String {
        if (text.isEmpty()) return text
        return metricUnitRegex.replace(text) { match ->
            val prefix = match.groupValues[1]
            val number = match.groupValues[2]
            val unit = match.groupValues[3]
            if (unit == "l") {
                "$prefix$number ${Units.LITER}"
            } else {
                "$prefix$number $unit"
            }
        }
    }
}
