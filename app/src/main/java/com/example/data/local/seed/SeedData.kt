package com.example.data.local.seed

import com.example.data.local.entity.ClassScheduleEntity
import com.example.data.local.entity.CourseEntity
import com.example.data.local.entity.ExamEntity
import com.example.data.local.entity.StudentProfileEntity
import com.example.data.local.entity.TermEntity
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.WeekParity

data class SeedScheduleSpec(
    val dayOfWeek: Int,
    val startMinutes: Int,
    val endMinutes: Int,
    val location: String,
    val instructor: String
)

data class SeedExamSpec(
    val jalaliYear: Int?,
    val jalaliMonth: Int?,
    val jalaliDay: Int?,
    val timeMinutes: Int?
)

data class SeedCourseSpec(
    val seedKey: String,
    val name: String,
    val type: CourseType,
    val credits: Int,
    val courseCode: String,
    val termNumber: Int,
    val status: CourseStatus,
    val professor: String = "",
    val schedule: SeedScheduleSpec? = null,
    val exam: SeedExamSpec? = null,
    val prerequisites: String = ""
)

object SeedData {

    fun defaultProfile(): StudentProfileEntity = StudentProfileEntity(
        firstName = "",
        lastName = "",
        studentNumber = "",
        university = "دانشگاه ملی مهارت",
        faculty = "دانشکده پسران ارومیه",
        major = "مهندسی حرفه‌ای کامپیوتر – نرم‌افزار",
        majorCode = "773",
        degreeLevel = "کارشناسی ناپیوسته",
        admissionType = "روزانه",
        entryTerm = "051",
        currentTermNumber = 1,
        maxCreditsLimit = 20,
        personalTargetGpa = 18.507,
        defaultTargetGpa = 17.0
    )

    fun defaultTerms(profileId: Long): List<TermEntity> = listOf(
        TermEntity(profileId = profileId, termNumber = 1, code = "051", title = "۰۵۱ – مهر ۱۴۰۵"),
        TermEntity(profileId = profileId, termNumber = 2, code = "052", title = "۰۵۲ – بهمن ۱۴۰۵"),
        TermEntity(profileId = profileId, termNumber = 3, code = "061", title = "۰۶۱ – مهر ۱۴۰۶"),
        TermEntity(profileId = profileId, termNumber = 4, code = "062", title = "۰۶۲ – بهمن ۱۴۰۶")
    )

