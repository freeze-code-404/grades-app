package com.valutami.app.data.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.valutami.app.BuildConfig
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
import com.valutami.app.domain.calculator.TrendPoint
import com.valutami.app.domain.calculator.UniversityPerformanceCalculator
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

data class PdfSubjectComparisonRow(
    val name: String,
    val shortCode: String,
    val colorHex: String,
    val average: Double,
    val target: Double,
    val gradeCount: Int,
    val isTargetReached: Boolean,
    val forecastNote: String
)

data class PdfForecastScenario(
    val label: String,
    val assumedRemainingAvg: Double,
    val projectedWeightedAvg: Double,
    val projectedDegree110: Double
)

data class PdfReportAnalyticsModel(
    val isSchool: Boolean,
    val primaryAvg: Double?,
    val secondaryAvg: Double?,
    val targetsReached: Int,
    val totalGraded: Int,
    val earnedCfu: Int,
    val targetCfu: Int,
    val creditRangeText: String?,
    val projectedDegree110: Double?,
    val baseDegree110: Double?,
    val trendPoints: List<TrendPoint>,
    val subjectBars: List<PdfSubjectComparisonRow>,
    val uniScenarios: List<PdfForecastScenario>,
    val totalAbsenceHours: Double,
    val unjustifiedCount: Int
)

