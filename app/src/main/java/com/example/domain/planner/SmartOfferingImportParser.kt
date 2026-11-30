package com.example.domain.planner

import com.example.data.local.seed.SeedData
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.excel.DocumentChartParser
import com.example.domain.excel.ExcelImportParser
import com.example.domain.excel.ImportSourceType
import com.example.domain.excel.OcrWordBox
import com.example.domain.model.Course
import com.example.domain.model.CourseType
import com.example.domain.model.WeekParity
import com.example.domain.text.PersianTextNormalizer
import java.util.UUID

data class ParsedSmartOfferingRow(
    val id: String = UUID.randomUUID().toString(),
    val rowIndex: Int,
    val courseCode: String = "",
    val courseName: String = "",
    val credits: Int = 3,
    val dayOfWeek: Int? = null, // 0..6
    val startMinutes: Int? = null,
    val endMinutes: Int? = null,
    val weekParity: WeekParity = WeekParity.ALL,
    val instructor: String = "",
    val classLocation: String = "",
    val jalaliYear: Int? = null,
    val jalaliMonth: Int? = null,
    val jalaliDay: Int? = null,
    val examTimeMinutes: Int? = null,
    val examLocation: String = "",
    val seatNumber: String = "",
    val prerequisites: String = "",
    val warningMessage: String? = null,
    val isSelected: Boolean = true
) {
    val hasValidClassTime: Boolean
        get() = dayOfWeek in 0..6 && startMinutes != null && endMinutes != null && endMinutes > startMinutes

    val hasValidExamDate: Boolean
        get() = jalaliYear != null && jalaliMonth in 1..12 && jalaliDay in 1..31

    val isValidCandidate: Boolean
        get() = courseName.isNotBlank() && credits in 1..6

    fun toSmartCourseOffering(
        existingCourses: List<Course>,
        sourceType: ImportSourceType?
    ): SmartCourseOffering {
        val normCode = ExcelImportParser.normalizeText(courseCode)
        val normName = ExcelImportParser.normalizeText(courseName)
        val matched = existingCourses.firstOrNull {
            (normCode.isNotBlank() && ExcelImportParser.normalizeText(it.courseCode) == normCode) ||
                ExcelImportParser.normalizeText(it.name) == normName
        }

        val resolvedPrereqs = when {
            prerequisites.isNotBlank() -> SmartCoursePlanner.parsePrerequisiteTokens(prerequisites)
            matched != null -> SmartCoursePlanner.effectivePrerequisites(matched)
            else -> SmartCoursePlanner.parsePrerequisiteTokens(SeedData.defaultPrerequisitesForCourse(courseName))
        }

        val sessionList = if (hasValidClassTime) {
            listOf(
                SmartSessionSpec(
                    dayOfWeek = dayOfWeek!!,
                    startMinutes = startMinutes!!,
                    endMinutes = endMinutes!!,
                    weekParity = weekParity,
                    location = classLocation.trim(),
                    instructor = instructor.trim()
                )
            )
        } else emptyList()

        val examSpec = if (hasValidExamDate || examTimeMinutes != null || examLocation.isNotBlank() || seatNumber.isNotBlank()) {
            SmartExamSpec(
                jalaliYear = jalaliYear,
                jalaliMonth = jalaliMonth,
                jalaliDay = jalaliDay,
                timeMinutes = examTimeMinutes,
                location = examLocation.trim(),
                seatNumber = seatNumber.trim()
            )
        } else null

        return SmartCourseOffering(
            id = id,
            matchedCourseId = matched?.id,
            courseCode = courseCode.ifBlank { matched?.courseCode.orEmpty() },
            courseName = courseName.trim(),
            credits = credits.coerceIn(1, 6),
            type = matched?.type ?: CourseType.SPECIALIZED,
            recommendedTerm = matched?.recommendedTerm ?: 1,
            prerequisites = resolvedPrereqs,
            sessions = sessionList,
            exam = examSpec,
            instructor = instructor.ifBlank { matched?.professor.orEmpty() }.trim(),
            sourceType = sourceType
        )
    }
}

