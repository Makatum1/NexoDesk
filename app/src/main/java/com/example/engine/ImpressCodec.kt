package com.example.engine

import android.util.Xml
import com.example.model.DocumentFormat
import com.example.model.ImpressPresentation
import com.example.model.SlideElement
import com.example.model.SlideElementKind
import com.example.model.SlideItem
import com.example.model.SlideLayoutType
import com.example.model.SlideThemePalette
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipOutputStream

object ImpressCodec {

    fun read(file: File, format: DocumentFormat): ImpressPresentation {
        FileInputStream(file).use { input ->
            return read(input, file.nameWithoutExtension, format)
        }
    }

    fun read(input: InputStream, title: String, format: DocumentFormat): ImpressPresentation {
        val bytes = input.readBytes()
        return when (format) {
            DocumentFormat.PPTX,
            DocumentFormat.PPTM,
            DocumentFormat.POTX,
            DocumentFormat.POTM,
            DocumentFormat.PPSX,
            DocumentFormat.PPSM -> {
                if (OfficeFormatSniffer.isZipSignature(bytes)) {
                    readPptx(ByteArrayInputStream(bytes), title).copy(format = format)
                } else {
                    LegacyPowerPointCodec.read(bytes, title, format)
                }
            }
            DocumentFormat.PPT, DocumentFormat.POT, DocumentFormat.PPS ->
                LegacyPowerPointCodec.read(bytes, title, format)
            DocumentFormat.ODP, DocumentFormat.OTP ->
                readOdp(ByteArrayInputStream(bytes), title).copy(format = format)
            else -> readOdp(ByteArrayInputStream(bytes), title).copy(format = format)
        }
    }

    fun write(presentation: ImpressPresentation, file: File) {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { output ->
            write(presentation, output)
        }
    }

    fun write(presentation: ImpressPresentation, output: OutputStream) {
        when (presentation.format) {
            DocumentFormat.PPTX,
            DocumentFormat.PPTM,
            DocumentFormat.POTX,
            DocumentFormat.POTM,
            DocumentFormat.PPSX,
            DocumentFormat.PPSM -> writePptx(presentation, output)
            else -> writeOdp(presentation, output)
        }
    }

    // ==================== PPTX (OOXML) ====================

    private fun readPptx(input: InputStream, title: String): ImpressPresentation {
        val entries = WriterCodec.readZipEntries(input)
        val orderedSlidePaths = resolveOrderedPptxSlides(entries).ifEmpty {
            entries.keys
                .filter { Regex("^ppt/slides/slide\\d+\\.xml$").matches(it) }
                .sortedBy { name ->
                    Regex("slide(\\d+)\\.xml").find(name)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                }
        }

        val slides = orderedSlidePaths.mapIndexed { idx, path ->
            val slideBytes = entries[path]
            val notesPath = resolveSlideNotesPath(path, entries) ?: "ppt/notesSlides/notesSlide${idx + 1}.xml"
            val notesBytes = entries[notesPath]
            val elements = if (slideBytes != null) parsePptxSlideElements(slideBytes) else emptyList()
            val notes = if (notesBytes != null) parsePptxNotes(notesBytes) else ""
            val layout = when {
                idx == 0 && elements.size <= 2 -> SlideLayoutType.TITLE_SLIDE
                elements.size >= 3 -> SlideLayoutType.TWO_COLUMNS
                else -> SlideLayoutType.TITLE_AND_CONTENT
            }
            SlideItem(
                layout = layout,
                elements = elements.ifEmpty {
                    listOf(SlideElement(kind = SlideElementKind.TITLE, text = "Diapositiva ${idx + 1}"))
                },
                speakerNotes = notes
            )
        }

        return ImpressPresentation(
            title = title,
            format = DocumentFormat.PPTX,
            slides = slides.ifEmpty {
                listOf(
                    SlideItem(
                        layout = SlideLayoutType.TITLE_SLIDE,
                        elements = listOf(
                            SlideElement(kind = SlideElementKind.TITLE, text = title),
                            SlideElement(kind = SlideElementKind.SUBTITLE, text = "Haz clic para editar el subtítulo")
                        )
                    )
                )
            }
        )
    }

