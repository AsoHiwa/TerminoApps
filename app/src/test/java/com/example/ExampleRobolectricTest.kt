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

        store.setSelectedFont(AppFont.SAHEL)
        store.setThemeMode(ThemeMode.LIGHT)

        val updated = store.settingsFlow.first()
        assertEquals(AppFont.SAHEL, updated.selectedFont)
        assertEquals(ThemeMode.LIGHT, updated.themeMode)

        store.setSelectedFont(AppFont.SHABNAM)
        assertEquals(AppFont.SHABNAM, store.settingsFlow.first().selectedFont)
    }

    @Test
    fun `theme uses Dark Teal in Light mode, keeps Gold in Dark mode, and maps distinct Persian fonts`() {
        var lightPrimary: androidx.compose.ui.graphics.Color? = null
        var darkPrimary: androidx.compose.ui.graphics.Color? = null
        var darkError: androidx.compose.ui.graphics.Color? = null
        var sahelFamily: androidx.compose.ui.text.font.FontFamily? = null

        composeRule.setContent {
            ChartTahsiliTheme(themeMode = ThemeMode.LIGHT, selectedFont = AppFont.SAHEL) {
                lightPrimary = MaterialTheme.colorScheme.primary
                sahelFamily = MaterialTheme.typography.bodyLarge.fontFamily
            }
            ChartTahsiliTheme(themeMode = ThemeMode.DARK, selectedFont = AppFont.VAZIRMATN) {
                darkPrimary = MaterialTheme.colorScheme.primary
                darkError = MaterialTheme.colorScheme.error
            }
        }

        composeRule.waitForIdle()
        assertEquals(DarkTealLight, lightPrimary)
        assertEquals(RichGoldDark, darkPrimary)
        assertEquals(SoftDeleteRedDark, darkError)
        assertEquals(fontFamilyFor(AppFont.SAHEL), sahelFamily)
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
            assertEquals(5, exams.count { it.gregorianEpochDay != null })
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