sealed interface SmartOfferingParseResult {
    data class Success(
        val rows: List<ParsedSmartOfferingRow>,
        val skippedCount: Int,
        val summary: String
    ) : SmartOfferingParseResult

    data class Failure(val errorMessage: String) : SmartOfferingParseResult
}

object SmartOfferingImportParser {

    private enum class OfferingCol {
        CODE, NAME, CREDITS, DAY, TIME_RANGE, START_TIME, END_TIME, PARITY,
        INSTRUCTOR, LOCATION, EXAM_DATE, EXAM_TIME, EXAM_LOCATION, SEAT, PREREQUISITES
    }

    private fun matchHeader(cell: String): OfferingCol? {
        val norm = ExcelImportParser.normalizeText(cell)
        if (norm.isEmpty()) return null
        return when {
            norm in setOf("نام درس", "عنوان درس", "درس", "course name", "course", "subject") ||
                (norm.contains("نام") && norm.contains("درس")) -> OfferingCol.NAME

            norm in setOf("کد درس", "کد", "کد ارائه", "course code", "code") ||
                (norm.contains("کد") && !norm.contains("ملی")) -> OfferingCol.CODE

            norm in setOf("واحد", "تعداد واحد", "واحد درسی", "credits", "units") ||
                norm.contains("واحد") -> OfferingCol.CREDITS

            norm in setOf("روز", "روز هفته", "روز کلاس", "day", "weekday") ||
                norm.startsWith("روز ") -> OfferingCol.DAY

            norm in setOf("ساعت شروع", "شروع", "start", "start time") -> OfferingCol.START_TIME
            norm in setOf("ساعت پایان", "پایان", "end", "end time") -> OfferingCol.END_TIME

            norm in setOf("مکان امتحان", "محل امتحان", "سالن امتحان", "exam location") -> OfferingCol.EXAM_LOCATION
            norm in setOf("ساعت امتحان", "زمان امتحان", "ساعت آزمون", "exam time") -> OfferingCol.EXAM_TIME
            norm in setOf("تاریخ امتحان", "امتحان", "تاریخ آزمون", "exam", "exam date") ||
                (norm.contains("امتحان") && !norm.contains("ساعت") && !norm.contains("مکان")) -> OfferingCol.EXAM_DATE

            norm in setOf("ساعت", "ساعت کلاس", "زمان کلاس", "زمان", "زمان تشکیل", "time", "schedule") ||
                (norm.contains("ساعت") && !norm.contains("امتحان")) -> OfferingCol.TIME_RANGE

            norm.contains("زوج") || norm.contains("فرد") || norm == "هفته" || norm == "parity" -> OfferingCol.PARITY

            norm in setOf("استاد", "نام استاد", "مدرس", "instructor", "professor") -> OfferingCol.INSTRUCTOR

            norm in setOf("مکان", "کلاس", "محل", "محل تشکیل", "location", "room") -> OfferingCol.LOCATION

            norm.contains("صندلی") || norm == "seat" -> OfferingCol.SEAT

            norm.contains("پیشنیاز") || norm.contains("پیش نیاز") || norm == "prerequisites" -> OfferingCol.PREREQUISITES

            else -> null
        }
    }

