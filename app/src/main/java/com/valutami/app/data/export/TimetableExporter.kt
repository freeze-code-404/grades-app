package com.valutami.app.data.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.data.local.entities.WeekPattern
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** One block of the exported table. [rowSpan] is in rows of [TimetableTable.rows]. */
data class TimetableCell(val day: Int, val row: Int, val rowSpan: Int, val slots: List<TimetableSlotEntity>)

data class TimetableTable(val days: List<Int>, val rows: List<IntRange>, val cells: List<TimetableCell>)

object TimetableExporter {
    private val dayNames = listOf("Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì", "Sabato", "Domenica")

    fun hhmm(minute: Int): String = String.format(Locale.ITALY, "%02d:%02d", minute / 60, minute % 60)

    /** Rows follow the real bell times instead of whole hours, so 8:15 lessons stay exact. */
    fun buildTable(slots: List<TimetableSlotEntity>): TimetableTable {
        val used = slots.map { it.dayOfWeek }
        val days = (1..maxOf(5, used.maxOrNull() ?: 5)).toList()
        val edges = slots.flatMap { listOf(it.startMinuteOfDay, it.endMinuteOfDay) }.distinct().sorted()
        val rows = edges.zipWithNext { a, b -> a until b }
            .filter { r -> slots.any { it.startMinuteOfDay < r.last + 1 && it.endMinuteOfDay > r.first } }
        fun at(day: Int, row: Int) = slots.filter {
            it.dayOfWeek == day && it.startMinuteOfDay <= rows[row].first && it.endMinuteOfDay >= rows[row].last + 1
        }.sortedBy { it.weekPattern.ordinal }

        val cells = mutableListOf<TimetableCell>()
        for (day in days) {
            var row = 0
            while (row < rows.size) {
                val here = at(day, row)
                var span = 1
                while (here.isNotEmpty() && row + span < rows.size && at(day, row + span) == here) span++
                if (here.isNotEmpty()) cells += TimetableCell(day, row, span, here)
                row += span
            }
        }
        return TimetableTable(days, rows, cells)
    }

    private fun subjectColor(subject: SubjectEntity?): Int =
        runCatching { Color.parseColor(subject?.colorHex ?: "#3344A8") }.getOrDefault(Color.rgb(51, 68, 168))

    private fun tint(color: Int, amount: Float): Int = Color.rgb(
        (Color.red(color) + (255 - Color.red(color)) * amount).toInt(),
        (Color.green(color) + (255 - Color.green(color)) * amount).toInt(),
        (Color.blue(color) + (255 - Color.blue(color)) * amount).toInt()
    )

    private fun slotLines(slot: TimetableSlotEntity, subject: SubjectEntity?): Pair<String, String> {
        val name = (subject?.name ?: "Lezione") + when (slot.weekPattern) {
            WeekPattern.EVERY_WEEK -> ""
            WeekPattern.WEEK_A -> " (sett. A)"
            WeekPattern.WEEK_B -> " (sett. B)"
        }
        return name to listOf(slot.room, subject?.teacherName.orEmpty()).filter { it.isNotBlank() }.joinToString(" • ")
    }

