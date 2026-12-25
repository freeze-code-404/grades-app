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
}
