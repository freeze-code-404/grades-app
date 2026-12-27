package com.valutami.app.data.export

import com.valutami.app.data.local.entities.AcademicPeriodEntity
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.ExamStatus
import com.valutami.app.data.local.entities.GradeCategory
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.UniversityExamEntity
import com.valutami.app.domain.calculator.GradeModifierParser
import com.valutami.app.domain.calculator.parsePositiveFiniteDouble
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

data class CsvImportRowPreview(
    val lineNumber: Int,
    val subjectName: String,
    val gradeRaw: String,
    val parsedValue: Double?,
    val isLode: Boolean = false,
    val isIdoneita: Boolean = false,
    val cfu: Int = 6,
    val category: GradeCategory = GradeCategory.SCRITTO,
    val weightPercent: Double = 100.0,
    val date: LocalDate,
    val topic: String = "",
    val countsInAverage: Boolean = true,
    val error: String? = null
) {
    val isValid: Boolean get() = error == null
}

data class CsvImportResult(
    val addedSubjects: List<SubjectEntity>,
    val schoolGrades: List<SchoolGradeEntity>,
    val universityExams: List<UniversityExamEntity>,
    val skippedRows: Int
)

object CsvImportExportManager {
    private val italianDateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val isoDateFmt = DateTimeFormatter.ISO_LOCAL_DATE

    fun exportSchoolGradesToCsv(
        subjects: List<SubjectEntity>,
        periods: List<AcademicPeriodEntity>,
        grades: List<SchoolGradeEntity>
    ): String {
        val subjectMap = subjects.associateBy { it.id }
        val periodMap = periods.associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine("Materia;Periodo;Voto;ValoreNumerico;Categoria;PesoPercent;FaMedia;Data;Argomento;Note")
        grades.sortedBy { it.dateEpochDay }.forEach { g ->
            val sub = subjectMap[g.subjectId]?.name ?: "Materia"
            val per = periodMap[g.periodId]?.name ?: ""
            val date = LocalDate.ofEpochDay(g.dateEpochDay).format(italianDateFmt)
            sb.appendLine(
                listOf(
                    escapeCsv(sub),
                    escapeCsv(per),
                    escapeCsv(g.displayLabel),
                    String.format(java.util.Locale.US, "%.2f", g.numericValue),
                    g.category.name,
                    String.format(java.util.Locale.US, "%.0f", g.weightPercent),
                    if (g.countsInAverage) "SI" else "NO",
                    date,
                    escapeCsv(g.topic),
                    escapeCsv(g.notes)
                ).joinToString(";")
            )
        }
        return sb.toString()
    }

    fun exportUniversityExamsToCsv(
        subjects: List<SubjectEntity>,
        exams: List<UniversityExamEntity>
    ): String {
        val subjectMap = subjects.associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine("Materia;Stato;Voto;CFU;FaMedia;Data;Note")
        exams.sortedBy { it.dateEpochDay ?: Long.MAX_VALUE }.forEach { e ->
            val sub = subjectMap[e.subjectId]?.name ?: "Esame"
            val gradeStr = when {
                e.isIdoneita -> "IDONEO"
                e.grade != null && e.isLode -> "${e.grade}L"
                e.grade != null -> e.grade.toString()
                else -> ""
            }
            val dateStr = e.dateEpochDay?.let { LocalDate.ofEpochDay(it).format(italianDateFmt) } ?: ""
            sb.appendLine(
                listOf(
                    escapeCsv(sub),
                    e.status.name,
                    gradeStr,
                    e.cfu.toString(),
                    if (e.countsInAverage) "SI" else "NO",
                    dateStr,
                    escapeCsv(e.notes)
                ).joinToString(";")
            )
        }
        return sb.toString()
    }

