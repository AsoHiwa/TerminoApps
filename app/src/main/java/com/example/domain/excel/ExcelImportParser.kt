package com.example.domain.excel

import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calendar.DigitFormatter
import com.example.domain.model.Course
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType

data class ParsedExcelCourseRow(
    val rowIndex: Int,
    val courseCode: String,
    val name: String,
    val type: CourseType,
    val credits: Int,
    val termNumber: Int,
    val status: CourseStatus,
    val grade: Double?,
    val professor: String,
    val notes: String,
    val isDuplicateInChart: Boolean = false,
    val isDuplicateInFile: Boolean = false,
    val warningMessage: String? = null,
    val isSelected: Boolean = true
) {
    val isValidForImport: Boolean
        get() = name.isNotBlank() &&
            !ExcelImportParser.isForbiddenCourseName(name) &&
            credits in 1..6 &&
            AcademicCalculator.isValidGrade(grade)
}

sealed interface ExcelParseResult {
    data class Success(
        val rows: List<ParsedExcelCourseRow>,
        val skippedHeaderOrEmptyCount: Int,
        val rejectedInvalidCount: Int,
        val detectedColumnsSummary: String
    ) : ExcelParseResult

    data class Failure(val errorMessage: String) : ExcelParseResult
}

object ExcelImportParser {

    private enum class ColField {
        CODE, NAME, TYPE, CREDITS, RECOMMENDED_TERM, ACTUAL_TERM, STATUS, GRADE, PROFESSOR, NOTES
    }

    private val typeKeywords = setOf(
        "عمومی", "پایه", "تخصصی", "اختیاری", "اصلی",
        "تخصصی اختیاری", "تخصصی اجباری", "عمومی اختیاری", "عمومی اجباری",
        "جبرانی", "پیش نیاز", "پیشنیاز", "کارگاهی", "آزمایشگاهی",
        "general", "basic", "specialized", "elective", "core"
    )

    private val statusKeywords = setOf(
        "گذرانده", "پاس", "قبول", "مشروط", "مردود", "افتاده", "رد",
        "اخذنشده", "اخذ نشده", "انتخابی", "در حال اخذ", "جاری", "حذف",
        "passed", "failed", "in_progress", "not_taken"
    )

    private val summaryKeywords = listOf(
        "جمع", "مجموع", "جمع کل", "معدل", "تعداد کل", "کل واحد", "توضیحات", "ردیف", "total", "sum", "average", "gpa"
    )

    fun normalizeText(raw: String): String {
        return DigitFormatter.normalizeToEnglishDigits(raw)
            .replace('\u200C', ' ') // ZWNJ to space for robust matching
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace('ة', 'ه')
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('ؤ', 'و')
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase()
    }

    fun isForbiddenCourseName(rawName: String): Boolean {
        val norm = normalizeText(rawName)
        if (norm.isEmpty()) return true
        if (norm in typeKeywords || norm in statusKeywords) return true
        if (norm.all { it.isDigit() || it == '.' || it == '-' || it == '/' }) return true
        if (summaryKeywords.any { norm == it || norm.startsWith("$it ") || norm.startsWith("$it:") }) return true
        if (norm in setOf("نام درس", "عنوان درس", "درس", "course", "course name", "title", "subject")) return true
        return false
    }

