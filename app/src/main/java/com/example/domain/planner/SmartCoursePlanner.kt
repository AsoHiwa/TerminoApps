package com.example.domain.planner

import com.example.data.local.seed.SeedData
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.calendar.JalaliDate
import com.example.domain.excel.ExcelImportParser
import com.example.domain.excel.ImportSourceType
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.ExamInfo
import com.example.domain.model.WeekParity

enum class ConflictCheckMode(val titleFa: String, val subtitleFa: String) {
    EXAM_ONLY("بدون تداخل امتحان", "فقط تداخل تاریخ و ساعت امتحانات بررسی می‌شود"),
    CLASS_ONLY("بدون تداخل کلاس", "فقط تداخل روز، ساعت و هفته زوج/فرد کلاس‌ها بررسی می‌شود"),
    CLASS_AND_EXAM("بدون تداخل کلاس و امتحان", "بررسی هم‌زمان تداخل برنامه کلاسی و امتحانات")
}

data class SmartSessionSpec(
    val dayOfWeek: Int, // 0 = شنبه .. 6 = جمعه
    val startMinutes: Int,
    val endMinutes: Int,
    val weekParity: WeekParity = WeekParity.ALL,
    val location: String = "",
    val instructor: String = ""
) {
    val isValid: Boolean
        get() = dayOfWeek in 0..6 && startMinutes in 0..(24 * 60) && endMinutes > startMinutes
}

data class SmartExamSpec(
    val jalaliYear: Int? = null,
    val jalaliMonth: Int? = null,
    val jalaliDay: Int? = null,
    val gregorianEpochDay: Long? = null,
    val timeMinutes: Int? = null,
    val durationMinutes: Int = 120,
    val location: String = "",
    val seatNumber: String = ""
) {
    val resolvedEpochDay: Long?
        get() {
            gregorianEpochDay?.let { return it }
            val jy = jalaliYear ?: return null
            val jm = jalaliMonth ?: return null
            val jd = jalaliDay ?: return null
            return runCatching { JalaliCalendar.toGregorian(jy, jm, jd).toEpochDay() }.getOrNull()
        }

    val hasDate: Boolean
        get() = resolvedEpochDay != null

    val hasDateAndTime: Boolean
        get() = resolvedEpochDay != null && timeMinutes != null
}

data class SmartCourseOffering(
    val id: String,
    val matchedCourseId: Long? = null,
    val courseCode: String = "",
    val courseName: String,
    val credits: Int,
    val type: CourseType = CourseType.SPECIALIZED,
    val recommendedTerm: Int = 1,
    val prerequisites: List<String> = emptyList(),
    val sessions: List<SmartSessionSpec> = emptyList(),
    val exam: SmartExamSpec? = null,
    val instructor: String = "",
    val sourceType: ImportSourceType? = null,
    val isRequiredInPlan: Boolean = false
) {
    val normalizedCourseKey: String
        get() = ExcelImportParser.normalizeText(courseName).ifBlank {
            ExcelImportParser.normalizeText(courseCode)
        }

    fun collectMissingDataWarnings(): List<String> {
        val warnings = mutableListOf<String>()
        if (sessions.isEmpty()) {
            warnings += "ساعت کلاس «$courseName» ثبت نشده است"
        } else if (sessions.any { !it.isValid }) {
            warnings += "بازه زمانی کلاس «$courseName» ناقص یا نامعتبر است"
        }
        if (exam != null) {
            if (!exam.hasDate) {
                warnings += "تاریخ امتحان «$courseName» ثبت نشده است"
            } else if (exam.timeMinutes == null) {
                warnings += "ساعت امتحان «$courseName» مشخص نشده است (بدون حدس زدن)"
            }
        } else {
            warnings += "اطلاعات امتحان «$courseName» ثبت نشده است"
        }
        return warnings
    }
}

data class PrerequisiteBlockInfo(
    val courseName: String,
    val missingPrerequisites: List<String>
)

data class SmartSchedulePlan(
    val rank: Int,
    val offerings: List<SmartCourseOffering>,
    val totalCredits: Int,
    val attendanceDays: Int,
    val activeDayIndices: List<Int>,
    val totalWeeklyMinutes: Int,
    val totalDailySpanMinutes: Int,
    val totalIdleGapMinutes: Int,
    val warnings: List<String>,
    val missingInfoCount: Int
)