    fun parseRows(
        sheetRows: List<List<String>>,
        sourceType: ImportSourceType = ImportSourceType.EXCEL
    ): SmartOfferingParseResult {
        if (sheetRows.isEmpty()) {
            return SmartOfferingParseResult.Failure("فایل انتخاب‌شده خالی است و سطری برای خواندن ندارد.")
        }

        var headerRowIdx = -1
        var colMap: Map<OfferingCol, Int> = emptyMap()
        var bestScore = 0
        val scanLimit = sheetRows.size.coerceAtMost(20)
        for (i in 0 until scanLimit) {
            val row = sheetRows[i]
            val mapping = mutableMapOf<OfferingCol, Int>()
            row.forEachIndexed { cIdx, cell ->
                val col = matchHeader(cell)
                if (col != null && col !in mapping) mapping[col] = cIdx
            }
            val score = mapping.size + if (OfferingCol.NAME in mapping) 2 else 0
            if (OfferingCol.NAME in mapping && mapping.size >= 2 && score > bestScore) {
                bestScore = score
                headerRowIdx = i
                colMap = mapping
            }
        }

        if (headerRowIdx == -1) {
            return parseSemiStructuredLines(
                rows = sheetRows,
                sourceType = sourceType
            )
        }

        val parsed = mutableListOf<ParsedSmartOfferingRow>()
        var skipped = headerRowIdx + 1

        for (rIdx in (headerRowIdx + 1) until sheetRows.size) {
            val row = sheetRows[rIdx]
            if (row.all { it.isBlank() }) {
                skipped++
                continue
            }
            val rawName = colMap[OfferingCol.NAME]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            if (rawName.isBlank() || ExcelImportParser.isForbiddenCourseName(rawName)) {
                skipped++
                continue
            }

            val code = colMap[OfferingCol.CODE]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val rawCredits = colMap[OfferingCol.CREDITS]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val credits = DigitFormatter.normalizeToEnglishDigits(rawCredits).toIntOrNull()?.coerceIn(1, 6) ?: 3

            val rawDay = colMap[OfferingCol.DAY]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val rawTimeRange = colMap[OfferingCol.TIME_RANGE]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val rawStart = colMap[OfferingCol.START_TIME]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val rawEnd = colMap[OfferingCol.END_TIME]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val rawParity = colMap[OfferingCol.PARITY]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val instructor = colMap[OfferingCol.INSTRUCTOR]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val classLoc = colMap[OfferingCol.LOCATION]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val rawExamDate = colMap[OfferingCol.EXAM_DATE]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val rawExamTime = colMap[OfferingCol.EXAM_TIME]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val examLoc = colMap[OfferingCol.EXAM_LOCATION]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val seat = colMap[OfferingCol.SEAT]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val prereqs = colMap[OfferingCol.PREREQUISITES]?.let { row.getOrNull(it)?.trim() }.orEmpty()

            val dayIdx = parseDayOfWeek(rawDay) ?: parseDayOfWeek(rawTimeRange)
            val timeRange = parseTimeRange(rawTimeRange) ?: run {
                val s = parseSingleTimeMinutes(rawStart)
                val e = parseSingleTimeMinutes(rawEnd)
                if (s != null && e != null && e > s) s to e else null
            }
            val parity = parseWeekParity("$rawParity $rawTimeRange $rawDay")

            val parsedExamDate = parseJalaliDate(rawExamDate)
            val parsedExamTime = parseSingleTimeMinutes(rawExamTime)
                ?: parseSingleTimeMinutes(extractTimeAfterDate(rawExamDate))

            val warnings = buildRowWarnings(
                dayIdx = dayIdx,
                timeRange = timeRange,
                rawTimeInput = "$rawDay $rawTimeRange $rawStart $rawEnd".trim(),
                examDate = parsedExamDate,
                examTime = parsedExamTime,
                rawExamInput = "$rawExamDate $rawExamTime".trim(),
                creditsMissing = rawCredits.isBlank()
            )

            parsed += ParsedSmartOfferingRow(
                rowIndex = rIdx + 1,
                courseCode = DigitFormatter.normalizeToEnglishDigits(code),
                courseName = PersianTextNormalizer.normalizeLogicalPersian(rawName),
                credits = credits,
                dayOfWeek = dayIdx,
                startMinutes = timeRange?.first,
                endMinutes = timeRange?.second,
                weekParity = parity,
                instructor = PersianTextNormalizer.normalizeLogicalPersian(instructor),
                classLocation = PersianTextNormalizer.normalizeLogicalPersian(classLoc),
                jalaliYear = parsedExamDate?.first,
                jalaliMonth = parsedExamDate?.second,
                jalaliDay = parsedExamDate?.third,
                examTimeMinutes = parsedExamTime,
                examLocation = PersianTextNormalizer.normalizeLogicalPersian(examLoc.ifBlank { classLoc }),
                seatNumber = DigitFormatter.normalizeToEnglishDigits(seat),
                prerequisites = PersianTextNormalizer.normalizeLogicalPersian(prereqs),
                warningMessage = warnings
            )
        }

        if (parsed.isEmpty()) {
            return SmartOfferingParseResult.Failure(
                "هیچ درس معتبری از ${sourceType.titleFa} استخراج نشد."
            )
        }

        return SmartOfferingParseResult.Success(
            rows = parsed,
            skippedCount = skipped,
            summary = "${sourceType.badgeFa} • ${parsed.size} ارائه درسی شناسایی شد"
        )
    }

