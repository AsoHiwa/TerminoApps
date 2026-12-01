package com.example.domain.excel

import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calendar.DigitFormatter
import com.example.domain.model.Course
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.text.PersianTextNormalizer
import kotlin.math.abs

enum class ImportSourceType(val titleFa: String, val badgeFa: String) {
    EXCEL("فایل اکسل (XLSX)", "اکسل"),
    PDF("فایل PDF (متن و جدول)", "PDF"),
    IMAGE("تصویر / عکس (OCR و تشخیص جدول)", "تصویر OCR")
}

data class OcrWordBox(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val confidence: Float = 1.0f
) {
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    val height: Float get() = (bottom - top).coerceAtLeast(1f)
    val width: Float get() = (right - left).coerceAtLeast(1f)
}

/**
 * Pure Kotlin parser that reconstructs tabular structure from positioned PDF/OCR word boxes
 * and extracts chart courses either via headered tables (ExcelImportParser) or
 * semi-structured row heuristics when headers are absent or partially recognized.
 */
object DocumentChartParser {

    fun buildTableRowsFromWordBoxes(wordBoxes: List<OcrWordBox>): List<List<String>> {
        val cleaned = wordBoxes
            .mapNotNull { box ->
                val txt = PersianTextNormalizer.normalizeLogicalPersian(box.text)
                if (txt.isBlank()) null else box.copy(text = txt)
            }
        if (cleaned.isEmpty()) return emptyList()

        // Median word height drives adaptive row clustering tolerance
        val heights = cleaned.map { it.height }.sorted()
        val medianH = heights[heights.size / 2].coerceAtLeast(8f)
        val rowTolerance = medianH * 0.65f

        val sortedByY = cleaned.sortedBy { it.centerY }
        val rowGroups = mutableListOf<MutableList<OcrWordBox>>()
        for (word in sortedByY) {
            val target = rowGroups.lastOrNull()
            if (target == null) {
                rowGroups += mutableListOf(word)
            } else {
                val avgY = target.map { it.centerY }.average().toFloat()
                if (abs(word.centerY - avgY) <= rowTolerance) {
                    target += word
                } else {
                    rowGroups += mutableListOf(word)
                }
            }
        }

        // Split each row into visual cells wherever horizontal gap exceeds columnThreshold
        val colGapThreshold = (medianH * 1.45f).coerceAtLeast(14f)
        val rawCellRows = rowGroups.map { rowWords ->
            val orderedLtr = rowWords.sortedBy { it.left }
            val cellClusters = mutableListOf<MutableList<OcrWordBox>>()
            for (w in orderedLtr) {
                val lastCluster = cellClusters.lastOrNull()
                if (lastCluster == null) {
                    cellClusters += mutableListOf(w)
                } else {
                    val prevRight = lastCluster.maxOf { it.right }
                    val gap = w.left - prevRight
                    if (gap > colGapThreshold) {
                        cellClusters += mutableListOf(w)
                    } else {
                        lastCluster += w
                    }
                }
            }
            // Join tokens inside each cell using logical order (RTL for Persian, LTR for ASCII)
            cellClusters.map { cluster ->
                val joined = joinCellTokens(cluster)
                joined to cluster.map { it.centerX }.average().toFloat()
            }
        }

        // Align cells into unified column centers across rows if multi-column structure exists
        val allCenters = rawCellRows.flatten().map { it.second }.sorted()
        val columnBins = mutableListOf<MutableList<Float>>()
        val colAlignTolerance = (medianH * 2.2f).coerceAtLeast(24f)
        for (cx in allCenters) {
            val bin = columnBins.lastOrNull { abs(it.average().toFloat() - cx) <= colAlignTolerance }
            if (bin != null) {
                bin += cx
            } else {
                columnBins += mutableListOf(cx)
            }
        }
        val binCenters = columnBins.map { it.average().toFloat() }
        if (binCenters.size <= 1) {
            return rawCellRows.map { row -> row.map { it.first } }
        }

        return rawCellRows.map { rowCells ->
            val arr = MutableList(binCenters.size) { "" }
            for ((cellText, cx) in rowCells) {
                val nearestIdx = binCenters.indices.minByOrNull { abs(binCenters[it] - cx) } ?: 0
                arr[nearestIdx] = if (arr[nearestIdx].isBlank()) {
                    cellText
                } else {
                    "${arr[nearestIdx]} $cellText".trim()
                }
            }
            arr
        }
    }

