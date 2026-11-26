package com.scanpro.scanner.util

import android.graphics.BitmapFactory
import java.io.BufferedOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object DocxExporter {

    private const val EMU_PER_INCH = 914400L
    private const val MAX_IMG_W = 6_400_000L
    private const val MAX_IMG_H = 8_900_000L

    fun build(files: List<File>, output: File): Boolean {
        val valid = files.filter { it.exists() && it.length() > 0 }
        if (valid.isEmpty()) return false
        return runCatching {
            ZipOutputStream(BufferedOutputStream(output.outputStream())).use { zip ->
                put(zip, "[Content_Types].xml", contentTypes(valid.size))
                put(zip, "_rels/.rels", rootRels())
                put(zip, "word/document.xml", documentXml(valid))
                put(zip, "word/_rels/document.xml.rels", documentRels(valid.size))
                valid.forEachIndexed { index, file ->
                    zip.putNextEntry(ZipEntry("word/media/page${index + 1}.jpg"))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            true
        }.getOrDefault(false)
    }

    private fun put(zip: ZipOutputStream, name: String, text: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(text.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypes(pageCount: Int): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Default Extension="jpg" ContentType="image/jpeg"/>
          <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
        </Types>
    """.trimIndent()

    private fun rootRels(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
        </Relationships>
    """.trimIndent()

    private fun documentRels(pageCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..pageCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/page$i.jpg"/>"""  )
        }
        append("</Relationships>")
    }

    private fun documentXml(files: List<File>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" """)
        append("""xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" """)
        append("""xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" """)
        append("""xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" """)
        append("""xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">""")
        append("<w:body>")
        files.forEachIndexed { index, file ->
            val (w, h) = fitSize(file)
            val id = index + 1
            append("<w:p><w:pPr><w:jc w:val=\"center\"/></w:pPr><w:r><w:drawing>")
            append("<wp:inline distT=\"0\" distB=\"0\" distL=\"0\" distR=\"0\">")
            append("<wp:extent cx=\"$w\" cy=\"$h\"/>")
            append("<wp:effectExtent l=\"0\" t=\"0\" r=\"0\" b=\"0\"/>")
            append("<wp:docPr id=\"$id\" name=\"Page$id\"/>")
            append("<wp:cNvGraphicFramePr><a:graphicFrameLocks noChangeAspect=\"1\"/></wp:cNvGraphicFramePr>")
            append("<a:graphic><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">")
            append("<pic:pic><pic:nvPicPr><pic:cNvPr id=\"$id\" name=\"page$id.jpg\"/><pic:cNvPicPr/></pic:nvPicPr>")
            append("<pic:blipFill><a:blip r:embed=\"rId$id\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>")
            append("<pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"$w\" cy=\"$h\"/></a:xfrm>")
            append("<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr>")
            append("</pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>")
            if (index != files.lastIndex) {
                append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>")
            }
        }
        append("<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/>")
        append("<w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" w:left=\"1134\" w:header=\"709\" w:footer=\"709\" w:gutter=\"0\"/>")
        append("</w:sectPr></w:body></w:document>")
    }

    private fun fitSize(file: File): Pair<Long, Long> {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        val srcW = options.outWidth.coerceAtLeast(1)
        val srcH = options.outHeight.coerceAtLeast(1)
        val ratio = minOf(
            MAX_IMG_W.toDouble() / srcW,
            MAX_IMG_H.toDouble() / srcH,
        )
        val w = (srcW * ratio).toLong().coerceAtLeast(1L)
        val h = (srcH * ratio).toLong().coerceAtLeast(1L)
        return (w / 1000L) * 1000L to (h / 1000L) * 1000L
    }
}