    fun draw(canvas: Canvas, width: Float, height: Float, title: String, slots: List<TimetableSlotEntity>, subjects: Map<String, SubjectEntity>) {
        val table = buildTable(slots)
        val unit = width / 842f
        val margin = 28f * unit
        canvas.drawColor(Color.WHITE)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 20, 20); textSize = 20f * unit; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText(
            TextUtils.ellipsize(title, titlePaint, width - margin * 2, TextUtils.TruncateAt.END).toString(),
            margin, margin + 16f * unit, titlePaint
        )
        val small = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(90, 93, 102); textSize = 8f * unit }
        canvas.drawText("Creato con ValutaMi", margin, height - margin + 12f * unit, small)
        if (table.rows.isEmpty()) return

        val top = margin + 34f * unit
        val timeWidth = 46f * unit
        val headerHeight = 22f * unit
        val columnWidth = (width - margin * 2 - timeWidth) / table.days.size
        val bodyTop = top + headerHeight
        val bodyHeight = height - margin - bodyTop - 6f * unit
        // Breaks stay visible but never squeeze lessons; lessons keep their proportions.
        val weights = table.rows.map { (it.last + 1 - it.first).coerceIn(25, 120).toFloat() }
        val rowTops = weights.runningFold(0f) { acc, w -> acc + w }.map { bodyTop + bodyHeight * it / weights.sum() }

        val head = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(40, 42, 50); textSize = 11f * unit; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
        }
        val hourPaint = TextPaint(small).apply { color = Color.rgb(40, 42, 50); textSize = 9.5f * unit; typeface = Typeface.DEFAULT_BOLD }
        val line = Paint().apply { color = Color.rgb(225, 227, 233); strokeWidth = 0.8f * unit }
        table.days.forEachIndexed { i, day ->
            canvas.drawText(dayNames[day - 1], margin + timeWidth + columnWidth * (i + 0.5f), top + 14f * unit, head)
        }
        table.rows.forEachIndexed { i, row ->
            canvas.drawLine(margin, rowTops[i], width - margin, rowTops[i], line)
            canvas.drawText(hhmm(row.first), margin, rowTops[i] + 11f * unit, hourPaint)
            canvas.drawText(hhmm(row.last + 1), margin, rowTops[i] + 21f * unit, small)
        }
        canvas.drawLine(margin, rowTops.last(), width - margin, rowTops.last(), line)

        val gap = 1.5f * unit
        for (cell in table.cells) {
            val cellLeft = margin + timeWidth + columnWidth * table.days.indexOf(cell.day)
            val cellTop = rowTops[cell.row]
            val each = (rowTops[cell.row + cell.rowSpan] - cellTop) / cell.slots.size
            cell.slots.forEachIndexed { i, slot ->
                val subject = subjects[slot.subjectId]
                val color = subjectColor(subject)
                val box = RectF(cellLeft + gap, cellTop + each * i + gap, cellLeft + columnWidth - gap, cellTop + each * (i + 1) - gap)
                canvas.drawRoundRect(box, 5f * unit, 5f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = tint(color, 0.82f) })
                canvas.drawRoundRect(RectF(box.left, box.top, box.left + 3f * unit, box.bottom), 1.5f * unit, 1.5f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
                drawCellText(canvas, box, slotLines(slot, subject), unit)
            }
        }
    }

    private fun drawCellText(canvas: Canvas, box: RectF, text: Pair<String, String>, unit: Float) {
        val width = (box.width() - 10f * unit).toInt()
        if (width <= 0) return
        fun layout(value: String, size: Float, bold: Boolean, lines: Int): StaticLayout {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (bold) Color.rgb(24, 24, 28) else Color.rgb(80, 83, 92)
                textSize = size * unit
                typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
            return StaticLayout.Builder.obtain(value, 0, value.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
                .setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).build()
        }
        val name = layout(text.first, 10f, true, if (box.height() > 34f * unit) 2 else 1)
        val detail = text.second.takeIf { it.isNotBlank() }?.let { layout(it, 8f, false, 1) }
        val showDetail = detail != null && name.height + detail.height + 3f * unit <= box.height()
        val total = name.height + if (showDetail) detail!!.height else 0
        canvas.save()
        canvas.clipRect(box)
        canvas.translate(box.left + 7f * unit, box.top + (box.height() - total) / 2f)
        name.draw(canvas)
        if (showDetail) {
            canvas.translate(0f, name.height.toFloat())
            detail!!.draw(canvas)
        }
        canvas.restore()
    }

    private fun exportFile(context: Context, name: String) =
        File(File(context.cacheDir, "exports").apply { mkdirs() }, name)

    fun exportPdf(context: Context, title: String, slots: List<TimetableSlotEntity>, subjects: Map<String, SubjectEntity>): File {
        val document = PdfDocument()
        try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(842, 595, 1).create()) // A4 landscape
            draw(page.canvas, 842f, 595f, title, slots, subjects)
            document.finishPage(page)
            return exportFile(context, "Orario_ValutaMi.pdf").also { file -> FileOutputStream(file).use(document::writeTo) }
        } finally {
            document.close()
        }
    }

    fun exportImage(context: Context, title: String, slots: List<TimetableSlotEntity>, subjects: Map<String, SubjectEntity>): File {
        val bitmap = Bitmap.createBitmap(2105, 1488, Bitmap.Config.ARGB_8888)
        try {
            draw(Canvas(bitmap), 2105f, 1488f, title, slots, subjects)
            return exportFile(context, "Orario_ValutaMi.png").also { file ->
                FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun exportXlsx(context: Context, title: String, slots: List<TimetableSlotEntity>, subjects: Map<String, SubjectEntity>): File =
        exportFile(context, "Orario_ValutaMi.xlsx").also { file ->
            FileOutputStream(file).use { writeXlsx(it, title, slots, subjects) }
        }

    /** A minimal but complete .xlsx: no library needed for one styled sheet. */
    fun writeXlsx(output: OutputStream, title: String, slots: List<TimetableSlotEntity>, subjects: Map<String, SubjectEntity>) {
        val table = buildTable(slots)
        val colors = slots.map { it.subjectId }.distinct()
        val fills = colors.joinToString("") { id ->
            val c = tint(subjectColor(subjects[id]), 0.75f)
            val rgb = String.format(Locale.ROOT, "FF%06X", c and 0xFFFFFF)
            "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"$rgb\"/><bgColor indexed=\"64\"/></patternFill></fill>"
        }
        val align = "<alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\"/>"
        val subjectStyles = colors.indices.joinToString("") { i ->
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"${i + 2}\" borderId=\"1\" xfId=\"0\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\">$align</xf>"
        }
        val styles = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="3"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="16"/><name val="Calibri"/></font></fonts><fills count="${colors.size + 2}"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>$fills</fills><borders count="2"><border><left/><right/><top/><bottom/><diagonal/></border><border><left style="thin"><color rgb="FFD0D3DB"/></left><right style="thin"><color rgb="FFD0D3DB"/></right><top style="thin"><color rgb="FFD0D3DB"/></top><bottom style="thin"><color rgb="FFD0D3DB"/></bottom><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="${colors.size + 3}"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1">$align</xf><xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>$subjectStyles</cellXfs></styleSheet>"""

        fun ref(column: Int, row: Int) = "${'A' + column}$row"
        fun text(column: Int, row: Int, style: Int, value: String) =
            "<c r=\"${ref(column, row)}\" s=\"$style\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${xml(value)}</t></is></c>"
        val merges = mutableListOf<String>()
        val rowsXml = StringBuilder()
        rowsXml.append("<row r=\"1\" ht=\"24\" customHeight=\"1\">${text(0, 1, 2, title)}</row>")
        rowsXml.append("<row r=\"2\">").append(text(0, 2, 1, "Ora"))
        table.days.forEachIndexed { i, day -> rowsXml.append(text(i + 1, 2, 1, dayNames[day - 1])) }
        rowsXml.append("</row>")
        table.rows.forEachIndexed { index, range ->
            val row = index + 3
            rowsXml.append("<row r=\"$row\" ht=\"42\" customHeight=\"1\">")
            rowsXml.append(text(0, row, 1, "${hhmm(range.first)}-${hhmm(range.last + 1)}"))
            table.days.forEachIndexed { i, day ->
                val cell = table.cells.firstOrNull { it.day == day && index in it.row until it.row + it.rowSpan } ?: return@forEachIndexed
                val style = colors.indexOf(cell.slots.first().subjectId) + 3
                if (cell.row == index) {
                    val value = cell.slots.joinToString("\n") { slot ->
                        val (name, detail) = slotLines(slot, subjects[slot.subjectId])
                        if (detail.isBlank()) name else "$name\n$detail"
                    }
                    rowsXml.append(text(i + 1, row, style, value))
                    if (cell.rowSpan > 1) merges += "<mergeCell ref=\"${ref(i + 1, row)}:${ref(i + 1, row + cell.rowSpan - 1)}\"/>"
                } else {
                    rowsXml.append("<c r=\"${ref(i + 1, row)}\" s=\"$style\"/>")
                }
            }
            rowsXml.append("</row>")
        }
        val mergeXml = if (merges.isEmpty()) "" else "<mergeCells count=\"${merges.size}\">${merges.joinToString("")}</mergeCells>"
        val sheet = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetPr><pageSetUpPr fitToPage="1"/></sheetPr><cols><col min="1" max="1" width="14" customWidth="1"/><col min="2" max="${table.days.size + 1}" width="22" customWidth="1"/></cols><sheetData>$rowsXml</sheetData>$mergeXml<pageSetup paperSize="9" orientation="landscape" fitToWidth="1" fitToHeight="1"/></worksheet>"""

        ZipOutputStream(output).use { zip ->
            fun entry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            entry("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/></Types>""")
            entry("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            entry("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Orario" sheetId="1" r:id="rId1"/></sheets></workbook>""")
            entry("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
            entry("xl/styles.xml", styles)
            entry("xl/worksheets/sheet1.xml", sheet)
        }
    }

    private fun xml(value: String): String = buildString {
        for (c in value) when {
            c == '&' -> append("&amp;")
            c == '<' -> append("&lt;")
            c == '>' -> append("&gt;")
            c == '"' -> append("&quot;")
            c < ' ' && c != '\n' && c != '\t' -> Unit // not allowed in XML 1.0
            else -> append(c)
        }
    }

    /** [activityContext] must be an Activity: Android refuses to print from any other context. */
    fun print(activityContext: Context, pdf: File) {
        val manager = activityContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val attributes = PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape()).build()
        manager.print("Orario ValutaMi", PdfFileAdapter(pdf), attributes)
    }

    private class PdfFileAdapter(private val file: File) : PrintDocumentAdapter() {
        override fun onLayout(old: PrintAttributes?, new: PrintAttributes, signal: CancellationSignal, callback: LayoutResultCallback, extras: Bundle?) {
            if (signal.isCanceled) return callback.onLayoutCancelled()
            val info = PrintDocumentInfo.Builder(file.name).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build()
            callback.onLayoutFinished(info, old != new)
        }

        override fun onWrite(pages: Array<out PageRange>, destination: ParcelFileDescriptor, signal: CancellationSignal, callback: WriteResultCallback) {
            runCatching {
                file.inputStream().use { input -> FileOutputStream(destination.fileDescriptor).use { input.copyTo(it) } }
            }.onSuccess { callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES)) }
                .onFailure { callback.onWriteFailed("Stampa non riuscita") }
        }
    }
}
