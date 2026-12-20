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
import com.example.domain.backup.BackupSettingsSnapshot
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
import com.example.domain.model.ReminderSettings
import com.example.domain.model.RepeatCoursePolicy
import com.example.domain.model.StudentProfile
import com.example.domain.model.TermCatalog
import com.example.domain.model.TermInfo
import com.example.domain.model.TermType
import com.example.domain.model.ThemeMode
import com.example.domain.model.WeekParity
import com.example.widget.WidgetRefreshManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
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
        val settings = runCatching { settingsDataStore.settingsFlow.first() }.getOrNull()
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
                terms = terms.map { BackupTerm(it.termNumber, it.code, it.title, it.termType.name) },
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
                            BackupSchedule(
                                it.dayOfWeek,
                                it.startMinutes,
                                it.endMinutes,
                                it.location,
                                it.instructor,
                                it.weekParity.name,
                                it.specificEpochDay
                            )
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
        val settingsSnapshot = settings?.let { s ->
            BackupSettingsSnapshot(
                themeMode = s.themeMode.name,
                selectedFont = s.selectedFont.name,
                usePersianDigits = s.usePersianDigits,
                fontScale = s.fontScale,
                examRemindersEnabled = s.reminderSettings.examRemindersEnabled,
                classRemindersEnabled = s.reminderSettings.classRemindersEnabled,
                classReminderMinutesBefore = s.reminderSettings.classReminderMinutesBefore,
                gradeRemindersEnabled = s.reminderSettings.gradeRemindersEnabled,
                gradeReminderDaysAfter = s.reminderSettings.gradeReminderDaysAfter,
                alarmSoundEnabled = s.reminderSettings.alarmSoundEnabled,
                quietHoursEnabled = s.reminderSettings.quietHoursEnabled,
                quietStartMinutes = s.reminderSettings.quietStartMinutes,
                quietEndMinutes = s.reminderSettings.quietEndMinutes
            )
        }
        return json.encodeToString(
            BackupPayload(
                schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
                exportedAtMillis = System.currentTimeMillis(),
                profiles = backupProfiles,
                settingsSnapshot = settingsSnapshot
            )
        )
    }

    data class SavedBackupInfo(
        val fileName: String,
        val displayLocation: String
    )

    suspend fun saveJsonBackupToUri(uri: Uri): Result<SavedBackupInfo> = runCatching {
        val rawJson = exportJsonBackup()
        val bytes = rawJson.toByteArray(Charsets.UTF_8)
        require(bytes.isNotEmpty()) { "محتوای فایل پشتیبان خالی است" }
        val stream = context.contentResolver.openOutputStream(uri, "wt")
            ?: context.contentResolver.openOutputStream(uri)
            ?: throw IllegalStateException("امکان باز کردن مسیر انتخاب‌شده برای نوشتن فایل وجود ندارد")
        stream.use { out ->
            out.write(bytes)
            out.flush()
        }
        val fileName = resolveDisplayName(uri) ?: "termino_backup.json"
        val displayLocation = uri.lastPathSegment?.substringAfterLast(':')?.ifBlank { null } ?: "حافظه انتخاب‌شده"
        SavedBackupInfo(fileName = fileName, displayLocation = displayLocation)
    }

    private fun resolveDisplayName(uri: Uri): String? {
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
    }

    fun validateBackupPayload(rawJson: String): BackupPayload {
        require(rawJson.isNotBlank()) { "فایل پشتیبان خالی است" }
        val payload = json.decodeFromString<BackupPayload>(rawJson)
        require(payload.schemaVersion in 1..BackupPayload.CURRENT_SCHEMA_VERSION) {
            "نسخه فایل پشتیبان (${payload.schemaVersion}) پشتیبانی نمی‌شود"
        }
        require(payload.profiles.isNotEmpty()) {
            "فایل پشتیبان فاقد پروفایل دانشجویی است"
        }
        for (p in payload.profiles) {
            RepeatCoursePolicy.valueOf(p.repeatCoursePolicy)
            require(p.currentTermNumber >= 1) { "شماره ترم جاری پروفایل نامعتبر است" }
            for (t in p.terms) {
                require(t.termNumber >= 1) { "شماره ترم نامعتبر در فایل پشتیبان" }
                TermType.valueOf(t.termType)
            }
            for (c in p.courses) {
                require(c.name.isNotBlank()) { "نام درس در فایل پشتیبان خالی است" }
                CourseType.valueOf(c.type)
                CourseStatus.valueOf(c.status)
                require(c.credits in 1..6) { "تعداد واحد درس ${c.name} نامعتبر است" }
                require(c.recommendedTerm >= 1 && c.actualTerm >= 1) { "شماره ترم درس ${c.name} نامعتبر است" }
                require(AcademicCalculator.isValidGrade(c.grade)) { "نمره درس ${c.name} نامعتبر است" }
                for (a in c.attempts) {
                    CourseStatus.valueOf(a.status)
                    require(AcademicCalculator.isValidGrade(a.grade)) { "نمره سابقه درس ${c.name} نامعتبر است" }
                }
                for (s in c.schedules) {
                    require(s.dayOfWeek in 0..6) { "روز کلاس درس ${c.name} نامعتبر است" }
                    require(s.startMinutes in 0..1439 && s.endMinutes > s.startMinutes) {
                        "ساعت کلاس درس ${c.name} نامعتبر است"
                    }
                    WeekParity.valueOf(s.weekParity)
                }
            }
        }
        return payload
    }

    /**
     * Validates JSON backup strictly BEFORE touching existing database rows,
     * then replaces database records atomically inside a single Room @Transaction.
     */
    suspend fun restoreJsonBackup(rawJson: String): Result<Int> = runCatching {
        val payload = validateBackupPayload(rawJson)
        val firstProfileId = dao.replaceAllBackupDataAtomically(payload)
        settingsDataStore.setActiveProfileId(firstProfileId)

        payload.settingsSnapshot?.let { snap ->
            settingsDataStore.setThemeMode(ThemeMode.fromStoredName(snap.themeMode))
            val restoredFont = AppFont.fromStoredName(snap.selectedFont)
            settingsDataStore.setSelectedFont(restoredFont)
            settingsDataStore.setUsePersianDigits(snap.usePersianDigits)
            settingsDataStore.setFontScale(snap.fontScale)
            settingsDataStore.updateReminderSettings(
                ReminderSettings(
                    examRemindersEnabled = snap.examRemindersEnabled,
                    classRemindersEnabled = snap.classRemindersEnabled,
                    classReminderMinutesBefore = snap.classReminderMinutesBefore.coerceIn(5, 240),
                    gradeRemindersEnabled = snap.gradeRemindersEnabled,
                    gradeReminderDaysAfter = snap.gradeReminderDaysAfter.coerceIn(0, 30),
                    alarmSoundEnabled = snap.alarmSoundEnabled,
                    quietHoursEnabled = snap.quietHoursEnabled,
                    quietStartMinutes = snap.quietStartMinutes.coerceIn(0, 1439),
                    quietEndMinutes = snap.quietEndMinutes.coerceIn(0, 1439)
                )
            )
        }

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
        val selectedTermNumbers = rows
            .filter { it.isSelected && it.isValidForImport }
            .map { it.termNumber }
            .toSet()
        val existingTermNumbers = dao.getTerms(profileId).map { it.termNumber }.toSet()
        for (termNumber in 5..6) {
            if (termNumber in selectedTermNumbers && termNumber !in existingTermNumbers) {
                dao.requireCanAddExtendedTerm(profileId, termNumber)
            }
        }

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
            AppFont.IRAN_SANS -> R.font.iranans to R.font.iranans
            AppFont.AVINY -> R.font.aviny to R.font.aviny
            AppFont.KOODK -> R.font.koodk to R.font.koodk
            AppFont.MANELI -> R.font.maneli to R.font.maneli
        }
        val regularTypeface = runCatching {
            ResourcesCompat.getFont(context, regFontRes)
        }.getOrNull() ?: runCatching {
            ResourcesCompat.getFont(context, R.font.vazirmatn_regular)
        }.getOrNull() ?: Typeface.DEFAULT
        val boldTypeface = if (boldFontRes == regFontRes) {
            Typeface.create(regularTypeface, Typeface.BOLD)
        } else {
            runCatching {
                ResourcesCompat.getFont(context, boldFontRes)
            }.getOrNull() ?: Typeface.create(regularTypeface, Typeface.BOLD)
        }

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

        // ==================== 2-Column RTL Geometry (Right-to-Left) ====================
        val gutter = 12f
        val colTableW = (contentWidth - gutter) / 2f
        val rightColX = margin + colTableW + gutter
        val leftColX = margin

        val subCodeW = 38f
        val subUnitW = 24f
        val subGradeW = 34f
        val subStatusW = 50f
        val subNameW = colTableW - subCodeW - subUnitW - subGradeW - subStatusW

        val subHeaderPaint = TextPaint(tableHeaderPaint).apply { textSize = 7.6f }
        val subBodyPaint = TextPaint(bodyPaint).apply { textSize = 7.8f }
        val subBodyBoldPaint = TextPaint(bodyBoldPaint).apply { textSize = 7.8f }
        val subPassedPaint = TextPaint(passedGradePaint).apply { textSize = 7.8f }
        val subFailedPaint = TextPaint(failedGradePaint).apply { textSize = 7.8f }
        val subTermMetaPaint = TextPaint(bodyBoldPaint).apply { textSize = 7.2f }

        fun drawSubTableHeader(colX: Float, yTop: Float) {
            val h = 17f
            val xStatus = colX
            val xGrade = xStatus + subStatusW
            val xUnit = xGrade + subGradeW
            val xName = xUnit + subUnitW
            val xCode = xName + subNameW

            canvas.save()
            canvas.clipRect(colX, yTop, colX + colTableW, yTop + h)
            canvas.drawRect(colX, yTop, colX + colTableW, yTop + h, tableHeaderBgPaint)
            canvas.drawRect(colX, yTop, colX + colTableW, yTop + h, strokePaint)
            drawRtlText(canvas, "وضعیت", subHeaderPaint, xStatus + 2f, subStatusW - 4f, yTop + 4f, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(canvas, "نمره", subHeaderPaint, xGrade + 2f, subGradeW - 4f, yTop + 4f, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(canvas, "واحد", subHeaderPaint, xUnit + 2f, subUnitW - 4f, yTop + 4f, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(canvas, "نام درس", subHeaderPaint, xName + 3f, subNameW - 6f, yTop + 4f)
            drawRtlText(canvas, "کد", subHeaderPaint, xCode + 2f, subCodeW - 4f, yTop + 4f, Layout.Alignment.ALIGN_CENTER)

            for (vx in listOf(xGrade, xUnit, xName, xCode)) {
                canvas.drawLine(vx, yTop, vx, yTop + h, strokePaint)
            }
            canvas.restore()
        }

        fun drawTermStrip(colX: Float, yTop: Float, term: TermInfo, termCoursesCount: Int) {
            val stripH = 26f
            val stats = AcademicCalculator.calculateTermStats(term.termNumber, courses)
            canvas.save()
            canvas.clipRect(colX, yTop, colX + colTableW, yTop + stripH)
            canvas.drawRoundRect(colX, yTop, colX + colTableW, yTop + stripH, 4f, 4f, goldTintFillPaint)
            canvas.drawRect(colX + colTableW - 3.5f, yTop, colX + colTableW, yTop + stripH, goldPaint)
            canvas.drawRoundRect(colX, yTop, colX + colTableW, yTop + stripH, 4f, 4f, strokePaint)

            val termLabel = TermCatalog.shortLabel(term, term.termNumber, usePersianDigits)
            val termCodePart = if (term.code.isNotBlank() && term.termType != TermType.SUMMER) {
                " (${DigitFormatter.formatDigits(term.code, usePersianDigits)})"
            } else {
                ""
            }
            val titleText = "$termLabel$termCodePart • ${DigitFormatter.formatNumber(termCoursesCount, usePersianDigits)} درس"
            val summaryText = "واحد: ${DigitFormatter.formatNumber(stats.totalCredits, usePersianDigits)} | " +
                "گذرانده: ${DigitFormatter.formatNumber(stats.passedCredits, usePersianDigits)} | " +
                "معدل: ${DigitFormatter.formatGpa(stats.gpa, usePersianDigits)}" +
                if (stats.isProbation) " (مشروط)" else ""

            drawRtlText(canvas, titleText, sectionTitlePaint, colX + 5f, colTableW - 14f, yTop + 3f)
            drawRtlText(canvas, summaryText, subTermMetaPaint, colX + 5f, colTableW - 14f, yTop + 14.5f)
            canvas.restore()
        }

        fun buildNameLayout(courseName: String): StaticLayout {
            return StaticLayout.Builder
                .obtain(courseName, 0, courseName.length, subBodyPaint, (subNameW - 6f).toInt().coerceAtLeast(10))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setIncludePad(false)
                .build()
        }

        fun drawSubCourseCell(
            colX: Float,
            rowTop: Float,
            rowH: Float,
            rowIndex: Int,
            course: Course,
            nameLayout: StaticLayout
        ) {
            val xStatus = colX
            val xGrade = xStatus + subStatusW
            val xUnit = xGrade + subGradeW
            val xName = xUnit + subUnitW
            val xCode = xName + subNameW

            val rowBg = if (rowIndex % 2 == 1) zebraPaint else whiteFillPaint
            canvas.save()
            canvas.clipRect(colX, rowTop, colX + colTableW, rowTop + rowH)
            canvas.drawRect(colX, rowTop, colX + colTableW, rowTop + rowH, rowBg)
            canvas.drawRect(colX, rowTop, colX + colTableW, rowTop + rowH, strokePaint)

            val textY = rowTop + (rowH - subBodyPaint.textSize) / 2f - 1f
            val gradePaint = when {
                course.grade == null -> subBodyPaint
                course.grade < 10.0 -> subFailedPaint
                course.grade >= 17.0 -> subPassedPaint
                else -> subBodyBoldPaint
            }
            val statusPaint = when (course.status) {
                CourseStatus.PASSED -> subPassedPaint
                CourseStatus.FAILED -> subFailedPaint
                else -> subBodyPaint
            }

            drawRtlText(canvas, course.status.titleFa, statusPaint, xStatus + 2f, subStatusW - 4f, textY, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(canvas, DigitFormatter.formatGpa(course.grade, usePersianDigits), gradePaint, xGrade + 2f, subGradeW - 4f, textY, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(canvas, DigitFormatter.formatNumber(course.credits, usePersianDigits), subBodyPaint, xUnit + 2f, subUnitW - 4f, textY, Layout.Alignment.ALIGN_CENTER)

            val nameTop = rowTop + ((rowH - nameLayout.height) / 2f).coerceAtLeast(2.5f)
            canvas.save()
            canvas.translate(xName + 3f, nameTop)
            nameLayout.draw(canvas)
            canvas.restore()

            drawRtlText(
                canvas,
                DigitFormatter.formatDigits(course.courseCode.ifEmpty { "—" }, usePersianDigits),
                subBodyPaint,
                xCode + 2f,
                subCodeW - 4f,
                textY,
                Layout.Alignment.ALIGN_CENTER
            )

            for (vx in listOf(xGrade, xUnit, xName, xCode)) {
                canvas.drawLine(vx, rowTop, vx, rowTop + rowH, strokePaint)
            }
            canvas.restore()
        }

        // ==================== Per-Term Paired Tables (2 Columns RTL) ====================
        val existingTermMap = terms.associateBy { it.termNumber }
        val mergedTerms = buildList {
            addAll(terms)
            courses.map { it.actualTerm }.distinct().forEach { num ->
                if (!existingTermMap.containsKey(num)) {
                    add(
                        TermInfo(
                            profileId = profile.id,
                            termNumber = num,
                            code = "",
                            title = TermCatalog.shortLabel(null, num, usePersianDigits),
                            termType = when {
                                num in 5..6 -> TermType.EXTENDED
                                num >= 7 -> TermType.SUMMER
                                else -> TermType.REGULAR
                            }
                        )
                    )
                }
            }
        }
        val orderedTermBlocks = TermCatalog.sortTerms(mergedTerms)
            .mapNotNull { term ->
                val tCourses = courses.filter { it.actualTerm == term.termNumber }
                if (tCourses.isEmpty()) null else term to tCourses
            }

        for (pair in orderedTermBlocks.chunked(2)) {
            val (rightTerm, rightCourses) = pair[0]
            val leftPair = pair.getOrNull(1)
            val leftTerm = leftPair?.first
            val leftCourses = leftPair?.second.orEmpty()

            // Reserve space for pair term header + column header + at least 1 row
            ensureSpace(64f)

            drawTermStrip(rightColX, y, rightTerm, rightCourses.size)
            if (leftTerm != null) {
                drawTermStrip(leftColX, y, leftTerm, leftCourses.size)
            }
            y += 28f

            drawSubTableHeader(rightColX, y)
            if (leftTerm != null) {
                drawSubTableHeader(leftColX, y)
            }
            y += 17f

            val maxRows = maxOf(rightCourses.size, leftCourses.size)
            for (rowIdx in 0 until maxRows) {
                val rCourse = rightCourses.getOrNull(rowIdx)
                val lCourse = leftCourses.getOrNull(rowIdx)
                val rLayout = rCourse?.let { buildNameLayout(it.name) }
                val lLayout = lCourse?.let { buildNameLayout(it.name) }
                val rHeight = rLayout?.let { maxOf(16f, it.height + 6f) } ?: 0f
                val lHeight = lLayout?.let { maxOf(16f, it.height + 6f) } ?: 0f
                val rowH = maxOf(16f, rHeight, lHeight)

                if (ensureSpace(rowH)) {
                    if (rowIdx < rightCourses.size) {
                        drawSubTableHeader(rightColX, y)
                    }
                    if (leftTerm != null && rowIdx < leftCourses.size) {
                        drawSubTableHeader(leftColX, y)
                    }
                    y += 17f
                }

                if (rCourse != null && rLayout != null) {
                    drawSubCourseCell(rightColX, y, rowH, rowIdx, rCourse, rLayout)
                }
                if (lCourse != null && lLayout != null) {
                    drawSubCourseCell(leftColX, y, rowH, rowIdx, lCourse, lLayout)
                }
                y += rowH
            }
            y += 10f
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
