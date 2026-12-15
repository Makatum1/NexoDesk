package com.example.data

import com.example.model.CalcCell
import com.example.model.CalcSheet
import com.example.model.CalcWorkbook
import com.example.model.CellCoord
import com.example.model.CellNumberFormat
import com.example.model.CellStyle
import com.example.model.DocumentFormat
import com.example.model.EsFormat
import com.example.model.ImpressPresentation
import com.example.model.OfficeModule
import com.example.model.ParagraphKind
import com.example.model.SlideElement
import com.example.model.SlideElementKind
import com.example.model.SlideItem
import com.example.model.SlideLayoutType
import com.example.model.SlideThemePalette
import com.example.model.TextAlignOption
import com.example.model.WriterBlock
import com.example.model.WriterDocument
import com.example.model.WriterTextStyle

data class OfficeTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val module: OfficeModule
)

object TemplateCatalog {

    val allTemplates: List<OfficeTemplate> = listOf(
        OfficeTemplate("writer_blank", "Documento en blanco", "Empieza desde cero en texto enriquecido", OfficeModule.WRITER),
        OfficeTemplate("writer_minutes", "Acta de reunión", "Orden del día, asistentes y acuerdos", OfficeModule.WRITER),
        OfficeTemplate("writer_letter", "Carta formal", "Encabezado, cuerpo y firma profesional", OfficeModule.WRITER),
        OfficeTemplate("writer_cv", "Currículum profesional", "Perfil, experiencia y formación académica", OfficeModule.WRITER),
        OfficeTemplate("calc_blank", "Hoja en blanco", "Cuadrícula lista para datos y fórmulas", OfficeModule.CALC),
        OfficeTemplate("calc_budget", "Presupuesto mensual", "Ingresos, gastos y balance con fórmulas", OfficeModule.CALC),
        OfficeTemplate("calc_invoice", "Factura de servicios", "Subtotal, IVA del 21 % y total automático", OfficeModule.CALC),
        OfficeTemplate("impress_blank", "Presentación en blanco", "Diapositiva limpia lista para diseñar", OfficeModule.IMPRESS),
        OfficeTemplate("impress_corp", "Informe ejecutivo", "Diapositivas corporativas con resumen", OfficeModule.IMPRESS),
        OfficeTemplate("impress_pitch", "Propuesta de proyecto", "Objetivos, cronograma y próximos pasos", OfficeModule.IMPRESS)
    )

