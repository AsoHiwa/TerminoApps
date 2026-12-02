package com.example

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.database.AcademicDatabase
import com.example.data.local.entity.toDomain
import com.example.data.local.preferences.SettingsDataStore
import com.example.data.local.seed.SeedData
import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.model.AppFont
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.ExamInfo
import com.example.domain.model.StudentProfile
import com.example.domain.model.ThemeMode
import java.time.LocalDate
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.theme.ChartTahsiliTheme
import com.example.ui.theme.DarkTealLight
import com.example.ui.theme.RichGoldDark
import com.example.ui.theme.SoftDeleteRedDark
import com.example.ui.theme.fontFamilyFor
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = "fa")
    fun `read Persian app name Termino from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ترمینو", appName)
    }

    @Test
    @Config(qualifiers = "en")
    fun `read English app name Termino from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Termino", appName)
    }

    @Test
    fun `settings datastore defaults to Dark mode and persists font and theme selections`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)

        val initial = store.settingsFlow.first()
        assertEquals(ThemeMode.DARK, initial.themeMode)
        assertEquals(AppFont.VAZIRMATN, initial.selectedFont)

        store.setSelectedFont(AppFont.IRAN_SANS)
        store.setThemeMode(ThemeMode.LIGHT)

        val updated = store.settingsFlow.first()
        assertEquals(AppFont.IRAN_SANS, updated.selectedFont)
        assertEquals(ThemeMode.LIGHT, updated.themeMode)

        store.setSelectedFont(AppFont.AVINY)
        assertEquals(AppFont.AVINY, store.settingsFlow.first().selectedFont)

        store.setSelectedFont(AppFont.KOODK)
        assertEquals(AppFont.KOODK, store.settingsFlow.first().selectedFont)

        store.setSelectedFont(AppFont.MANELI)
        assertEquals(AppFont.MANELI, store.settingsFlow.first().selectedFont)

        store.setThemeMode(ThemeMode.OCEAN)
        assertEquals(ThemeMode.OCEAN, store.settingsFlow.first().themeMode)

        store.setThemeMode(ThemeMode.CREAMY)
        assertEquals(ThemeMode.CREAMY, store.settingsFlow.first().themeMode)

        assertEquals(ThemeMode.CREAMY, ThemeMode.fromStoredName("EMERALD"))
        assertTrue(ThemeMode.entries.none { it.name == "EMERALD" })
    }

    @Test
    fun `theme uses Dark Teal in Light mode, keeps Gold in Dark mode, supports Ocean and Creamy, and maps distinct Persian fonts`() {
        var lightPrimary: androidx.compose.ui.graphics.Color? = null
        var darkPrimary: androidx.compose.ui.graphics.Color? = null
        var darkError: androidx.compose.ui.graphics.Color? = null
        var oceanPrimary: androidx.compose.ui.graphics.Color? = null
        var creamyPrimary: androidx.compose.ui.graphics.Color? = null
        var creamyBackground: androidx.compose.ui.graphics.Color? = null
        var iranSansFamily: androidx.compose.ui.text.font.FontFamily? = null
        var maneliFamily: androidx.compose.ui.text.font.FontFamily? = null

        composeRule.setContent {
            ChartTahsiliTheme(themeMode = ThemeMode.LIGHT, selectedFont = AppFont.IRAN_SANS) {
                lightPrimary = MaterialTheme.colorScheme.primary
                iranSansFamily = MaterialTheme.typography.bodyLarge.fontFamily
            }
            ChartTahsiliTheme(themeMode = ThemeMode.DARK, selectedFont = AppFont.VAZIRMATN) {
                darkPrimary = MaterialTheme.colorScheme.primary
                darkError = MaterialTheme.colorScheme.error
            }
            ChartTahsiliTheme(themeMode = ThemeMode.OCEAN, selectedFont = AppFont.AVINY) {
                oceanPrimary = MaterialTheme.colorScheme.primary
            }
            ChartTahsiliTheme(themeMode = ThemeMode.CREAMY, selectedFont = AppFont.MANELI) {
                creamyPrimary = MaterialTheme.colorScheme.primary
                creamyBackground = MaterialTheme.colorScheme.background
                maneliFamily = MaterialTheme.typography.bodyLarge.fontFamily
            }
        }

        composeRule.waitForIdle()
        assertEquals(DarkTealLight, lightPrimary)
        assertEquals(RichGoldDark, darkPrimary)
        assertEquals(SoftDeleteRedDark, darkError)
        assertTrue(oceanPrimary != null && oceanPrimary != darkPrimary)
        assertEquals(com.example.ui.theme.CreamyCrimsonPrimary, creamyPrimary)
        assertEquals(com.example.ui.theme.CreamyBackground, creamyBackground)
        assertEquals(fontFamilyFor(AppFont.IRAN_SANS), iranSansFamily)
        assertEquals(fontFamilyFor(AppFont.MANELI), maneliFamily)
        assertTrue(fontFamilyFor(AppFont.KOODK) != fontFamilyFor(AppFont.VAZIRMATN))
    }

    @Test
    fun `dashboard next exam spotlight and about brand cards render cleanly`() {
        val tomorrow = LocalDate.now().plusDays(1)
        val tomorrowJalali = JalaliCalendar.toJalali(tomorrow)
        val sampleCourse = Course(
            id = 5L,
            profileId = 1L,
            courseCode = "773010",
            name = "هوش مصنوعی",
            type = CourseType.SPECIALIZED,
            credits = 3,
            recommendedTerm = 3,
            actualTerm = 3,
            status = CourseStatus.IN_PROGRESS
        )
        val sampleExam = ExamInfo(
            id = 5L,
            profileId = 1L,
            courseId = 5L,
            jalaliYear = tomorrowJalali.year,
            jalaliMonth = tomorrowJalali.month,
            jalaliDay = tomorrowJalali.day,
            gregorianEpochDay = tomorrow.toEpochDay(),
            timeMinutes = 9 * 60 + 30,
            seatNumber = "۱۲"
        )
        val summary = AcademicCalculator.buildDashboardSummary(
            profile = StudentProfile(),
            courses = listOf(sampleCourse),
            attempts = emptyList(),
            exams = listOf(sampleExam),
            todayEpochDay = LocalDate.now().toEpochDay()
        )

        composeRule.setContent {
            ChartTahsiliTheme(themeMode = ThemeMode.LIGHT) {
                DashboardScreen(
                    state = MainUiState(isLoading = false, dashboardSummary = summary),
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
            .performScrollToNode(hasTestTag("next_exam_card"))
        composeRule.onNodeWithTag("next_exam_card").assertIsDisplayed()
        composeRule.onNodeWithText("هوش مصنوعی").assertIsDisplayed()
        composeRule.onNodeWithText("فوری • فردا").assertIsDisplayed()
    }

    @Test
    fun `about screen renders creator info with Telegram only and omits Instagram and tech stack`() {
        composeRule.setContent {
            ChartTahsiliTheme {
                AboutScreen(onShowMessage = { _, _ -> })
            }
        }

        composeRule.onNodeWithText("Aso Hiwa").assertIsDisplayed()
        composeRule.onNodeWithTag("about_screen_list")
            .performScrollToNode(hasTestTag("about_telegram_button"))
        composeRule.onNodeWithTag("about_telegram_button").assertIsDisplayed()
        composeRule.onNodeWithText("@Aso_Hiwa_Ch").assertIsDisplayed()
        composeRule.onNodeWithTag("about_instagram_button").assertDoesNotExist()
        composeRule.onNodeWithText("ساخته شده با فناوری‌های مدرن اندروید").assertDoesNotExist()
    }

    @Test
    fun `room database preserves schema and seeds 33 courses and 71 credits accurately`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AcademicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.academicDao()
            val profileId = dao.insertProfile(SeedData.defaultProfile())
            dao.insertTerms(SeedData.defaultTerms(profileId))
            for (spec in SeedData.curriculumSpecs) {
                val cid = dao.insertCourse(SeedData.toCourseEntity(spec, profileId))
                SeedData.toScheduleEntity(spec, profileId, cid)?.let { dao.insertSchedule(it) }
                SeedData.toExamEntity(spec, profileId, cid)?.let { dao.insertExam(it) }
            }

            val courses = dao.getCourses(profileId).map { it.toDomain() }
            val schedules = dao.getSchedules(profileId).map { it.toDomain() }
            val exams = dao.getExams(profileId).map { it.toDomain() }

            assertEquals(33, courses.size)
            assertEquals(71, courses.sumOf { it.credits })
            assertEquals(9, schedules.size)
            assertEquals(9, exams.size)
            assertEquals(6, exams.count { it.gregorianEpochDay != null })

            // Verify corrected courses in SeedData
            val andishe = courses.first { it.courseCode == "9103" }
            val andisheSched = schedules.first { it.courseId == andishe.id }
            val andisheExam = exams.first { it.courseId == andishe.id }
            assertEquals(8 * 60 + 30, andisheSched.startMinutes)
            assertEquals(10 * 60, andisheSched.endMinutes)
            assertEquals("سالن اجتماعات (آمفیتئاتر)", andisheSched.location)
            assertEquals(1405, andisheExam.jalaliYear)
            assertEquals(10, andisheExam.jalaliMonth)
            assertEquals(30, andisheExam.jalaliDay)
            assertEquals(8 * 60, andisheExam.timeMinutes)

            val internetEng = courses.first { it.courseCode == "773012" }
            val internetSched = schedules.first { it.courseId == internetEng.id }
            assertEquals(15 * 60, internetSched.startMinutes)
            assertEquals(18 * 60, internetSched.endMinutes)

            val sport1 = courses.first { it.courseCode == "9123" }
            val sportSched = schedules.first { it.courseId == sport1.id }
            assertEquals(8 * 60 + 30, sportSched.startMinutes)
            assertEquals(10 * 60, sportSched.endMinutes)
            assertEquals("سالن ۱", sportSched.location)

            val algo = courses.first { it.courseCode == "773009" }
            val algoSched = schedules.first { it.courseId == algo.id }
            assertEquals(16 * 60, algoSched.startMinutes)
            assertEquals(18 * 60, algoSched.endMinutes)

            assertTrue(
                AcademicCalculator.detectScheduleConflicts(
                    schedules,
                    courses.associate { it.id to it.name }
                ).isEmpty()
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun `curriculum upgrade patch updates existing Software profile in-place idempotently and ignores unrelated profiles`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AcademicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.academicDao()
            // Legacy Software profile with pre-patch times/locations
            val swId = dao.insertProfile(SeedData.defaultProfile())
            val andisheCid = dao.insertCourse(
                com.example.data.local.entity.CourseEntity(
                    profileId = swId,
                    courseCode = "9103",
                    name = "اندیشه اسلامی (۲)",
                    type = CourseType.GENERAL,
                    credits = 2,
                    recommendedTerm = 1,
                    actualTerm = 1,
                    status = CourseStatus.IN_PROGRESS
                )
            )
            dao.insertSchedule(
                com.example.data.local.entity.ClassScheduleEntity(
                    profileId = swId,
                    courseId = andisheCid,
                    dayOfWeek = 0,
                    startMinutes = 8 * 60,
                    endMinutes = 10 * 60,
                    location = "کلاس ۲۰۱",
                    instructor = "امین اسدی"
                )
            )
            dao.insertExam(
                com.example.data.local.entity.ExamEntity(
                    profileId = swId,
                    courseId = andisheCid,
                    jalaliYear = null,
                    jalaliMonth = null,
                    jalaliDay = null,
                    gregorianEpochDay = null,
                    timeMinutes = null
                )
            )

            // Unrelated profile (must remain completely untouched even if course code collides)
            val otherId = dao.insertProfile(
                SeedData.defaultProfile().copy(
                    major = "مهندسی برق قدرت",
                    majorCode = "888"
                )
            )
            val otherCid = dao.insertCourse(
                com.example.data.local.entity.CourseEntity(
                    profileId = otherId,
                    courseCode = "9103",
                    name = "اندیشه اسلامی (۲)",
                    type = CourseType.GENERAL,
                    credits = 2,
                    recommendedTerm = 1,
                    actualTerm = 1,
                    status = CourseStatus.IN_PROGRESS
                )
            )
            dao.insertSchedule(
                com.example.data.local.entity.ClassScheduleEntity(
                    profileId = otherId,
                    courseId = otherCid,
                    dayOfWeek = 2,
                    startMinutes = 11 * 60,
                    endMinutes = 13 * 60,
                    location = "کلاس ۹۹۹",
                    instructor = "استاد تست"
                )
            )

            val firstRun = SeedData.applyCurriculumCorrectionsToExistingProfiles(dao)
            assertTrue(firstRun)

            val patchedSwScheds = dao.getSchedules(swId)
            val patchedSwExams = dao.getExams(swId)
            assertEquals(1, patchedSwScheds.size) // no duplicate row inserted
            assertEquals(8 * 60 + 30, patchedSwScheds[0].startMinutes)
            assertEquals("سالن اجتماعات (آمفیتئاتر)", patchedSwScheds[0].location)
            assertEquals(1, patchedSwExams.size) // no duplicate exam row inserted
            assertEquals(1405, patchedSwExams[0].jalaliYear)
            assertEquals(10, patchedSwExams[0].jalaliMonth)
            assertEquals(30, patchedSwExams[0].jalaliDay)
            assertEquals(8 * 60, patchedSwExams[0].timeMinutes)

            // Verify unrelated profile stayed untouched
            val otherScheds = dao.getSchedules(otherId)
            assertEquals("کلاس ۹۹۹", otherScheds[0].location)
            assertEquals(11 * 60, otherScheds[0].startMinutes)

            // Verify idempotency on second run
            val secondRun = SeedData.applyCurriculumCorrectionsToExistingProfiles(dao)
            assertEquals(false, secondRun)
        } finally {
            db.close()
        }
    }

    @Test
    fun `pin lock screen renders boxed digit cells and unlocks on matching pin`() {
        var unlocked = false
        composeRule.setContent {
            ChartTahsiliTheme {
                AppLockScreen(
                    expectedPin = "2580",
                    biometricEnabled = false,
                    usePersianDigits = false,
                    onRequestBiometric = {},
                    onUnlocked = { unlocked = true }
                )
            }
        }

        // Verify 4 discrete digit boxes exist
        composeRule.onNodeWithTag("pin_box_0").assertIsDisplayed()
        composeRule.onNodeWithTag("pin_box_1").assertIsDisplayed()
        composeRule.onNodeWithTag("pin_box_2").assertIsDisplayed()
        composeRule.onNodeWithTag("pin_box_3").assertIsDisplayed()
        composeRule.onNodeWithTag("pin_box_4").assertDoesNotExist()

        // Enter wrong PIN first
        composeRule.onNodeWithTag("pin_key_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_2").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_3").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_4").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_error_text").performScrollTo().assertIsDisplayed()
        assertEquals(false, unlocked)

        // Clear and enter matching PIN
        composeRule.onNodeWithTag("pin_clear").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_2").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_5").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_8").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_0").performScrollTo().performClick()
        assertEquals(true, unlocked)
    }

    @Test
    fun `schedule screen omits Friday from top day strip and places it inside filters`() {
        val fridaySched = ClassSchedule(
            id = 99L,
            profileId = 1L,
            courseId = 1L,
            dayOfWeek = 6,
            startMinutes = 9 * 60,
            endMinutes = 11 * 60
        )
        composeRule.setContent {
            ChartTahsiliTheme {
                ScheduleScreen(
                    state = MainUiState(isLoading = false, schedules = listOf(fridaySched)),
                    onSaveSchedule = {},
                    onDeleteSchedule = {}
                )
            }
        }

        // Saturday..Thursday chips (0..5) exist in top strip, Friday (6) does NOT
        composeRule.onNodeWithTag("day_chip_0").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_day_strip")
            .performScrollToNode(hasTestTag("day_chip_5"))
        composeRule.onNodeWithTag("day_chip_5").assertIsDisplayed()
        composeRule.onNodeWithTag("day_chip_6").assertDoesNotExist()

        // Friday filter is accessible inside Filters bottom sheet
        composeRule.onNodeWithTag("schedule_filters_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("filter_friday_chip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("filter_friday_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("فقط جمعه ✕").assertIsDisplayed()
    }
}
