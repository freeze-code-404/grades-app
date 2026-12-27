package com.valutami.app.data.export

import com.valutami.app.data.local.DemoDataSeeder
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CareerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvAndJsonSerializationTest {

    @Test
    fun jsonBackupRoundTripPreservesDemoData() {
        val original = DemoDataSeeder.buildDemoPayload()
        val raw = JsonBackupManager.serialize(original)
        val decoded = JsonBackupManager.deserialize(raw).getOrThrow()

        assertEquals(original.careers.size, decoded.careers.size)
        assertEquals(original.agendas.size, decoded.agendas.size)
        assertEquals(original.subjects.size, decoded.subjects.size)
        assertEquals(original.schoolGrades.size, decoded.schoolGrades.size)
        assertEquals(original.universityExams.size, decoded.universityExams.size)
        assertEquals(original.partialExams.size, decoded.partialExams.size)
    }

    @Test
    fun csvImportParsesSchoolGradesAndFlagsErrors() {
        val schoolCareer = CareerEntity("c1", "Liceo", CareerType.SCUOLA, "2026/2027")
        val csv = """
            Materia;Voto;Categoria;Peso;Data;Argomento
            Matematica;7+;Scritto;100;12/10/2026;Limiti
            Fisica;6½;Orale;80;2026-10-15;"Moto, forze"
            Storia;99;Orale;100;16/10/2026;Errore voto
        """.trimIndent()

        val preview = CsvImportExportManager.previewImport(csv, schoolCareer)
        assertEquals(3, preview.size)
        assertTrue(preview[0].isValid)
        assertEquals(7.25, preview[0].parsedValue!!, 0.001)
        assertTrue(preview[1].isValid)
        assertEquals(6.50, preview[1].parsedValue!!, 0.001)
        assertEquals("Moto, forze", preview[1].topic)
        assertFalse(preview[2].isValid)
    }

    @Test
    fun csvImportParsesUniversityExamsAndLode() {
        val uniCareer = CareerEntity("u1", "Informatica", CareerType.UNIVERSITA, "2026/2027")
        val csv = """
            Materia;Voto;CFU;Data
            Algoritmi;30L;12;20/01/2026
            Inglese B2;Idoneo;3;01/02/2026
            Analisi;27;9;15/02/2026
        """.trimIndent()

        val preview = CsvImportExportManager.previewImport(csv, uniCareer)
        assertEquals(3, preview.size)
        assertTrue(preview[0].isLode)
        assertEquals(12, preview[0].cfu)
        assertTrue(preview[1].isIdoneita)
        assertEquals(27.0, preview[2].parsedValue!!, 0.001)
    }

    @Test
    fun legacyBackupV1WithoutTodosOrAgendasDeserializesSafely() {
        val legacyJson = """
            {
              "schemaVersion": 1,
              "careers": [{"id":"c1","name":"Liceo Vecchio","type":"SCUOLA","academicYearLabel":"2025/2026"}],
              "subjects": [{"id":"s1","careerId":"c1","name":"Matematica","shortCode":"MAT","colorHex":"#3949AB","targetGrade":7.5}],
              "schoolGrades": [{"id":"g1","careerId":"c1","subjectId":"s1","periodId":"p1","numericValue":8.0,"displayLabel":"8","dateEpochDay":20000}]
            }
        """.trimIndent()
        val decoded = JsonBackupManager.deserialize(legacyJson).getOrThrow()
        assertEquals(1, decoded.careers.size)
        assertEquals("Liceo Vecchio", decoded.careers.first().name)
        assertEquals(1, decoded.schoolGrades.size)
        assertEquals(0, decoded.todos.size)
        assertEquals(0, decoded.agendas.size)
    }

    @Test
    fun pdfReportAnalyticsBuilderPreparesChartsAndForecasts() {
        val payload = DemoDataSeeder.buildDemoPayload()
        val schoolCareer = payload.careers.first { it.type == CareerType.SCUOLA }
        val schoolModel = PdfReportAnalyticsBuilder.build(
            career = schoolCareer,
            subjects = payload.subjects.filter { it.careerId == schoolCareer.id },
            schoolGrades = payload.schoolGrades.filter { it.careerId == schoolCareer.id },
            universityExams = emptyList(),
            attendance = payload.attendanceRecords.filter { it.careerId == schoolCareer.id }
        )
        assertTrue(schoolModel.isSchool)
        assertTrue(schoolModel.trendPoints.isNotEmpty())
        assertTrue(schoolModel.subjectBars.isNotEmpty())
        assertTrue(schoolModel.creditRangeText != null)

        val uniCareer = payload.careers.first { it.type == CareerType.UNIVERSITA }
        val uniModel = PdfReportAnalyticsBuilder.build(
            career = uniCareer,
            subjects = payload.subjects.filter { it.careerId == uniCareer.id },
            schoolGrades = emptyList(),
            universityExams = payload.universityExams.filter { it.careerId == uniCareer.id },
            attendance = emptyList()
        )
        assertFalse(uniModel.isSchool)
        assertEquals(4, uniModel.uniScenarios.size)
        assertTrue(uniModel.projectedDegree110 != null)
    }

    @Test
    fun backupV5RoundTripPreservesActivityHistoryAndScuolaMediaDemo() {
        val original = DemoDataSeeder.buildScuolaMediaDemoPayload()
        assertEquals(5, original.schemaVersion)
        assertEquals(CareerType.SCUOLA_MEDIA, original.careers.single().type)
        assertTrue(original.subjects.size >= 10)
        assertTrue(original.activityHistory.isNotEmpty())

        val json = JsonBackupManager.serialize(original)
        val decoded = JsonBackupManager.deserialize(json).getOrThrow()
        assertEquals(5, decoded.schemaVersion)
        assertEquals(original.careers.size, decoded.careers.size)
        assertEquals(CareerType.SCUOLA_MEDIA, decoded.careers.single().type)
        assertEquals(original.activityHistory.size, decoded.activityHistory.size)
        assertEquals(original.activityHistory.first().actionTitle, decoded.activityHistory.first().actionTitle)

        // Verify PdfReportAnalyticsBuilder treats SCUOLA_MEDIA as school 1-10 with no MIM credits
        val mediaModel = PdfReportAnalyticsBuilder.build(
            career = decoded.careers.single(),
            subjects = decoded.subjects,
            schoolGrades = decoded.schoolGrades,
            universityExams = emptyList(),
            attendance = emptyList()
        )
        assertTrue(mediaModel.isSchool)
        assertEquals(null, mediaModel.creditRangeText)
    }

    @Test
    fun legacyBackupsV3AndV4DeserializeSafelyWithEmptyActivityHistory() {
        val legacyV3 = """
            {
              "schemaVersion": 3,
              "careers": [{"id":"c3","name":"3ª Media","type":"SCUOLA_MEDIA","academicYearLabel":"2025/2026"}],
              "agendaEvents": [{"id":"e1","careerId":"c3","type":"VERIFICA","title":"Verifica","dateEpochDay":20000}],
              "todos": [{"id":"t1","careerId":"c3","title":"Studiare"}]
            }
        """.trimIndent()
        val decodedV3 = JsonBackupManager.deserialize(legacyV3).getOrThrow()
        assertEquals(3, decodedV3.schemaVersion)
        assertEquals(CareerType.SCUOLA_MEDIA, decodedV3.careers.single().type)
        assertFalse(decodedV3.agendaEvents.single().urgentCallAlert)
        assertEquals(null, decodedV3.todos.single().reminderMinutesBefore)
        assertTrue(decodedV3.activityHistory.isEmpty())

        val legacyV4 = """
            {
              "schemaVersion": 4,
              "careers": [{"id":"c4","name":"Liceo","type":"SCUOLA","academicYearLabel":"2025/2026"}],
              "unknownFutureField": "ignored"
            }
        """.trimIndent()
        val decodedV4 = JsonBackupManager.deserialize(legacyV4).getOrThrow()
        assertEquals(4, decodedV4.schemaVersion)
        assertEquals(1, decodedV4.careers.size)
        assertTrue(decodedV4.activityHistory.isEmpty())
    }

    @Test
    fun emptyJsonAndBackupWithoutCareersAreRejected() {
        assertTrue(JsonBackupManager.deserialize("{}").isFailure)
        assertTrue(JsonBackupManager.deserialize("""{"schemaVersion": 5, "activityHistory": []}""").isFailure)
        assertTrue(JsonBackupManager.deserialize("""{"schemaVersion": 5, "careers": []}""").isFailure)
    }

    @Test
    fun csvImportSanitizesNonFiniteNegativeAndOutOfRangeWeights() {
        val schoolCareer = CareerEntity("c1", "Liceo", CareerType.SCUOLA, "2026/2027")
        val csv = """
            Materia;Voto;Categoria;Peso;Data;Argomento
            Matematica;7;Scritto;NaN;12/10/2026;Test NaN
            Fisica;8;Orale;Infinity;13/10/2026;Test Inf
            Storia;6;Orale;-Infinity;14/10/2026;Test NegInf
            Latino;7;Scritto;-50;15/10/2026;Test Neg
            Inglese;9;Scritto;0;16/10/2026;Test Zero
            Scienze;7;Pratico;;17/10/2026;Test Empty
            Arte;8;Pratico;600;18/10/2026;Test High
            Musica;7;Pratico;0.5;19/10/2026;Test Low
            Informatica;8;Pratico;80,5;20/10/2026;Test Comma
        """.trimIndent()

        val preview = CsvImportExportManager.previewImport(csv, schoolCareer)
        assertEquals(9, preview.size)
        preview.forEach { assertTrue("Row ${it.lineNumber} should be valid", it.isValid) }
        assertEquals(100.0, preview[0].weightPercent, 0.001)
        assertEquals(100.0, preview[1].weightPercent, 0.001)
        assertEquals(100.0, preview[2].weightPercent, 0.001)
        assertEquals(100.0, preview[3].weightPercent, 0.001)
        assertEquals(100.0, preview[4].weightPercent, 0.001)
        assertEquals(100.0, preview[5].weightPercent, 0.001)
        assertEquals(500.0, preview[6].weightPercent, 0.001)
        assertEquals(1.0, preview[7].weightPercent, 0.001)
        assertEquals(80.5, preview[8].weightPercent, 0.001)

        val entities = CsvImportExportManager.buildImportEntities(preview, schoolCareer, "p1", emptyList())
        assertEquals(9, entities.schoolGrades.size)
        entities.schoolGrades.forEach { g ->
            assertTrue("Non-finite weight for ${g.topic}: ${g.weightPercent}", g.weightPercent.isFinite() && g.weightPercent > 0.0)
        }
    }

    @Test
    fun exportedGradesComeBackTheSameAndNeverAsFormulas() {
        val career = CareerEntity("c1", "Liceo", CareerType.SCUOLA, "2026/2027")
        val subject = com.valutami.app.data.local.entities.SubjectEntity("s", "c1", name = "Fisica", shortCode = "FIS", colorHex = "#000000")
        fun grade(id: String, topic: String, counts: Boolean) = com.valutami.app.data.local.entities.SchoolGradeEntity(
            id, "c1", "s", "p", 7.25, "7+", countsInAverage = counts, dateEpochDay = 20_000L + id.toInt(), topic = topic
        )
        val topics = listOf("=HYPERLINK(\"http://x\";\"premi\")", "@cmd", "-6 gradi", "Moto; \"rettilineo\"")
        val csv = CsvImportExportManager.exportSchoolGradesToCsv(listOf(subject), emptyList(), topics.mapIndexed { i, topic -> grade("$i", topic, counts = i != 1) })
        csv.lines().drop(1).filter { it.isNotBlank() }.forEach { line ->
            CsvImportExportManager.splitCsvLine(line, ';').forEach { cell -> assertTrue(cell, cell.firstOrNull() !in listOf('=', '@')) }
        }
        assertTrue("grades stay readable", csv.contains(";7+;"))
        val back = CsvImportExportManager.previewImport(csv, career)
        assertEquals(topics, back.map { it.topic })
        assertEquals(listOf(true, false, true, true), back.map { it.countsInAverage })
        assertTrue(back.all { it.parsedValue == 7.25 })
    }
}