    fun createWriterFromTemplate(templateId: String, title: String, format: DocumentFormat, author: String): WriterDocument {
        val nowMs = System.currentTimeMillis()
        val todayLong = EsFormat.formatLongDate(nowMs)
        val todayShort = EsFormat.formatShortDate(nowMs)
        val blocks: List<WriterBlock> = when (templateId) {
            "writer_minutes" -> listOf(
                WriterBlock.Paragraph(text = title, kind = ParagraphKind.HEADING_1, style = WriterTextStyle(bold = true, fontSizeSp = 24f, textColorHex = "#1B6AC9")),
                WriterBlock.Paragraph(text = "Fecha: $todayLong  •  Ubicación: Sala Principal", kind = ParagraphKind.NORMAL, style = WriterTextStyle(italic = true, textColorHex = "#515B6B")),
                WriterBlock.HorizontalRule(),
                WriterBlock.Paragraph(text = "1. Asistentes", kind = ParagraphKind.HEADING_2, style = WriterTextStyle(bold = true, fontSizeSp = 18f)),
                WriterBlock.Paragraph(text = "Dirección de Producto — Coordinación general", kind = ParagraphKind.BULLET),
                WriterBlock.Paragraph(text = "Equipo de Ingeniería — Revisión técnica y plazos", kind = ParagraphKind.BULLET),
                WriterBlock.Paragraph(text = "Diseño UX — Validación de interfaz en español", kind = ParagraphKind.BULLET),
                WriterBlock.Paragraph(text = "2. Acuerdos y tareas", kind = ParagraphKind.HEADING_2, style = WriterTextStyle(bold = true, fontSizeSp = 18f)),
                WriterBlock.Table(
                    rows = listOf(
                        listOf("Acción", "Responsable", "Fecha límite"),
                        listOf("Revisar compatibilidad ODF y OOXML", "Ingeniería", EsFormat.formatShortDate(nowMs + 3L * 86_400_000L)),
                        listOf("Finalizar guía de estilo en español", "Diseño", EsFormat.formatShortDate(nowMs + 5L * 86_400_000L)),
                        listOf("Publicar versión candidata", "Producto", todayShort)
                    )
                ),
                WriterBlock.Paragraph(text = "Nota: La próxima reunión de seguimiento queda fijada para el lunes a las 10:00 h.", kind = ParagraphKind.QUOTE, style = WriterTextStyle(italic = true, textColorHex = "#394456"))
            )
            "writer_letter" -> listOf(
                WriterBlock.Paragraph(text = "Madrid, $todayLong", kind = ParagraphKind.NORMAL, style = WriterTextStyle(align = TextAlignOption.RIGHT, textColorHex = "#515B6B")),
                WriterBlock.Paragraph(text = "Estimado/a cliente:", kind = ParagraphKind.HEADING_2, style = WriterTextStyle(bold = true, fontSizeSp = 17f)),
                WriterBlock.Paragraph(text = "Nos complace ponernos en contacto con usted para presentarle nuestra propuesta de colaboración para el próximo trimestre. Hemos preparado toda la documentación en formatos abiertos y totalmente compatibles."),
                WriterBlock.Paragraph(text = "Quedamos a su entera disposición para resolver cualquier duda o concertar una reunión cuando mejor le convenga."),
                WriterBlock.Paragraph(text = "Reciba un cordial saludo,"),
                WriterBlock.Paragraph(text = author, kind = ParagraphKind.NORMAL, style = WriterTextStyle(bold = true))
            )
            "writer_cv" -> listOf(
                WriterBlock.Paragraph(text = author, kind = ParagraphKind.HEADING_1, style = WriterTextStyle(bold = true, fontSizeSp = 24f, textColorHex = "#1B6AC9")),
                WriterBlock.Paragraph(text = "Especialista en Desarrollo y Gestión de Proyectos • contacto@ejemplo.es • Madrid", style = WriterTextStyle(textColorHex = "#515B6B")),
                WriterBlock.HorizontalRule(),
                WriterBlock.Paragraph(text = "Perfil profesional", kind = ParagraphKind.HEADING_2, style = WriterTextStyle(bold = true, fontSizeSp = 18f)),
                WriterBlock.Paragraph(text = "Profesional orientado a resultados con amplia experiencia liderando equipos técnicos, diseño de arquitectura de software y mejora continua de productos digitales."),
                WriterBlock.Paragraph(text = "Experiencia laboral", kind = ParagraphKind.HEADING_2, style = WriterTextStyle(bold = true, fontSizeSp = 18f)),
                WriterBlock.Paragraph(text = "Responsable Técnico — Estudio Digital (2023 – Actualidad)", kind = ParagraphKind.BULLET, style = WriterTextStyle(bold = true)),
                WriterBlock.Paragraph(text = "Coordinación de arquitectura móvil, automatización de pruebas y lanzamiento de aplicaciones nativas."),
                WriterBlock.Paragraph(text = "Formación académica", kind = ParagraphKind.HEADING_2, style = WriterTextStyle(bold = true, fontSizeSp = 18f)),
                WriterBlock.Paragraph(text = "Grado en Ingeniería Informática — Universidad Politécnica", kind = ParagraphKind.BULLET)
            )
            else -> listOf(
                WriterBlock.Paragraph(text = title, kind = ParagraphKind.HEADING_1, style = WriterTextStyle(bold = true, fontSizeSp = 22f)),
                WriterBlock.Paragraph(text = "")
            )
        }
        return WriterDocument(title = title, format = format, blocks = blocks, author = author)
    }

