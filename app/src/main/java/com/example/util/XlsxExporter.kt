package com.example.util

import com.example.data.SheetFormat
import com.example.data.local.SavedAccountEntity
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object XlsxExporter {

    fun suggestedXlsxFileName(): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.US).format(Date())
        return "raj-insta-accounts-$stamp.xlsx"
    }

    fun writeXlsx(
        outputStream: OutputStream,
        accounts: List<SavedAccountEntity>,
        format: SheetFormat
    ) {
        val headers = when (format) {
            SheetFormat.NUMBER_PASSWORD_COOKIES -> listOf("SL", "Number", "Password", "Cookies")
            SheetFormat.NUMBER_PASSWORD_2FA -> listOf("SL", "Number", "Password", "2FA")
        }

        val colWidths = headers.map { header ->
            when (header) {
                "Cookies" -> 42
                "2FA" -> 30
                "Password" -> 24
                "Number" -> 20
                else -> 10
            }
        }

        val rows: List<List<CellValue>> = buildList {
            add(headers.map { CellValue.Text(it, isHeader = true) })
            accounts.forEachIndexed { index, acc ->
                val sl = CellValue.Number(index + 1)
                val number = CellValue.Text(acc.number)
                val password = CellValue.Text(acc.password)
                when (format) {
                    SheetFormat.NUMBER_PASSWORD_COOKIES -> {
                        add(listOf(sl, number, password, CellValue.Text(acc.cookies)))
                    }
                    SheetFormat.NUMBER_PASSWORD_2FA -> {
                        add(listOf(sl, number, password, CellValue.Text(acc.twoFa)))
                    }
                }
            }
        }

        ZipOutputStream(outputStream).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", contentTypesXml())
            writeZipEntry(zip, "_rels/.rels", rootRelsXml())
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", workbookXml(format.sheetName))
            writeZipEntry(zip, "xl/styles.xml", stylesXml())
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", worksheetXml(colWidths, rows))
        }
    }

    private sealed interface CellValue {
        data class Number(val value: Int) : CellValue
        data class Text(val value: String, val isHeader: Boolean = false) : CellValue
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun escapeXml(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> {
                    val code = ch.code
                    if (code == 0x9 || code == 0xA || code == 0xD || code >= 0x20) {
                        append(ch)
                    }
                }
            }
        }
    }

    private fun colLetter(zeroBasedCol: Int): String {
        var n = zeroBasedCol
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun contentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-package.spreadsheetml.main+xml"/>
          <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-package.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-package.spreadsheetml.styles+xml"/>
        </Types>
    """.trimIndent()

    private fun rootRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    private fun workbookRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
          <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
        </Relationships>
    """.trimIndent()

    private fun workbookXml(sheetName: String): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets>
            <sheet name="${escapeXml(sheetName)}" sheetId="1" r:id="rId1"/>
          </sheets>
        </workbook>
    """.trimIndent()

    private fun stylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <fonts count="2">
            <font><sz val="11"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><name val="Calibri"/></font>
          </fonts>
          <fills count="2">
            <fill><patternFill patternType="none"/></fill>
            <fill><patternFill patternType="gray125"/></fill>
          </fills>
          <borders count="1">
            <border><left/><right/><top/><bottom/><diagonal/></border>
          </borders>
          <cellStyleXfs count="1">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
          </cellStyleXfs>
          <cellXfs count="2">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
            <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
          </cellXfs>
        </styleSheet>
    """.trimIndent()

    private fun worksheetXml(colWidths: List<Int>, rows: List<List<CellValue>>): String {
        val colsXml = buildString {
            append("<cols>")
            colWidths.forEachIndexed { idx, w ->
                val colNum = idx + 1
                append("<col min=\"$colNum\" max=\"$colNum\" width=\"$w\" customWidth=\"1\"/>")
            }
            append("</cols>")
        }

        val rowsXml = buildString {
            rows.forEachIndexed { rIdx, row ->
                val rowNum = rIdx + 1
                append("<row r=\"$rowNum\">")
                row.forEachIndexed { cIdx, cell ->
                    val ref = "${colLetter(cIdx)}$rowNum"
                    when (cell) {
                        is CellValue.Number -> {
                            append("<c r=\"$ref\" t=\"n\"><v>${cell.value}</v></c>")
                        }
                        is CellValue.Text -> {
                            val styleAttr = if (cell.isHeader) " s=\"1\"" else ""
                            append("<c r=\"$ref\"$styleAttr t=\"inlineStr\"><is><t>${escapeXml(cell.value)}</t></is></c>")
                        }
                    }
                }
                append("</row>")
            }
        }

        return """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              $colsXml
              <sheetData>$rowsXml</sheetData>
            </worksheet>
        """.trimIndent()
    }
}
