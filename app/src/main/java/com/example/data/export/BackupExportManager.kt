package com.example.data.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.alarm.AlarmScheduler
import com.example.data.local.dao.AcademicDao
import com.example.data.local.entity.ClassScheduleEntity
import com.example.data.local.entity.CourseAttemptEntity
import com.example.data.local.entity.CourseEntity
import com.example.data.local.entity.ExamEntity
import com.example.data.local.entity.StudentProfileEntity
import com.example.data.local.entity.StudySessionEntity
import com.example.data.local.entity.TermEntity
import com.example.data.local.entity.toDomain
import com.example.data.local.entity.toEntity
import com.example.data.local.preferences.SettingsDataStore
import com.example.data.importexport.DocumentOcrExtractor
import com.example.domain.backup.BackupAttempt
import com.example.domain.backup.BackupCourse
import com.example.domain.backup.BackupExam
import com.example.domain.backup.BackupPayload
import com.example.domain.backup.BackupProfile
import com.example.domain.backup.BackupSchedule
import com.example.domain.backup.BackupStudySession
import com.example.domain.backup.BackupTerm
import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.excel.DocumentChartParser
import com.example.domain.excel.ExcelImportParser
import com.example.domain.excel.ExcelParseResult
import com.example.domain.excel.ImportSourceType
import com.example.domain.excel.ParsedExcelCourseRow
import com.example.domain.model.AppFont
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.ExamCountdownItem
import com.example.domain.model.RepeatCoursePolicy
import com.example.domain.model.StudentProfile
import com.example.domain.model.TermInfo
import com.example.domain.model.WeekParity
import com.example.widget.WidgetRefreshManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.parsers.DocumentBuilderFactory

