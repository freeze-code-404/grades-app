package com.valutami.app.data.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.valutami.app.data.local.entities.AcademicPeriodEntity
import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.ExamStatus
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.UniversityExamEntity
import com.valutami.app.domain.calculator.AttendanceCalculator
import com.valutami.app.domain.calculator.SchoolPerformanceCalculator
import com.valutami.app.domain.calculator.UniversityPerformanceCalculator
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object PdfReportGenerator {
    private val dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    fun generateCareerReportPdf(
        context: Context,
        career: CareerEntity,
        periods: List<AcademicPeriodEntity>,
        subjects: List<SubjectEntity>,
        schoolGrades: List<SchoolGradeEntity>,
        universityExams: List<UniversityExamEntity>,
        attendanceRecords: List<AttendanceRecordEntity>
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = career.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "carriera" }
        val outputFile = File(exportDir, "ValutaMi_${safeName}_${LocalDate.now()}.pdf")

        val doc = PdfDocument()
        val pageWidth = 595 // A4 pt
        val pageHeight = 842
        val margin = 40f

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#283593")
            style = Paint.Style.FILL
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            isFakeBoldText = true
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E8EAF6")
            textSize = 11f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A237E")
            textSize = 13f
            isFakeBoldText = true
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 10f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 9f
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D1D5DB")
            strokeWidth = 1f
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = 0f

        fun newPage() {
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            y = margin
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - margin) {
                newPage()
            }
        }

        // Header banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 95f, headerPaint)
        val docType = if (career.type == CareerType.SCUOLA) "PAGELLA & RIEPILOGO SCOLASTICO" else "LIBRETTO UNIVERSITARIO"
        canvas.drawText("ValutaMi • $docType", margin, 40f, titlePaint)
        canvas.drawText(
            "${career.name}  |  A.A. ${career.academicYearLabel}  |  Generato il ${LocalDate.now().format(dateFmt)}",
            margin,
            66f,
            subHeaderPaint
        )
        y = 122f

        if (career.type == CareerType.SCUOLA) {
            val summary = SchoolPerformanceCalculator.computeSummary(career, subjects, schoolGrades)
            canvas.drawText("Riepilogo Generale", margin, y, sectionPaint)
            y += 20f
            val avgStr = summary.overallAverage?.let { String.format(Locale.ITALY, "%.2f", it) } ?: "—"
            val attSummary = AttendanceCalculator.computeSchoolSummary(attendanceRecords, subjects)
            canvas.drawText(
                "Media generale: $avgStr   •   Materie insufficienti: ${summary.insufficientSubjectsCount}   •   Assenze: ${String.format(Locale.ITALY, "%.1f", attSummary.totalAbsenceHours)} h (${attSummary.unjustifiedCount} da giustificare)",
                margin,
                y,
                bodyPaint
            )
            y += 16f
            summary.creditEstimate?.let { cred ->
                canvas.drawText(
                    "Stima Crediti Scolastici (${career.schoolYearTier.labelIt}): ${cred.minCredits}–${cred.maxCredits} pt (fascia media ${String.format(Locale.ITALY, "%.2f", cred.roundedAverage)})",
                    margin,
                    y,
                    bodyPaint
                )
                y += 16f
            }
            y += 10f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 22f

            canvas.drawText("Dettaglio per Materia", margin, y, sectionPaint)
            y += 18f
            val periodMap = periods.associateBy { it.id }
            subjects.forEach { subject ->
                ensureSpace(48f)
                val stats = summary.subjectStats.firstOrNull { it.subject.id == subject.id }
                val avgLabel = stats?.overallAverage?.let { String.format(Locale.ITALY, "%.2f", it) } ?: "N/D"
                canvas.drawText("${subject.name} (${subject.teacherName.ifBlank { "Docente non indicato" }})", margin, y, bodyPaint.apply { isFakeBoldText = true })
                canvas.drawText("Media: $avgLabel", pageWidth - margin - 80f, y, bodyPaint)
                bodyPaint.isFakeBoldText = false
                y += 14f

                val subGrades = schoolGrades.filter { it.subjectId == subject.id }.sortedByDescending { it.dateEpochDay }
                if (subGrades.isEmpty()) {
                    canvas.drawText("Nessuna valutazione registrata.", margin + 12f, y, mutedPaint)
                    y += 14f
                } else {
                    subGrades.forEach { g ->
                        ensureSpace(16f)
                        val d = LocalDate.ofEpochDay(g.dateEpochDay).format(dateFmt)
                        val p = periodMap[g.periodId]?.name ?: ""
                        val excl = if (!g.countsInAverage) " [non fa media]" else ""
                        canvas.drawText(
                            "$d • ${g.displayLabel} (${g.category.labelIt}, ${g.weightPercent.toInt()}%) $p — ${g.topic}$excl",
                            margin + 12f,
                            y,
                            mutedPaint
                        )
                        y += 13f
                    }
                }
                y += 8f
            }
        } else {
            val summary = UniversityPerformanceCalculator.computeSummary(career, subjects, universityExams, emptyList())
            canvas.drawText("Riepilogo Carriera Universitaria", margin, y, sectionPaint)
            y += 20f
            val weighted = summary.weightedAverage?.let { String.format(Locale.ITALY, "%.2f", it) } ?: "—"
            val arith = summary.arithmeticAverage?.let { String.format(Locale.ITALY, "%.2f", it) } ?: "—"
            val proj = summary.projectedDegreeGrade?.let { String.format(Locale.ITALY, "%.1f / 110", it) } ?: "—"
            canvas.drawText("Media Ponderata: $weighted   •   Media Aritmetica: $arith   •   CFU: ${summary.earnedCfu}/${career.totalTargetCfu}", margin, y, bodyPaint)
            y += 16f
            canvas.drawText("Previsione Laurea (incl. tesi/bonus): $proj   •   Valore Lode: ${String.format(Locale.ITALY, "%.1f", career.lodeValue)}", margin, y, bodyPaint)
            y += 20f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 22f

            canvas.drawText("Elenco Esami e Libretto", margin, y, sectionPaint)
            y += 18f
            val subjectMap = subjects.associateBy { it.id }
            universityExams.sortedByDescending { it.dateEpochDay ?: 0L }.forEach { exam ->
                ensureSpace(24f)
                val name = subjectMap[exam.subjectId]?.name ?: "Esame"
                val gradeText = when {
                    exam.status != ExamStatus.SUPERATO -> exam.status.labelIt
                    exam.isIdoneita -> "Idoneo"
                    exam.grade != null && exam.isLode -> "${exam.grade}L"
                    exam.grade != null -> exam.grade.toString()
                    else -> "—"
                }
                val dateText = exam.dateEpochDay?.let { LocalDate.ofEpochDay(it).format(dateFmt) } ?: "—"
                canvas.drawText("$name (${exam.cfu} CFU)", margin, y, bodyPaint)
                canvas.drawText(gradeText, pageWidth - margin - 140f, y, bodyPaint)
                canvas.drawText(dateText, pageWidth - margin - 65f, y, mutedPaint)
                y += 16f
            }
        }

        // Footer
        ensureSpace(28f)
        canvas.drawLine(margin, pageHeight - 36f, pageWidth - margin, pageHeight - 36f, linePaint)
        canvas.drawText("Generato con ValutaMi • Pagina $pageNum", margin, pageHeight - 22f, mutedPaint)
        doc.finishPage(page)

        FileOutputStream(outputFile).use { out ->
            doc.writeTo(out)
        }
        doc.close()
        return outputFile
    }
}