    private fun matchHeaderColumn(headerCell: String): ColField? {
        val norm = normalizeText(headerCell)
        if (norm.isEmpty()) return null

        return when {
            norm in setOf("نام درس", "عنوان درس", "درس", "نام واحد درسی", "course name", "course title", "subject", "title") ||
                (norm.contains("نام") && norm.contains("درس")) ||
                (norm.contains("عنوان") && norm.contains("درس")) -> ColField.NAME

            norm in setOf("کد درس", "کد", "شماره درس", "شناسه درس", "course code", "code", "course id") ||
                (norm.contains("کد") && !norm.contains("ملی")) -> ColField.CODE

            norm in setOf("نوع درس", "نوع", "ماهیت", "ماهیت درس", "گروه درس", "گروه درسی", "course type", "type", "category") -> ColField.TYPE

            norm in setOf("واحد", "تعداد واحد", "واحد درسی", "واحد کل", "تعداد واحدها", "credits", "credit", "units", "unit") ||
                norm.contains("واحد") -> ColField.CREDITS

            norm in setOf("ترم پیشنهادی", "نیمسال پیشنهادی", "recommended term") -> ColField.RECOMMENDED_TERM

            norm in setOf("ترم", "ترم اخذ", "نیمسال", "نیمسال اخذ", "شماره ترم", "term", "semester") ||
                norm.contains("ترم") || norm.contains("نیمسال") -> ColField.ACTUAL_TERM

            norm in setOf("وضعیت", "وضعیت درس", "نتیجه", "status", "state") ||
                norm.contains("وضعیت") -> ColField.STATUS

            norm in setOf("نمره", "نمره نهایی", "نمره درس", "امتیاز", "grade", "score", "mark") ||
                norm.contains("نمره") -> ColField.GRADE

            norm in setOf("استاد", "نام استاد", "مدرس", "نام مدرس", "professor", "instructor", "teacher") -> ColField.PROFESSOR

            norm in setOf("یادداشت", "توضیحات", "ملاحظات", "notes", "note", "remark", "comment") -> ColField.NOTES

            else -> null
        }
    }