    fun previewImport(csvText: String, career: CareerEntity): List<CsvImportRowPreview> {
        val lines = csvText.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        val firstLine = lines.first()
        val delimiter = if (firstLine.count { it == ';' } >= firstLine.count { it == ',' }) ';' else ','
        val firstCells = splitCsvLine(firstLine, delimiter).map { it.trim().lowercase() }
        val hasHeader = firstCells.any {
            it.contains("materia") || it.contains("voto") || it.contains("esame") || it.contains("subject")
        }
        val dataLines = if (hasHeader) lines.drop(1) else lines
        val startLineNum = if (hasHeader) 2 else 1

        val colMateria = firstCells.indexOfFirst { it.contains("materia") || it.contains("corso") || it.contains("subject") }
            .let { if (hasHeader && it >= 0) it else 0 }
        val colVoto = firstCells.indexOfFirst { it == "voto" || it.contains("valutaz") || it.contains("grade") }
            .let { if (hasHeader && it >= 0) it else 1 }
        val colCategoria = if (hasHeader) firstCells.indexOfFirst { it.contains("cat") || it.contains("tipo") } else -1
        val colPeso = if (hasHeader) firstCells.indexOfFirst { it.contains("peso") || it.contains("weight") } else -1
        val colCfu = if (hasHeader) firstCells.indexOfFirst { it.contains("cfu") || it.contains("credit") } else -1
        val colData = if (hasHeader) firstCells.indexOfFirst { it.contains("data") || it.contains("date") } else 2
        val colArgomento = if (hasHeader) firstCells.indexOfFirst { it.contains("argom") || it.contains("note") || it.contains("topic") } else -1

        val colFaMedia = if (hasHeader) firstCells.indexOfFirst { it == "famedia" || it.contains("fa media") } else -1

        val rows = dataLines.mapIndexed { idx, rawLine ->
            val cells = splitCsvLine(rawLine, delimiter)
            val lineNumber = startLineNum + idx
            val subjectName = cells.getOrNull(colMateria)?.trim().orEmpty()
            val gradeRaw = cells.getOrNull(colVoto)?.trim().orEmpty()
            val dateRaw = if (colData >= 0) cells.getOrNull(colData)?.trim().orEmpty() else ""
            val parsedDate = parseDate(dateRaw) ?: LocalDate.now()
            val topic = if (colArgomento >= 0) cells.getOrNull(colArgomento)?.trim().orEmpty() else ""

            if (subjectName.isBlank()) {
                return@mapIndexed CsvImportRowPreview(
                    lineNumber = lineNumber,
                    subjectName = "",
                    gradeRaw = gradeRaw,
                    parsedValue = null,
                    date = parsedDate,
                    topic = topic,
                    error = "Nome materia mancante"
                )
            }

            if (career.type.isSchool1To10) {
                val parsed = GradeModifierParser.parse(
                    input = gradeRaw,
                    plusModifier = career.plusModifier,
                    minusModifier = career.minusModifier,
                    halfModifier = career.halfModifier
                )
                val cat = parseCategory(if (colCategoria >= 0) cells.getOrNull(colCategoria) else null)
                val weight = if (colPeso >= 0) {
                    cells.getOrNull(colPeso)
                        ?.let(::parsePositiveFiniteDouble)
                        ?.coerceIn(1.0, 500.0)
                        ?: 100.0
                } else 100.0
                CsvImportRowPreview(
                    lineNumber = lineNumber,
                    subjectName = subjectName,
                    gradeRaw = gradeRaw,
                    parsedValue = parsed,
                    category = cat,
                    weightPercent = weight,
                    date = parsedDate,
                    topic = topic,
                    error = if (parsed == null) "Voto non valido: '$gradeRaw'" else null
                )
            } else {
                val cfu = if (colCfu >= 0) {
                    cells.getOrNull(colCfu)?.trim()?.toIntOrNull()?.coerceIn(1, 60) ?: 6
                } else 6
                val upper = gradeRaw.uppercase()
                when {
                    upper.contains("IDON") || upper == "PASS" -> CsvImportRowPreview(
                        lineNumber = lineNumber,
                        subjectName = subjectName,
                        gradeRaw = "Idoneo",
                        parsedValue = null,
                        isIdoneita = true,
                        cfu = cfu,
                        date = parsedDate,
                        topic = topic
                    )
                    upper == "30L" || upper == "30 E LODE" || upper == "30+LODE" || upper == "30 LODE" -> CsvImportRowPreview(
                        lineNumber = lineNumber,
                        subjectName = subjectName,
                        gradeRaw = "30L",
                        parsedValue = 30.0,
                        isLode = true,
                        cfu = cfu,
                        date = parsedDate,
                        topic = topic
                    )
                    else -> {
                        val intGrade = upper.toIntOrNull()
                        if (intGrade != null && intGrade in 18..30) {
                            CsvImportRowPreview(
                                lineNumber = lineNumber,
                                subjectName = subjectName,
                                gradeRaw = intGrade.toString(),
                                parsedValue = intGrade.toDouble(),
                                cfu = cfu,
                                date = parsedDate,
                                topic = topic
                            )
                        } else {
                            CsvImportRowPreview(
                                lineNumber = lineNumber,
                                subjectName = subjectName,
                                gradeRaw = gradeRaw,
                                parsedValue = null,
                                cfu = cfu,
                                date = parsedDate,
                                topic = topic,
                                error = "Voto universitario non valido (18–30, 30L o Idoneo)"
                            )
                        }
                    }
                }
            }
        }
        return rows.mapIndexed { idx, row ->
            val counts = colFaMedia < 0 || splitCsvLine(dataLines[idx], delimiter).getOrNull(colFaMedia)?.trim()?.uppercase() != "NO"
            row.copy(topic = unescapeFormula(row.topic), countsInAverage = counts)
        }
    }

