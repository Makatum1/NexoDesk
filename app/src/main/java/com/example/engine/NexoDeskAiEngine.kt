package com.example.engine

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

enum class AiQuickAction(val label: String, val instruction: String) {
    SUMMARIZE(
        "Resumir",
        "Resume el siguiente contenido de forma clara y estructurada en español, destacando lo esencial en párrafos breves."
    ),
    FIX_SPELLING(
        "Corregir ortografía",
        "Corrige la ortografía, acentuación, puntuación y gramática del siguiente texto manteniendo intactos su significado y estructura."
    ),
    IMPROVE(
        "Mejorar redacción",
        "Mejora la claridad, fluidez y tono profesional del siguiente texto en español manteniendo su sentido original."
    ),
    KEY_POINTS(
        "Puntos clave",
        "Extrae los puntos clave y acciones pendientes del siguiente contenido en una lista con viñetas clara."
    ),
    TRANSLATE_EN(
        "Traducir a inglés",
        "Traduce el siguiente texto al inglés profesional manteniendo formato y estructura."
    ),
    TRANSLATE_ES(
        "Traducir a español",
        "Traduce el siguiente texto al español natural y profesional manteniendo formato y estructura."
    ),
    EXPAND(
        "Ampliar texto",
        "Amplía y desarrolla el siguiente texto con mayor detalle profesional en español, listo para incluir en un documento."
    )
}

data class AiGeneratedSlideDraft(
    val title: String,
    val body: String,
    val notes: String
)

/**
 * Motor de Inteligencia Artificial para NexoDesk:
 * Usa Gemini API (GEMINI_API_KEY) como proveedor principal y Groq (GROQ_API_KEY) como respaldo.
 */
object NexoDeskAiEngine {

    private val GEMINI_MODELS = listOf("gemini-2.5-flash", "gemini-2.0-flash")
    private val GROQ_MODELS = listOf("llama-3.3-70b-versatile", "openai/gpt-oss-120b", "openai/gpt-oss-20b")
    private const val TIMEOUT_MS = 35_000

    fun isConfigured(): Boolean =
        BuildConfig.GEMINI_API_KEY.isNotBlank() || BuildConfig.GROQ_API_KEY.isNotBlank()

    suspend fun generateTextAssist(
        instruction: String,
        sourceText: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val clipped = sourceText.trim().take(18_000)
        val prompt = buildString {
            append(instruction.trim())
            if (clipped.isNotEmpty()) {
                append("\n\n--- CONTENIDO ---\n")
                append(clipped)
            }
            append("\n\nResponde directamente con el resultado útil, sin rodeos innecesarios.")
        }
        requestCompletion(
            systemPrompt = "Eres el asistente ofimático de NexoDesk (España). Trabaja siempre por defecto con el sistema métrico decimal (m, km, cm, mm, g, kg, t, L, ml, m², ha, °C, km/h, m/s), formato numérico español (coma decimal y punto de miles), moneda detrás (12,50 €), porcentajes con espacio (20 %) y fechas DD/MM/AAAA (hora 24h). Si el usuario pide explícitamente unidades imperiales, respétalo mostrando el equivalente métrico entre paréntesis. Responde con precisión en español salvo que se pida otro idioma.",
            userPrompt = prompt
        )
    }

    suspend fun generateCalcAssist(
        userRequest: String,
        selectedCellRef: String,
        sheetSummary: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val prompt = buildString {
            append("Celda seleccionada: ").append(selectedCellRef).append("\n")
            if (sheetSummary.isNotBlank()) {
                append("Muestra de datos de la hoja:\n").append(sheetSummary.take(6_000)).append("\n\n")
            }
            append("Petición del usuario: ").append(userRequest.trim()).append("\n\n")
            append(
                "Reglas: NexoDesk Calc soporta fórmulas como =SUMA(...)/=SUM(...), =PROMEDIO(...)/=AVERAGE(...), " +
                    "=MIN(...), =MAX(...), =CONTAR(...)/=COUNT(...), =SI(...)/=IF(...), =REDONDEAR(...), " +
                    "=ABS(...), =RAIZ(...), =POTENCIA(...), =CONCAT(...). " +
                    "Si el usuario pide una fórmula para la celda, pon la fórmula exacta en la PRIMERA línea empezando por '=' y debajo una breve explicación en 1-2 frases."
            )
        }
        requestCompletion(
            systemPrompt = "Eres un experto en hojas de cálculo (Excel/Calc en español es-ES). Usa siempre ';' como separador de argumentos en fórmulas, ',' como decimal, '.' para miles, unidades métricas y formato de fecha DD/MM/AAAA. Responde de forma concisa y precisa.",
            userPrompt = prompt
        )
    }

