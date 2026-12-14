package com.example

import com.example.data.UserPreferencesRepository
import com.example.engine.NexoDeskAiEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NexoDeskAiAndSecurityTest {

    @Test
    fun `parseSlidesJson parses fenced JSON array and skips blank noise`() {
        val raw = """
            Aquí tienes la presentación:
            ```json
            [
              {"title": "Introducción", "body": "Objetivo\nAlcance", "notes": "Saludar al equipo"},
              {"title": "Resultados", "body": "Crecimiento 25%", "notes": "Mostrar gráfico"}
            ]
            ```
        """.trimIndent()

        val parsed = NexoDeskAiEngine.parseSlidesJson(raw)
        assertEquals(2, parsed.size)
        assertEquals("Introducción", parsed[0].title)
        assertTrue(parsed[0].body.contains("Alcance"))
        assertEquals("Saludar al equipo", parsed[0].notes)
        assertEquals("Resultados", parsed[1].title)
    }

    @Test
    fun `extractLeadingFormula extracts Calc formula and ignores prose`() {
        val withFormula = """
            ```
            =SUM(B2:B10)
            ```
            Esta fórmula suma el rango completo.
        """.trimIndent()
        assertEquals("=SUM(B2:B10)", NexoDeskAiEngine.extractLeadingFormula(withFormula))

        val analysisOnly = "La tabla muestra un margen medio del 24% sin anomalías."
        assertNull(NexoDeskAiEngine.extractLeadingFormula(analysisOnly))
    }

    @Test
    fun `hashPin and verifyPin validate matching PIN consistently`() {
        val stored = UserPreferencesRepository.hashPin("4829")
        assertTrue(stored.length == 64)
        assertTrue(UserPreferencesRepository.verifyPin("4829", stored))
        assertTrue(UserPreferencesRepository.verifyPin(" 4829 ", stored))
        assertFalse(UserPreferencesRepository.verifyPin("0000", stored))
        assertFalse(UserPreferencesRepository.verifyPin("4829", ""))
    }
}