    private fun resolveOrderedPptxSlides(entries: Map<String, ByteArray>): List<String> {
        val presBytes = entries["ppt/presentation.xml"] ?: return emptyList()
        val relBytes = entries["ppt/_rels/presentation.xml.rels"] ?: return emptyList()
        val relTargets = parsePptRelTargets(relBytes)
        val orderedIds = mutableListOf<String>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(ByteArrayInputStream(presBytes), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && WriterCodec.localName(parser.name) == "sldId") {
                    val rId = WriterCodec.attrValue(parser, "id")
                    if (rId.isNotEmpty() && !rId.all { it.isDigit() }) {
                        orderedIds.add(rId)
                    } else {
                        for (i in 0 until parser.attributeCount) {
                            val name = parser.getAttributeName(i)
                            if (name.endsWith(":id") || name == "r:id") {
                                orderedIds.add(parser.getAttributeValue(i))
                            }
                        }
                    }
                }
                event = parser.next()
            }
        }
        return orderedIds.mapNotNull { rId ->
            val target = relTargets[rId]?.removePrefix("/") ?: return@mapNotNull null
            val fullPath = if (target.startsWith("ppt/")) target else "ppt/${target.removePrefix("../")}"
            if (entries.containsKey(fullPath)) fullPath else null
        }
    }

    private fun resolveSlideNotesPath(slidePath: String, entries: Map<String, ByteArray>): String? {
        val slideFileName = slidePath.substringAfterLast('/')
        val relsPath = "ppt/slides/_rels/$slideFileName.rels"
        val relsBytes = entries[relsPath] ?: return null
        val relTargets = parsePptRelTargets(relsBytes)
        val notesTarget = relTargets.values.firstOrNull { it.contains("notesSlide", ignoreCase = true) }
            ?: return null
        val clean = notesTarget.removePrefix("/")
        return when {
            clean.startsWith("ppt/") -> clean
            clean.startsWith("../") -> "ppt/${clean.removePrefix("../")}"
            else -> "ppt/slides/$clean"
        }
    }

    private fun parsePptRelTargets(bytes: ByteArray): Map<String, String> {
        val map = mutableMapOf<String, String>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && WriterCodec.localName(parser.name) == "Relationship") {
                    val id = WriterCodec.attrValue(parser, "Id")
                    val target = WriterCodec.attrValue(parser, "Target")
                    if (id.isNotEmpty() && target.isNotEmpty()) map[id] = target
                }
                event = parser.next()
            }
        }
        return map
    }

    private fun parsePptxSlideElements(bytes: ByteArray): List<SlideElement> {
        val elements = mutableListOf<SlideElement>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var inSp = false
        var inTable = false
        var placeholderType = ""
        val paragraphs = mutableListOf<String>()
        var currentPara = StringBuilder()
        var inP = false
        val tableRows = mutableListOf<String>()
        val currentRowCells = mutableListOf<String>()
        var inTc = false
        var currentCell = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (WriterCodec.localName(parser.name)) {
                        "sp" -> {
                            inSp = true
                            placeholderType = ""
                            paragraphs.clear()
                        }
                        "tbl" -> {
                            inTable = true
                            tableRows.clear()
                        }
                        "tr" -> if (inTable) currentRowCells.clear()
                        "tc" -> if (inTable) {
                            inTc = true
                            currentCell = StringBuilder()
                        }
                        "ph" -> if (inSp) {
                            placeholderType = WriterCodec.attrValue(parser, "type").lowercase()
                        }
                        "p" -> if (inSp && !inTable) {
                            inP = true
                            currentPara = StringBuilder()
                        }
                        "t" -> {
                            val txt = parser.nextText()
                            if (inTc) {
                                if (currentCell.isNotEmpty() && txt.isNotEmpty()) currentCell.append(" ")
                                currentCell.append(txt)
                            } else if (inP) {
                                currentPara.append(txt)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (WriterCodec.localName(parser.name)) {
                        "p" -> if (inP) {
                            inP = false
                            val str = currentPara.toString().trim()
                            if (str.isNotEmpty()) paragraphs.add(str)
                        }
                        "sp" -> if (inSp) {
                            inSp = false
                            val joined = paragraphs.joinToString("\n")
                            if (joined.isNotBlank()) {
                                val kind = when {
                                    placeholderType == "title" || placeholderType == "ctrtitle" -> SlideElementKind.TITLE
                                    placeholderType == "subtitle" -> SlideElementKind.SUBTITLE
                                    elements.isEmpty() -> SlideElementKind.TITLE
                                    paragraphs.size > 1 -> SlideElementKind.BULLETS
                                    else -> SlideElementKind.BODY
                                }
                                elements.add(SlideElement(kind = kind, text = joined))
                            }
                        }
                        "tc" -> if (inTc) {
                            inTc = false
                            currentRowCells.add(currentCell.toString().trim())
                        }
                        "tr" -> if (inTable && currentRowCells.isNotEmpty()) {
                            tableRows.add(currentRowCells.joinToString(" | "))
                        }
                        "tbl" -> if (inTable) {
                            inTable = false
                            if (tableRows.isNotEmpty()) {
                                elements.add(SlideElement(kind = SlideElementKind.BODY, text = tableRows.joinToString("\n")))
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return elements
    }

    private fun parsePptxNotes(bytes: ByteArray): String {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        val sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && WriterCodec.localName(parser.name) == "t") {
                val txt = parser.nextText().trim()
                if (txt.isNotEmpty()) {
                    if (sb.isNotEmpty()) sb.append('\n')
                    sb.append(txt)
                }
            }
            event = parser.next()
        }
        return sb.toString()
    }

    private fun writePptx(presentation: ImpressPresentation, output: OutputStream) {
        val slides = presentation.slides.ifEmpty {
            listOf(
                SlideItem(
                    layout = SlideLayoutType.TITLE_SLIDE,
                    elements = listOf(SlideElement(kind = SlideElementKind.TITLE, text = presentation.title))
                )
            )
        }

        val slideListXml = slides.indices.joinToString("") { idx ->
            """<p:sldId id="${256 + idx}" r:id="rId${idx + 1}"/>"""
        }

        val presentationXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
  xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:sldIdLst>$slideListXml</p:sldIdLst>
  <p:sldSz cx="12192000" cy="6858000"/>
  <p:notesSz cx="6858000" cy="9144000"/>
</p:presentation>"""

        val presRels = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            slides.indices.forEach { idx ->
                append("""<Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide${idx + 1}.xml"/>""")
            }
            append("</Relationships>")
        }

        val contentTypes = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            append("""<Default Extension="xml" ContentType="application/xml"/>""")
            append("""<Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>""")
            slides.indices.forEach { idx ->
                append("""<Override PartName="/ppt/slides/slide${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
                append("""<Override PartName="/ppt/notesSlides/notesSlide${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.notesSlide+xml"/>""")
            }
            append("</Types>")
        }

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""

        val bgHex = presentation.theme.backgroundHex.removePrefix("#")

        ZipOutputStream(output).use { zos ->
            WriterCodec.putZipEntry(zos, "[Content_Types].xml", contentTypes)
            WriterCodec.putZipEntry(zos, "_rels/.rels", rootRels)
            WriterCodec.putZipEntry(zos, "ppt/presentation.xml", presentationXml)
            WriterCodec.putZipEntry(zos, "ppt/_rels/presentation.xml.rels", presRels)

            slides.forEachIndexed { idx, slide ->
                val shapesXml = StringBuilder()
                slide.elements.forEachIndexed { elIdx, el ->
                    val phType = when (el.kind) {
                        SlideElementKind.TITLE -> "title"
                        SlideElementKind.SUBTITLE -> "subTitle"
                        else -> "body"
                    }
                    val yOffset = 685800 + elIdx * 1650000
                    val height = if (el.kind == SlideElementKind.TITLE) 1143000 else 2800000
                    val sz = (el.fontSizeSp * 100).toInt()
                    val colorHex = (el.textColorHex ?: if (el.kind == SlideElementKind.TITLE) presentation.theme.titleColorHex else presentation.theme.bodyColorHex).removePrefix("#")

                    val parasXml = el.text.lines().joinToString("") { line ->
                        """<a:p><a:r><a:rPr lang="es-ES" sz="$sz" b="${if (el.bold) "1" else "0"}" i="${if (el.italic) "1" else "0"}"><a:solidFill><a:srgbClr val="$colorHex"/></a:solidFill></a:rPr><a:t>${WriterCodec.escapeXml(line)}</a:t></a:r></a:p>"""
                    }

                    shapesXml.append(
                        """<p:sp>
  <p:nvSpPr><p:cNvPr id="${elIdx + 2}" name="Forma ${elIdx + 1}"/><p:cNvSpPr/><p:nvPr><p:ph type="$phType"/></p:nvPr></p:nvSpPr>
  <p:spPr><a:xfrm><a:off x="685800" y="$yOffset"/><a:ext cx="10820400" cy="$height"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
  <p:txBody><a:bodyPr/><a:lstStyle/>$parasXml</p:txBody>
</p:sp>"""
                    )
                }

                val slideXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
  xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:bg><p:bgPr><a:solidFill><a:srgbClr val="$bgHex"/></a:solidFill></p:bgPr></p:bg>
    <p:spTree>
      <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
      <p:grpSpPr/>
      $shapesXml
    </p:spTree>
  </p:cSld>
</p:sld>"""

                val notesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:notes xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
  xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree>
    <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
    <p:grpSpPr/>
    <p:sp><p:nvSpPr><p:cNvPr id="2" name="Notas"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr><p:spPr/>
      <p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:r><a:t>${WriterCodec.escapeXml(slide.speakerNotes)}</a:t></a:r></a:p></p:txBody>
    </p:sp>
  </p:spTree></p:cSld>
</p:notes>"""

                WriterCodec.putZipEntry(zos, "ppt/slides/slide${idx + 1}.xml", slideXml)
                WriterCodec.putZipEntry(zos, "ppt/notesSlides/notesSlide${idx + 1}.xml", notesXml)
            }
        }
    }

    // ==================== ODP (OpenDocument Presentation) ====================

    private fun readOdp(input: InputStream, title: String): ImpressPresentation {
        val entries = WriterCodec.readZipEntries(input)
        val contentXml = entries["content.xml"]
            ?: return ImpressPresentation(
                title = title,
                format = DocumentFormat.ODP,
                slides = listOf(
                    SlideItem(
                        layout = SlideLayoutType.TITLE_SLIDE,
                        elements = listOf(SlideElement(kind = SlideElementKind.TITLE, text = title))
                    )
                )
            )

        val slides = mutableListOf<SlideItem>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(contentXml), "UTF-8")

        var inPage = false
        var inNotes = false
        var inFrame = false
        var frameClass = ""
        val currentElements = mutableListOf<SlideElement>()
        val frameLines = mutableListOf<String>()
        var currentLine = StringBuilder()
        var inP = false
        var notesText = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (WriterCodec.localName(parser.name)) {
                        "page" -> {
                            inPage = true
                            currentElements.clear()
                            notesText = StringBuilder()
                        }
                        "notes" -> if (inPage) inNotes = true
                        "frame" -> if (inPage && !inNotes) {
                            inFrame = true
                            frameClass = WriterCodec.attrValue(parser, "class").lowercase()
                            frameLines.clear()
                        }
                        "p" -> if (inFrame || inNotes) {
                            inP = true
                            currentLine = StringBuilder()
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inP) currentLine.append(parser.text ?: "")
                }
                XmlPullParser.END_TAG -> {
                    when (WriterCodec.localName(parser.name)) {
                        "p" -> if (inP) {
                            inP = false
                            val str = currentLine.toString().trim()
                            if (str.isNotEmpty()) {
                                if (inNotes) {
                                    if (notesText.isNotEmpty()) notesText.append('\n')
                                    notesText.append(str)
                                } else if (inFrame) {
                                    frameLines.add(str)
                                }
                            }
                        }
                        "frame" -> if (inFrame) {
                            inFrame = false
                            val text = frameLines.joinToString("\n")
                            if (text.isNotBlank()) {
                                val kind = when {
                                    frameClass == "title" -> SlideElementKind.TITLE
                                    frameClass == "subtitle" -> SlideElementKind.SUBTITLE
                                    currentElements.isEmpty() -> SlideElementKind.TITLE
                                    frameLines.size > 1 -> SlideElementKind.BULLETS
                                    else -> SlideElementKind.BODY
                                }
                                currentElements.add(SlideElement(kind = kind, text = text))
                            }
                        }
                        "notes" -> inNotes = false
                        "page" -> if (inPage) {
                            inPage = false
                            slides.add(
                                SlideItem(
                                    layout = if (slides.isEmpty()) SlideLayoutType.TITLE_SLIDE else SlideLayoutType.TITLE_AND_CONTENT,
                                    elements = currentElements.toList().ifEmpty {
                                        listOf(SlideElement(kind = SlideElementKind.TITLE, text = "Diapositiva ${slides.size + 1}"))
                                    },
                                    speakerNotes = notesText.toString()
                                )
                            )
                        }
                    }
                }
            }
            event = parser.next()
        }

        return ImpressPresentation(
            title = title,
            format = DocumentFormat.ODP,
            slides = slides.ifEmpty {
                listOf(
                    SlideItem(
                        layout = SlideLayoutType.TITLE_SLIDE,
                        elements = listOf(SlideElement(kind = SlideElementKind.TITLE, text = title))
                    )
                )
            }
        )
    }

    private fun writeOdp(presentation: ImpressPresentation, output: OutputStream) {
        val pagesXml = StringBuilder()
        presentation.slides.forEachIndexed { idx, slide ->
            pagesXml.append("<draw:page draw:name=\"Diapositiva${idx + 1}\">")
            slide.elements.forEachIndexed { elIdx, el ->
                val pClass = when (el.kind) {
                    SlideElementKind.TITLE -> "title"
                    SlideElementKind.SUBTITLE -> "subtitle"
                    else -> "outline"
                }
                val yCm = 1.5 + elIdx * 3.8
                pagesXml.append("<draw:frame presentation:class=\"$pClass\" svg:x=\"1.8cm\" svg:y=\"${yCm}cm\" svg:width=\"24cm\" svg:height=\"3.5cm\"><draw:text-box>")
                el.text.lines().forEach { line ->
                    pagesXml.append("<text:p>${WriterCodec.escapeXml(line)}</text:p>")
                }
                pagesXml.append("</draw:text-box></draw:frame>")
            }
            if (slide.speakerNotes.isNotBlank()) {
                pagesXml.append("<presentation:notes><draw:frame><draw:text-box><text:p>${WriterCodec.escapeXml(slide.speakerNotes)}</text:p></draw:text-box></draw:frame></presentation:notes>")
            }
            pagesXml.append("</draw:page>")
        }

        val contentXml = """<?xml version="1.0" encoding="UTF-8"?>
<office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0"
  xmlns:draw="urn:oasis:names:tc:opendocument:xmlns:drawing:1.0"
  xmlns:presentation="urn:oasis:names:tc:opendocument:xmlns:presentation:1.0"
  xmlns:svg="urn:oasis:names:tc:opendocument:xmlns:svg-compatible:1.0"
  xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0"
  office:version="1.3">
  <office:body><office:presentation>$pagesXml</office:presentation></office:body>
</office:document-content>"""

        val manifestXml = """<?xml version="1.0" encoding="UTF-8"?>
<manifest:manifest xmlns:manifest="urn:oasis:names:tc:opendocument:xmlns:manifest:1.0" manifest:version="1.3">
  <manifest:file-entry manifest:full-path="/" manifest:media-type="application/vnd.oasis.opendocument.presentation"/>
  <manifest:file-entry manifest:full-path="content.xml" manifest:media-type="text/xml"/>
</manifest:manifest>"""

        ZipOutputStream(output).use { zos ->
            WriterCodec.putStoredMimetype(zos, DocumentFormat.ODP.mimeType)
            WriterCodec.putZipEntry(zos, "META-INF/manifest.xml", manifestXml)
            WriterCodec.putZipEntry(zos, "content.xml", contentXml)
        }
    }
}