object PdfReportAnalyticsBuilder {
    fun build(
        career: CareerEntity,
        subjects: List<SubjectEntity>,
        schoolGrades: List<SchoolGradeEntity>,
        universityExams: List<UniversityExamEntity>,
        attendance: List<AttendanceRecordEntity>
    ): PdfReportAnalyticsModel {
        val isSchool = career.type.isSchool1To10
        return if (isSchool) {
            val summary = SchoolPerformanceCalculator.computeSummary(career, subjects, schoolGrades)
            val att = AttendanceCalculator.computeSchoolSummary(attendance, subjects, career.annualSchoolHours, career.maxAbsencePercent)
            val bars = summary.subjectStats.filter { it.overallAverage != null }.map { st ->
                val req = SchoolPerformanceCalculator.requiredNextGrade(
                    career, schoolGrades.filter { it.subjectId == st.subject.id }, st.subject.targetGrade
                )
                val note = when {
                    req.isTargetReached -> "Obiettivo OK (+${String.format(Locale.ITALY, "%.2f", (req.targetDelta ?: 0.0))})"
                    req.isAchievableInOneTest -> "Serve ${String.format(Locale.ITALY, "%.2f", req.requiredScore)}"
                    req.suggestedCountToReach > 0 -> "Servono circa ${req.suggestedCountToReach} prove"
                    else -> "Obiettivo troppo lontano"
                }
                PdfSubjectComparisonRow(
                    name = st.subject.name,
                    shortCode = st.subject.shortCode,
                    colorHex = st.subject.colorHex,
                    average = st.overallAverage!!,
                    target = st.subject.targetGrade,
                    gradeCount = st.gradeCount,
                    isTargetReached = st.isTargetReached,
                    forecastNote = note
                )
            }
            PdfReportAnalyticsModel(
                isSchool = true,
                primaryAvg = summary.overallAverage,
                secondaryAvg = summary.arithmeticOverallAverage,
                targetsReached = summary.targetsReachedCount,
                totalGraded = summary.gradedSubjectsCount,
                earnedCfu = 0,
                targetCfu = 0,
                creditRangeText = summary.creditEstimate?.let { "${it.minCredits}–${it.maxCredits} pt (${it.bandLabel})" },
                projectedDegree110 = null,
                baseDegree110 = null,
                trendPoints = summary.trendPoints,
                subjectBars = bars,
                uniScenarios = emptyList(),
                totalAbsenceHours = att.totalAbsenceHours,
                unjustifiedCount = att.unjustifiedCount
            )
        } else {
            val summary = UniversityPerformanceCalculator.computeSummary(career, subjects, universityExams, emptyList())
            val remainingCfu = (career.totalTargetCfu - summary.countedCfu).coerceAtLeast(0)
            val scenarios = if (summary.weightedAverage != null && remainingCfu > 0) {
                listOf(25.0, 27.0, 28.5, 30.0).map { assumed ->
                    val totCfu = (summary.countedCfu + remainingCfu).coerceAtLeast(1)
                    val projAvg = (summary.weightedAverage * summary.countedCfu + assumed * remainingCfu) / totCfu.toDouble()
                    val proj110 = (projAvg * career.degreeBaseMultiplier + career.degreeBaseOffset +
                        career.estimatedThesisPoints + career.estimatedBonusPoints).coerceIn(0.0, 113.0)
                    PdfForecastScenario(
                        label = "Media ${String.format(Locale.ITALY, "%.1f", assumed)} sui restanti $remainingCfu CFU",
                        assumedRemainingAvg = assumed,
                        projectedWeightedAvg = projAvg,
                        projectedDegree110 = proj110
                    )
                }
            } else emptyList()

            val subMap = subjects.associateBy { it.id }
            val bars = universityExams.filter { it.status == ExamStatus.SUPERATO && !it.isIdoneita && it.grade != null }.mapNotNull { ex ->
                val sub = subMap[ex.subjectId] ?: return@mapNotNull null
                val eff = UniversityPerformanceCalculator.effectiveExamValue(ex, career.lodeValue) ?: return@mapNotNull null
                val reached = eff + 1e-6 >= sub.targetGrade
                PdfSubjectComparisonRow(
                    name = sub.name,
                    shortCode = sub.shortCode,
                    colorHex = sub.colorHex,
                    average = eff,
                    target = sub.targetGrade,
                    gradeCount = ex.cfu,
                    isTargetReached = reached,
                    forecastNote = if (reached) "Obiettivo OK" else "Target ${sub.targetGrade.toInt()}"
                )
            }

            PdfReportAnalyticsModel(
                isSchool = false,
                primaryAvg = summary.weightedAverage,
                secondaryAvg = summary.arithmeticAverage,
                targetsReached = summary.targetsReachedCount,
                totalGraded = summary.passedExamsCount,
                earnedCfu = summary.earnedCfu,
                targetCfu = career.totalTargetCfu,
                creditRangeText = null,
                projectedDegree110 = summary.projectedDegreeGrade,
                baseDegree110 = summary.baseDegreeGrade,
                trendPoints = summary.trendPoints,
                subjectBars = bars,
                uniScenarios = scenarios,
                totalAbsenceHours = 0.0,
                unjustifiedCount = 0
            )
        }
    }

    fun ellipsize(text: String, maxChars: Int): String {
        val clean = text.replace("\n", " ").trim()
        return if (clean.length <= maxChars) clean else clean.take((maxChars - 1).coerceAtLeast(1)) + "…"
    }
}

object PdfReportGenerator {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 36f
    private const val CONTENT_W = PAGE_W - MARGIN * 2f
    private const val BOTTOM_SAFE_Y = PAGE_H - 46f

    private fun ellipsizePaint(text: String, paint: Paint, maxWidth: Float): String {
        val clean = text.replace("\n", " ").trim()
        if (clean.isEmpty() || paint.measureText(clean) <= maxWidth) return clean
        val ellipsis = "…"
        val ellW = paint.measureText(ellipsis)
        var end = clean.length
        while (end > 1 && paint.measureText(clean, 0, end) + ellW > maxWidth) {
            end--
        }
        return clean.substring(0, end) + ellipsis
    }

    private fun safeColor(hex: String, fallback: Int): Int =
        runCatching { Color.parseColor(hex) }.getOrDefault(fallback)