    fun parseExtractedDocument(
        pagesWordBoxes: List<List<OcrWordBox>>,
        fallbackLines: List<String>,
        sourceType: ImportSourceType
    ): SmartOfferingParseResult {
        val grids = pagesWordBoxes
            .map { DocumentChartParser.buildTableRowsFromWordBoxes(it) }
            .filter { it.isNotEmpty() }
            .flatten()

        if (grids.isNotEmpty()) {
            val headerAttempt = parseRows(grids, sourceType)
            if (headerAttempt is SmartOfferingParseResult.Success && headerAttempt.rows.isNotEmpty()) {
                return headerAttempt
            }
        }

        val linesAsRows = if (grids.isNotEmpty()) {
            grids
        } else {
            fallbackLines
                .map { PersianTextNormalizer.normalizeLogicalPersian(it) }
                .filter { it.isNotBlank() }
                .map { line ->
                    line.split(Regex("[|\\t]+| {3,}")).map { it.trim() }.filter { it.isNotEmpty() }
                }
        }
        return parseSemiStructuredLines(linesAsRows, sourceType)
    }

    private fun parseSemiStructuredLines(
        rows: List<List<String>>,
        sourceType: ImportSourceType
    ): SmartOfferingParseResult {
        if (rows.isEmpty()) {
            return SmartOfferingParseResult.Failure(
                "متن یا جدول قابل خواندنی در ${sourceType.titleFa} پیدا نشد."
            )
        }
        val out = mutableListOf<ParsedSmartOfferingRow>()
        var skipped = 0

        rows.forEachIndexed { idx, cells ->
            val joinedRaw = cells.filter { it.isNotBlank() }.joinToString(" ").trim()
            if (joinedRaw.length < 3) {
                skipped++
                return@forEachIndexed
            }
            val joined = PersianTextNormalizer.normalizeLogicalPersian(joinedRaw)
            val eng = DigitFormatter.normalizeToEnglishDigits(joined)

            // Skip likely header lines
            val norm = ExcelImportParser.normalizeText(joined)
            if (norm.contains("نام درس") && (norm.contains("ساعت") || norm.contains("امتحان") || norm.contains("واحد"))) {
                skipped++
                return@forEachIndexed
            }

            val code = Regex("\\b\\d{4,9}\\b").find(eng)?.value.orEmpty()
            val dayIdx = parseDayOfWeek(joined)
            val timeRange = parseTimeRange(eng)
            val examDate = parseJalaliDate(eng)
            val parity = parseWeekParity(joined)

            // Look for standalone HH:MM not already inside class timeRange as exam time
            val allTimes = Regex("\\b([01]?\\d|2[0-3]):([0-5]\\d)\\b").findAll(eng)
                .map { it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt() }
                .toList()
            val examTime = allTimes.firstOrNull { t ->
                timeRange == null || (t != timeRange.first && t != timeRange.second)
            }

            // Detect credits: numeric cell 1..6 or number before "واحد"
            val explicitUnit = Regex("(\\d)\\s*واحد").find(eng)?.groupValues?.get(1)?.toIntOrNull()
            val cellCredits = cells.firstNotNullOfOrNull { c ->
                val v = DigitFormatter.normalizeToEnglishDigits(c.trim()).toIntOrNull()
                if (v != null && v in 1..6) v else null
            }
            val credits = (explicitUnit ?: cellCredits ?: 3).coerceIn(1, 6)

            // Try extracting course name from longest cell without timestamps/dates or strip known tokens
            val bestNameCell = cells
                .map { cleanTextForCourseName(it, code) }
                .filter { cand ->
                    cand.length >= 2 &&
                        !ExcelImportParser.isForbiddenCourseName(cand) &&
                        PersianTextNormalizer.hasPersianOrArabicLetters(cand)
                }
                .maxByOrNull { it.length }
                ?: cleanTextForCourseName(joined, code)

            if (bestNameCell.length < 2 || ExcelImportParser.isForbiddenCourseName(bestNameCell)) {
                skipped++
                return@forEachIndexed
            }

            val instructorMatch = Regex("(?:استاد|دکتر|مهندس)\\s+([\\u0600-\\u06FF\\s]{3,28})").find(joined)
            val instructor = instructorMatch?.value?.trim().orEmpty()

            val locMatch = Regex("(?:کلاس|سایت|سالن|آزمایشگاه)\\s*[\\u0600-\\u06FF0-9\\-]{1,18}").find(joined)
            val location = locMatch?.value?.trim().orEmpty()

            val warnings = buildRowWarnings(
                dayIdx = dayIdx,
                timeRange = timeRange,
                rawTimeInput = "",
                examDate = examDate,
                examTime = examTime,
                rawExamInput = "",
                creditsMissing = (explicitUnit == null && cellCredits == null)
            )

            out += ParsedSmartOfferingRow(
                rowIndex = idx + 1,
                courseCode = code,
                courseName = bestNameCell,
                credits = credits,
                dayOfWeek = dayIdx,
                startMinutes = timeRange?.first,
                endMinutes = timeRange?.second,
                weekParity = parity,
                instructor = instructor,
                classLocation = location,
                jalaliYear = examDate?.first,
                jalaliMonth = examDate?.second,
                jalaliDay = examDate?.third,
                examTimeMinutes = examTime,
                examLocation = "",
                seatNumber = "",
                prerequisites = "",
                warningMessage = warnings
            )
        }

        if (out.isEmpty()) {
            return SmartOfferingParseResult.Failure(
                "ردیف دروس از ${sourceType.titleFa} قابل استخراج نبود. مطمئن شوید تصویر واضح باشد و نام درس و بازه زمانی مشخص باشند."
            )
        }

        return SmartOfferingParseResult.Success(
            rows = out,
            skippedCount = skipped,
            summary = "${sourceType.badgeFa} • استخراج نیمه‌ساختاریافته (${out.size} درس)"
        )
    }