    fun parseRows(
        sheetRows: List<List<String>>,
        existingCourses: List<Course>
    ): ExcelParseResult {
        if (sheetRows.isEmpty()) {
            return ExcelParseResult.Failure("فایل اکسل خالی است و هیچ سطری ندارد.")
        }

        // 1. Find the header row among first 20 non-empty rows
        var headerRowIndex = -1
        var colMap: Map<ColField, Int> = emptyMap()
        var bestScore = 0

        val scanLimit = sheetRows.size.coerceAtMost(20)
        for (i in 0 until scanLimit) {
            val row = sheetRows[i]
            val mapping = mutableMapOf<ColField, Int>()
            row.forEachIndexed { colIdx, cell ->
                val field = matchHeaderColumn(cell)
                if (field != null && field !in mapping) {
                    mapping[field] = colIdx
                }
            }
            val score = mapping.size + if (ColField.NAME in mapping) 2 else 0
            if (ColField.NAME in mapping && mapping.size >= 2 && score > bestScore) {
                bestScore = score
                headerRowIndex = i
                colMap = mapping
            }
        }

        if (headerRowIndex == -1 || ColField.NAME !in colMap) {
            return ExcelParseResult.Failure(
                "ساختار ستون‌های فایل اکسل شناسایی نشد. فایل باید حداقل دارای ستون «نام درس» و یکی از ستون‌های «واحد»، «نوع درس» یا «کد درس» باشد."
            )
        }

        val nameCol = colMap[ColField.NAME]!!
        val codeCol = colMap[ColField.CODE]
        val typeCol = colMap[ColField.TYPE]
        val creditsCol = colMap[ColField.CREDITS]
        val recTermCol = colMap[ColField.RECOMMENDED_TERM]
        val actTermCol = colMap[ColField.ACTUAL_TERM]
        val statusCol = colMap[ColField.STATUS]
        val gradeCol = colMap[ColField.GRADE]
        val profCol = colMap[ColField.PROFESSOR]
        val notesCol = colMap[ColField.NOTES]

        val existingByCode = existingCourses
            .filter { it.courseCode.isNotBlank() }
            .associateBy { normalizeText(it.courseCode) }
        val existingByName = existingCourses.associateBy { normalizeText(it.name) }

        val seenInFile = mutableSetOf<String>()
        val parsed = mutableListOf<ParsedExcelCourseRow>()
        var skippedCount = headerRowIndex + 1
        var rejectedCount = 0

        for (rIdx in (headerRowIndex + 1) until sheetRows.size) {
            val row = sheetRows[rIdx]
            if (row.all { it.isBlank() }) {
                skippedCount++
                continue
            }

            val rawName = row.getOrNull(nameCol)?.trim().orEmpty()
            val normName = normalizeText(rawName)

            // Skip repeated header rows or summary/blank rows
            if (normName.isEmpty() || summaryKeywords.any { normName == it || normName.startsWith("$it ") || normName.startsWith("$it:") }) {
                skippedCount++
                continue
            }

            // Never accept a course type keyword or status keyword or pure number as course name
            if (isForbiddenCourseName(rawName)) {
                rejectedCount++
                continue
            }

            val rawCode = codeCol?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val normCode = normalizeText(rawCode)

            // Check credits strictly (never blindly guess if ambiguous non-numeric text)
            val rawCredits = creditsCol?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val parsedCredits = DigitFormatter.normalizeToEnglishDigits(rawCredits).toIntOrNull()
            var warning: String? = null
            val creditsValue: Int
            if (creditsCol != null) {
                if (parsedCredits == null || parsedCredits !in 1..6) {
                    creditsValue = parsedCredits?.coerceIn(1, 6) ?: 2
                    warning = "تعداد واحد نامشخص یا خارج از بازه ۱ تا ۶ است"
                } else {
                    creditsValue = parsedCredits
                }
            } else {
                creditsValue = 2
                warning = "ستون واحد در فایل نبود (مقدار پیش‌فرض ۲)"
            }

            // Parse type strictly
            val rawType = typeCol?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val parsedType = parseCourseType(rawType)
            if (typeCol != null && rawType.isNotEmpty() && parsedType == null) {
                warning = listOfNotNull(warning, "نوع درس «$rawType» ناشناخته بود").joinToString(" • ")
            }
            val finalType = parsedType ?: CourseType.SPECIALIZED

            // Parse term strictly
            val rawTerm = actTermCol?.let { row.getOrNull(it)?.trim() }
                ?: recTermCol?.let { row.getOrNull(it)?.trim() }
                ?: ""
            val parsedTerm = parseTermNumber(rawTerm)
            val finalTerm = parsedTerm ?: 1
            if ((actTermCol != null || recTermCol != null) && rawTerm.isNotEmpty() && parsedTerm == null) {
                warning = listOfNotNull(warning, "شماره ترم «$rawTerm» نامعتبر بود").joinToString(" • ")
            }

            // Parse grade strictly
            val rawGrade = gradeCol?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val normGradeStr = DigitFormatter.normalizeToEnglishDigits(rawGrade)
            val parsedGrade: Double? = if (normGradeStr.isEmpty() || normGradeStr == "-" || normGradeStr == "—") {
                null
            } else {
                val g = normGradeStr.toDoubleOrNull()
                if (g == null || !AcademicCalculator.isValidGrade(g)) {
                    warning = listOfNotNull(warning, "نمره «$rawGrade» نامعتبر است").joinToString(" • ")
                    null
                } else {
                    g
                }
            }

            // Parse status
            val rawStatus = statusCol?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val parsedStatus = parseCourseStatus(rawStatus)
            val finalStatus = if (parsedGrade != null) {
                AcademicCalculator.deriveStatusFromGrade(parsedGrade, parsedStatus ?: CourseStatus.IN_PROGRESS)
            } else {
                parsedStatus ?: CourseStatus.NOT_TAKEN
            }

            val professor = profCol?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val notes = notesCol?.let { row.getOrNull(it)?.trim() }.orEmpty()

            val fileKey = if (normCode.isNotEmpty()) "code:$normCode" else "name:$normName|term:$finalTerm"
            val isDuplicateInFile = !seenInFile.add(fileKey)
            val isDuplicateInChart = (normCode.isNotEmpty() && normCode in existingByCode) || (normName in existingByName)

            val shouldSelectByDefault = warning == null && !isDuplicateInFile && !isDuplicateInChart

            parsed += ParsedExcelCourseRow(
                rowIndex = rIdx + 1,
                courseCode = rawCode,
                name = rawName,
                type = finalType,
                credits = creditsValue,
                termNumber = finalTerm,
                status = finalStatus,
                grade = parsedGrade,
                professor = professor,
                notes = notes,
                isDuplicateInChart = isDuplicateInChart,
                isDuplicateInFile = isDuplicateInFile,
                warningMessage = when {
                    isDuplicateInFile -> "ردیف تکراری داخل فایل اکسل"
                    else -> warning
                },
                isSelected = shouldSelectByDefault
            )
        }

        if (parsed.isEmpty()) {
            return ExcelParseResult.Failure(
                "هیچ درس معتبری در فایل اکسل یافت نشد. بررسی کنید ستون «نام درس» حاوی عنوان‌های دروس باشد و نه مقادیر نوع درس یا سطرهای جمع‌بندی."
            )
        }

        val colLabels = colMap.keys.joinToString("، ") { fieldLabelFa(it) }
        return ExcelParseResult.Success(
            rows = parsed,
            skippedHeaderOrEmptyCount = skippedCount,
            rejectedInvalidCount = rejectedCount,
            detectedColumnsSummary = colLabels
        )
    }