    suspend fun generateImpressSlides(
        topicOrPrompt: String,
        slideCount: Int = 4
    ): Result<List<AiGeneratedSlideDraft>> = withContext(Dispatchers.IO) {
        val safeCount = slideCount.coerceIn(2, 8)
        val prompt = """
            Genera una estructura de presentación profesional en español sobre: "${topicOrPrompt.trim()}".
            Número exacto de diapositivas: $safeCount.
            Devuelve EXCLUSIVAMENTE un array JSON válido (sin texto adicional) con objetos de esta forma:
            [{"title": "Título corto", "body": "Punto 1\nPunto 2\nPunto 3", "notes": "Notas breves del orador"}]
        """.trimIndent()

        requestCompletion(
            systemPrompt = "Eres un diseñador experto de presentaciones corporativas en español. Usa unidades métricas, formatos españoles de fecha y moneda (€ detrás). Responde únicamente con JSON válido.",
            userPrompt = prompt
        ).mapCatching { raw ->
            parseSlidesJson(raw)
        }
    }

    internal fun parseSlidesJson(raw: String): List<AiGeneratedSlideDraft> {
        val start = raw.indexOf('[')
        val end = raw.lastIndexOf(']')
        if (start < 0 || end <= start) {
            throw IllegalStateException("La IA no devolvió una estructura de diapositivas válida.")
        }
        val arr = JSONArray(raw.substring(start, end + 1))
        val out = mutableListOf<AiGeneratedSlideDraft>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val title = obj.optString("title", "").trim().ifBlank { "Diapositiva ${i + 1}" }
            val body = obj.optString("body", "").trim()
            val notes = obj.optString("notes", "").trim()
            out.add(AiGeneratedSlideDraft(title = title, body = body, notes = notes))
        }
        if (out.isEmpty()) {
            throw IllegalStateException("No se pudieron extraer diapositivas del resultado de IA.")
        }
        return out
    }

    /**
     * Extrae la primera línea con fórmula '=' si la respuesta de IA empieza por una fórmula.
     */
    fun extractLeadingFormula(aiResponse: String): String? {
        val firstLine = aiResponse.lineSequence()
            .map { it.trim().removePrefix("`").removeSuffix("`").trim() }
            .firstOrNull { it.startsWith("=") }
        return firstLine?.takeIf { it.length > 1 }
    }

    private fun requestCompletion(systemPrompt: String, userPrompt: String): Result<String> {
        val geminiKey = BuildConfig.GEMINI_API_KEY.trim()
        val groqKey = BuildConfig.GROQ_API_KEY.trim()
        if (geminiKey.isEmpty() && groqKey.isEmpty()) {
            return Result.failure(
                IllegalStateException("No hay clave de IA configurada (GEMINI_API_KEY / GROQ_API_KEY).")
            )
        }

        var lastError: Throwable? = null
        if (geminiKey.isNotEmpty()) {
            for (model in GEMINI_MODELS) {
                val res = callGemini(geminiKey, model, systemPrompt, userPrompt)
                if (res.isSuccess) return res
                lastError = res.exceptionOrNull()
            }
        }
        if (groqKey.isNotEmpty()) {
            for (model in GROQ_MODELS) {
                val res = callGroq(groqKey, model, systemPrompt, userPrompt)
                if (res.isSuccess) return res
                lastError = res.exceptionOrNull()
            }
        }
        return Result.failure(
            lastError ?: IllegalStateException("No se pudo obtener respuesta del servicio de IA.")
        )
    }

    private fun callGemini(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> = runCatching {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
        val body = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                )
            )
            put("generationConfig", JSONObject().put("temperature", 0.35))
        }
        val responseStr = postJson(url, body.toString(), emptyMap())
        val json = JSONObject(responseStr)
        val candidates = json.optJSONArray("candidates")
            ?: throw IllegalStateException("Respuesta vacía de Gemini.")
        val parts = candidates.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?: throw IllegalStateException("Gemini no devolvió contenido.")
        val text = (0 until parts.length())
            .mapNotNull { parts.optJSONObject(it)?.optString("text") }
            .joinToString("")
            .trim()
        if (text.isEmpty()) throw IllegalStateException("Texto vacío de Gemini.")
        text
    }

    private fun callGroq(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> = runCatching {
        val url = URL("https://api.groq.com/openai/v1/chat/completions")
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", systemPrompt))
            .put(JSONObject().put("role", "user").put("content", userPrompt))
        val body = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("temperature", 0.35)
        val responseStr = postJson(url, body.toString(), mapOf("Authorization" to "Bearer $apiKey"))
        val json = JSONObject(responseStr)
        val text = json.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            ?.trim()
            .orEmpty()
        if (text.isEmpty()) throw IllegalStateException("Respuesta vacía de Groq.")
        text
    }

    private fun postJson(
        url: URL,
        payload: String,
        headers: Map<String, String>
    ): String {
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            conn.outputStream.use { os ->
                os.write(payload.toByteArray(Charsets.UTF_8))
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val bodyText = stream?.use { s ->
                BufferedReader(InputStreamReader(s, Charsets.UTF_8)).readText()
            }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Error HTTP $code del servicio de IA.")
            }
            bodyText
        } finally {
            conn.disconnect()
        }
    }
}