    private fun buildRowWarnings(
        dayIdx: Int?,
        timeRange: Pair<Int, Int>?,
        rawTimeInput: String,
        examDate: Triple<Int, Int, Int>?,
        examTime: Int?,
        rawExamInput: String,
        creditsMissing: Boolean
    ): String? {
        val parts = mutableListOf<String>()
        if (dayIdx == null || timeRange == null) {
            parts += if (rawTimeInput.isNotBlank()) "ساعت/روز کلاس ناقص است — بررسی کنید" else "روز یا ساعت کلاس مشخص نیست"
        }
        if (examDate == null) {
            if (rawExamInput.isNotBlank()) parts += "تاریخ امتحان نامعتبر یا ناقص است"
        } else if (examTime == null) {
            parts += "تاریخ امتحان ثبت شد اما ساعت امتحان نامشخص است"
        }
        if (creditsMissing) parts += "تعداد واحد پیش‌فرض ۳ لحاظ شد"
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" • ")
    }

    fun parseDayOfWeek(raw: String): Int? {
        if (raw.isBlank()) return null
        val norm = ExcelImportParser.normalizeText(raw)
        return when {
            norm.contains("یکشنبه") || norm.contains("یک شنبه") -> 1
            norm.contains("دوشنبه") || norm.contains("دو شنبه") -> 2
            norm.contains("سه شنبه") -> 3
            norm.contains("چهارشنبه") || norm.contains("چهار شنبه") -> 4
            norm.contains("پنجشنبه") || norm.contains("پنج شنبه") -> 5
            norm.contains("جمعه") -> 6
            norm.contains("شنبه") -> 0
            norm.contains("sat") -> 0
            norm.contains("sun") -> 1
            norm.contains("mon") -> 2
            norm.contains("tue") -> 3
            norm.contains("wed") -> 4
            norm.contains("thu") -> 5
            norm.contains("fri") -> 6
            else -> null
        }
    }

    fun parseWeekParity(raw: String): WeekParity {
        val norm = ExcelImportParser.normalizeText(raw)
        return when {
            norm.contains("زوج") || norm == "even" -> WeekParity.EVEN
            norm.contains("فرد") || norm == "odd" -> WeekParity.ODD
            else -> WeekParity.ALL
        }
    }

    fun parseTimeRange(raw: String): Pair<Int, Int>? {
        if (raw.isBlank()) return null
        val eng = DigitFormatter.normalizeToEnglishDigits(raw)
            .replace('٫', ':')
            .replace("تا", "-")
            .replace("الی", "-")
            .replace("to", "-", ignoreCase = true)

        val match = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*[-–—]\\s*(\\d{1,2})(?::(\\d{2}))?").find(eng)
            ?: return null
        val sh = match.groupValues[1].toIntOrNull() ?: return null
        val sm = match.groupValues[2].toIntOrNull() ?: 0
        val eh = match.groupValues[3].toIntOrNull() ?: return null
        val em = match.groupValues[4].toIntOrNull() ?: 0
        if (sh !in 0..23 || eh !in 0..23 || sm !in 0..59 || em !in 0..59) return null
        val start = sh * 60 + sm
        val end = eh * 60 + em
        return if (end > start) start to end else null
    }

    fun parseSingleTimeMinutes(raw: String): Int? {
        if (raw.isBlank()) return null
        val eng = DigitFormatter.normalizeToEnglishDigits(raw).trim()
        val match = Regex("\\b([01]?\\d|2[0-3]):([0-5]\\d)\\b").find(eng)
        if (match != null) {
            return match.groupValues[1].toInt() * 60 + match.groupValues[2].toInt()
        }
        val hourOnly = Regex("\\b([6-9]|1\\d|2[0-2])\\b").find(eng)?.groupValues?.get(1)?.toIntOrNull()
        return hourOnly?.times(60)
    }

    private fun extractTimeAfterDate(raw: String): String {
        val eng = DigitFormatter.normalizeToEnglishDigits(raw)
        val dateMatch = Regex("(13\\d{2}|14\\d{2})[/\\-]\\d{1,2}[/\\-]\\d{1,2}").find(eng) ?: return ""
        return eng.substring(dateMatch.range.last + 1).trim()
    }

    fun parseJalaliDate(raw: String): Triple<Int, Int, Int>? {
        if (raw.isBlank()) return null
        val eng = DigitFormatter.normalizeToEnglishDigits(raw)
        val match = Regex("(13\\d{2}|14\\d{2})[/\\-.](\\d{1,2})[/\\-.](\\d{1,2})").find(eng)
            ?: return null
        val y = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        val d = match.groupValues[3].toIntOrNull() ?: return null
        if (m !in 1..12) return null
        val maxD = JalaliCalendar.daysInJalaliMonth(y, m)
        if (d !in 1..maxD) return null
        return Triple(y, m, d)
    }

    private fun cleanTextForCourseName(raw: String, code: String): String {
        var s = DigitFormatter.normalizeToEnglishDigits(PersianTextNormalizer.normalizeLogicalPersian(raw))
        if (code.isNotEmpty()) s = s.replace(code, " ")
        s = s.replace(Regex("(13\\d{2}|14\\d{2})[/\\-.]\\d{1,2}[/\\-.]\\d{1,2}"), " ")
        s = s.replace(Regex("\\d{1,2}:\\d{2}\\s*(?:-|تا|الی)?\\s*(?:\\d{1,2}:\\d{2})?"), " ")
        for (kw in listOf("شنبه", "یکشنبه", "یک شنبه", "دوشنبه", "دو شنبه", "سه شنبه", "سه‌شنبه", "چهارشنبه", "چهار شنبه", "پنجشنبه", "پنج شنبه", "پنج‌شنبه", "جمعه", "زوج", "فرد", "واحد", "ساعت", "تاریخ", "امتحان")) {
            s = s.replace(kw, " ")
        }
        s = s.replace(Regex("\\b\\d+\\b"), " ")
        s = s.replace(Regex("[|•—\\-_:/\\\\()]+"), " ")
        return s.replace(Regex("\\s+"), " ").trim()
    }
}