data class SmartPlanRequest(
    val candidates: List<SmartCourseOffering>,
    val minCredits: Int = 12,
    val maxCredits: Int = 20,
    val mode: ConflictCheckMode = ConflictCheckMode.CLASS_AND_EXAM,
    val passedCourses: List<Course> = emptyList(),
    val enforcePrerequisites: Boolean = true,
    val maxResults: Int = 12
)

sealed interface SmartPlanResult {
    data class Success(
        val plans: List<SmartSchedulePlan>,
        val blockedByPrerequisites: List<PrerequisiteBlockInfo>,
        val warnings: List<String>
    ) : SmartPlanResult

    data class EmptyOrImpossible(
        val reasons: List<String>,
        val blockedByPrerequisites: List<PrerequisiteBlockInfo>,
        val conflictPairs: List<String>
    ) : SmartPlanResult
}

object SmartCoursePlanner {

    fun parsePrerequisiteTokens(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val norm = raw.trim()
        if (norm == "ندارد" || norm.equals("none", ignoreCase = true) || norm == "-" || norm == "—") {
            return emptyList()
        }
        return raw.split(',', '،', ';', '؛', '\n')
            .map { it.trim() }
            .filter { it.isNotBlank() && it != "ندارد" && it != "-" }
            .distinctBy { ExcelImportParser.normalizeText(it) }
    }

    fun effectivePrerequisites(course: Course): List<String> {
        val raw = course.prerequisites.trim()
        if (raw == "ندارد" || raw.equals("none", ignoreCase = true)) return emptyList()
        val explicit = parsePrerequisiteTokens(raw)
        if (explicit.isNotEmpty()) return explicit
        return parsePrerequisiteTokens(SeedData.defaultPrerequisitesForCourse(course.name))
    }

    fun findMissingPrerequisites(
        prerequisites: List<String>,
        passedCourses: List<Course>
    ): List<String> {
        if (prerequisites.isEmpty()) return emptyList()
        val passedNames = passedCourses
            .filter { it.status == CourseStatus.PASSED }
            .map { ExcelImportParser.normalizeText(it.name) }
            .toSet()
        val passedCodes = passedCourses
            .filter { it.status == CourseStatus.PASSED && it.courseCode.isNotBlank() }
            .map { ExcelImportParser.normalizeText(it.courseCode) }
            .toSet()

        return prerequisites.filter { prereq ->
            val norm = ExcelImportParser.normalizeText(prereq)
            norm.isNotBlank() && norm !in passedNames && norm !in passedCodes
        }
    }

    fun parityOverlaps(a: WeekParity, b: WeekParity): Boolean {
        return a == WeekParity.ALL || b == WeekParity.ALL || a == b
    }

    fun sessionsConflict(a: SmartSessionSpec, b: SmartSessionSpec): Boolean {
        if (!a.isValid || !b.isValid) return false
        if (a.dayOfWeek != b.dayOfWeek) return false
        if (!parityOverlaps(a.weekParity, b.weekParity)) return false
        return a.startMinutes < b.endMinutes && b.startMinutes < a.endMinutes
    }

    /**
     * Exact exam conflict detection without guessing missing exam times.
     * Returns Pair(isDefiniteConflict, uncertainSameDayWarning).
     */
    fun evaluateExamConflict(
        a: SmartExamSpec?,
        b: SmartExamSpec?,
        courseNameA: String,
        courseNameB: String,
        usePersianDigits: Boolean = true
    ): Pair<Boolean, String?> {
        if (a == null || b == null) return false to null
        val dayA = a.resolvedEpochDay ?: return false to null
        val dayB = b.resolvedEpochDay ?: return false to null
        if (dayA != dayB) return false to null

        val timeA = a.timeMinutes
        val timeB = b.timeMinutes
        if (timeA == null || timeB == null) {
            val j = JalaliCalendar.toJalali(java.time.LocalDate.ofEpochDay(dayA))
            val dateText = JalaliCalendar.formatJalali(j, usePersianDigits)
            return false to "امتحان «$courseNameA» و «$courseNameB» هر دو در تاریخ $dateText هستند، اما ساعت امتحان یکی نامشخص است (تداخل احتمالی)"
        }

        val endA = timeA + a.durationMinutes.coerceIn(30, 300)
        val endB = timeB + b.durationMinutes.coerceIn(30, 300)
        val overlaps = timeA < endB && timeB < endA
        return overlaps to null
    }