@Singleton
class BackupExportManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: AcademicDao,
    private val settingsDataStore: SettingsDataStore,
    private val alarmScheduler: AlarmScheduler,
    private val documentOcrExtractor: DocumentOcrExtractor,
    private val scheduleImageExporter: ScheduleImageExporter,
    private val widgetRefreshManager: WidgetRefreshManager
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportJsonBackup(): String {
        val profiles = dao.getAllProfiles()
        val backupProfiles = profiles.map { p ->
            val terms = dao.getTerms(p.id)
            val courses = dao.getCourses(p.id)
            val attempts = dao.getAttempts(p.id).groupBy { it.courseId }
            val schedules = dao.getSchedules(p.id).groupBy { it.courseId }
            val exams = dao.getExams(p.id).groupBy { it.courseId }
            val studySessions = dao.getStudySessions(p.id)

            BackupProfile(
                firstName = p.firstName,
                lastName = p.lastName,
                studentNumber = p.studentNumber,
                university = p.university,
                faculty = p.faculty,
                major = p.major,
                majorCode = p.majorCode,
                degreeLevel = p.degreeLevel,
                admissionType = p.admissionType,
                entryTerm = p.entryTerm,
                currentTermNumber = p.currentTermNumber,
                maxCreditsLimit = p.maxCreditsLimit,
                personalTargetGpa = p.personalTargetGpa,
                defaultTargetGpa = p.defaultTargetGpa,
                repeatCoursePolicy = p.repeatCoursePolicy.name,
                countFailedInRemaining = p.countFailedInRemaining,
                terms = terms.map { BackupTerm(it.termNumber, it.code, it.title) },
                courses = courses.map { c ->
                    BackupCourse(
                        courseCode = c.courseCode,
                        name = c.name,
                        type = c.type.name,
                        credits = c.credits,
                        recommendedTerm = c.recommendedTerm,
                        actualTerm = c.actualTerm,
                        status = c.status.name,
                        grade = c.grade,
                        attemptCount = c.attemptCount,
                        notes = c.notes,
                        professor = c.professor,
                        attempts = attempts[c.id].orEmpty().map {
                            BackupAttempt(it.termNumber, it.attemptNumber, it.grade, it.status.name, it.recordedAtMillis)
                        },
                        schedules = schedules[c.id].orEmpty().map {
                            BackupSchedule(it.dayOfWeek, it.startMinutes, it.endMinutes, it.location, it.instructor, it.weekParity.name)
                        },
                        exams = exams[c.id].orEmpty().map {
                            BackupExam(it.jalaliYear, it.jalaliMonth, it.jalaliDay, it.gregorianEpochDay, it.timeMinutes, it.seatNumber, it.location, it.notes)
                        }
                    )
                },
                studySessions = studySessions.map {
                    BackupStudySession(it.durationMinutes, it.gregorianEpochDay, it.notes)
                }
            )
        }
        return json.encodeToString(
            BackupPayload(
                exportedAtMillis = System.currentTimeMillis(),
                profiles = backupProfiles
            )
        )
    }

    /**
     * Validates JSON backup strictly BEFORE touching existing database rows.
     */
    suspend fun restoreJsonBackup(rawJson: String): Result<Int> = runCatching {
        val payload = json.decodeFromString<BackupPayload>(rawJson)
        require(payload.schemaVersion in 1..BackupPayload.CURRENT_SCHEMA_VERSION) {
            "نسخه فایل پشتیبان پشتیبانی نمی‌شود"
        }
        require(payload.profiles.isNotEmpty()) {
            "فایل پشتیبان خالی است"
        }
        // Validate enums & bounds before deleting existing data
        for (p in payload.profiles) {
            RepeatCoursePolicy.valueOf(p.repeatCoursePolicy)
            for (c in p.courses) {
                CourseType.valueOf(c.type)
                CourseStatus.valueOf(c.status)
                require(c.credits > 0) { "تعداد واحد درس ${c.name} نامعتبر است" }
                require(AcademicCalculator.isValidGrade(c.grade)) { "نمره درس ${c.name} نامعتبر است" }
            }
        }

        // Safe to replace data now
        dao.deleteAllProfiles()
        var firstProfileId = 1L
        payload.profiles.forEachIndexed { idx, p ->
            val pid = dao.insertProfile(
                StudentProfileEntity(
                    firstName = p.firstName,
                    lastName = p.lastName,
                    studentNumber = p.studentNumber,
                    university = p.university,
                    faculty = p.faculty,
                    major = p.major,
                    majorCode = p.majorCode,
                    degreeLevel = p.degreeLevel,
                    admissionType = p.admissionType,
                    entryTerm = p.entryTerm,
                    currentTermNumber = p.currentTermNumber,
                    maxCreditsLimit = p.maxCreditsLimit,
                    personalTargetGpa = p.personalTargetGpa,
                    defaultTargetGpa = p.defaultTargetGpa,
                    repeatCoursePolicy = RepeatCoursePolicy.valueOf(p.repeatCoursePolicy),
                    countFailedInRemaining = p.countFailedInRemaining
                )
            )
            if (idx == 0) firstProfileId = pid
            dao.insertTerms(p.terms.map { TermEntity(profileId = pid, termNumber = it.termNumber, code = it.code, title = it.title) })
            for (c in p.courses) {
                val cid = dao.insertCourse(
                    CourseEntity(
                        profileId = pid,
                        courseCode = c.courseCode,
                        name = c.name,
                        type = CourseType.valueOf(c.type),
                        credits = c.credits,
                        recommendedTerm = c.recommendedTerm,
                        actualTerm = c.actualTerm,
                        status = CourseStatus.valueOf(c.status),
                        grade = c.grade,
                        attemptCount = c.attemptCount,
                        notes = c.notes,
                        professor = c.professor
                    )
                )
                c.attempts.forEach { a ->
                    dao.insertAttempt(
                        CourseAttemptEntity(
                            courseId = cid,
                            profileId = pid,
                            termNumber = a.termNumber,
                            attemptNumber = a.attemptNumber,
                            grade = a.grade,
                            status = CourseStatus.valueOf(a.status),
                            recordedAtMillis = a.recordedAtMillis
                        )
                    )
                }
                c.schedules.forEach { s ->
                    dao.insertSchedule(
                        ClassScheduleEntity(
                            profileId = pid,
                            courseId = cid,
                            dayOfWeek = s.dayOfWeek,
                            startMinutes = s.startMinutes,
                            endMinutes = s.endMinutes,
                            location = s.location,
                            instructor = s.instructor,
                            weekParity = runCatching { WeekParity.valueOf(s.weekParity) }.getOrDefault(WeekParity.ALL)
                        )
                    )
                }
                c.exams.forEach { e ->
                    dao.insertExam(
                        ExamEntity(
                            profileId = pid,
                            courseId = cid,
                            jalaliYear = e.jalaliYear,
                            jalaliMonth = e.jalaliMonth,
                            jalaliDay = e.jalaliDay,
                            gregorianEpochDay = e.gregorianEpochDay,
                            timeMinutes = e.timeMinutes,
                            seatNumber = e.seatNumber,
                            location = e.location,
                            notes = e.notes
                        )
                    )
                }
            }
            p.studySessions.forEach { st ->
                dao.insertStudySession(
                    StudySessionEntity(
                        profileId = pid,
                        durationMinutes = st.durationMinutes,
                        gregorianEpochDay = st.gregorianEpochDay,
                        notes = st.notes
                    )
                )
            }
        }
        settingsDataStore.setActiveProfileId(firstProfileId)
        alarmScheduler.rescheduleAllReminders()
        widgetRefreshManager.refreshAllWidgets()
        payload.profiles.size
    }

    // ==================== Genuine XLSX Export & Import ====================

    fun buildXlsxBytes(courses: List<Course>): ByteArray {
        val headers = listOf("کد درس", "نام درس", "نوع", "واحد", "ترم پیشنهادی", "ترم اخذ", "وضعیت", "نمره", "استاد", "یادداشت")
        val rows = mutableListOf<List<String>>()
        rows += headers
        for (c in courses) {
            rows += listOf(
                c.courseCode,
                c.name,
                c.type.titleFa,
                c.credits.toString(),
                c.recommendedTerm.toString(),
                c.actualTerm.toString(),
                c.status.titleFa,
                c.grade?.let { String.format(java.util.Locale.US, "%.2f", it) } ?: "",
                c.professor,
                c.notes
            )
        }
        return XlsxCodec.encodeSheet("Courses", rows)
    }

    suspend fun parseExcelPreview(profileId: Long, bytes: ByteArray): ExcelParseResult {
        val rows = runCatching { XlsxCodec.decodeFirstSheet(bytes) }.getOrElse { err ->
            val msg = err.message?.takeIf { it.isNotBlank() }
                ?: "فایل انتخاب‌شده یک فایل اکسل معتبر (.xlsx) نیست یا قابل خواندن نیست."
            return ExcelParseResult.Failure(msg)
        }
        val existing = dao.getCourses(profileId).map { it.toDomain() }
        return ExcelImportParser.parseRows(rows, existing)
    }

    suspend fun parsePdfPreview(profileId: Long, pdfBytes: ByteArray): ExcelParseResult {
        val extraction = documentOcrExtractor.extractFromPdfBytes(pdfBytes).getOrElse { err ->
            val msg = err.message?.takeIf { it.isNotBlank() }
                ?: "خواندن فایل PDF ناموفق بود."
            return ExcelParseResult.Failure(msg)
        }
        val existing = dao.getCourses(profileId).map { it.toDomain() }
        return DocumentChartParser.parseExtractedDocument(
            pagesWordBoxes = extraction.pagesWordBoxes,
            fallbackLines = extraction.fallbackLines,
            existingCourses = existing,
            sourceType = ImportSourceType.PDF
        )
    }

    suspend fun parseImagePreview(profileId: Long, imageUri: Uri): ExcelParseResult {
        val extraction = documentOcrExtractor.extractFromImageUri(imageUri).getOrElse { err ->
            val msg = err.message?.takeIf { it.isNotBlank() }
                ?: "پردازش تصویر ناموفق بود."
            return ExcelParseResult.Failure(msg)
        }
        val existing = dao.getCourses(profileId).map { it.toDomain() }
        return DocumentChartParser.parseExtractedDocument(
            pagesWordBoxes = extraction.pagesWordBoxes,
            fallbackLines = extraction.fallbackLines,
            existingCourses = existing,
            sourceType = ImportSourceType.IMAGE
        )
    }

    suspend fun parseImageBytesPreview(profileId: Long, imageBytes: ByteArray): ExcelParseResult {
        val extraction = documentOcrExtractor.extractFromImageBytes(imageBytes).getOrElse { err ->
            val msg = err.message?.takeIf { it.isNotBlank() }
                ?: "پردازش تصویر ناموفق بود."
            return ExcelParseResult.Failure(msg)
        }
        val existing = dao.getCourses(profileId).map { it.toDomain() }
        return DocumentChartParser.parseExtractedDocument(
            pagesWordBoxes = extraction.pagesWordBoxes,
            fallbackLines = extraction.fallbackLines,
            existingCourses = existing,
            sourceType = ImportSourceType.IMAGE
        )
    }

    suspend fun commitParsedExcelCourses(
        profileId: Long,
        rows: List<ParsedExcelCourseRow>,
        updateExistingDuplicates: Boolean
    ): Result<Pair<Int, Int>> = runCatching {
        val existing = dao.getCourses(profileId).map { it.toDomain() }
        val existingByCode = existing
            .filter { it.courseCode.isNotBlank() }
            .associateBy { ExcelImportParser.normalizeText(it.courseCode) }
        val existingByName = existing.associateBy { ExcelImportParser.normalizeText(it.name) }

        var inserted = 0
        var updated = 0

        for (row in rows) {
            if (!row.isSelected || !row.isValidForImport) continue
            val normCode = ExcelImportParser.normalizeText(row.courseCode)
            val normName = ExcelImportParser.normalizeText(row.name)
            val match = (normCode.takeIf { it.isNotEmpty() }?.let { existingByCode[it] })
                ?: existingByName[normName]

            if (match != null) {
                if (updateExistingDuplicates) {
                    dao.updateCourse(
                        match.copy(
                            courseCode = row.courseCode.ifBlank { match.courseCode },
                            name = row.name,
                            type = row.type,
                            credits = row.credits,
                            actualTerm = row.termNumber,
                            status = row.status,
                            grade = row.grade,
                            professor = row.professor.ifBlank { match.professor },
                            notes = row.notes.ifBlank { match.notes }
                        ).toEntity()
                    )
                    updated++
                }
            } else {
                dao.insertCourse(
                    CourseEntity(
                        profileId = profileId,
                        courseCode = row.courseCode,
                        name = row.name,
                        type = row.type,
                        credits = row.credits,
                        recommendedTerm = row.termNumber,
                        actualTerm = row.termNumber,
                        status = row.status,
                        grade = row.grade,
                        attemptCount = if (row.status == CourseStatus.NOT_TAKEN) 0 else 1,
                        notes = row.notes,
                        professor = row.professor
                    )
                )
                inserted++
            }
        }
        widgetRefreshManager.refreshAllWidgets()
        inserted to updated
    }

    // ==================== Official Persian RTL PDF Transcript ====================

    fun generateTranscriptPdfUri(
        profile: StudentProfile,
        terms: List<TermInfo>,
        courses: List<Course>,
        cumulativeGpa: Double?,
        usePersianDigits: Boolean,
        selectedFont: AppFont = AppFont.VAZIRMATN
    ): Uri {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "کارنامه_تحصیلی_${profile.id}.pdf")

        val fontRes = when (selectedFont) {
            AppFont.VAZIRMATN -> R.font.vazirmatn_regular
            AppFont.IBM_PLEX -> R.font.ibm_plex_sans_arabic_regular
            AppFont.SAHEL -> R.font.sahel_regular
            AppFont.SHABNAM -> R.font.shabnam_regular
        }
        val vazirmatnTypeface = runCatching {
            ResourcesCompat.getFont(context, fontRes)
        }.getOrNull() ?: Typeface.DEFAULT

        val pdf = PdfDocument()
        val pageWidth = 595 // A4 points at 72 DPI
        val pageHeight = 842
        val margin = 36f
        val contentWidth = pageWidth - margin * 2

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(vazirmatnTypeface, Typeface.BOLD)
            textSize = 15f
            color = Color.parseColor("#184E68")
        }
        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(vazirmatnTypeface, Typeface.BOLD)
            textSize = 11f
            color = Color.parseColor("#1E293B")
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = vazirmatnTypeface
            textSize = 9.5f
            color = Color.parseColor("#0F172A")
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#E6F1F5")
            style = Paint.Style.FILL
        }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin

        fun newPage() {
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            y = margin
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - margin) newPage()
        }

        fun drawRtlText(
            c: Canvas,
            text: String,
            paint: TextPaint,
            xLeft: Float,
            width: Float,
            yTop: Float,
            align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
        ): Float {
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(10))
                .setAlignment(align)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .build()
            c.save()
            c.translate(xLeft, yTop)
            layout.draw(c)
            c.restore()
            return layout.height.toFloat()
        }

        // Title Header
        y += drawRtlText(canvas, "کارنامه رسمی تحصیلی دانشجو", titlePaint, margin, contentWidth, y, Layout.Alignment.ALIGN_CENTER)
        y += 4f
        val todayJalali = JalaliCalendar.formatJalali(JalaliCalendar.toJalali(LocalDate.now()), usePersianDigits)
        y += drawRtlText(
            canvas,
            "${profile.university} – ${profile.faculty} | تاریخ صدور: $todayJalali",
            bodyPaint,
            margin,
            contentWidth,
            y,
            Layout.Alignment.ALIGN_CENTER
        )
        y += 10f

        // Student Info Box
        canvas.drawRect(margin, y, pageWidth - margin, y + 54f, headerBgPaint)
        val infoLine1 = "دانشجو: ${profile.fullName}    شماره دانشجویی: ${DigitFormatter.formatDigits(profile.studentNumber.ifEmpty { "—" }, usePersianDigits)}    نیمسال ورود: ${DigitFormatter.formatDigits(profile.entryTerm, usePersianDigits)}"
        val infoLine2 = "رشته: ${profile.major} (کد ${DigitFormatter.formatDigits(profile.majorCode, usePersianDigits)}) | مقطع: ${profile.degreeLevel} (${profile.admissionType})"
        drawRtlText(canvas, infoLine1, bodyPaint, margin + 8f, contentWidth - 16f, y + 6f)
        drawRtlText(canvas, infoLine2, bodyPaint, margin + 8f, contentWidth - 16f, y + 28f)
        y += 64f

        // Per-term Tables
        for (term in terms.sortedBy { it.termNumber }) {
            val termCourses = courses.filter { it.actualTerm == term.termNumber }
            if (termCourses.isEmpty()) continue
            val stats = AcademicCalculator.calculateTermStats(term.termNumber, courses)

            ensureSpace(70f)
            val termTitle = "ترم ${DigitFormatter.formatNumber(term.termNumber, usePersianDigits)}: ${DigitFormatter.formatDigits(term.title, usePersianDigits)}"
            y += drawRtlText(canvas, termTitle, headerPaint, margin, contentWidth, y)
            y += 4f

            // Column headers (RTL from right to left)
            canvas.drawRect(margin, y, pageWidth - margin, y + 20f, headerBgPaint)
            val colCodeW = 65f
            val colNameW = 200f
            val colUnitW = 45f
            val colGradeW = 60f
            val colStatusW = contentWidth - colCodeW - colNameW - colUnitW - colGradeW

            val xStatus = margin
            val xGrade = xStatus + colStatusW
            val xUnit = xGrade + colGradeW
            val xName = xUnit + colUnitW
            val xCode = xName + colNameW

            drawRtlText(canvas, "وضعیت", headerPaint, xStatus + 4f, colStatusW - 8f, y + 3f, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(canvas, "نمره", headerPaint, xGrade + 4f, colGradeW - 8f, y + 3f, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(canvas, "واحد", headerPaint, xUnit + 4f, colUnitW - 8f, y + 3f, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(canvas, "نام درس", headerPaint, xName + 4f, colNameW - 8f, y + 3f)
            drawRtlText(canvas, "کد", headerPaint, xCode + 4f, colCodeW - 8f, y + 3f, Layout.Alignment.ALIGN_CENTER)
            y += 22f

            for (course in termCourses) {
                ensureSpace(22f)
                drawRtlText(canvas, course.status.titleFa, bodyPaint, xStatus + 4f, colStatusW - 8f, y + 2f, Layout.Alignment.ALIGN_CENTER)
                val gradeText = DigitFormatter.formatGpa(course.grade, usePersianDigits)
                drawRtlText(canvas, gradeText, bodyPaint, xGrade + 4f, colGradeW - 8f, y + 2f, Layout.Alignment.ALIGN_CENTER)
                drawRtlText(canvas, DigitFormatter.formatNumber(course.credits, usePersianDigits), bodyPaint, xUnit + 4f, colUnitW - 8f, y + 2f, Layout.Alignment.ALIGN_CENTER)
                val rowH = drawRtlText(canvas, course.name, bodyPaint, xName + 4f, colNameW - 8f, y + 2f)
                drawRtlText(canvas, DigitFormatter.formatDigits(course.courseCode.ifEmpty { "—" }, usePersianDigits), bodyPaint, xCode + 4f, colCodeW - 8f, y + 2f, Layout.Alignment.ALIGN_CENTER)
                val lineY = y + rowH + 6f
                canvas.drawLine(margin, lineY, pageWidth - margin, lineY, linePaint)
                y = lineY + 2f
            }

            val summaryLine = "جمع واحد ترم: ${DigitFormatter.formatNumber(stats.totalCredits, usePersianDigits)} | " +
                "گذرانده: ${DigitFormatter.formatNumber(stats.passedCredits, usePersianDigits)} | " +
                "مشروط: ${DigitFormatter.formatNumber(stats.failedCredits, usePersianDigits)} | " +
                "معدل ترم: ${DigitFormatter.formatGpa(stats.gpa, usePersianDigits)}" +
                if (stats.isProbation) " (مشروط)" else ""
            y += drawRtlText(canvas, summaryLine, headerPaint, margin, contentWidth, y + 2f)
            y += 12f
        }

        // Grand Summary + Legend + Signature
        ensureSpace(120f)
        val totalCredits = courses.sumOf { it.credits }
        val passedCredits = courses.filter { it.status == CourseStatus.PASSED }.sumOf { it.credits }
        val failedCredits = courses.filter { it.status == CourseStatus.FAILED }.sumOf { it.credits }
        val totalPoints = courses.filter { it.grade != null }.sumOf { (it.grade ?: 0.0) * it.credits }
        canvas.drawRect(margin, y, pageWidth - margin, y + 48f, headerBgPaint)
        val grandSummary = "خلاصه کل دوره — جمع واحدها: ${DigitFormatter.formatNumber(totalCredits, usePersianDigits)} | " +
            "گذرانده: ${DigitFormatter.formatNumber(passedCredits, usePersianDigits)} | " +
            "مشروط: ${DigitFormatter.formatNumber(failedCredits, usePersianDigits)}"
        val gpaLine = "معدل کل: ${DigitFormatter.formatGpa(cumulativeGpa, usePersianDigits)} | امتیاز کل: ${DigitFormatter.formatGpa(totalPoints, usePersianDigits)}"
        drawRtlText(canvas, grandSummary, headerPaint, margin + 8f, contentWidth - 16f, y + 6f)
        drawRtlText(canvas, gpaLine, headerPaint, margin + 8f, contentWidth - 16f, y + 26f)
        y += 58f

        y += drawRtlText(
            canvas,
            "راهنمای وضعیت‌ها: گذرانده (نمره ۱۰ به بالا) • مشروط (کمتر از ۱۰) • انتخابی / در حال اخذ • اخذنشده",
            bodyPaint,
            margin,
            contentWidth,
            y
        )
        y += 18f
        drawRtlText(
            canvas,
            "امضای دانشجو: ....................          مهر و امضای آموزش دانشکده: ....................",
            bodyPaint,
            margin,
            contentWidth,
            y,
            Layout.Alignment.ALIGN_CENTER
        )

        pdf.finishPage(page)
        FileOutputStream(file).use { out -> pdf.writeTo(out) }
        pdf.close()

        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun writeTempExportUri(fileName: String, bytes: ByteArray): Uri {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        FileOutputStream(file).use { it.write(bytes) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    // ==================== Schedule & Exam High-Res PNG Export ====================

    fun exportWeeklyScheduleImageShareUri(
        profile: StudentProfile,
        schedules: List<ClassSchedule>,
        coursesById: Map<Long, Course>,
        usePersianDigits: Boolean,
        selectedFont: AppFont
    ): Uri {
        val png = scheduleImageExporter.renderWeeklySchedulePng(
            profile = profile,
            schedules = schedules,
            coursesById = coursesById,
            usePersianDigits = usePersianDigits,
            selectedFont = selectedFont
        )
        val tag = JalaliCalendar.formatJalali(JalaliCalendar.toJalali(LocalDate.now()), false).replace("/", "-")
        return scheduleImageExporter.createShareUri("termino_schedule_$tag.png", png)
    }

    fun saveWeeklyScheduleImageToGallery(
        profile: StudentProfile,
        schedules: List<ClassSchedule>,
        coursesById: Map<Long, Course>,
        usePersianDigits: Boolean,
        selectedFont: AppFont
    ): SavedImageResult {
        val png = scheduleImageExporter.renderWeeklySchedulePng(
            profile = profile,
            schedules = schedules,
            coursesById = coursesById,
            usePersianDigits = usePersianDigits,
            selectedFont = selectedFont
        )
        val tag = JalaliCalendar.formatJalali(JalaliCalendar.toJalali(LocalDate.now()), false).replace("/", "-")
        return scheduleImageExporter.savePngToGallery("Termino_Schedule_$tag.png", png)
    }

    fun exportExamScheduleImageShareUri(
        profile: StudentProfile,
        datedExams: List<ExamCountdownItem>,
        undatedExams: List<ExamCountdownItem>,
        usePersianDigits: Boolean,
        selectedFont: AppFont
    ): Uri {
        val png = scheduleImageExporter.renderExamSchedulePng(
            profile = profile,
            datedExams = datedExams,
            undatedExams = undatedExams,
            usePersianDigits = usePersianDigits,
            selectedFont = selectedFont
        )
        val tag = JalaliCalendar.formatJalali(JalaliCalendar.toJalali(LocalDate.now()), false).replace("/", "-")
        return scheduleImageExporter.createShareUri("termino_exams_$tag.png", png)
    }

    fun saveExamScheduleImageToGallery(
        profile: StudentProfile,
        datedExams: List<ExamCountdownItem>,
        undatedExams: List<ExamCountdownItem>,
        usePersianDigits: Boolean,
        selectedFont: AppFont
    ): SavedImageResult {
        val png = scheduleImageExporter.renderExamSchedulePng(
            profile = profile,
            datedExams = datedExams,
            undatedExams = undatedExams,
            usePersianDigits = usePersianDigits,
            selectedFont = selectedFont
        )
        val tag = JalaliCalendar.formatJalali(JalaliCalendar.toJalali(LocalDate.now()), false).replace("/", "-")
        return scheduleImageExporter.savePngToGallery("Termino_Exams_$tag.png", png)
    }
}

/**
 * Pure Kotlin minimal OOXML (.xlsx) encoder & decoder using built-in java.util.zip + XmlPullParser.
 * Produces real standards-compliant Excel XLSX spreadsheets without heavy third-party POI jars.
 */
object XlsxCodec {

    private fun escapeXml(s: String): String = buildString(s.length) {
        for (ch in s) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A'.code + (n % 26)).toChar())
            n = n / 26 - 1
        }
        return sb.toString()
    }

    fun encodeSheet(sheetName: String, rows: List<List<String>>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            fun addEntry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            addEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""
            )

            addEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )

            addEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""
            )

            addEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="${escapeXml(sheetName)}" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""
            )

            val sheetXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetViews><sheetView rightToLeft="1" workbookViewId="0"/></sheetViews><sheetData>""")
                rows.forEachIndexed { rIdx, row ->
                    val rowNum = rIdx + 1
                    append("""<row r="$rowNum">""")
                    row.forEachIndexed { cIdx, value ->
                        val ref = "${colLetter(cIdx)}$rowNum"
                        append("""<c r="$ref" t="inlineStr"><is><t>${escapeXml(value)}</t></is></c>""")
                    }
                    append("</row>")
                }
                append("</sheetData></worksheet>")
            }
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
        return baos.toByteArray()
    }

    fun decodeFirstSheet(bytes: ByteArray): List<List<String>> {
        var sharedStringsXml: ByteArray? = null
        var sheetXml: ByteArray? = null

        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name
                if (name == "xl/sharedStrings.xml") {
                    sharedStringsXml = zis.readBytes()
                } else if (name == "xl/worksheets/sheet1.xml" || (sheetXml == null && name.startsWith("xl/worksheets/sheet"))) {
                    sheetXml = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }

        val targetSheet = sheetXml ?: throw IllegalArgumentException("ساختار فایل اکسل معتبر نیست")
        val sharedStrings = sharedStringsXml?.let { parseSharedStrings(it) } ?: emptyList()
        return parseSheet(targetSheet, sharedStrings)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }
            .newDocumentBuilder()
            .parse(ByteArrayInputStream(xmlBytes))
        val siNodes = doc.getElementsByTagName("si")
        for (i in 0 until siNodes.length) {
            result += siNodes.item(i).textContent.orEmpty()
        }
        return result
    }

    private fun colRefToIndex(ref: String): Int {
        var idx = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                idx = idx * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                idx = idx * 26 + (ch - 'a' + 1)
            } else break
        }
        return (idx - 1).coerceAtLeast(0)
    }

    private fun parseSheet(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }
            .newDocumentBuilder()
            .parse(ByteArrayInputStream(xmlBytes))
        val rowNodes = doc.getElementsByTagName("row")
        for (r in 0 until rowNodes.length) {
            val rowEl = rowNodes.item(r) as? Element ?: continue
            val currentRow = mutableListOf<String>()
            val cNodes = rowEl.getElementsByTagName("c")
            for (c in 0 until cNodes.length) {
                val cellEl = cNodes.item(c) as? Element ?: continue
                val ref = cellEl.getAttribute("r").orEmpty()
                val cellCol = if (ref.isNotEmpty()) colRefToIndex(ref) else currentRow.size
                val cellType = cellEl.getAttribute("t").orEmpty()
                while (currentRow.size < cellCol) currentRow.add("")
                val value = when (cellType) {
                    "s" -> {
                        val vText = cellEl.getElementsByTagName("v").item(0)?.textContent?.trim().orEmpty()
                        vText.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                    }
                    "inlineStr" -> {
                        cellEl.getElementsByTagName("t").item(0)?.textContent.orEmpty()
                    }
                    else -> {
                        cellEl.getElementsByTagName("v").item(0)?.textContent ?: cellEl.textContent.orEmpty()
                    }
                }
                currentRow.add(value)
            }
            rows.add(currentRow)
        }
        return rows
    }
}