    fun generateCareerReportPdf(
        context: Context,
        career: CareerEntity,
        periods: List<AcademicPeriodEntity>,
        subjects: List<SubjectEntity>,
        schoolGrades: List<SchoolGradeEntity>,
        universityExams: List<UniversityExamEntity>,
        attendance: List<AttendanceRecordEntity>
    ): File {
        val model = PdfReportAnalyticsBuilder.build(career, subjects, schoolGrades, universityExams, attendance)
        val doc = PdfDocument()
        val pages = mutableListOf<PdfDocument.Page>()
        val todayStr = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        val dateFmt = DateTimeFormatter.ofPattern("dd/MM/yy")

        val brandPrimary = Color.parseColor("#2B3A99")
        val brandAccent = Color.parseColor("#0E7A70")
        val successGreen = Color.parseColor("#047857")
        val successBg = Color.parseColor("#D1FAE5")
        val dangerRed = Color.parseColor("#B91C1C")
        val inkDark = Color.parseColor("#0F172A")
        val inkMuted = Color.parseColor("#475569")
        val lineSoft = Color.parseColor("#CBD5E1")
        val zebraBg = Color.parseColor("#F1F5F9")

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 20f
            color = Color.WHITE
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 10.5f
            color = Color.parseColor("#E0E7FF")
        }
        val h2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 12.5f
            color = brandPrimary
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 9.5f
            color = inkDark
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 9f
            color = inkDark
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 8f
            color = inkMuted
        }

        var currentPage: PdfDocument.Page? = null
        var canvas: Canvas = Canvas()
        var y = MARGIN

        fun drawFooter(targetCanvas: Canvas, pageNum: Int) {
            val fPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 7.5f
                color = inkMuted
            }
            targetCanvas.drawLine(MARGIN, PAGE_H - 30f, PAGE_W - MARGIN, PAGE_H - 30f, Paint().apply { color = lineSoft; strokeWidth = 0.7f })
            targetCanvas.drawText("ValutaMi v${BuildConfig.VERSION_NAME} • Generato il $todayStr", MARGIN, PAGE_H - 18f, fPaint)
            val rightTxt = "Pagina $pageNum"
            val rw = fPaint.measureText(rightTxt)
            targetCanvas.drawText(rightTxt, PAGE_W - MARGIN - rw, PAGE_H - 18f, fPaint)
        }

        fun startPage(isFirst: Boolean) {
            currentPage?.let {
                drawFooter(it.canvas, pages.size)
                doc.finishPage(it)
            }
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pages.size + 1).create()
            val p = doc.startPage(pageInfo)
            pages.add(p)
            currentPage = p
            canvas = p.canvas

            if (isFirst) {
                val headerRect = RectF(0f, 0f, PAGE_W.toFloat(), 96f)
                val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = brandPrimary }
                canvas.drawRect(headerRect, headerPaint)
                canvas.drawText("ValutaMi • Report Rendimento v${BuildConfig.VERSION_NAME}", MARGIN, 38f, titlePaint)
                val sub = "${career.name} (${career.type.labelIt}) • Anno ${career.academicYearLabel} • Generato il $todayStr"
                canvas.drawText(ellipsizePaint(sub, subtitlePaint, CONTENT_W), MARGIN, 58f, subtitlePaint)
                val modeLine = if (model.isSchool) {
                    "Modalità: ${career.categoryAverageMode.labelIt} • Sufficienza: ${String.format(Locale.ITALY, "%.1f", career.passingGrade)}"
                } else {
                    "CFU obiettivo: ${career.totalTargetCfu} • Lode: ${String.format(Locale.ITALY, "%.1f", career.lodeValue)} • Tesi +${String.format(Locale.ITALY, "%.1f", career.estimatedThesisPoints)}"
                }
                canvas.drawText(ellipsizePaint(modeLine, subtitlePaint, CONTENT_W), MARGIN, 76f, subtitlePaint)
                y = 114f
            } else {
                canvas.drawText("ValutaMi • ${career.name} (segue)", MARGIN, 32f, h2Paint)
                canvas.drawLine(MARGIN, 38f, PAGE_W - MARGIN, 38f, Paint().apply { color = lineSoft; strokeWidth = 1f })
                y = 54f
            }
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > BOTTOM_SAFE_Y) {
                startPage(isFirst = false)
            }
        }

        fun drawKpiCards() {
            val boxW = (CONTENT_W - 24f) / 4f
            val boxH = 52f
            val kpis = if (model.isSchool) {
                val thirdKpi = if (career.type == CareerType.SCUOLA_MEDIA) {
                    Triple("PERCORSO", "Media", "Scala 1–10")
                } else {
                    Triple("CREDITI MIM", model.creditRangeText?.substringBefore(" (") ?: "Biennio", career.schoolYearTier.labelIt.take(18))
                }
                listOf(
                    Triple("MEDIA GENERALE", model.primaryAvg?.let { String.format(Locale.ITALY, "%.2f", it) } ?: "—", "Aritm. ${model.secondaryAvg?.let { String.format(Locale.ITALY, "%.2f", it) } ?: "—"}"),
                    Triple("OBIETTIVI", "${model.targetsReached}/${model.totalGraded}", "materie centrate"),
                    thirdKpi,
                    Triple("ASSENZE", "${String.format(Locale.ITALY, "%.1f", model.totalAbsenceHours)}h", "${model.unjustifiedCount} da giustificare")
                )
            } else {
                listOf(
                    Triple("MEDIA PONDERATA", model.primaryAvg?.let { String.format(Locale.ITALY, "%.2f", it) } ?: "—", "Aritm. ${model.secondaryAvg?.let { String.format(Locale.ITALY, "%.2f", it) } ?: "—"}"),
                    Triple("CFU ACQUISITI", "${model.earnedCfu}/${model.targetCfu}", "${model.totalGraded} esami"),
                    Triple("LAUREA STIMATA", model.projectedDegree110?.let { String.format(Locale.ITALY, "%.1f", it) } ?: "—", "Base ${model.baseDegree110?.let { String.format(Locale.ITALY, "%.1f", it) } ?: "—"}"),
                    Triple("OBIETTIVI", "${model.targetsReached}/${model.totalGraded}", "esami oltre target")
                )
            }

            kpis.forEachIndexed { idx, (label, value, sub) ->
                val left = MARGIN + idx * (boxW + 8f)
                val rect = RectF(left, y, left + boxW, y + boxH)
                canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = zebraBg })
                canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lineSoft; style = Paint.Style.STROKE; strokeWidth = 0.8f })
                canvas.drawText(label, left + 8f, y + 14f, Paint(mutedPaint).apply { textSize = 6.8f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) })
                canvas.drawText(value, left + 8f, y + 33f, Paint(boldPaint).apply { textSize = 14f; color = brandPrimary })
                canvas.drawText(ellipsizePaint(sub, mutedPaint, boxW - 14f), left + 8f, y + 45f, Paint(mutedPaint).apply { textSize = 7f })
            }
            y += boxH + 18f
        }

        fun drawTrendChart() {
            if (model.trendPoints.isEmpty()) return
            ensureSpace(158f)
            canvas.drawText("Andamento della Media", MARGIN, y, h2Paint)
            y += 10f
            val chartRect = RectF(MARGIN, y, MARGIN + CONTENT_W, y + 124f)
            canvas.drawRoundRect(chartRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") })
            canvas.drawRoundRect(chartRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lineSoft; style = Paint.Style.STROKE; strokeWidth = 0.8f })

            val padL = 34f
            val padR = 16f
            val padT = 16f
            val padB = 22f
            val cx = chartRect.left + padL
            val cy = chartRect.top + padT
            val cw = chartRect.width() - padL - padR
            val ch = chartRect.height() - padT - padB
            val minY = if (model.isSchool) 4.0 else 18.0
            val maxY = if (model.isSchool) 10.0 else career.lodeValue.coerceAtLeast(30.0)
            val range = (maxY - minY).coerceAtLeast(1.0)
            val gridPaint = Paint().apply { color = lineSoft; strokeWidth = 0.6f }

            fun py(v: Double): Float = cy + ch * (1f - ((v - minY) / range).toFloat().coerceIn(0f, 1f))

            for (i in 0..3) {
                val valTick = minY + (range * i / 3.0)
                val gy = py(valTick)
                canvas.drawLine(cx, gy, cx + cw, gy, gridPaint)
                canvas.drawText(String.format(Locale.ITALY, "%.1f", valTick), chartRect.left + 6f, gy + 3f, Paint(mutedPaint).apply { textSize = 7f })
            }

            // Target dashed line
            val targetVal = if (model.isSchool) career.targetAverage.coerceIn(4.0, 10.0) else career.targetAverage.coerceIn(18.0, 30.0)
            val ty = py(targetVal)
            canvas.drawLine(cx, ty, cx + cw, ty, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = successGreen
                strokeWidth = 1f
                pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
            })

            val pts = model.trendPoints
            val stepX = if (pts.size <= 1) 0f else cw / (pts.size - 1)
            val linePath = Path()
            val fillPath = Path()
            pts.forEachIndexed { idx, p ->
                val px = if (pts.size == 1) cx + cw / 2f else cx + stepX * idx
                val ppy = py(p.value)
                if (idx == 0) {
                    linePath.moveTo(px, ppy)
                    fillPath.moveTo(px, cy + ch)
                    fillPath.lineTo(px, ppy)
                } else {
                    linePath.lineTo(px, ppy)
                    fillPath.lineTo(px, ppy)
                }
            }
            fillPath.lineTo(if (pts.size == 1) cx + cw / 2f else cx + cw, cy + ch)
            fillPath.close()

            canvas.drawPath(fillPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#223344A8") })
            canvas.drawPath(linePath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = brandPrimary
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
            })
            pts.forEachIndexed { idx, p ->
                val px = if (pts.size == 1) cx + cw / 2f else cx + stepX * idx
                val ppy = py(p.value)
                canvas.drawCircle(px, ppy, 2.8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                canvas.drawCircle(px, ppy, 2.1f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = brandPrimary })
                if (idx == 0 || idx == pts.lastIndex || (pts.size <= 8)) {
                    val dLbl = LocalDate.ofEpochDay(p.epochDay).format(dateFmt)
                    canvas.drawText(dLbl, (px - 14f).coerceIn(cx, cx + cw - 28f), chartRect.bottom - 6f, Paint(mutedPaint).apply { textSize = 6.5f })
                }
            }
            y += 140f
        }

        fun drawComparisonBarsAndForecasts() {
            if (model.subjectBars.isEmpty()) return
            ensureSpace(32f)
            canvas.drawText(
                if (model.isSchool) "Confronto Materie, Scrutinio e Obiettivi" else "Confronto Esami vs Obiettivi",
                MARGIN, y, h2Paint
            )
            y += 12f
            val maxVal = if (model.isSchool) 10.0 else career.lodeValue.coerceAtLeast(30.0)
            val labelW = 128f
            val barW = 186f
            val barLeft = MARGIN + labelW + 8f
            val valLeft = barLeft + barW + 10f
            val noteLeft = valLeft + 44f
            val noteMaxW = PAGE_W - MARGIN - noteLeft

            model.subjectBars.forEach { row ->
                ensureSpace(22f)
                canvas.drawText(ellipsizePaint(row.name, boldPaint, labelW), MARGIN, y + 11f, boldPaint)
                // Background track
                val trackRect = RectF(barLeft, y + 2f, barLeft + barW, y + 12f)
                canvas.drawRoundRect(trackRect, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") })
                // Filled value bar
                val fillW = (barW * (row.average / maxVal).toFloat().coerceIn(0f, 1f))
                val barCol = if (row.isTargetReached) successGreen else safeColor(row.colorHex, brandPrimary)
                canvas.drawRoundRect(RectF(barLeft, y + 2f, barLeft + fillW, y + 12f), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = barCol })
                // Target tick marker
                val tx = barLeft + barW * (row.target / maxVal).toFloat().coerceIn(0.02f, 0.98f)
                canvas.drawLine(tx, y, tx, y + 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = inkDark; strokeWidth = 1.6f })
                // Average value
                val avgStr = if (model.isSchool) String.format(Locale.ITALY, "%.2f", row.average) else String.format(Locale.ITALY, "%.0f", row.average)
                canvas.drawText(avgStr, valLeft, y + 11f, Paint(boldPaint).apply { color = if (row.isTargetReached) successGreen else inkDark })
                // Forecast / status pill
                val pillColor = if (row.isTargetReached) successBg else zebraBg
                val pillTextColor = if (row.isTargetReached) successGreen else inkMuted
                val noteTxt = ellipsizePaint(row.forecastNote, Paint(mutedPaint).apply { textSize = 7.5f }, noteMaxW - 8f)
                canvas.drawRoundRect(RectF(noteLeft, y, noteLeft + noteMaxW, y + 15f), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillColor })
                canvas.drawText(noteTxt, noteLeft + 5f, y + 10.5f, Paint(mutedPaint).apply { textSize = 7.5f; color = pillTextColor; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) })
                y += 20f
            }
            y += 10f

            if (!model.isSchool && model.uniScenarios.isNotEmpty()) {
                ensureSpace(96f)
                canvas.drawText("Previsioni Voto di Laurea (110mi)", MARGIN, y, h2Paint)
                y += 10f
                canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + 18f, Paint().apply { color = brandAccent })
                val wh = Paint(boldPaint).apply { color = Color.WHITE; textSize = 8.5f }
                canvas.drawText("Scenario sui CFU rimanenti", MARGIN + 8f, y + 12f, wh)
                canvas.drawText("Media finale", MARGIN + 290f, y + 12f, wh)
                canvas.drawText("Voto di laurea", MARGIN + 390f, y + 12f, wh)
                y += 18f
                model.uniScenarios.forEachIndexed { idx, sc ->
                    if (idx % 2 == 1) canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + 18f, Paint().apply { color = zebraBg })
                    canvas.drawText(sc.label, MARGIN + 8f, y + 12f, bodyPaint)
                    canvas.drawText(String.format(Locale.ITALY, "%.2f", sc.projectedWeightedAvg), MARGIN + 290f, y + 12f, boldPaint)
                    canvas.drawText("${String.format(Locale.ITALY, "%.1f", sc.projectedDegree110)} / 110", MARGIN + 390f, y + 12f, Paint(boldPaint).apply { color = brandPrimary })
                    y += 18f
                }
                y += 12f
            }
        }

        fun drawDetailsTable() {
            val subjectMap = subjects.associateBy { it.id }
            val periodMap = periods.associateBy { it.id }
            ensureSpace(44f)
            canvas.drawText(if (model.isSchool) "Dettaglio Valutazioni" else "Libretto Esami", MARGIN, y, h2Paint)
            y += 10f

            // Table Header
            canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + 20f, Paint().apply { color = brandPrimary })
            val th = Paint(boldPaint).apply { color = Color.WHITE; textSize = 8.5f }
            if (model.isSchool) {
                canvas.drawText("Data", MARGIN + 6f, y + 13f, th)
                canvas.drawText("Materia", MARGIN + 58f, y + 13f, th)
                canvas.drawText("Tipo", MARGIN + 178f, y + 13f, th)
                canvas.drawText("Voto", MARGIN + 236f, y + 13f, th)
                canvas.drawText("Peso", MARGIN + 278f, y + 13f, th)
                canvas.drawText("Argomento / Note", MARGIN + 322f, y + 13f, th)
                y += 20f
                schoolGrades.sortedByDescending { it.dateEpochDay }.forEachIndexed { idx, g ->
                    ensureSpace(19f)
                    if (idx % 2 == 1) canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + 18f, Paint().apply { color = zebraBg })
                    canvas.drawText(LocalDate.ofEpochDay(g.dateEpochDay).format(dateFmt), MARGIN + 6f, y + 12f, mutedPaint)
                    canvas.drawText(ellipsizePaint(subjectMap[g.subjectId]?.name ?: "—", bodyPaint, 114f), MARGIN + 58f, y + 12f, bodyPaint)
                    canvas.drawText(g.category.shortIt, MARGIN + 178f, y + 12f, mutedPaint)
                    val gPaint = Paint(boldPaint).apply { color = if (g.numericValue < career.passingGrade) dangerRed else inkDark }
                    canvas.drawText(g.displayLabel, MARGIN + 236f, y + 12f, gPaint)
                    canvas.drawText("${g.weightPercent.toInt()}%", MARGIN + 278f, y + 12f, mutedPaint)
                    val topicTxt = buildString {
                        append(g.topic.ifBlank { g.notes.ifBlank { "—" } })
                        if (!g.countsInAverage) append(" (extra)")
                        periodMap[g.periodId]?.let { append(" • ${it.name.take(8)}") }
                    }
                    canvas.drawText(ellipsizePaint(topicTxt, mutedPaint, PAGE_W - MARGIN - (MARGIN + 326f)), MARGIN + 322f, y + 12f, mutedPaint)
                    y += 18f
                }
            } else {
                canvas.drawText("Insegnamento", MARGIN + 6f, y + 13f, th)
                canvas.drawText("CFU", MARGIN + 226f, y + 13f, th)
                canvas.drawText("Stato", MARGIN + 266f, y + 13f, th)
                canvas.drawText("Esito", MARGIN + 356f, y + 13f, th)
                canvas.drawText("Data / Note", MARGIN + 418f, y + 13f, th)
                y += 20f
                universityExams.sortedByDescending { it.dateEpochDay ?: 0L }.forEachIndexed { idx, ex ->
                    ensureSpace(19f)
                    if (idx % 2 == 1) canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + 18f, Paint().apply { color = zebraBg })
                    canvas.drawText(ellipsizePaint(subjectMap[ex.subjectId]?.name ?: "—", bodyPaint, 212f), MARGIN + 6f, y + 12f, bodyPaint)
                    canvas.drawText(ex.cfu.toString(), MARGIN + 226f, y + 12f, bodyPaint)
                    canvas.drawText(ellipsizePaint(ex.status.labelIt, mutedPaint, 84f), MARGIN + 266f, y + 12f, mutedPaint)
                    val res = when {
                        ex.status != ExamStatus.SUPERATO -> "—"
                        ex.isIdoneita -> "Idoneo"
                        ex.isLode -> "${ex.grade}L"
                        else -> ex.grade?.toString() ?: "—"
                    }
                    canvas.drawText(res, MARGIN + 356f, y + 12f, boldPaint)
                    val dt = ex.dateEpochDay?.let { LocalDate.ofEpochDay(it).format(dateFmt) } ?: ex.notes.ifBlank { "—" }
                    canvas.drawText(ellipsizePaint(dt, mutedPaint, PAGE_W - MARGIN - (MARGIN + 422f)), MARGIN + 418f, y + 12f, mutedPaint)
                    y += 18f
                }
            }
        }

        // Render document
        startPage(isFirst = true)
        drawKpiCards()
        drawTrendChart()
        drawComparisonBarsAndForecasts()
        drawDetailsTable()

        // Finish last page after writing page numbers (note: PdfDocument pages are finalized sequentially, so draw footer before finishPage)
        currentPage?.let {
            drawFooter(it.canvas, pages.size)
            doc.finishPage(it)
        }

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "ValutaMi_${career.type.name.lowercase()}_v${BuildConfig.VERSION_NAME}_${LocalDate.now()}.pdf"
        val outFile = File(outDir, fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }
}