    private fun joinCellTokens(tokens: List<OcrWordBox>): String {
        if (tokens.size == 1) return tokens.first().text
        val hasPersian = tokens.any { PersianTextNormalizer.hasPersianOrArabicLetters(it.text) }
        val ordered = if (hasPersian) {
            // In visual RTL table cells, higher X comes first in reading order
            tokens.sortedByDescending { it.centerX }
        } else {
            tokens.sortedBy { it.left }
        }
        return ordered.joinToString(" ") { it.text }.trim()
    }

    fun parseExtractedDocument(
        pagesWordBoxes: List<List<OcrWordBox>>,
        fallbackLines: List<String>,
        existingCourses: List<Course>,
        sourceType: ImportSourceType
    ): ExcelParseResult {
        val pageGrids = pagesWordBoxes
            .map { buildTableRowsFromWordBoxes(it) }
            .filter { it.isNotEmpty() }

        // 1. Try strict header-aligned ExcelImportParser across merged grids
        val mergedGrid = normalizeGridWidths(pageGrids.flatten())
        if (mergedGrid.isNotEmpty()) {
            val strictResult = ExcelImportParser.parseRows(mergedGrid, existingCourses)
            if (strictResult is ExcelParseResult.Success && strictResult.rows.isNotEmpty()) {
                val annotatedRows = strictResult.rows.map { row ->
                    if (sourceType == ImportSourceType.IMAGE && row.warningMessage == null) {
                        row.copy(warningMessage = "استخراج‌شده از جدول تصویر — لطفاً بررسی کنید")
                    } else {
                        row
                    }
                }
                return strictResult.copy(
                    rows = annotatedRows,
                    detectedColumnsSummary = "${sourceType.badgeFa} • ${strictResult.detectedColumnsSummary}"
                )
            }
        }

        // 2. Fallback: semi-structured row / line extraction (e.g. cropped tables without header row or OCR text lines)
        val candidateLines: List<List<String>> = if (mergedGrid.isNotEmpty()) {
            mergedGrid
        } else {
            fallbackLines
                .map { PersianTextNormalizer.normalizeLogicalPersian(it) }
                .filter { it.isNotBlank() }
                .map { splitLineIntoTokensOrCells(it) }
        }

        return parseSemiStructuredRows(candidateLines, existingCourses, sourceType)
    }

    private fun normalizeGridWidths(rows: List<List<String>>): List<List<String>> {
        val maxCols = rows.maxOfOrNull { it.size } ?: return emptyList()
        if (maxCols == 0) return emptyList()
        return rows.map { row ->
            if (row.size == maxCols) row else row + List(maxCols - row.size) { "" }
        }
    }

    private fun splitLineIntoTokensOrCells(line: String): List<String> {
        val tabOrPipe = line.split(Regex("[|\\t]+| {3,}")).map { it.trim() }.filter { it.isNotEmpty() }
        return if (tabOrPipe.size >= 2) tabOrPipe else listOf(line)
    }

    fun parseSemiStructuredRows(
        rows: List<List<String>>,
        existingCourses: List<Course>,
        sourceType: ImportSourceType
    ): ExcelParseResult {
        if (rows.isEmpty()) {
            return ExcelParseResult.Failure(
                "متن یا جدول قابل خواندنی از ${sourceType.titleFa} استخراج نشد. مطمئن شوید تصویر واضح و دارای نور مناسب است."
            )
        }

        val existingByCode = existingCourses
            .filter { it.courseCode.isNotBlank() }
            .associateBy { ExcelImportParser.normalizeText(it.courseCode) }
        val existingByName = existingCourses.associateBy { ExcelImportParser.normalizeText(it.name) }

        val seenInDoc = mutableSetOf<String>()
        val extracted = mutableListOf<ParsedExcelCourseRow>()
        var skippedCount = 0

        rows.forEachIndexed { idx, cells ->
            val rowText = cells.filter { it.isNotBlank() }.joinToString(" | ").trim()
            if (rowText.length < 3 || isHeaderOrFooterLine(rowText)) {
                skippedCount++
                return@forEachIndexed
            }

            val parsedRow = extractCourseFromRow(
                rowIndex = idx + 1,
                cells = cells,
                existingByCode = existingByCode,
                existingByName = existingByName,
                seenInDoc = seenInDoc,
                sourceType = sourceType
            )
            if (parsedRow != null) {
                extracted += parsedRow
            } else {
                skippedCount++
            }
        }

        if (extracted.isEmpty()) {
            return ExcelParseResult.Failure(
                "ساختار دروس دانشگاهی در ${sourceType.titleFa} تشخیص داده نشد. مطمئن شوید ستون نام درس و واحد در تصویر یا PDF مشخص و خوانا باشند."
            )
        }

        return ExcelParseResult.Success(
            rows = extracted,
            skippedHeaderOrEmptyCount = skippedCount,
            rejectedInvalidCount = 0,
            detectedColumnsSummary = "${sourceType.badgeFa} • تشخیص هوشمند ردیف‌های چارت (${extracted.size} مورد)"
        )
    }

