package com.valutami.app

import android.app.Application
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.valutami.app.data.export.TimetableExporter
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.data.local.entities.WeekPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TimetableExportTest {
    private val subjects = listOf("Matematica" to "#3344A8", "Storia & <Civica>" to "#E53935")
        .mapIndexed { i, (n, c) -> SubjectEntity(id = "s$i", careerId = "c", name = n, shortCode = "X$i", colorHex = c, teacherName = "Prof. \"Rossi\"") }.associateBy { it.id }

    private fun slot(id: String, sub: Int, day: Int, start: Int, end: Int, week: WeekPattern = WeekPattern.EVERY_WEEK) =
        TimetableSlotEntity(id = id, careerId = "c", subjectId = "s$sub", dayOfWeek = day, startMinuteOfDay = start, endMinuteOfDay = end, weekPattern = week, room = "Aula 2")

    private val slots = listOf(
        slot("a", 0, 1, 495, 615), slot("b", 1, 1, 630, 690), slot("c", 1, 2, 495, 555),
        slot("d", 0, 6, 555, 615, WeekPattern.WEEK_A), slot("e", 1, 6, 555, 615, WeekPattern.WEEK_B)
    )

    @Test
    fun tableFollowsBellTimesAndSpansDoubleHours() {
        val table = TimetableExporter.buildTable(slots)
        assertEquals(listOf(1, 2, 3, 4, 5, 6), table.days)
        assertEquals(listOf(495, 555, 630), table.rows.map { it.first })
        assertEquals(2, table.cells.single { it.slots.first().id == "a" }.rowSpan)
        assertEquals(2, table.cells.single { it.day == 6 }.slots.size)
        assertTrue(TimetableExporter.buildTable(emptyList()).rows.isEmpty())
    }

    @Test
    fun xlsxIsValidXmlWithEscapedTextAndMerges() {
        val bytes = ByteArrayOutputStream().also { TimetableExporter.writeXlsx(it, "Orario 1ª A", slots, subjects) }.toByteArray()
        val parts = mutableMapOf<String, ByteArray>()
        ZipInputStream(bytes.inputStream()).use { zip -> while (true) { val e = zip.nextEntry ?: break; parts[e.name] = zip.readBytes() } }
        assertEquals(6, parts.size)
        parts.values.forEach { DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it.inputStream()) }
        val sheet = parts.getValue("xl/worksheets/sheet1.xml").decodeToString()
        assertTrue(sheet.contains("Storia &amp; &lt;Civica&gt;"))
        assertTrue(sheet.contains("<mergeCell ref=\"B3:B4\"/>"))
        java.io.File("build/test-orario.xlsx").writeBytes(bytes)
    }

    @Test
    fun imageIsDrawn() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val file = TimetableExporter.exportImage(context, "Orario 1ª A", slots, subjects)
        val bitmap = BitmapFactory.decodeFile(file.path)
        assertEquals(2105, bitmap.width)
        file.copyTo(java.io.File("build/test-orario.png"), overwrite = true)
    }
}