    val curriculumSpecs: List<SeedCourseSpec> = listOf(
        // ==================== ترم اول: ۹ درس، ۱۸ واحد ====================
        SeedCourseSpec(
            seedKey = "t1_andishe2",
            name = "اندیشه اسلامی (۲)",
            type = CourseType.GENERAL,
            credits = 2,
            courseCode = "9103",
            termNumber = 1,
            status = CourseStatus.IN_PROGRESS,
            professor = "امین اسدی",
            schedule = SeedScheduleSpec(0, 8 * 60 + 30, 10 * 60, "سالن اجتماعات (آمفیتئاتر)", "امین اسدی"),
            exam = SeedExamSpec(1405, 10, 30, 8 * 60)
        ),
        SeedCourseSpec(
            seedKey = "t1_db_lab2",
            name = "آزمایشگاه پایگاه داده‌ها ۲",
            type = CourseType.SPECIALIZED,
            credits = 1,
            courseCode = "773008",
            termNumber = 1,
            status = CourseStatus.IN_PROGRESS,
            professor = "توحید عزیزی",
            schedule = SeedScheduleSpec(0, 10 * 60, 13 * 60, "سایت ۵", "توحید عزیزی"),
            exam = SeedExamSpec(null, null, null, null)
        ),
        SeedCourseSpec(
            seedKey = "t1_internet_eng",
            name = "مهندسی اینترنت",
            type = CourseType.SPECIALIZED,
            credits = 3,
            courseCode = "773012",
            termNumber = 1,
            status = CourseStatus.IN_PROGRESS,
            professor = "قاسم غلام‌محبی",
            schedule = SeedScheduleSpec(0, 15 * 60, 18 * 60, "سایت ۲", "قاسم غلام‌محبی"),
            exam = SeedExamSpec(1405, 10, 26, 10 * 60 + 30)
        ),
        SeedCourseSpec(
            seedKey = "t1_sport1",
            name = "ورزش ۱",
            type = CourseType.GENERAL,
            credits = 1,
            courseCode = "9123",
            termNumber = 1,
            status = CourseStatus.IN_PROGRESS,
            professor = "میلاد پورابراهیم",
            schedule = SeedScheduleSpec(1, 8 * 60 + 30, 10 * 60, "سالن ۱", "میلاد پورابراهیم"),
            exam = SeedExamSpec(null, null, null, null)
        ),
        SeedCourseSpec(
            seedKey = "t1_adv_prog2",
            name = "برنامه‌نویسی پیشرفته ۲",
            type = CourseType.SPECIALIZED,
            credits = 2,
            courseCode = "773005",
            termNumber = 1,
            status = CourseStatus.IN_PROGRESS,
            professor = "بهنام فرناد",
            schedule = SeedScheduleSpec(1, 10 * 60 + 45, 13 * 60 + 45, "سایت ۶", "بهنام فرناد"),
            exam = SeedExamSpec(1405, 10, 23, 10 * 60 + 30)
        ),
        SeedCourseSpec(
            seedKey = "t1_algorithms",
            name = "طراحی الگوریتم",
            type = CourseType.SPECIALIZED,
            credits = 3,
            courseCode = "773009",
            termNumber = 1,
            status = CourseStatus.IN_PROGRESS,
            professor = "مهدی قرهچالی",
            schedule = SeedScheduleSpec(1, 16 * 60, 18 * 60, "کلاس ۲۰۳", "مهدی قرهچالی"),
            exam = SeedExamSpec(1405, 10, 21, 10 * 60 + 30)
        ),
        SeedCourseSpec(
            seedKey = "t1_graphics_lab",
            name = "آزمایشگاه گرافیک",
            type = CourseType.SPECIALIZED,
            credits = 1,
            courseCode = "773015",
            termNumber = 1,
            status = CourseStatus.IN_PROGRESS,
            professor = "یعقوب محمدی",
            schedule = SeedScheduleSpec(2, 8 * 60, 11 * 60, "سایت ۶", "یعقوب محمدی"),
            exam = SeedExamSpec(null, null, null, null)
        ),
        SeedCourseSpec(
            seedKey = "t1_logic_circuits",
            name = "مدار منطقی",
            type = CourseType.SPECIALIZED,
            credits = 2,
            courseCode = "773025",
            termNumber = 1,
            status = CourseStatus.IN_PROGRESS,
            professor = "پرویز محسن‌زاده",
            schedule = SeedScheduleSpec(2, 16 * 60, 18 * 60, "کلاس ۲۰۷", "پرویز محسن‌زاده"),
            exam = SeedExamSpec(1405, 10, 19, 10 * 60 + 30)
        ),
        SeedCourseSpec(
            seedKey = "t1_stats_prob",
            name = "آمار و احتمالات",
            type = CourseType.BASIC,
            credits = 3,
            courseCode = "773003",
            termNumber = 1,
            status = CourseStatus.IN_PROGRESS,
            professor = "محمدباقر صحابی",
            schedule = SeedScheduleSpec(3, 10 * 60, 13 * 60, "کلاس ۲۰۹", "محمدباقر صحابی"),
            exam = SeedExamSpec(1405, 10, 28, 8 * 60)
        ),

        // ==================== ترم دوم: ۹ درس، ۱۸ واحد ====================
        SeedCourseSpec("t2_enghelab", "گروه انقلاب اسلامی", CourseType.GENERAL, 2, "", 2, CourseStatus.NOT_TAKEN),
        SeedCourseSpec("t2_web_server", "وب سرویس‌دهنده", CourseType.SPECIALIZED, 2, "", 2, CourseStatus.NOT_TAKEN, prerequisites = "برنامه‌نویسی پیشرفته ۲، مهندسی اینترنت"),
        SeedCourseSpec("t2_mobile2", "برنامه‌نویسی موبایل ۲", CourseType.SPECIALIZED, 2, "", 2, CourseStatus.NOT_TAKEN, prerequisites = "برنامه‌نویسی پیشرفته ۲"),
        SeedCourseSpec("t2_tarikh", "گروه تاریخ اسلامی", CourseType.GENERAL, 2, "", 2, CourseStatus.NOT_TAKEN),
        SeedCourseSpec("t2_os_workshop", "کارگاه سیستم‌عامل", CourseType.SPECIALIZED, 1, "", 2, CourseStatus.NOT_TAKEN),
        SeedCourseSpec("t2_tech_lang", "زبان تخصصی", CourseType.SPECIALIZED, 2, "", 2, CourseStatus.NOT_TAKEN),
        SeedCourseSpec("t2_se", "مهندسی نرم‌افزار", CourseType.SPECIALIZED, 2, "", 2, CourseStatus.NOT_TAKEN, prerequisites = "برنامه‌نویسی پیشرفته ۲"),
        SeedCourseSpec("t2_arch", "معماری کامپیوتر", CourseType.SPECIALIZED, 2, "", 2, CourseStatus.NOT_TAKEN, prerequisites = "مدار منطقی"),
        SeedCourseSpec("t2_diff_eq", "معادلات دیفرانسیل", CourseType.BASIC, 3, "", 2, CourseStatus.NOT_TAKEN),

        // ==================== ترم سوم: ۸ درس، ۱۸ واحد ====================
        SeedCourseSpec("t3_web_client", "وب سرویس‌گیرنده", CourseType.SPECIALIZED, 2, "", 3, CourseStatus.NOT_TAKEN, prerequisites = "وب سرویس‌دهنده"),
        SeedCourseSpec("t3_game_dev", "بازی‌سازی", CourseType.SPECIALIZED, 3, "", 3, CourseStatus.NOT_TAKEN, prerequisites = "برنامه‌نویسی پیشرفته ۲، آزمایشگاه گرافیک"),
        SeedCourseSpec("t3_arch_lab", "آزمایشگاه معماری کامپیوتر", CourseType.SPECIALIZED, 1, "", 3, CourseStatus.NOT_TAKEN, prerequisites = "معماری کامپیوتر"),
        SeedCourseSpec("t3_sys_analysis", "تحلیل و طراحی سیستم", CourseType.SPECIALIZED, 3, "", 3, CourseStatus.NOT_TAKEN, prerequisites = "مهندسی نرم‌افزار"),
        SeedCourseSpec("t3_se_lab", "آزمایشگاه مهندسی نرم‌افزار", CourseType.SPECIALIZED, 1, "", 3, CourseStatus.NOT_TAKEN, prerequisites = "مهندسی نرم‌افزار"),
        SeedCourseSpec("t3_manabe", "گروه منابع اسلامی", CourseType.GENERAL, 2, "", 3, CourseStatus.NOT_TAKEN),
        SeedCourseSpec("t3_elective_1", "درس اختیاری", CourseType.ELECTIVE, 3, "", 3, CourseStatus.NOT_TAKEN),
        SeedCourseSpec("t3_data_science", "علم داده‌ها", CourseType.SPECIALIZED, 3, "", 3, CourseStatus.NOT_TAKEN, prerequisites = "آمار و احتمالات، برنامه‌نویسی پیشرفته ۲"),

        // ==================== ترم چهارم: ۷ درس، ۱۷ واحد ====================
        SeedCourseSpec("t4_iot", "اینترنت اشیاء", CourseType.SPECIALIZED, 2, "", 4, CourseStatus.NOT_TAKEN, prerequisites = "مهندسی اینترنت، معماری کامپیوتر"),
        SeedCourseSpec("t4_sw_dev", "توسعه نرم‌افزار", CourseType.SPECIALIZED, 2, "", 4, CourseStatus.NOT_TAKEN, prerequisites = "مهندسی نرم‌افزار، تحلیل و طراحی سیستم"),
        SeedCourseSpec("t4_elective_2", "درس اختیاری", CourseType.ELECTIVE, 3, "", 4, CourseStatus.NOT_TAKEN),
        SeedCourseSpec("t4_ml", "یادگیری ماشین", CourseType.SPECIALIZED, 3, "", 4, CourseStatus.NOT_TAKEN, prerequisites = "آمار و احتمالات، علم داده‌ها"),
        SeedCourseSpec("t4_net_sec", "امنیت شبکه", CourseType.SPECIALIZED, 2, "", 4, CourseStatus.NOT_TAKEN, prerequisites = "مهندسی اینترنت"),
        SeedCourseSpec("t4_internship", "کارآموزی", CourseType.SPECIALIZED, 2, "", 4, CourseStatus.NOT_TAKEN, prerequisites = "مهندسی نرم‌افزار"),
        SeedCourseSpec("t4_project", "پروژه", CourseType.SPECIALIZED, 3, "", 4, CourseStatus.NOT_TAKEN, prerequisites = "تحلیل و طراحی سیستم")
    )

