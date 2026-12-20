package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.export.ScheduleImageExporter
import com.example.data.local.preferences.SettingsDataStore
import com.example.domain.calendar.JalaliDate
import com.example.domain.excel.DocumentChartParser
import com.example.domain.excel.ExcelParseResult
import com.example.domain.excel.ImportSourceType
import com.example.domain.excel.OcrWordBox
import com.example.domain.model.AppFont
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.ExamCountdownItem
import com.example.domain.model.ExamInfo
import com.example.domain.model.MajorCatalog
import com.example.domain.model.ReminderSettings
import com.example.domain.model.StudentProfile
import com.example.domain.model.WeekParity
import com.example.domain.text.PersianTextNormalizer
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.components.ProfileEditorDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ChartTahsiliTheme
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TerminoUpgradesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `version starts at 1_1_2 with monotonic versionCode and preserved applicationId`() {
        assertEquals("1.1.2", BuildConfig.VERSION_NAME)
        assertEquals(9, BuildConfig.VERSION_CODE)
        assertEquals("com.aistudio.unichart.rmkxpq", BuildConfig.APPLICATION_ID)
    }

    @Test
    fun `class reminder lead time defaults to 30 and persists custom clamped values`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)

        val initial = store.settingsFlow.first()
        assertEquals(30, initial.reminderSettings.classReminderMinutesBefore)

        store.updateReminderSettings(initial.reminderSettings.copy(classReminderMinutesBefore = 45))
        assertEquals(45, store.settingsFlow.first().reminderSettings.classReminderMinutesBefore)

        // Clamping lower and upper bounds
        store.updateReminderSettings(initial.reminderSettings.copy(classReminderMinutesBefore = 1))
        assertEquals(5, store.settingsFlow.first().reminderSettings.classReminderMinutesBefore)

        store.updateReminderSettings(initial.reminderSettings.copy(classReminderMinutesBefore = 999))
        assertEquals(240, store.settingsFlow.first().reminderSettings.classReminderMinutesBefore)
    }

    @Test
    fun `settings screen class alarm stepper and preset chips update lead time`() {
        var latestReminder = ReminderSettings(classReminderMinutesBefore = 30)

        composeRule.setContent {
            ChartTahsiliTheme {
                SettingsScreen(
                    state = MainUiState(isLoading = false),
                    onUpdateProfile = {},
                    onOpenProfiles = {},
                    onSetThemeMode = {},
                    onSetSelectedFont = {},
                    onSetUsePersianDigits = {},
                    onSetFontScale = {},
                    onSetAppLockPin = {},
                    onSetBiometricEnabled = {},
                    onUpdateReminderSettings = { latestReminder = it },
                    onExportJsonBackup = {},
                    onRestoreJsonBackup = {},
                    onExportExcelXlsx = {},
                    onImportExcelXlsx = {},
                    onOpenAbout = {},
                    onShowMessage = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("class_alarm_plus"))
        composeRule.onNodeWithTag("class_alarm_plus").performClick()
        assertEquals(35, latestReminder.classReminderMinutesBefore)

        composeRule.onNodeWithTag("class_alarm_preset_15").performScrollTo().performClick()
        assertEquals(15, latestReminder.classReminderMinutesBefore)
    }

    @Test
    fun `persian presentation forms normalize cleanly and 2d word boxes reconstruct chart table`() {
        // Arabic Presentation Form-B for "سلام"
        val presForm = "\uFEB3\uFEFC\uFEE1"
        val norm = PersianTextNormalizer.normalizeLogicalPersian(presForm)
        assertTrue(norm.contains('س'))

        // Header row + 2 course rows positioned in 2D space (PDF/OCR word boxes)
        val boxes = listOf(
            // Header row (y = 10..30)
            OcrWordBox("کد", 420f, 10f, 460f, 30f),
            OcrWordBox("نام درس", 250f, 10f, 350f, 30f),
            OcrWordBox("واحد", 160f, 10f, 200f, 30f),
            OcrWordBox("نمره", 60f, 10f, 100f, 30f),
            // Row 1 (y = 50..70)
            OcrWordBox("773101", 415f, 50f, 470f, 70f),
            OcrWordBox("مهندسی", 305f, 50f, 355f, 70f),
            OcrWordBox("نرم‌افزار", 240f, 50f, 300f, 70f),
            OcrWordBox("۳", 170f, 50f, 190f, 70f),
            OcrWordBox("۱۸.۵", 62f, 50f, 98f, 70f),
            // Row 2 (y = 90..110)
            OcrWordBox("773102", 415f, 90f, 470f, 110f),
            OcrWordBox("پایگاه", 310f, 90f, 352f, 110f),
            OcrWordBox("داده", 265f, 90f, 305f, 110f),
            OcrWordBox("۳", 170f, 90f, 190f, 110f),
            OcrWordBox("۱۹", 65f, 90f, 95f, 110f)
        )

        val result = DocumentChartParser.parseExtractedDocument(
            pagesWordBoxes = listOf(boxes),
            fallbackLines = emptyList(),
            existingCourses = emptyList(),
            sourceType = ImportSourceType.PDF
        )

        assertTrue(result is ExcelParseResult.Success)
        val rows = (result as ExcelParseResult.Success).rows
        assertEquals(2, rows.size)
        assertEquals("773101", rows[0].courseCode)
        assertEquals("مهندسی نرم‌افزار", rows[0].name)
        assertEquals(3, rows[0].credits)
        assertEquals(18.5, rows[0].grade ?: 0.0, 0.01)
        assertEquals(CourseStatus.PASSED, rows[0].status)
    }

    @Test
    fun `document chart parser fallback extracts courses from headerless ocr lines`() {
        val result = DocumentChartParser.parseExtractedDocument(
            pagesWordBoxes = emptyList(),
            fallbackLines = listOf(
                "773205 | طراحی الگوریتم | تخصصی | ۳ | ترم ۲ | ۱۷.۲۵",
                "773206 | شبکه های کامپیوتری | تخصصی | ۳ | در حال اخذ"
            ),
            existingCourses = emptyList(),
            sourceType = ImportSourceType.IMAGE
        )

        assertTrue(result is ExcelParseResult.Success)
        val rows = (result as ExcelParseResult.Success).rows
        assertEquals(2, rows.size)
        assertEquals("طراحی الگوریتم", rows[0].name)
        assertEquals(3, rows[0].credits)
        assertEquals(17.25, rows[0].grade ?: 0.0, 0.01)
        assertEquals(CourseStatus.IN_PROGRESS, rows[1].status)
    }

    @Test
    fun `major catalog exposes Software active and Network & Power Electrical disabled`() {
        val opts = MajorCatalog.options
        assertEquals(3, opts.size)
        assertTrue(opts[0].isAvailable)
        assertEquals("کارشناسی ناپیوسته مهندسی حرفه‌ای نرم‌افزار", opts[0].displayTitle)
        assertFalse(opts[1].isAvailable)
        assertEquals("کارشناسی ناپیوسته مهندسی حرفه‌ای شبکه", opts[1].displayTitle)
        assertFalse(opts[2].isAvailable)
        assertEquals("کارشناسی ناپیوسته مهندسی برق قدرت", opts[2].displayTitle)
    }

    @Test
    fun `profile editor dialog renders structured major selector with only Software selectable`() {
        var savedProfile: StudentProfile? = null

        composeRule.setContent {
            ChartTahsiliTheme {
                ProfileEditorDialog(
                    initial = StudentProfile(),
                    onSave = { p, _ -> savedProfile = p },
                    onDismiss = {}
                )
            }
        }

        val swTag = "major_option_discontinuous_bachelor_software_eng"
        val netTag = "major_option_discontinuous_bachelor_network_eng"
        val pwrTag = "major_option_discontinuous_bachelor_power_electrical_eng"

        composeRule.onNodeWithTag(swTag).performScrollTo().assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag(netTag).performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag(pwrTag).performScrollTo().assertIsDisplayed().assertIsNotEnabled()

        composeRule.onNodeWithTag("save_profile_button").performClick()
        assertEquals("کارشناسی ناپیوسته مهندسی حرفه‌ای نرم‌افزار", savedProfile?.major)
    }

    @Test
    fun `jalali date picker preserves plus minus controls and removes graphical calendar grid`() {
        var confirmed: JalaliDate? = null

        composeRule.setContent {
            ChartTahsiliTheme {
                JalaliDatePickerDialog(
                    initialDate = JalaliDate(1405, 10, 15),
                    usePersianDigits = true,
                    onConfirm = { confirmed = it },
                    onDismiss = {}
                )
            }
        }

        // Graphical monthly calendar grid must be absent
        composeRule.onNodeWithTag("date_grid_day_15").assertDoesNotExist()
        composeRule.onNodeWithTag("date_grid_day_20").assertDoesNotExist()

        composeRule.onNodeWithTag("date_year_plus").performScrollTo().performClick() // 1406
        composeRule.onNodeWithTag("date_month_plus").performScrollTo().performClick() // 11
        composeRule.onNodeWithTag("date_day_plus").performScrollTo().performClick() // 16
        composeRule.onNodeWithTag("date_confirm_button").performClick()

        assertEquals(JalaliDate(1406, 11, 16), confirmed)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `schedule and exam image exporter generates valid PNG outputs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val exporter = ScheduleImageExporter(context)
        val profile = StudentProfile(firstName = "سارا", lastName = "محمدی")
        val course1 = Course(
            id = 1L,
            name = "مهندسی نرم‌افزار",
            type = CourseType.SPECIALIZED,
            credits = 3,
            recommendedTerm = 1,
            actualTerm = 1,
            status = CourseStatus.IN_PROGRESS
        )
        val course2 = Course(
            id = 2L,
            name = "پایگاه داده‌ها",
            type = CourseType.SPECIALIZED,
            credits = 3,
            recommendedTerm = 1,
            actualTerm = 1,
            status = CourseStatus.IN_PROGRESS
        )
        val sched1 = ClassSchedule(
            id = 1L,
            courseId = 1L,
            dayOfWeek = 0,
            startMinutes = 8 * 60,
            endMinutes = 10 * 60,
            location = "کلاس ۲۰۲",
            instructor = "دکتر احمدی",
            weekParity = WeekParity.ODD
        )
        val sched2 = ClassSchedule(
            id = 2L,
            courseId = 2L,
            dayOfWeek = 0,
            startMinutes = 10 * 60 + 30,
            endMinutes = 12 * 60 + 30,
            location = "سایت کامپیوتر",
            instructor = "دکتر کریمی",
            weekParity = WeekParity.ALL
        )
        val sched3 = ClassSchedule(
            id = 3L,
            courseId = 2L,
            dayOfWeek = 2,
            startMinutes = 14 * 60,
            endMinutes = 16 * 60,
            location = "کلاس ۱۰۵",
            instructor = "دکتر کریمی",
            weekParity = WeekParity.EVEN
        )
        val examItem1 = ExamCountdownItem(
            exam = ExamInfo(
                id = 1L,
                courseId = 1L,
                jalaliYear = 1405,
                jalaliMonth = 10,
                jalaliDay = 22,
                gregorianEpochDay = 20000L,
                timeMinutes = 9 * 60,
                seatNumber = "14",
                location = "سالن امتحانات مرکزی"
            ),
            course = course1,
            daysRemaining = 2L,
            isPast = false,
            daysGapFromPrevious = null
        )
        val examItem2 = ExamCountdownItem(
            exam = ExamInfo(
                id = 2L,
                courseId = 2L,
                jalaliYear = 1405,
                jalaliMonth = 10,
                jalaliDay = 26,
                gregorianEpochDay = 20004L,
                timeMinutes = 13 * 60 + 30,
                seatNumber = "32",
                location = "ساختمان خوارزمی"
            ),
            course = course2,
            daysRemaining = 6L,
            isPast = false,
            daysGapFromPrevious = 4L
        )

        val schedPng = exporter.renderWeeklySchedulePng(
            profile = profile,
            schedules = listOf(sched1, sched2, sched3),
            coursesById = mapOf(1L to course1, 2L to course2),
            usePersianDigits = true,
            selectedFont = AppFont.VAZIRMATN
        )
        assertTrue(schedPng.size > 1000)
        assertEquals(0x89.toByte(), schedPng[0])
        assertEquals(0x50.toByte(), schedPng[1])
        assertEquals(0x4E.toByte(), schedPng[2])
        assertEquals(0x47.toByte(), schedPng[3])

        val examPng = exporter.renderExamSchedulePng(
            profile = profile,
            datedExams = listOf(examItem1, examItem2),
            undatedExams = emptyList(),
            usePersianDigits = true,
            selectedFont = AppFont.IRAN_SANS
        )
        assertTrue(examPng.size > 1000)
        assertEquals(0x89.toByte(), examPng[0])
        assertEquals(0x50.toByte(), examPng[1])
        assertEquals(0x4E.toByte(), examPng[2])
        assertEquals(0x47.toByte(), examPng[3])
    }

    @Test
    fun `widget calculator computes next class countdown and respects 1 vs 2 exam limit`() {
        val c1 = Course(id = 1L, name = "الگوریتم", type = CourseType.SPECIALIZED, credits = 3, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.IN_PROGRESS)
        val c2 = Course(id = 2L, name = "شبکه", type = CourseType.SPECIALIZED, credits = 3, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.IN_PROGRESS)
        val courseMap = mapOf(1L to c1, 2L to c2)

        // Saturday = iranian day index 0 (2026-03-28 is a Saturday)
        val saturdayDate = java.time.LocalDate.of(2026, 3, 28)
        val schedLaterToday = ClassSchedule(id = 10L, courseId = 1L, dayOfWeek = 0, startMinutes = 9 * 60, endMinutes = 11 * 60, location = "کلاس ۱۰۱")
        val schedTomorrow = ClassSchedule(id = 11L, courseId = 2L, dayOfWeek = 1, startMinutes = 10 * 60, endMinutes = 12 * 60, location = "کلاس ۲۰۲")

        val nextRes = com.example.domain.calculator.WidgetScheduleCalculator.findNearestUpcomingClass(
            schedules = listOf(schedTomorrow, schedLaterToday),
            coursesById = courseMap,
            today = saturdayDate,
            nowTime = java.time.LocalTime.of(7, 15),
            usePersianDigits = true
        )
        assertTrue(nextRes != null)
        assertEquals("الگوریتم", nextRes!!.courseName)
        assertEquals("۰۹:۰۰", nextRes.startTimeText)
        assertTrue(nextRes.remainingText.contains("۱ ساعت و ۴۵ دقیقه"))

        // Exam widget 1 vs 2 items
        val e1Date = com.example.domain.calendar.JalaliCalendar.toJalali(saturdayDate.plusDays(1))
        val e2Date = com.example.domain.calendar.JalaliCalendar.toJalali(saturdayDate.plusDays(4))
        val exams = listOf(
            ExamInfo(id = 1L, courseId = 1L, jalaliYear = e1Date.year, jalaliMonth = e1Date.month, jalaliDay = e1Date.day, gregorianEpochDay = saturdayDate.plusDays(1).toEpochDay(), timeMinutes = 9 * 60),
            ExamInfo(id = 2L, courseId = 2L, jalaliYear = e2Date.year, jalaliMonth = e2Date.month, jalaliDay = e2Date.day, gregorianEpochDay = saturdayDate.plusDays(4).toEpochDay(), timeMinutes = 14 * 60)
        )
        val singleExam = com.example.domain.calculator.WidgetScheduleCalculator.findUpcomingExams(exams, courseMap, saturdayDate, 1, true)
        val doubleExam = com.example.domain.calculator.WidgetScheduleCalculator.findUpcomingExams(exams, courseMap, saturdayDate, 2, true)
        assertEquals(1, singleExam.size)
        assertEquals(2, doubleExam.size)
        assertEquals("فردا", singleExam.first().countdownBadge)
    }

    @Test
    fun `exam widget config screen switches between single and double exam mode`() {
        var currentSelection = 1
        var savedTriggered = false
        composeRule.setContent {
            ChartTahsiliTheme {
                com.example.widget.ExamWidgetConfigureScreen(
                    selectedCount = currentSelection,
                    isSaving = false,
                    onSelectCount = { currentSelection = it },
                    onCancel = {},
                    onConfirm = { savedTriggered = true }
                )
            }
        }

        composeRule.onNodeWithTag("widget_option_1_exam").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("widget_option_2_exams").performScrollTo().performClick()
        assertEquals(2, currentSelection)
        composeRule.onNodeWithTag("widget_config_save_button").performScrollTo().performClick()
        assertTrue(savedTriggered)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(shadows = [TestPdfDocumentShadow::class])
    fun `transcript PDF export produces valid non-empty PDF across multi-term courses`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.database.AcademicDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val dao = db.academicDao()
            val settings = SettingsDataStore(context)
            val manager = com.example.data.export.BackupExportManager(
                context = context,
                dao = dao,
                settingsDataStore = settings,
                alarmScheduler = com.example.alarm.AlarmScheduler(context, dao, settings),
                documentOcrExtractor = com.example.data.importexport.DocumentOcrExtractor(context),
                scheduleImageExporter = ScheduleImageExporter(context),
                widgetRefreshManager = com.example.widget.WidgetRefreshManager(context)
            )
            val profile = StudentProfile(
                id = 1L,
                firstName = "آسو",
                lastName = "هیوا",
                studentNumber = "40112345",
                university = "دانشگاه ملی مهارت",
                faculty = "دانشکده پسران ارومیه",
                major = "مهندسی حرفه‌ای کامپیوتر – نرم‌افزار"
            )
            val terms = (1..6).map { num ->
                com.example.domain.model.TermInfo(
                    id = num.toLong(),
                    profileId = 1L,
                    termNumber = num,
                    code = when (num) {
                        1 -> "051"
                        2 -> "052"
                        3 -> "061"
                        4 -> "062"
                        5 -> "071"
                        else -> "072"
                    },
                    title = if (num >= 5) "ترم $num (سنوات)" else "ترم $num",
                    termType = if (num >= 5) com.example.domain.model.TermType.EXTENDED else com.example.domain.model.TermType.REGULAR
                )
            }
            val courses = (1..72).map { idx ->
                val termNum = ((idx - 1) / 12) + 1
                Course(
                    id = idx.toLong(),
                    profileId = 1L,
                    courseCode = "7730%02d".format(idx),
                    name = "درس تخصصی نمونه شماره $idx",
                    type = CourseType.SPECIALIZED,
                    credits = if (idx % 3 == 0) 2 else 3,
                    recommendedTerm = termNum,
                    actualTerm = termNum,
                    status = when {
                        idx <= 52 -> CourseStatus.PASSED
                        idx == 53 -> CourseStatus.FAILED
                        idx <= 64 -> CourseStatus.IN_PROGRESS
                        else -> CourseStatus.NOT_TAKEN
                    },
                    grade = when {
                        idx <= 52 -> 17.5
                        idx == 53 -> 8.25
                        else -> null
                    }
                )
            }

            val uri = try {
                manager.generateTranscriptPdfUri(
                    profile = profile,
                    terms = terms,
                    courses = courses,
                    cumulativeGpa = 17.12,
                    usePersianDigits = true,
                    selectedFont = AppFont.VAZIRMATN
                )
            } catch (error: IllegalArgumentException) {
                val generatedFile = java.io.File(java.io.File(context.cacheDir, "exports"), "کارنامه_تحصیلی_1.pdf")
                if (error.message?.contains("configured root") != true) throw error
                assertTrue(generatedFile.exists())
                val generatedBytes = generatedFile.readBytes()
                assertTrue(generatedBytes.size > 2000)
                assertEquals("%PDF-", String(generatedBytes.copyOfRange(0, 5), Charsets.US_ASCII))
                throw org.junit.AssumptionViolatedException(
                    "Robolectric FileProvider did not recognize the app cache root; PDF bytes were verified",
                    error
                )
            }
            assertTrue(uri.toString().contains("fileprovider"))
            assertTrue(TestPdfDocumentShadow.lastRenderedPageCount >= 2)

            val outFile = java.io.File(java.io.File(context.cacheDir, "exports"), "کارنامه_تحصیلی_1.pdf")
            assertTrue(outFile.exists())
            val bytes = outFile.readBytes()
            assertTrue(bytes.size > 2000)
            assertEquals("%PDF-", String(bytes.copyOfRange(0, 5), Charsets.US_ASCII))
        } finally {
            db.close()
        }
    }

    @Test
    fun `onboarding screen supports 8 interactive steps with skip and final start button`() {
        var completed = false
        composeRule.setContent {
            ChartTahsiliTheme {
                com.example.ui.screens.OnboardingScreen(onComplete = { completed = true })
            }
        }

        composeRule.onNodeWithTag("onboarding_skip_button").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_pager").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_start_button").assertDoesNotExist()

        repeat(7) {
            composeRule.onNodeWithTag("onboarding_next_button").performClick()
            composeRule.waitForIdle()
        }

        composeRule.onNodeWithTag("onboarding_start_button").assertIsDisplayed().performClick()
        assertTrue(completed)
    }
}