    fun offeringsConflict(
        a: SmartCourseOffering,
        b: SmartCourseOffering,
        mode: ConflictCheckMode
    ): String? {
        if (mode == ConflictCheckMode.CLASS_ONLY || mode == ConflictCheckMode.CLASS_AND_EXAM) {
            for (sa in a.sessions) {
                for (sb in b.sessions) {
                    if (sessionsConflict(sa, sb)) {
                        val day = JalaliCalendar.dayName(sa.dayOfWeek)
                        val tA = "${DigitFormatter.formatTime(sa.startMinutes, true)}-${DigitFormatter.formatTime(sa.endMinutes, true)}"
                        val tB = "${DigitFormatter.formatTime(sb.startMinutes, true)}-${DigitFormatter.formatTime(sb.endMinutes, true)}"
                        return "تداخل کلاس در روز $day ($tA با $tB)"
                    }
                }
            }
        }
        if (mode == ConflictCheckMode.EXAM_ONLY || mode == ConflictCheckMode.CLASS_AND_EXAM) {
            val (examClashes, _) = evaluateExamConflict(a.exam, b.exam, a.courseName, b.courseName)
            if (examClashes) {
                val epoch = a.exam?.resolvedEpochDay
                val dateTxt = epoch?.let {
                    JalaliCalendar.formatJalali(JalaliCalendar.toJalali(java.time.LocalDate.ofEpochDay(it)), true)
                } ?: ""
                val timeTxt = a.exam?.timeMinutes?.let { DigitFormatter.formatTime(it, true) } ?: ""
                return "تداخل امتحان در تاریخ $dateTxt ساعت $timeTxt".trim()
            }
        }
        return null
    }