    private val defaultPrerequisitesByNormalizedName: Map<String, String> by lazy {
        curriculumSpecs
            .filter { it.prerequisites.isNotBlank() }
            .associate { normalizeCourseTitle(it.name) to it.prerequisites }
    }

    fun defaultPrerequisitesForCourse(courseName: String): String =
        defaultPrerequisitesByNormalizedName[normalizeCourseTitle(courseName)].orEmpty()

    fun toCourseEntity(spec: SeedCourseSpec, profileId: Long): CourseEntity = CourseEntity(
        profileId = profileId,
        courseCode = spec.courseCode,
        name = spec.name,
        type = spec.type,
        credits = spec.credits,
        recommendedTerm = spec.termNumber,
        actualTerm = spec.termNumber,
        status = spec.status,
        grade = null,
        attemptCount = if (spec.status == CourseStatus.IN_PROGRESS) 1 else 0,
        notes = "",
        professor = spec.professor,
        prerequisites = spec.prerequisites
    )

    fun toScheduleEntity(spec: SeedCourseSpec, profileId: Long, courseId: Long): ClassScheduleEntity? {
        val s = spec.schedule ?: return null
        return ClassScheduleEntity(
            profileId = profileId,
            courseId = courseId,
            dayOfWeek = s.dayOfWeek,
            startMinutes = s.startMinutes,
            endMinutes = s.endMinutes,
            location = s.location,
            instructor = s.instructor,
            weekParity = WeekParity.ALL
        )
    }