    private fun isHeaderOrFooterLine(line: String): Boolean {
        val norm = ExcelImportParser.normalizeText(line)
        if (norm.contains("نام درس") && (norm.contains("واحد") || norm.contains("نمره") || norm.contains("کد"))) {
            return true
        }
        if (norm.startsWith("جمع کل") || norm.startsWith("معدل کل") || norm.startsWith("صفحه ") || norm.startsWith("امضای ")) {
            return true
        }
        return false
    }

    private fun extractCourseFromRow(
        rowIndex: Int,
        cells: List<String>,
        existingByCode: Map<String, Course>,
        existingByName: Map<String, Course>,
        seenInDoc: MutableSet<String>,
        sourceType: ImportSourceType
    ): ParsedExcelCourseRow? {
        val nonEmptyCells = cells.map { PersianTextNormalizer.normalizeLogicalPersian(it) }.filter { it.isNotBlank() }
        if (nonEmptyCells.isEmpty()) return null

        val rawJoined = nonEmptyCells.joinToString(" ")
        val engJoined = DigitFormatter.normalizeToEnglishDigits(rawJoined)

        // 1. Detect course code (4..9 digit token like 773010 or 11023)
        val codeRegex = Regex("\\b\\d{4,9}\\b")
        val courseCode = codeRegex.find(engJoined)?.value.orEmpty()

        // 2. Detect CourseType
        val detectedType = when {
            rawJoined.contains("اختیاری") -> CourseType.ELECTIVE
            rawJoined.contains("عمومی") -> CourseType.GENERAL
            rawJoined.contains("پایه") -> CourseType.BASIC
            rawJoined.contains("تخصصی") || rawJoined.contains("اصلی") -> CourseType.SPECIALIZED
            else -> CourseType.SPECIALIZED
        }

        // 3. Detect Grade (decimal like 17.5 or number tagged with نمره / between 0..20 with decimals or in grade position)
        val tokens = engJoined
            .replace("|", " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        var credits: Int? = null
        var grade: Double? = null
        var termNum: Int? = null

        // Check individual cells first for cleaner numeric disambiguation
        val numericCandidates = mutableListOf<Double>()
        for (cell in nonEmptyCells) {
            val cellNorm = PersianTextNormalizer.normalizeDecimalAndDigits(cell).trim()
            val asDouble = cellNorm.toDoubleOrNull()
            if (asDouble != null && cellNorm != courseCode) {
                numericCandidates += asDouble
            }
        }

        // Look for explicit decimal grade anywhere in row (e.g., 18.25, 16.5, 9.75)
        for (tok in tokens) {
            if (tok == courseCode) continue
            val normalizedTok = tok.replace('٫', '.').replace(',', '.')
            if (normalizedTok.contains('.')) {
                val d = normalizedTok.toDoubleOrNull()
                if (d != null && d in 0.0..20.0 && grade == null) {
                    grade = d
                    continue
                }
            }
        }

        // Infer integer credits (1..6), integer grade (0..20), and term (1..8 or 051/4051/071..)
        for (num in numericCandidates) {
            val intVal = num.toInt()
            val isWhole = abs(num - intVal) < 1e-6
            when {
                isWhole && intVal in listOf(51, 52, 53, 61, 62, 63, 71, 72, 4031, 4032, 4041, 4042, 4051, 4052, 4061, 4062, 4071, 4072) -> {
                    termNum = when (intVal % 100) {
                        51, 31, 41 -> 1
                        52, 32, 42 -> 2
                        61 -> 3
                        62 -> 4
                        71 -> 5
                        72 -> 6
                        53, 63 -> 7
                        else -> 1
                    }
                }
                isWhole && credits == null && intVal in 1..6 -> {
                    credits = intVal
                }
                grade == null && num in 0.0..20.0 -> {
                    grade = num
                }
                isWhole && termNum == null && intVal in 1..8 -> {
                    termNum = intVal
                }
            }
        }

        // Fallback scanning tokens if table cells were merged into single line
        if (credits == null) {
            val creditToken = tokens.firstOrNull { tok ->
                tok != courseCode && tok.toIntOrNull() in 1..6
            }
            credits = creditToken?.toIntOrNull()
        }
        if (grade == null) {
            val gradeToken = tokens.lastOrNull { tok ->
                tok != courseCode &&
                    tok.toIntOrNull() != credits &&
                    tok.replace('٫', '.').toDoubleOrNull()?.let { it in 7.0..20.0 || it == 0.0 } == true
            }
            grade = gradeToken?.replace('٫', '.')?.toDoubleOrNull()
        }

        val finalStatus = when {
            grade != null -> AcademicCalculator.deriveStatusFromGrade(grade, CourseStatus.IN_PROGRESS)
            rawJoined.contains("گذرانده") || rawJoined.contains("قبول") || rawJoined.contains("پاس") -> CourseStatus.PASSED
            rawJoined.contains("مشروط") || rawJoined.contains("مردود") || rawJoined.contains("رد") -> CourseStatus.FAILED
            rawJoined.contains("انتخابی") || rawJoined.contains("در حال") || rawJoined.contains("جاری") -> CourseStatus.IN_PROGRESS
            else -> CourseStatus.NOT_TAKEN
        }

        // 4. Determine best course name candidate: longest text cell that is NOT a forbidden keyword or pure number
        val nameCellCandidate = nonEmptyCells
            .map { cleanCandidateName(it, courseCode) }
            .filter { cand ->
                cand.length >= 2 &&
                    !ExcelImportParser.isForbiddenCourseName(cand) &&
                    PersianTextNormalizer.hasPersianOrArabicLetters(cand)
            }
            .maxByOrNull { it.length }
            ?: cleanCandidateName(rawJoined, courseCode)

        if (nameCellCandidate.length < 2 ||
            ExcelImportParser.isForbiddenCourseName(nameCellCandidate) ||
            !nameCellCandidate.any { it.isLetter() }
        ) {
            return null
        }

        val normCode = ExcelImportParser.normalizeText(courseCode)
        val normName = ExcelImportParser.normalizeText(nameCellCandidate)
        val docKey = if (normCode.isNotEmpty()) "code:$normCode" else "name:$normName|term:${termNum ?: 1}"
        val isDupInFile = !seenInDoc.add(docKey)
        val isDupInChart = (normCode.isNotEmpty() && normCode in existingByCode) || (normName in existingByName)

        val finalCredits = (credits ?: 2).coerceIn(1, 6)
        val finalTerm = (termNum ?: 1).coerceAtLeast(1)

        val notice = buildString {
            append("استخراج‌شده از ${sourceType.badgeFa}")
            if (credits == null) append(" • واحد پیش‌فرض ۲")
            append(" (لطفاً پیش از ثبت بررسی کنید)")
        }

        return ParsedExcelCourseRow(
            rowIndex = rowIndex,
            courseCode = courseCode,
            name = nameCellCandidate,
            type = detectedType,
            credits = finalCredits,
            termNumber = finalTerm,
            status = finalStatus,
            grade = grade,
            professor = "",
            notes = "",
            isDuplicateInChart = isDupInChart,
            isDuplicateInFile = isDupInFile,
            warningMessage = if (isDupInFile) "ردیف تکراری در سند" else notice,
            isSelected = !isDupInFile && !isDupInChart
        )
    }

    private fun cleanCandidateName(raw: String, courseCode: String): String {
        var cleaned = DigitFormatter.normalizeToEnglishDigits(PersianTextNormalizer.normalizeLogicalPersian(raw))
        if (courseCode.isNotEmpty()) {
            cleaned = cleaned.replace(courseCode, " ")
        }
        val stripKeywords = listOf(
            "تخصصی اجباری", "تخصصی اختیاری", "عمومی اجباری", "عمومی اختیاری",
            "عمومی", "پایه", "تخصصی", "اختیاری", "اصلی",
            "گذرانده", "مشروط", "مردود", "قبول", "انتخابی", "در حال اخذ", "اخذنشده", "اخذ نشده",
            "واحد", "نمره"
        )
        for (kw in stripKeywords) {
            cleaned = cleaned.replace(kw, " ")
        }
        cleaned = cleaned
            .replace(Regex("\\b\\d+([./٫,]\\d+)?\\b"), " ")
            .replace(Regex("[|•—\\-_]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned
    }
}