    fun createCalcFromTemplate(templateId: String, title: String, format: DocumentFormat, author: String): CalcWorkbook {
        val headerStyle = CellStyle(bold = true, backgroundColorHex = "#E0F5E9", textColorHex = "#0D331E")
        val currencyStyle = CellStyle(numberFormat = CellNumberFormat.CURRENCY, align = TextAlignOption.RIGHT)
        val totalStyle = CellStyle(bold = true, numberFormat = CellNumberFormat.CURRENCY, align = TextAlignOption.RIGHT, backgroundColorHex = "#EDF7F1")
        val percentStyle = CellStyle(numberFormat = CellNumberFormat.PERCENT, align = TextAlignOption.RIGHT)

        val sheets = when (templateId) {
            "calc_budget" -> listOf(
                CalcSheet(
                    name = "Presupuesto",
                    cells = mapOf(
                        CellCoord(0, 0) to CalcCell("Concepto", headerStyle),
                        CellCoord(0, 1) to CalcCell("Previsto", headerStyle.copy(align = TextAlignOption.RIGHT)),
                        CellCoord(0, 2) to CalcCell("Real", headerStyle.copy(align = TextAlignOption.RIGHT)),
                        CellCoord(0, 3) to CalcCell("Diferencia", headerStyle.copy(align = TextAlignOption.RIGHT)),

                        CellCoord(1, 0) to CalcCell("Vivienda y suministros"),
                        CellCoord(1, 1) to CalcCell("950", currencyStyle),
                        CellCoord(1, 2) to CalcCell("920", currencyStyle),
                        CellCoord(1, 3) to CalcCell("=B2-C2", currencyStyle),

                        CellCoord(2, 0) to CalcCell("Alimentación"),
                        CellCoord(2, 1) to CalcCell("420", currencyStyle),
                        CellCoord(2, 2) to CalcCell("395,5", currencyStyle),
                        CellCoord(2, 3) to CalcCell("=B3-C3", currencyStyle),

                        CellCoord(3, 0) to CalcCell("Transporte"),
                        CellCoord(3, 1) to CalcCell("140", currencyStyle),
                        CellCoord(3, 2) to CalcCell("128", currencyStyle),
                        CellCoord(3, 3) to CalcCell("=B4-C4", currencyStyle),

                        CellCoord(4, 0) to CalcCell("Suscripciones y ocio"),
                        CellCoord(4, 1) to CalcCell("180", currencyStyle),
                        CellCoord(4, 2) to CalcCell("165", currencyStyle),
                        CellCoord(4, 3) to CalcCell("=B5-C5", currencyStyle),

                        CellCoord(5, 0) to CalcCell("TOTAL GASTOS", CellStyle(bold = true, backgroundColorHex = "#EDF7F1")),
                        CellCoord(5, 1) to CalcCell("=SUMA(B2:B5)", totalStyle),
                        CellCoord(5, 2) to CalcCell("=SUMA(C2:C5)", totalStyle),
                        CellCoord(5, 3) to CalcCell("=SUMA(D2:D5)", totalStyle),

                        CellCoord(7, 0) to CalcCell("Promedio por partida", CellStyle(italic = true)),
                        CellCoord(7, 2) to CalcCell("=PROMEDIO(C2:C5)", currencyStyle)
                    )
                ),
                CalcSheet(
                    name = "Ingresos",
                    cells = mapOf(
                        CellCoord(0, 0) to CalcCell("Fuente de ingreso", headerStyle),
                        CellCoord(0, 1) to CalcCell("Importe", headerStyle.copy(align = TextAlignOption.RIGHT)),
                        CellCoord(1, 0) to CalcCell("Nómina principal"),
                        CellCoord(1, 1) to CalcCell("2450", currencyStyle),
                        CellCoord(2, 0) to CalcCell("Proyectos independientes"),
                        CellCoord(2, 1) to CalcCell("480", currencyStyle),
                        CellCoord(3, 0) to CalcCell("TOTAL INGRESOS", CellStyle(bold = true)),
                        CellCoord(3, 1) to CalcCell("=SUMA(B2:B3)", totalStyle)
                    )
                )
            )
            "calc_invoice" -> listOf(
                CalcSheet(
                    name = "Factura",
                    cells = mapOf(
                        CellCoord(0, 0) to CalcCell("Descripción del servicio", headerStyle),
                        CellCoord(0, 1) to CalcCell("Horas", headerStyle.copy(align = TextAlignOption.RIGHT)),
                        CellCoord(0, 2) to CalcCell("Tarifa", headerStyle.copy(align = TextAlignOption.RIGHT)),
                        CellCoord(0, 3) to CalcCell("Importe", headerStyle.copy(align = TextAlignOption.RIGHT)),

                        CellCoord(1, 0) to CalcCell("Consultoría de sistemas"),
                        CellCoord(1, 1) to CalcCell("12", CellStyle(align = TextAlignOption.RIGHT)),
                        CellCoord(1, 2) to CalcCell("65", currencyStyle),
                        CellCoord(1, 3) to CalcCell("=B2*C2", currencyStyle),

                        CellCoord(2, 0) to CalcCell("Desarrollo de módulos Android"),
                        CellCoord(2, 1) to CalcCell("24", CellStyle(align = TextAlignOption.RIGHT)),
                        CellCoord(2, 2) to CalcCell("75", currencyStyle),
                        CellCoord(2, 3) to CalcCell("=B3*C3", currencyStyle),

                        CellCoord(4, 2) to CalcCell("Base imponible", CellStyle(bold = true)),
                        CellCoord(4, 3) to CalcCell("=SUMA(D2:D3)", currencyStyle),
                        CellCoord(5, 2) to CalcCell("IVA (21 %)", CellStyle(bold = true)),
                        CellCoord(5, 3) to CalcCell("=D5*0,21", currencyStyle),
                        CellCoord(6, 2) to CalcCell("TOTAL FACTURA", CellStyle(bold = true, backgroundColorHex = "#EDF7F1")),
                        CellCoord(6, 3) to CalcCell("=D5+D6", totalStyle),
                        CellCoord(8, 0) to CalcCell("Margen objetivo"),
                        CellCoord(8, 1) to CalcCell("0,28", percentStyle)
                    )
                )
            )
            else -> listOf(CalcSheet(name = "Hoja 1"))
        }
        return CalcWorkbook(title = title, format = format, sheets = sheets, author = author)
    }