    private fun parseCourseType(raw: String): CourseType? {
        val norm = normalizeText(raw)
        if (norm.isEmpty()) return null
        return when {
            norm.contains("اختیاری") || norm == "elective" -> CourseType.ELECTIVE
            norm.contains("عمومی") || norm == "general" -> CourseType.GENERAL
            norm.contains("پایه") || norm == "basic" -> CourseType.BASIC
            norm.contains("تخصصی") || norm.contains("اصلی") || norm == "specialized" || norm == "core" -> CourseType.SPECIALIZED
            else -> null
        }
    }

    private fun parseCourseStatus(raw: String): CourseStatus? {
        val norm = normalizeText(raw)
        if (norm.isEmpty()) return null
        return when {
            norm.contains("گذرانده") || norm == "passed" || norm == "پاس" || norm == "قبول" -> CourseStatus.PASSED
            norm.contains("مشروط") || norm == "failed" || norm == "مردود" || norm == "افتاده" -> CourseStatus.FAILED
            norm.contains("انتخابی") || norm.contains("در حال") || norm == "in_progress" || norm == "جاری" -> CourseStatus.IN_PROGRESS
            norm.contains("اخذنشده") || norm.contains("اخذ نشده") || norm == "not_taken" -> CourseStatus.NOT_TAKEN
            else -> null
        }
    }

    private fun parseTermNumber(raw: String): Int? {
        val norm = normalizeText(raw)
        if (norm.isEmpty()) return null
        val direct = norm.toIntOrNull()
        if (direct != null) {
            return when (direct) {
                in 1..8 -> direct
                51, 4051 -> 1
                52, 4052 -> 2
                61, 4061 -> 3
                62, 4062 -> 4
                71, 4071 -> 5
                72, 4072 -> 6
                53, 63, 73, 4053, 4063, 4073 -> 7
                else -> null
            }
        }
        return when {
            norm.contains("تابستان") -> 7
            norm.contains("اول") || norm.contains("1") || norm.contains("051") -> 1
            norm.contains("دوم") || norm.contains("2") || norm.contains("052") -> 2
            norm.contains("سوم") || norm.contains("3") || norm.contains("061") -> 3
            norm.contains("چهارم") || norm.contains("4") || norm.contains("062") -> 4
            norm.contains("پنجم") || norm.contains("5") || norm.contains("071") -> 5
            norm.contains("ششم") || norm.contains("6") || norm.contains("072") -> 6
            else -> null
        }
    }

    private fun fieldLabelFa(field: ColField): String = when (field) {
        ColField.CODE -> "کد درس"
        ColField.NAME -> "نام درس"
        ColField.TYPE -> "نوع درس"
        ColField.CREDITS -> "واحد"
        ColField.RECOMMENDED_TERM -> "ترم پیشنهادی"
        ColField.ACTUAL_TERM -> "ترم"
        ColField.STATUS -> "وضعیت"
        ColField.GRADE -> "نمره"
        ColField.PROFESSOR -> "استاد"
        ColField.NOTES -> "یادداشت"
    }
}