    fun generatePlans(request: SmartPlanRequest): SmartPlanResult {
        if (request.candidates.isEmpty()) {
            return SmartPlanResult.EmptyOrImpossible(
                reasons = listOf("هیچ درسی برای برنامه‌ریزی انتخاب نشده است."),
                blockedByPrerequisites = emptyList(),
                conflictPairs = emptyList()
            )
        }

        val blockedList = mutableListOf<PrerequisiteBlockInfo>()
        val eligibleOfferings = mutableListOf<SmartCourseOffering>()

        // 1. Prerequisite filtering
        for (offer in request.candidates) {
            val missing = if (request.enforcePrerequisites) {
                findMissingPrerequisites(offer.prerequisites, request.passedCourses)
            } else emptyList()
            if (missing.isNotEmpty()) {
                if (blockedList.none { ExcelImportParser.normalizeText(it.courseName) == offer.normalizedCourseKey }) {
                    blockedList += PrerequisiteBlockInfo(offer.courseName, missing)
                }
            } else {
                eligibleOfferings += offer
            }
        }

        if (eligibleOfferings.isEmpty()) {
            val prereqMsg = if (blockedList.isNotEmpty()) {
                "همه دروس انتخابی دارای پیش‌نیاز گذرانده‌نشده هستند: " +
                    blockedList.joinToString("؛ ") { "${it.courseName} (نیازمند ${it.missingPrerequisites.joinToString("، ")})" }
            } else {
                "هیچ درس واجد شرایطی برای ترکیب یافت نشد."
            }
            return SmartPlanResult.EmptyOrImpossible(
                reasons = listOf(prereqMsg),
                blockedByPrerequisites = blockedList,
                conflictPairs = emptyList()
            )
        }

        // Check if any required course was blocked by prerequisites
        val requiredBlocked = request.candidates
            .filter { it.isRequiredInPlan }
            .mapNotNull { req ->
                blockedList.firstOrNull { ExcelImportParser.normalizeText(it.courseName) == req.normalizedCourseKey }
            }
            .distinctBy { ExcelImportParser.normalizeText(it.courseName) }
        if (requiredBlocked.isNotEmpty()) {
            return SmartPlanResult.EmptyOrImpossible(
                reasons = requiredBlocked.map {
                    "درس الزامی «${it.courseName}» به دلیل عدم گذراندن پیش‌نیاز (${it.missingPrerequisites.joinToString("، ")}) قابل اخذ نیست."
                },
                blockedByPrerequisites = blockedList,
                conflictPairs = emptyList()
            )
        }

        // 2. Group offerings by course (at most 1 section per course)
        data class CourseGroup(
            val key: String,
            val options: List<SmartCourseOffering>,
            val isRequired: Boolean,
            val maxCredits: Int
        )

        val groupsRaw = eligibleOfferings
            .groupBy { it.normalizedCourseKey }
            .map { (key, list) ->
                CourseGroup(
                    key = key,
                    options = list.sortedBy { it.collectMissingDataWarnings().size },
                    isRequired = list.any { it.isRequiredInPlan },
                    maxCredits = list.maxOf { it.credits }
                )
            }
            .sortedWith(
                compareByDescending<CourseGroup> { it.isRequired }
                    .thenBy { it.options.size }
                    .thenByDescending { it.maxCredits }
            )

        val minCredits = request.minCredits.coerceAtLeast(1)
        val maxCredits = request.maxCredits.coerceAtLeast(minCredits)

        val totalMaxPossible = groupsRaw.sumOf { it.maxCredits }
        if (totalMaxPossible < minCredits) {
            return SmartPlanResult.EmptyOrImpossible(
                reasons = listOf(
                    "مجموع واحد دروس مجاز (${DigitFormatter.formatNumber(totalMaxPossible, true)} واحد) کمتر از حداقل واحد درخواستی (${DigitFormatter.formatNumber(minCredits, true)} واحد) است."
                ),
                blockedByPrerequisites = blockedList,
                conflictPairs = emptyList()
            )
        }

        val requiredCreditsSum = groupsRaw.filter { it.isRequired }.sumOf { it.options.minOf { o -> o.credits } }
        if (requiredCreditsSum > maxCredits) {
            return SmartPlanResult.EmptyOrImpossible(
                reasons = listOf(
                    "مجموع واحد دروس اجباری (${DigitFormatter.formatNumber(requiredCreditsSum, true)} واحد) از سقف مجاز (${DigitFormatter.formatNumber(maxCredits, true)} واحد) بیشتر است."
                ),
                blockedByPrerequisites = blockedList,
                conflictPairs = emptyList()
            )
        }

        // Suffix upper-bound credits for pruning
        val suffixMaxCredits = IntArray(groupsRaw.size + 1)
        for (i in groupsRaw.lastIndex downTo 0) {
            suffixMaxCredits[i] = suffixMaxCredits[i + 1] + groupsRaw[i].maxCredits
        }

        val collectedSets = mutableListOf<List<SmartCourseOffering>>()
        val currentChosen = mutableListOf<SmartCourseOffering>()
        var searchSteps = 0
        val maxSearchSteps = 60_000
        val maxRawCandidates = 250

        fun backtrack(idx: Int, currentCredits: Int) {
            if (searchSteps >= maxSearchSteps || collectedSets.size >= maxRawCandidates) return
            searchSteps++

            if (currentCredits + suffixMaxCredits[idx] < minCredits) return

            if (idx == groupsRaw.size) {
                if (currentCredits in minCredits..maxCredits && currentChosen.isNotEmpty()) {
                    collectedSets += currentChosen.toList()
                }
                return
            }

            val group = groupsRaw[idx]
            // Branch 1: try each section of this course
            for (option in group.options) {
                if (currentCredits + option.credits > maxCredits) continue
                val hasConflict = currentChosen.any { existing ->
                    offeringsConflict(existing, option, request.mode) != null
                }
                if (!hasConflict) {
                    currentChosen.add(option)
                    backtrack(idx + 1, currentCredits + option.credits)
                    currentChosen.removeAt(currentChosen.lastIndex)
                }
            }

            // Branch 2: skip this course if not marked required and remaining groups can still satisfy minCredits
            if (!group.isRequired && currentCredits + suffixMaxCredits[idx + 1] >= minCredits) {
                backtrack(idx + 1, currentCredits)
            }
        }

        backtrack(0, 0)

        if (collectedSets.isEmpty()) {
            return buildFailureDiagnostic(
                eligibleOfferings = eligibleOfferings,
                blockedList = blockedList,
                mode = request.mode,
                minCredits = minCredits,
                maxCredits = maxCredits
            )
        }

        val scoredPlans = collectedSets
            .distinctBy { combo -> combo.map { it.id }.sorted().joinToString("|") }
            .map { combo -> scorePlan(combo, request.mode) }
            .sortedWith(
                compareBy<SmartSchedulePlan> { it.attendanceDays }
                    .thenBy { it.totalIdleGapMinutes }
                    .thenBy { it.totalDailySpanMinutes }
                    .thenByDescending { it.totalCredits }
                    .thenBy { it.missingInfoCount }
            )
            .take(request.maxResults.coerceIn(1, 25))
            .mapIndexed { index, plan -> plan.copy(rank = index + 1) }

        val globalWarnings = buildList {
            if (blockedList.isNotEmpty()) {
                add("${DigitFormatter.formatNumber(blockedList.size, true)} درس به دلیل پیش‌نیاز گذرانده‌نشده از ترکیب حذف شدند.")
            }
            if (scoredPlans.first().warnings.isNotEmpty()) {
                add("برخی دروس دارای اطلاعات ناقص (ساعت کلاس یا امتحان) هستند؛ سیستم بدون حدس زدن، این موارد را با هشدار مشخص کرده است.")
            }
        }

        return SmartPlanResult.Success(
            plans = scoredPlans,
            blockedByPrerequisites = blockedList,
            warnings = globalWarnings
        )
    }