    fun toExamEntity(spec: SeedCourseSpec, profileId: Long, courseId: Long): ExamEntity? {
        val e = spec.exam ?: return null
        val epochDay = if (e.jalaliYear != null && e.jalaliMonth != null && e.jalaliDay != null) {
            JalaliCalendar.toGregorian(e.jalaliYear, e.jalaliMonth, e.jalaliDay).toEpochDay()
        } else {
            null
        }
        return ExamEntity(
            profileId = profileId,
            courseId = courseId,
            jalaliYear = e.jalaliYear,
            jalaliMonth = e.jalaliMonth,
            jalaliDay = e.jalaliDay,
            gregorianEpochDay = epochDay,
            timeMinutes = e.timeMinutes,
            seatNumber = "",
            location = "",
            notes = ""
        )
    }

    /**
     * Applies the latest verified schedule and exam updates directly onto matching Software
     * Engineering profiles in an existing Room database without creating duplicate rows or
     * altering unrelated courses or unrelated profiles.
     */
    suspend fun applyCurriculumCorrectionsToExistingProfiles(dao: com.example.data.local.dao.AcademicDao): Boolean {
        var modified = false
        val profiles = dao.getAllProfiles()
        for (profile in profiles) {
            val isSoftwareProfile = profile.majorCode == "773" ||
                profile.major.contains("نرم‌افزار") ||
                profile.major.contains("نرم افزار")
            if (!isSoftwareProfile) continue

            val courses = dao.getCourses(profile.id)
            if (courses.isEmpty()) continue
            val schedules = dao.getSchedules(profile.id)
            val exams = dao.getExams(profile.id)

            fun findCourse(code: String, normalizedName: String): CourseEntity? {
                return courses.firstOrNull { it.courseCode.trim() == code }
                    ?: courses.firstOrNull { normalizeCourseTitle(it.name) == normalizeCourseTitle(normalizedName) }
            }

            // 1. اندیشه اسلامی (۲)
            findCourse("9103", "اندیشه اسلامی (۲)")?.let { course ->
                val existingSched = schedules.firstOrNull { it.courseId == course.id }
                if (existingSched != null) {
                    val updated = existingSched.copy(
                        startMinutes = 8 * 60 + 30,
                        endMinutes = 10 * 60,
                        location = "سالن اجتماعات (آمفیتئاتر)"
                    )
                    if (updated != existingSched) {
                        dao.updateSchedule(updated)
                        modified = true
                    }
                } else {
                    dao.insertSchedule(
                        ClassScheduleEntity(
                            profileId = profile.id,
                            courseId = course.id,
                            dayOfWeek = 0,
                            startMinutes = 8 * 60 + 30,
                            endMinutes = 10 * 60,
                            location = "سالن اجتماعات (آمفیتئاتر)",
                            instructor = course.professor.ifBlank { "امین اسدی" },
                            weekParity = WeekParity.ALL
                        )
                    )
                    modified = true
                }

                val epochDay = JalaliCalendar.toGregorian(1405, 10, 30).toEpochDay()
                val existingExam = exams.firstOrNull { it.courseId == course.id }
                if (existingExam != null) {
                    val updated = existingExam.copy(
                        jalaliYear = 1405,
                        jalaliMonth = 10,
                        jalaliDay = 30,
                        gregorianEpochDay = epochDay,
                        timeMinutes = 8 * 60
                    )
                    if (updated != existingExam) {
                        dao.updateExam(updated)
                        modified = true
                    }
                } else {
                    dao.insertExam(
                        ExamEntity(
                            profileId = profile.id,
                            courseId = course.id,
                            jalaliYear = 1405,
                            jalaliMonth = 10,
                            jalaliDay = 30,
                            gregorianEpochDay = epochDay,
                            timeMinutes = 8 * 60,
                            seatNumber = "",
                            location = "",
                            notes = ""
                        )
                    )
                    modified = true
                }
            }

            // 2. مهندسی اینترنت
            findCourse("773012", "مهندسی اینترنت")?.let { course ->
                val existingSched = schedules.firstOrNull { it.courseId == course.id }
                if (existingSched != null) {
                    val updated = existingSched.copy(
                        startMinutes = 15 * 60,
                        endMinutes = 18 * 60
                    )
                    if (updated != existingSched) {
                        dao.updateSchedule(updated)
                        modified = true
                    }
                }
            }

            // 3. ورزش ۱
            findCourse("9123", "ورزش ۱")?.let { course ->
                val existingSched = schedules.firstOrNull { it.courseId == course.id }
                if (existingSched != null) {
                    val updated = existingSched.copy(
                        startMinutes = 8 * 60 + 30,
                        endMinutes = 10 * 60,
                        location = "سالن ۱"
                    )
                    if (updated != existingSched) {
                        dao.updateSchedule(updated)
                        modified = true
                    }
                }
            }

            // 4. طراحی الگوریتم
            findCourse("773009", "طراحی الگوریتم")?.let { course ->
                val existingSched = schedules.firstOrNull { it.courseId == course.id }
                if (existingSched != null) {
                    val updated = existingSched.copy(
                        startMinutes = 16 * 60,
                        endMinutes = 18 * 60
                    )
                    if (updated != existingSched) {
                        dao.updateSchedule(updated)
                        modified = true
                    }
                }
            }
        }
        return modified
    }

    private fun normalizeCourseTitle(raw: String): String {
        return com.example.domain.calendar.DigitFormatter.normalizeToEnglishDigits(raw)
            .replace("ي", "ی")
            .replace("ك", "ک")
            .replace("\u200C", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
