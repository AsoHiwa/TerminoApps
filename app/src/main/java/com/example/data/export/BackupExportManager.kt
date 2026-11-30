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
import com.example.domain.planner.SmartOfferingImportParser
import com.example.domain.planner.SmartOfferingParseResult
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
    @param:ApplicationContext private val context: Context,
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
                        prerequisites = c.prerequisites,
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
                        professor = c.professor,
                        prerequisites = c.prerequisites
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

    suspend fun parseSmartOfferingsExcel(bytes: ByteArray): SmartOfferingParseResult {
        val rows = runCatching { XlsxCodec.decodeFirstSheet(bytes) }.getOrElse { err ->
            val msg = err.message?.takeIf { it.isNotBlank() }
                ?: "فایل انتخاب‌شده یک فایل اکسل معتبر (.xlsx) نیست یا قابل خواندن نیست."
            return SmartOfferingParseResult.Failure(msg)
        }
        return SmartOfferingImportParser.parseRows(rows, ImportSourceType.EXCEL)
    }

    suspend fun parseSmartOfferingsPdf(pdfBytes: ByteArray): SmartOfferingParseResult {
        val extraction = documentOcrExtractor.extractFromPdfBytes(pdfBytes).getOrElse { err ->
            val msg = err.message?.takeIf { it.isNotBlank() } ?: "خواندن فایل PDF ناموفق بود."
            return SmartOfferingParseResult.Failure(msg)
        }
        return SmartOfferingImportParser.parseExtractedDocument(
            pagesWordBoxes = extraction.pagesWordBoxes,
            fallbackLines = extraction.fallbackLines,
            sourceType = ImportSourceType.PDF
        )
    }

    suspend fun parseSmartOfferingsImage(imageUri: Uri): SmartOfferingParseResult {
        val extraction = documentOcrExtractor.extractFromImageUri(imageUri).getOrElse { err ->
            val msg = err.message?.takeIf { it.isNotBlank() } ?: "پردازش تصویر ناموفق بود."
            return SmartOfferingParseResult.Failure(msg)
        }
        return SmartOfferingImportParser.parseExtractedDocument(
            pagesWordBoxes = extraction.pagesWordBoxes,
            fallbackLines = extraction.fallbackLines,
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

        val (regFontRes, boldFontRes) = when (selectedFont) {
            AppFont.VAZIRMATN -> R.font.vazirmatn_regular to R.font.vazirmatn_bold
            AppFont.IBM_PLEX -> R.font.ibm_plex_sans_arabic_regular to R.font.ibm_plex_sans_arabic_bold
            AppFont.SAHEL -> R.font.sahel_regular to R.font.sahel_bold
            AppFont.SHABNAM -> R.font.shabnam_regular to R.font.shabnam_bold
        }
        val regularTypeface = runCatching {
            ResourcesCompat.getFont(context, regFontRes)
        }.getOrNull() ?: Typeface.DEFAULT
        val boldTypeface = runCatching {
            ResourcesCompat.getFont(context, boldFontRes)
        }.getOrNull() ?: Typeface.create(regularTypeface, Typeface.BOLD)

        val pdf = PdfDocument()
        val pageWidth = 595 // A4 points at 72 DPI
        val pageHeight = 842
        val margin = 24f
        val footerReserve = 24f
        val contentWidth = pageWidth - margin * 2f

        // Official Termino Navy + Warm Gold + Clean Slate palette (print-friendly on white paper)
        val navyColor = Color.parseColor("#0F172A")
        val tealAccentColor = Color.parseColor("#0E5A6A")
        val goldColor = Color.parseColor("#D49B27")
        val softGoldTint = Color.parseColor("#FEF9EC")
        val zebraBgColor = Color.parseColor("#F8FAFC")
        val headerRowBgColor = Color.parseColor("#EDF2F7")
        val borderColor = Color.parseColor("#CBD5E1")

        val bannerTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = 13.5f
            color = Color.WHITE
        }
        val bannerSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regularTypeface
            textSize = 8.5f
            color = Color.parseColor("#CBD5E1")
        }
        val bannerBadgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = 9f
            color = Color.parseColor("#FDE68A")
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = 9.5f
            color = navyColor
        }
        val tableHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = 8.5f
            color = navyColor
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regularTypeface
            textSize = 8.5f
            color = Color.parseColor("#0F172A")
        }
        val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = 8.5f
            color = Color.parseColor("#0F172A")
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regularTypeface
            textSize = 7.8f
            color = Color.parseColor("#475569")
        }
        val passedGradePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = 8.5f
            color = Color.parseColor("#15803D")
        }
        val failedGradePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = 8.5f
            color = Color.parseColor("#B91C1C")
        }

        val bannerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navyColor
            style = Paint.Style.FILL
        }
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldColor
            style = Paint.Style.FILL
        }
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = zebraBgColor
            style = Paint.Style.FILL
        }
        val goldTintFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = softGoldTint
            style = Paint.Style.FILL
        }
        val tableHeaderBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = headerRowBgColor
            style = Paint.Style.FILL
        }
        val zebraPaint = Paint().apply {
            color = zebraBgColor
            style = Paint.Style.FILL
        }
        val whiteFillPaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
        }
        val goldStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldColor
            style = Paint.Style.STROKE
            strokeWidth = 1.0f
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
                .setIncludePad(false)
                .build()
            c.save()
            c.translate(xLeft, yTop)
            layout.draw(c)
            c.restore()
            return layout.height.toFloat()
        }

        val todayJalali = JalaliCalendar.formatJalali(JalaliCalendar.toJalali(LocalDate.now()), usePersianDigits)
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin

        fun drawPageFooter(c: Canvas, pNum: Int) {
            val fy = pageHeight - margin + 4f
            c.drawLine(margin, fy - 4f, pageWidth - margin, fy - 4f, strokePaint)
            drawRtlText(
                c,
                "گزارش رسمی نرم‌افزار ترمینو (Termino) • تاریخ صدور: $todayJalali",
                mutedPaint,
                margin + 70f,
                contentWidth - 70f,
                fy
            )
            drawRtlText(
                c,
                "صفحه ${DigitFormatter.formatNumber(pNum, usePersianDigits)}",
                mutedPaint,
                margin,
                65f,
                fy,
                Layout.Alignment.ALIGN_OPPOSITE
            )
        }

        fun startNewPage() {
            drawPageFooter(canvas, pageNum)
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            y = margin
            // Compact continuation header strip on subsequent pages
            canvas.drawRoundRect(margin, y, pageWidth - margin, y + 20f, 4f, 4f, tableHeaderBgPaint)
            canvas.drawRect(pageWidth - margin - 3f, y, pageWidth - margin, y + 20f, goldPaint)
            drawRtlText(
                canvas,
                "کارنامه رسمی تحصیلی — ${profile.fullName}",
                sectionTitlePaint,
                margin + 8f,
                contentWidth - 18f,
                y + 4f
            )
            y += 26f
        }

        fun ensureSpace(needed: Float): Boolean {
            return if (y + needed > pageHeight - margin - footerReserve) {
                startNewPage()
                true
            } else {
                false
            }
        }

        // ==================== Compact Official Termino Header Banner ====================
        val bannerH = 48f
        canvas.drawRoundRect(margin, y, pageWidth - margin, y + bannerH, 8f, 8f, bannerBgPaint)
        canvas.drawRect(margin, y + bannerH - 3f, pageWidth - margin, y + bannerH, goldPaint)

        drawRtlText(
            canvas,
            "کارنامه رسمی تحصیلی دانشجو",
            bannerTitlePaint,
            margin + 150f,
            contentWidth - 162f,
            y + 8f
        )
        drawRtlText(
            canvas,
            "${profile.university} – ${profile.faculty}",
            bannerSubPaint,
            margin + 150f,
            contentWidth - 162f,
            y + 27f
        )
        drawRtlText(
            canvas,
            "Termino | ترمینو",
            bannerBadgePaint,
            margin + 10f,
            135f,
            y + 10f,
            Layout.Alignment.ALIGN_OPPOSITE
        )
        drawRtlText(
            canvas,
            "تاریخ: $todayJalali",
            bannerSubPaint,
            margin + 10f,
            135f,
            y + 26f,
            Layout.Alignment.ALIGN_OPPOSITE
        )
        y += bannerH + 8f

        // ==================== Compact 2-Row Student Profile Card ====================
        val infoCardH = 46f
        canvas.drawRoundRect(margin, y, pageWidth - margin, y + infoCardH, 6f, 6f, cardFillPaint)
        canvas.drawRoundRect(margin, y, pageWidth - margin, y + infoCardH, 6f, 6f, strokePaint)
        val col1W = contentWidth * 0.40f // Rightmost
        val col2W = contentWidth * 0.34f // Middle
        val col3W = contentWidth - col1W - col2W // Leftmost
        val xCol3 = margin
        val xCol2 = xCol3 + col3W
        val xCol1 = xCol2 + col2W

        // Row 1
        drawRtlText(canvas, "دانشجو: ${profile.fullName}", bodyBoldPaint, xCol1 + 6f, col1W - 12f, y + 6f)
        drawRtlText(
            canvas,
            "شماره دانشجویی: ${DigitFormatter.formatDigits(profile.studentNumber.ifEmpty { "—" }, usePersianDigits)}",
            bodyPaint,
            xCol2 + 6f,
            col2W - 12f,
            y + 6f
        )
        drawRtlText(
            canvas,
            "نیمسال ورود: ${DigitFormatter.formatDigits(profile.entryTerm, usePersianDigits)}",
            bodyPaint,
            xCol3 + 6f,
            col3W - 12f,
            y + 6f
        )

        canvas.drawLine(margin + 6f, y + 23f, pageWidth - margin - 6f, y + 23f, strokePaint)

        // Row 2
        val row2LeftW = contentWidth * 0.42f
        val row2RightW = contentWidth - row2LeftW
        drawRtlText(
            canvas,
            "رشته: ${profile.major} (${DigitFormatter.formatDigits(profile.majorCode, usePersianDigits)})",
            bodyPaint,
            margin + row2LeftW + 6f,
            row2RightW - 12f,
            y + 27f
        )
        drawRtlText(
            canvas,
            "مقطع: ${profile.degreeLevel} • معدل کل: ${DigitFormatter.formatGpa(cumulativeGpa, usePersianDigits)}",
            bodyBoldPaint,
            margin + 6f,
            row2LeftW - 12f,
            y + 27f
        )
        y += infoCardH + 10f

        // ==================== Column Geometry (RTL Right-to-Left) ====================
        val colCodeW = 52f
        val colNameW = 228f
        val colTypeW = 64f
        val colUnitW = 40f
        val colGradeW = 58f
        val colStatusW = contentWidth - colCodeW - colNameW - colTypeW - colUnitW - colGradeW

        val xStatus = margin
        val xGrade = xStatus + colStatusW
        val xUnit = xGrade + colGradeW
        val xType = xUnit + colUnitW
        val xName = xType + colTypeW
        val xCode = xName + colNameW

        fun drawTableHeaderRow() {
            val h = 19f
            canvas.drawRect(margin, y, pageWidth - margin, y + h, tableHeaderBgPaint)
            canvas.drawRect(margin, y, pageWidth - margin, y + h, strokePaint)
            drawRtlText(canvas, "وضعیت", tableHeaderPaint, xStatus + 3f, colStatusW - 6f, y + 4f, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(canvas, "نمره", tableHeaderPaint, xGrade + 3f, colGradeW - 6f, y + 4f, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(canvas, "واحد", tableHeaderPaint, xUnit + 3f, colUnitW - 6f, y + 4f, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(canvas, "نوع", tableHeaderPaint, xType + 3f, colTypeW - 6f, y + 4f, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(canvas, "نام درس", tableHeaderPaint, xName + 5f, colNameW - 10f, y + 4f)
            drawRtlText(canvas, "کد", tableHeaderPaint, xCode + 3f, colCodeW - 6f, y + 4f, Layout.Alignment.ALIGN_CENTER)

            for (vx in listOf(xGrade, xUnit, xType, xName, xCode)) {
                canvas.drawLine(vx, y, vx, y + h, strokePaint)
            }
            y += h
        }

        // ==================== Per-Term Compact Tables ====================
        for (term in terms.sortedBy { it.termNumber }) {
            val termCourses = courses.filter { it.actualTerm == term.termNumber }
            if (termCourses.isEmpty()) continue
            val stats = AcademicCalculator.calculateTermStats(term.termNumber, courses)

            // Reserve space for term header bar + column header + at least 1 row
            ensureSpace(64f)

            // Compact Term Title + Term GPA Strip
            val termStripH = 21f
            canvas.drawRoundRect(margin, y, pageWidth - margin, y + termStripH, 4f, 4f, goldTintFillPaint)
            canvas.drawRect(pageWidth - margin - 3.5f, y, pageWidth - margin, y + termStripH, goldPaint)
            canvas.drawRoundRect(margin, y, pageWidth - margin, y + termStripH, 4f, 4f, strokePaint)

            val termTitle = "ترم ${DigitFormatter.formatNumber(term.termNumber, usePersianDigits)}: ${DigitFormatter.formatDigits(term.title, usePersianDigits)}"
            val termSummary = "واحد: ${DigitFormatter.formatNumber(stats.totalCredits, usePersianDigits)} | " +
                "گذرانده: ${DigitFormatter.formatNumber(stats.passedCredits, usePersianDigits)} | " +
                "معدل ترم: ${DigitFormatter.formatGpa(stats.gpa, usePersianDigits)}" +
                if (stats.isProbation) " (مشروط)" else ""

            drawRtlText(canvas, termTitle, sectionTitlePaint, margin + 225f, contentWidth - 235f, y + 4.5f)
            drawRtlText(canvas, termSummary, bodyBoldPaint, margin + 8f, 215f, y + 4.5f, Layout.Alignment.ALIGN_OPPOSITE)
            y += termStripH + 2f

            drawTableHeaderRow()

            termCourses.forEachIndexed { idx, course ->
                if (ensureSpace(20f)) {
                    drawTableHeaderRow()
                }
                val rowTop = y
                // Pre-measure name height cleanly
                val nameLayout = StaticLayout.Builder
                    .obtain(course.name, 0, course.name.length, bodyPaint, (colNameW - 10f).toInt().coerceAtLeast(10))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setTextDirection(TextDirectionHeuristics.RTL)
                    .setIncludePad(false)
                    .build()
                val rowH = maxOf(17f, nameLayout.height + 6f)

                val rowBg = if (idx % 2 == 1) zebraPaint else whiteFillPaint
                canvas.drawRect(margin, rowTop, pageWidth - margin, rowTop + rowH, rowBg)
                canvas.drawRect(margin, rowTop, pageWidth - margin, rowTop + rowH, strokePaint)

                val textY = rowTop + (rowH - bodyPaint.textSize) / 2f - 1f
                val gradePaint = when {
                    course.grade == null -> bodyPaint
                    course.grade < 10.0 -> failedGradePaint
                    course.grade >= 17.0 -> passedGradePaint
                    else -> bodyBoldPaint
                }
                val statusPaint = when (course.status) {
                    CourseStatus.PASSED -> passedGradePaint
                    CourseStatus.FAILED -> failedGradePaint
                    else -> bodyPaint
                }

                drawRtlText(canvas, course.status.titleFa, statusPaint, xStatus + 3f, colStatusW - 6f, textY, Layout.Alignment.ALIGN_CENTER)
                drawRtlText(canvas, DigitFormatter.formatGpa(course.grade, usePersianDigits), gradePaint, xGrade + 3f, colGradeW - 6f, textY, Layout.Alignment.ALIGN_CENTER)
                drawRtlText(canvas, DigitFormatter.formatNumber(course.credits, usePersianDigits), bodyPaint, xUnit + 3f, colUnitW - 6f, textY, Layout.Alignment.ALIGN_CENTER)
                drawRtlText(canvas, course.type.titleFa, mutedPaint, xType + 3f, colTypeW - 6f, textY, Layout.Alignment.ALIGN_CENTER)
                canvas.save()
                canvas.translate(xName + 5f, rowTop + 3f)
                nameLayout.draw(canvas)
                canvas.restore()
                drawRtlText(
                    canvas,
                    DigitFormatter.formatDigits(course.courseCode.ifEmpty { "—" }, usePersianDigits),
                    bodyPaint,
                    xCode + 3f,
                    colCodeW - 6f,
                    textY,
                    Layout.Alignment.ALIGN_CENTER
                )

                for (vx in listOf(xGrade, xUnit, xType, xName, xCode)) {
                    canvas.drawLine(vx, rowTop, vx, rowTop + rowH, strokePaint)
                }
                y = rowTop + rowH
            }
            y += 9f
        }

        // ==================== Compact Grand Summary & Signatures ====================
        ensureSpace(92f)
        val totalCredits = courses.sumOf { it.credits }
        val passedCredits = courses.filter { it.status == CourseStatus.PASSED }.sumOf { it.credits }
        val failedCredits = courses.filter { it.status == CourseStatus.FAILED }.sumOf { it.credits }
        val totalPoints = courses.filter { it.grade != null }.sumOf { (it.grade ?: 0.0) * it.credits }

        val summaryH = 42f
        canvas.drawRoundRect(margin, y, pageWidth - margin, y + summaryH, 6f, 6f, goldTintFillPaint)
        canvas.drawRoundRect(margin, y, pageWidth - margin, y + summaryH, 6f, 6f, goldStrokePaint)

        val kpiW = contentWidth / 4f
        val kpis = listOf(
            "معدل کل / امتیاز" to "${DigitFormatter.formatGpa(cumulativeGpa, usePersianDigits)} (${DigitFormatter.formatGpa(totalPoints, usePersianDigits)})",
            "واحد مشروط" to DigitFormatter.formatNumber(failedCredits, usePersianDigits),
            "واحد گذرانده" to DigitFormatter.formatNumber(passedCredits, usePersianDigits),
            "جمع کل واحدها" to DigitFormatter.formatNumber(totalCredits, usePersianDigits)
        )
        kpis.forEachIndexed { idx, (label, value) ->
            val kx = margin + idx * kpiW
            if (idx > 0) {
                canvas.drawLine(kx, y + 6f, kx, y + summaryH - 6f, strokePaint)
            }
            drawRtlText(canvas, label, mutedPaint, kx + 4f, kpiW - 8f, y + 6f, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(canvas, value, sectionTitlePaint, kx + 4f, kpiW - 8f, y + 21f, Layout.Alignment.ALIGN_CENTER)
        }
        y += summaryH + 8f

        y += drawRtlText(
            canvas,
            "راهنمای وضعیت‌ها: گذرانده (نمره ۱۰ به بالا) • مشروط (زیر ۱۰) • در حال اخذ • اخذنشده",
            mutedPaint,
            margin,
            contentWidth,
            y
        )
        y += 14f
        drawRtlText(
            canvas,
            "امضای دانشجو: ...........................          مهر و امضای آموزش دانشکده: ...........................",
            bodyPaint,
            margin,
            contentWidth,
            y,
            Layout.Alignment.ALIGN_CENTER
        )

        drawPageFooter(canvas, pageNum)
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