    private fun scorePlan(
        offerings: List<SmartCourseOffering>,
        mode: ConflictCheckMode
    ): SmartSchedulePlan {
        val allSessions = offerings.flatMap { it.sessions }.filter { it.isValid }
        val byDay = allSessions.groupBy { it.dayOfWeek }
        val activeDays = byDay.keys.sorted()

        var totalWeeklyMinutes = 0
        var totalDailySpanMinutes = 0
        var totalIdleGapMinutes = 0

        for ((_, daySessions) in byDay) {
            val minStart = daySessions.minOf { it.startMinutes }
            val maxEnd = daySessions.maxOf { it.endMinutes }
            val span = (maxEnd - minStart).coerceAtLeast(0)
            val classDurationSum = daySessions.sumOf { (it.endMinutes - it.startMinutes).coerceAtLeast(0) }

            // Compute exact idle gaps between merged intervals on the same day
            val sorted = daySessions.sortedBy { it.startMinutes }
            var mergedEnd = sorted.first().endMinutes
            var dayGap = 0
            for (i in 1 until sorted.size) {
                val s = sorted[i]
                if (s.startMinutes > mergedEnd) {
                    dayGap += (s.startMinutes - mergedEnd)
                }
                if (s.endMinutes > mergedEnd) {
                    mergedEnd = s.endMinutes
                }
            }

            totalWeeklyMinutes += classDurationSum
            totalDailySpanMinutes += span
            totalIdleGapMinutes += dayGap
        }

        val warnings = mutableListOf<String>()
        for (offer in offerings) {
            warnings += offer.collectMissingDataWarnings()
        }
        if (mode == ConflictCheckMode.EXAM_ONLY || mode == ConflictCheckMode.CLASS_AND_EXAM) {
            for (i in offerings.indices) {
                for (j in (i + 1) until offerings.size) {
                    val (_, uncertainMsg) = evaluateExamConflict(
                        offerings[i].exam,
                        offerings[j].exam,
                        offerings[i].courseName,
                        offerings[j].courseName
                    )
                    if (uncertainMsg != null) warnings += uncertainMsg
                }
            }
        }
        val distinctWarnings = warnings.distinct()

        return SmartSchedulePlan(
            rank = 0,
            offerings = offerings,
            totalCredits = offerings.sumOf { it.credits },
            attendanceDays = activeDays.size,
            activeDayIndices = activeDays,
            totalWeeklyMinutes = totalWeeklyMinutes,
            totalDailySpanMinutes = totalDailySpanMinutes,
            totalIdleGapMinutes = totalIdleGapMinutes,
            warnings = distinctWarnings,
            missingInfoCount = offerings.sumOf { it.collectMissingDataWarnings().size }
        )
    }

    private fun buildFailureDiagnostic(
        eligibleOfferings: List<SmartCourseOffering>,
        blockedList: List<PrerequisiteBlockInfo>,
        mode: ConflictCheckMode,
        minCredits: Int,
        maxCredits: Int
    ): SmartPlanResult.EmptyOrImpossible {
        val conflictPairs = mutableListOf<String>()
        val requiredConflictReasons = mutableListOf<String>()

        for (i in eligibleOfferings.indices) {
            for (j in (i + 1) until eligibleOfferings.size) {
                val a = eligibleOfferings[i]
                val b = eligibleOfferings[j]
                if (a.normalizedCourseKey == b.normalizedCourseKey) continue
                val reason = offeringsConflict(a, b, mode)
                if (reason != null) {
                    val desc = "«${a.courseName}» و «${b.courseName}»: $reason"
                    conflictPairs += desc
                    if (a.isRequiredInPlan && b.isRequiredInPlan) {
                        requiredConflictReasons += "تداخل بین دو درس الزامی $desc"
                    }
                }
            }
        }

        val reasons = mutableListOf<String>()
        reasons += requiredConflictReasons
        if (reasons.isEmpty()) {
            if (conflictPairs.isNotEmpty()) {
                reasons += "با توجه به تداخل‌های زمانی زیر، هیچ ترکیبی در بازه ${DigitFormatter.formatNumber(minCredits, true)} تا ${DigitFormatter.formatNumber(maxCredits, true)} واحد پیدا نشد."
            } else {
                reasons += "امکان جمع‌بندی واحدهای انتخابی دقیقاً در بازه ${DigitFormatter.formatNumber(minCredits, true)} تا ${DigitFormatter.formatNumber(maxCredits, true)} واحد وجود نداشت (مقادیر حداقل/حداکثر واحد را بررسی کنید)."
            }
        }

        return SmartPlanResult.EmptyOrImpossible(
            reasons = reasons.distinct(),
            blockedByPrerequisites = blockedList,
            conflictPairs = conflictPairs.distinct().take(8)
        )
    }