    fun buildImportEntities(
        previews: List<CsvImportRowPreview>,
        career: CareerEntity,
        defaultPeriodId: String,
        existingSubjects: List<SubjectEntity>
    ): CsvImportResult {
        val now = System.currentTimeMillis()
        val subjectByName = existingSubjects.associateBy { it.name.trim().lowercase() }.toMutableMap()
        val newSubjects = mutableListOf<SubjectEntity>()
        val grades = mutableListOf<SchoolGradeEntity>()
        val exams = mutableListOf<UniversityExamEntity>()
        var skipped = 0
        val palette = listOf("#3949AB", "#00897B", "#D81B60", "#F4511E", "#8E24AA", "#1E88E5", "#43A047", "#6D4C41")

        previews.forEach { row ->
            if (!row.isValid) {
                skipped++
                return@forEach
            }
            val key = row.subjectName.trim().lowercase()
            val subject = subjectByName.getOrPut(key) {
                val created = SubjectEntity(
                    id = UUID.randomUUID().toString(),
                    careerId = career.id,
                    periodId = defaultPeriodId.takeIf { career.type == CareerType.UNIVERSITA },
                    name = row.subjectName.trim(),
                    shortCode = row.subjectName.trim().take(3).uppercase(),
                    colorHex = palette[(subjectByName.size + newSubjects.size) % palette.size],
                    targetGrade = if (career.type.isSchool1To10) 7.0 else 27.0,
                    cfu = row.cfu,
                    countsInAverage = !row.isIdoneita && row.countsInAverage,
                    updatedAt = now
                )
                newSubjects += created
                created
            }

            if (career.type.isSchool1To10 && row.parsedValue != null) {
                grades += SchoolGradeEntity(
                    id = UUID.randomUUID().toString(),
                    careerId = career.id,
                    subjectId = subject.id,
                    periodId = defaultPeriodId,
                    numericValue = row.parsedValue,
                    displayLabel = GradeModifierParser.format(
                        row.parsedValue,
                        career.plusModifier,
                        career.minusModifier,
                        career.halfModifier
                    ),
                    category = row.category,
                    weightPercent = row.weightPercent.takeIf { it.isFinite() && it > 0.0 }?.coerceIn(1.0, 500.0) ?: 100.0,
                    countsInAverage = row.countsInAverage,
                    dateEpochDay = row.date.toEpochDay(),
                    topic = row.topic,
                    updatedAt = now
                )
            } else if (career.type == CareerType.UNIVERSITA) {
                exams += UniversityExamEntity(
                    id = UUID.randomUUID().toString(),
                    careerId = career.id,
                    subjectId = subject.id,
                    periodId = defaultPeriodId,
                    status = ExamStatus.SUPERATO,
                    grade = if (row.isIdoneita) null else row.parsedValue?.toInt(),
                    isLode = row.isLode,
                    isIdoneita = row.isIdoneita,
                    cfu = row.cfu,
                    countsInAverage = !row.isIdoneita && row.countsInAverage,
                    dateEpochDay = row.date.toEpochDay(),
                    notes = row.topic,
                    updatedAt = now
                )
            }
        }

        return CsvImportResult(newSubjects, grades, exams, skipped)
    }

    internal fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == delimiter && !inQuotes -> {
                    result += current.toString()
                    current.setLength(0)
                }
                else -> current.append(c)
            }
            i++
        }
        result += current.toString()
        return result
    }

    /**
     * Text starting like a formula gets an apostrophe, so a spreadsheet shows it instead of running
     * it: notes may come from someone else's file. Grades such as "7+" or "-6" are left alone.
     */
    private fun escapeCsv(value: String): String {
        val line = value.replace(Regex("[\\r\\n]+"), " ")
        val safe = if (looksLikeFormula(line)) "'$line" else line
        return if (safe.any { it == ';' || it == ',' || it == '"' }) "\"${safe.replace("\"", "\"\"")}\"" else safe
    }

    private fun looksLikeFormula(text: String): Boolean = when (text.firstOrNull()) {
        '=', '@', '\t' -> true
        '+', '-' -> text.length > 1 && !text[1].isDigit()
        else -> false
    }

    private fun unescapeFormula(text: String): String = if (text.startsWith("'") && looksLikeFormula(text.drop(1))) text.drop(1) else text

    private fun parseDate(raw: String): LocalDate? {
        if (raw.isBlank()) return null
        return runCatching { LocalDate.parse(raw, italianDateFmt) }.getOrNull()
            ?: runCatching { LocalDate.parse(raw, isoDateFmt) }.getOrNull()
    }

    private fun parseCategory(raw: String?): GradeCategory {
        val norm = raw?.trim()?.uppercase().orEmpty()
        return when {
            norm.startsWith("ORA") -> GradeCategory.ORALE
            norm.startsWith("PRA") || norm.startsWith("LAB") -> GradeCategory.PRATICO
            else -> GradeCategory.SCRITTO
        }
    }
}
