package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calculator.ExamUrgency
import com.example.domain.calculator.WidgetScheduleCalculator
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.ExamInfo
import com.example.domain.model.StudentProfile
import com.example.domain.model.ThemeMode
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.ChartTahsiliTheme
import com.example.ui.viewmodel.MainUiState
import com.example.widget.ExamWidgetConfigureScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetsAndDashboardTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `widget calculator returns 1 or 2 upcoming exams sorted chronologically`() {
        val today = LocalDate.of(2026, 1, 10)
        val todayJ = JalaliCalendar.toJalali(today)
        val in2Days = today.plusDays(2)
        val in2DaysJ = JalaliCalendar.toJalali(in2Days)
        val in6Days = today.plusDays(6)
        val in6DaysJ = JalaliCalendar.toJalali(in6Days)
        val pastDay = today.minusDays(1)
        val pastJ = JalaliCalendar.toJalali(pastDay)

        val c1 = Course(id = 1L, name = "هوش مصنوعی", type = CourseType.SPECIALIZED, credits = 3, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.IN_PROGRESS)
        val c2 = Course(id = 2L, name = "پایگاه داده‌ها", type = CourseType.SPECIALIZED, credits = 3, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.IN_PROGRESS)
        val c3 = Course(id = 3L, name = "آمار و احتمال", type = CourseType.BASIC, credits = 3, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.IN_PROGRESS)

        val exams = listOf(
            ExamInfo(id = 10L, courseId = 3L, jalaliYear = pastJ.year, jalaliMonth = pastJ.month, jalaliDay = pastJ.day, gregorianEpochDay = pastDay.toEpochDay(), timeMinutes = 8 * 60),
            ExamInfo(id = 11L, courseId = 2L, jalaliYear = in6DaysJ.year, jalaliMonth = in6DaysJ.month, jalaliDay = in6DaysJ.day, gregorianEpochDay = in6Days.toEpochDay(), timeMinutes = 13 * 60 + 30),
            ExamInfo(id = 12L, courseId = 1L, jalaliYear = in2DaysJ.year, jalaliMonth = in2DaysJ.month, jalaliDay = in2DaysJ.day, gregorianEpochDay = in2Days.toEpochDay(), timeMinutes = 9 * 60)
        )
        val map = mapOf(1L to c1, 2L to c2, 3L to c3)

        val single = WidgetScheduleCalculator.findUpcomingExams(exams, map, today = today, maxCount = 1, usePersianDigits = true)
        assertEquals(1, single.size)
        assertEquals("هوش مصنوعی", single[0].courseName)
        assertEquals(ExamUrgency.SOON, single[0].urgency)

        val pair = WidgetScheduleCalculator.findUpcomingExams(exams, map, today = today, maxCount = 2, usePersianDigits = true)
        assertEquals(2, pair.size)
        assertEquals("هوش مصنوعی", pair[0].courseName)
        assertEquals("پایگاه داده‌ها", pair[1].courseName)

        // Check same-day urgency
        val todayExam = listOf(ExamInfo(id = 15L, courseId = 1L, jalaliYear = todayJ.year, jalaliMonth = todayJ.month, jalaliDay = todayJ.day, gregorianEpochDay = today.toEpochDay(), timeMinutes = 14 * 60))
        val urgentList = WidgetScheduleCalculator.findUpcomingExams(todayExam, map, today = today, maxCount = 1)
        assertEquals(ExamUrgency.TODAY, urgentList[0].urgency)
        assertEquals("امروز", urgentList[0].countdownBadge)
    }

    @Test
    fun `widget calculator finds nearest upcoming class today and computes remaining duration`() {
        val saturday = LocalDate.of(2026, 1, 10) // Saturday -> Iranian day 0
        val todayIr = JalaliCalendar.toIranianDayIndex(saturday.dayOfWeek)
        assertEquals(0, todayIr)

        val c1 = Course(id = 1L, name = "مهندسی نرم‌افزار", type = CourseType.SPECIALIZED, credits = 3, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.IN_PROGRESS)
        val c2 = Course(id = 2L, name = "سیستم‌عامل", type = CourseType.SPECIALIZED, credits = 3, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.IN_PROGRESS)

        val pastToday = ClassSchedule(id = 1L, courseId = 1L, dayOfWeek = 0, startMinutes = 8 * 60, endMinutes = 10 * 60, location = "۱۰۱")
        val nextToday = ClassSchedule(id = 2L, courseId = 2L, dayOfWeek = 0, startMinutes = 14 * 60, endMinutes = 16 * 60, location = "۲۰۲")

        val upcoming = WidgetScheduleCalculator.findNearestUpcomingClass(
            schedules = listOf(pastToday, nextToday),
            coursesById = mapOf(1L to c1, 2L to c2),
            today = saturday,
            nowTime = LocalTime.of(12, 15),
            usePersianDigits = true
        )

        assertNotNull(upcoming)
        assertEquals("سیستم‌عامل", upcoming!!.courseName)
        assertEquals("۱۴:۰۰", upcoming.startTimeText)
        assertEquals(105, upcoming.minutesUntilStart)
        assertEquals("۱ ساعت و ۴۵ دقیقه مانده", upcoming.remainingText)
    }

    @Test
    fun `exam widget configure screen allows choosing 1 or 2 upcoming exams`() {
        val selectedCount = androidx.compose.runtime.mutableIntStateOf(1)
        var savedTriggered = false

        composeRule.setContent {
            ChartTahsiliTheme(themeMode = ThemeMode.DARK) {
                ExamWidgetConfigureScreen(
                    selectedCount = selectedCount.intValue,
                    isSaving = false,
                    onSelectCount = { selectedCount.intValue = it },
                    onCancel = {},
                    onConfirm = { savedTriggered = true }
                )
            }
        }

        composeRule.onNodeWithTag("widget_option_1_exam").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("widget_option_2_exams").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(2, selectedCount.intValue)

        composeRule.onNodeWithTag("widget_config_save_button").performScrollTo().performClick()
        assertEquals(true, savedTriggered)
    }

    @Test
    fun `redesigned dashboard renders upcoming class card alongside next exam spotlight`() {
        val today = LocalDate.now()
        val todayIr = JalaliCalendar.toIranianDayIndex(today.dayOfWeek)
        val tomorrow = today.plusDays(1)
        val tomorrowJ = JalaliCalendar.toJalali(tomorrow)

        val c1 = Course(
            id = 1L,
            profileId = 1L,
            courseCode = "773001",
            name = "معماری کامپیوتر",
            type = CourseType.SPECIALIZED,
            credits = 3,
            recommendedTerm = 1,
            actualTerm = 1,
            status = CourseStatus.IN_PROGRESS
        )
        val c2 = Course(
            id = 2L,
            profileId = 1L,
            courseCode = "773002",
            name = "هوش مصنوعی",
            type = CourseType.SPECIALIZED,
            credits = 3,
            recommendedTerm = 1,
            actualTerm = 1,
            status = CourseStatus.IN_PROGRESS
        )
        val sched = ClassSchedule(
            id = 10L,
            profileId = 1L,
            courseId = 1L,
            dayOfWeek = (todayIr + 1) % 7,
            startMinutes = 10 * 60,
            endMinutes = 12 * 60,
            location = "سالن ۲۰۴"
        )
        val exam = ExamInfo(
            id = 20L,
            profileId = 1L,
            courseId = 2L,
            jalaliYear = tomorrowJ.year,
            jalaliMonth = tomorrowJ.month,
            jalaliDay = tomorrowJ.day,
            gregorianEpochDay = tomorrow.toEpochDay(),
            timeMinutes = 9 * 60
        )

        val summary = AcademicCalculator.buildDashboardSummary(
            profile = StudentProfile(),
            courses = listOf(c1, c2),
            attempts = emptyList(),
            exams = listOf(exam),
            todayEpochDay = today.toEpochDay()
        )

        composeRule.setContent {
            ChartTahsiliTheme(themeMode = ThemeMode.DARK) {
                DashboardScreen(
                    state = MainUiState(
                        isLoading = false,
                        courses = listOf(c1, c2),
                        schedules = listOf(sched),
                        exams = listOf(exam),
                        dashboardSummary = summary
                    ),
                    onOpenProfiles = {},
                    onNavigateToTranscript = {},
                    onNavigateToSimulator = {},
                    onNavigateToRemaining = {},
                    onNavigateToExams = {},
                    onNavigateToStudyTimer = {}
                )
            }
        }

        composeRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("upcoming_class_card"))
        composeRule.onNodeWithTag("upcoming_class_card").assertIsDisplayed()
        composeRule.onNodeWithText("معماری کامپیوتر").assertIsDisplayed()

        composeRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("next_exam_card"))
        composeRule.onNodeWithTag("next_exam_card").assertIsDisplayed()
        composeRule.onNodeWithText("فوری • فردا").assertIsDisplayed()
    }

    @Test
    fun `widget calculator returns up to 3 upcoming classes and prioritizes active ongoing class`() {
        val saturday = LocalDate.of(2026, 1, 10) // Saturday -> Iranian day 0
        val c1 = Course(id = 1L, name = "اندیشه اسلامی (۲)", type = CourseType.GENERAL, credits = 2, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.IN_PROGRESS)
        val c2 = Course(id = 2L, name = "آزمایشگاه پایگاه داده‌ها ۲", type = CourseType.SPECIALIZED, credits = 1, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.IN_PROGRESS)
        val c3 = Course(id = 3L, name = "مهندسی اینترنت", type = CourseType.SPECIALIZED, credits = 3, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.IN_PROGRESS)
        val c4 = Course(id = 4L, name = "ورزش ۱", type = CourseType.GENERAL, credits = 1, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.IN_PROGRESS)

        val schedules = listOf(
            ClassSchedule(id = 1L, courseId = 1L, dayOfWeek = 0, startMinutes = 8 * 60 + 30, endMinutes = 10 * 60, location = "سالن اجتماعات (آمفیتئاتر)", instructor = "امین اسدی"),
            ClassSchedule(id = 2L, courseId = 2L, dayOfWeek = 0, startMinutes = 10 * 60, endMinutes = 13 * 60, location = "سایت ۵", instructor = "توحید عزیزی"),
            ClassSchedule(id = 3L, courseId = 3L, dayOfWeek = 0, startMinutes = 15 * 60, endMinutes = 18 * 60, location = "سایت ۲", instructor = "قاسم غلام‌محبی"),
            ClassSchedule(id = 4L, courseId = 4L, dayOfWeek = 1, startMinutes = 8 * 60 + 30, endMinutes = 10 * 60, location = "سالن ۱", instructor = "میلاد پورابراهیم")
        )
        val courseMap = mapOf(1L to c1, 2L to c2, 3L to c3, 4L to c4)

        val upcoming = WidgetScheduleCalculator.findUpcomingClasses(
            schedules = schedules,
            coursesById = courseMap,
            today = saturday,
            nowTime = LocalTime.of(9, 15), // Right in the middle of اندیشه اسلامی (۲)
            maxCount = 3,
            usePersianDigits = true
        )

        assertEquals(3, upcoming.size)
        // First item must be the currently ongoing class
        assertEquals("اندیشه اسلامی (۲)", upcoming[0].courseName)
        assertEquals(true, upcoming[0].isOngoing)
        assertEquals("در حال برگزاری", upcoming[0].shortRemainingBadge)
        assertEquals(45, upcoming[0].minutesRemainingInClass)
        assertEquals("امین اسدی", upcoming[0].instructor)
        // Remaining 2 items follow chronologically
        assertEquals("آزمایشگاه پایگاه داده‌ها ۲", upcoming[1].courseName)
        assertEquals(false, upcoming[1].isOngoing)
        assertEquals("مهندسی اینترنت", upcoming[2].courseName)
    }

    @Test
    fun `dashboard upcoming class card highlights live ongoing class with green badge`() {
        val today = LocalDate.now()
        val todayIr = JalaliCalendar.toIranianDayIndex(today.dayOfWeek)
        val now = LocalTime.now()
        val nowMins = now.hour * 60 + now.minute
        // Guard against boundary right near midnight by picking a safe window or skipping only if within 2 mins of 23:59
        val startMins = (nowMins - 15).coerceIn(0, 23 * 60)
        val endMins = (startMins + 60).coerceAtMost(24 * 60 - 1)

        val course = Course(
            id = 1L,
            profileId = 1L,
            courseCode = "9103",
            name = "اندیشه اسلامی (۲)",
            type = CourseType.GENERAL,
            credits = 2,
            recommendedTerm = 1,
            actualTerm = 1,
            status = CourseStatus.IN_PROGRESS
        )
        val sched = ClassSchedule(
            id = 10L,
            profileId = 1L,
            courseId = 1L,
            dayOfWeek = todayIr,
            startMinutes = startMins,
            endMinutes = endMins,
            location = "سالن اجتماعات (آمفیتئاتر)",
            instructor = "امین اسدی"
        )
        val summary = AcademicCalculator.buildDashboardSummary(
            profile = StudentProfile(),
            courses = listOf(course),
            attempts = emptyList(),
            exams = emptyList(),
            todayEpochDay = today.toEpochDay()
        )

        composeRule.setContent {
            ChartTahsiliTheme(themeMode = ThemeMode.DARK) {
                DashboardScreen(
                    state = MainUiState(
                        isLoading = false,
                        courses = listOf(course),
                        schedules = listOf(sched),
                        dashboardSummary = summary
                    ),
                    onOpenProfiles = {},
                    onNavigateToTranscript = {},
                    onNavigateToSimulator = {},
                    onNavigateToRemaining = {},
                    onNavigateToExams = {},
                    onNavigateToSchedule = {},
                    onNavigateToStudyTimer = {}
                )
            }
        }

        composeRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("upcoming_class_card"))
        composeRule.onNodeWithTag("upcoming_class_card").assertIsDisplayed()
        composeRule.onNodeWithText("اندیشه اسلامی (۲)").assertIsDisplayed()
        composeRule.onNodeWithText("در حال برگزاری").assertIsDisplayed()
    }
}