    /**
     * Checks a chosen plan against existing active-profile schedules & exams in Room DB
     * before committing.
     */
    fun checkConflictsWithExistingDb(
        plan: SmartSchedulePlan,
        existingCourses: List<Course>,
        existingSchedules: List<ClassSchedule>,
        existingExams: List<ExamInfo>,
        replaceActiveTermSchedules: Boolean,
        activeTermNumber: Int
    ): List<String> {
        val coursesById = existingCourses.associateBy { it.id }
        val activeTermInProgressIds = existingCourses
            .filter { it.status == CourseStatus.IN_PROGRESS && it.actualTerm == activeTermNumber }
            .map { it.id }
            .toSet()

        val planCourseNames = plan.offerings.map { it.normalizedCourseKey }.toSet()
        val planCourseIds = plan.offerings.mapNotNull { it.matchedCourseId }.toSet()

        val survivingSchedules = existingSchedules.filter { sched ->
            val cid = sched.courseId
            if (cid in planCourseIds) return@filter false
            val courseNameNorm = coursesById[cid]?.name?.let { ExcelImportParser.normalizeText(it) }
            if (courseNameNorm != null && courseNameNorm in planCourseNames) return@filter false
            if (replaceActiveTermSchedules && cid in activeTermInProgressIds) return@filter false
            true
        }

        val survivingExams = existingExams.filter { exam ->
            val cid = exam.courseId
            if (cid in planCourseIds) return@filter false
            val courseNameNorm = coursesById[cid]?.name?.let { ExcelImportParser.normalizeText(it) }
            if (courseNameNorm != null && courseNameNorm in planCourseNames) return@filter false
            if (replaceActiveTermSchedules && cid in activeTermInProgressIds) return@filter false
            true
        }

        val warnings = mutableListOf<String>()
        for (offer in plan.offerings) {
            for (session in offer.sessions) {
                val dbSessionSpecs = survivingSchedules.map {
                    SmartSessionSpec(it.dayOfWeek, it.startMinutes, it.endMinutes, it.weekParity, it.location, it.instructor) to (coursesById[it.courseId]?.name ?: "درس موجود")
                }
                for ((dbSpec, dbName) in dbSessionSpecs) {
                    if (sessionsConflict(session, dbSpec)) {
                        val day = JalaliCalendar.dayName(session.dayOfWeek)
                        warnings += "تداخل کلاسی با برنامه فعلی: «${offer.courseName}» و «$dbName» در روز $day"
                    }
                }
            }
            offer.exam?.let { planExam ->
                for (dbExam in survivingExams) {
                    val dbSpec = SmartExamSpec(
                        jalaliYear = dbExam.jalaliYear,
                        jalaliMonth = dbExam.jalaliMonth,
                        jalaliDay = dbExam.jalaliDay,
                        gregorianEpochDay = dbExam.gregorianEpochDay,
                        timeMinutes = dbExam.timeMinutes,
                        location = dbExam.location,
                        seatNumber = dbExam.seatNumber
                    )
                    val dbName = coursesById[dbExam.courseId]?.name ?: "امتحان موجود"
                    val (clashes, uncertain) = evaluateExamConflict(planExam, dbSpec, offer.courseName, dbName)
                    if (clashes) {
                        warnings += "تداخل امتحانی با برنامه فعلی: «${offer.courseName}» و «$dbName»"
                    } else if (uncertain != null) {
                        warnings += uncertain
                    }
                }
            }
        }
        return warnings.distinct()
    }
}