    fun createImpressFromTemplate(templateId: String, title: String, format: DocumentFormat, author: String): ImpressPresentation {
        return when (templateId) {
            "impress_corp" -> ImpressPresentation(
                title = title,
                format = format,
                theme = SlideThemePalette.EXECUTIVE_DARK,
                author = author,
                slides = listOf(
                    SlideItem(
                        layout = SlideLayoutType.TITLE_SLIDE,
                        elements = listOf(
                            SlideElement(kind = SlideElementKind.TITLE, text = title, fontSizeSp = 28f),
                            SlideElement(kind = SlideElementKind.SUBTITLE, text = "Resultados estratégicos y hoja de ruta • $author")
                        ),
                        speakerNotes = "Dar la bienvenida al equipo y resumir los tres pilares clave de la presentación."
                    ),
                    SlideItem(
                        layout = SlideLayoutType.TITLE_AND_CONTENT,
                        elements = listOf(
                            SlideElement(kind = SlideElementKind.TITLE, text = "Hitos alcanzados este trimestre"),
                            SlideElement(
                                kind = SlideElementKind.BULLETS,
                                text = "Compatibilidad completa con documentos ODF y Microsoft Office\nFlujo de trabajo móvil optimizado al 100% en español\nExportación directa a PDF con fidelidad tipográfica"
                            )
                        ),
                        speakerNotes = "Destacar la velocidad de carga y el soporte offline."
                    ),
                    SlideItem(
                        layout = SlideLayoutType.TWO_COLUMNS,
                        elements = listOf(
                            SlideElement(kind = SlideElementKind.TITLE, text = "Próximos pasos"),
                            SlideElement(kind = SlideElementKind.CALLOUT, text = "Fase 1: Adopción interna y plantillas corporativas"),
                            SlideElement(kind = SlideElementKind.CALLOUT, text = "Fase 2: Despliegue global en todos los dispositivos Android")
                        ),
                        speakerNotes = "Abrir turno de preguntas y comentarios finales."
                    )
                )
            )
            "impress_pitch" -> ImpressPresentation(
                title = title,
                format = format,
                theme = SlideThemePalette.NEXO_ORANGE,
                author = author,
                slides = listOf(
                    SlideItem(
                        layout = SlideLayoutType.TITLE_SLIDE,
                        elements = listOf(
                            SlideElement(kind = SlideElementKind.TITLE, text = title, fontSizeSp = 28f),
                            SlideElement(kind = SlideElementKind.SUBTITLE, text = "Propuesta de valor y plan de ejecución")
                        ),
                        speakerNotes = "Presentación inicial del proyecto."
                    ),
                    SlideItem(
                        layout = SlideLayoutType.TITLE_AND_CONTENT,
                        elements = listOf(
                            SlideElement(kind = SlideElementKind.TITLE, text = "Objetivos principales"),
                            SlideElement(
                                kind = SlideElementKind.BULLETS,
                                text = "Unificar edición de texto, hojas de cálculo y presentaciones\nGarantizar privacidad local sin depender de la nube\nInterfaz rápida y productiva en teléfonos y tabletas"
                            )
                        )
                    )
                )
            )
            else -> ImpressPresentation(
                title = title,
                format = format,
                theme = SlideThemePalette.CLASSIC_LIGHT,
                author = author,
                slides = listOf(
                    SlideItem(
                        layout = SlideLayoutType.TITLE_SLIDE,
                        elements = listOf(
                            SlideElement(kind = SlideElementKind.TITLE, text = title, fontSizeSp = 28f),
                            SlideElement(kind = SlideElementKind.SUBTITLE, text = "Toca aquí para añadir un subtítulo")
                        )
                    )
                )
            )
        }
    }
}
