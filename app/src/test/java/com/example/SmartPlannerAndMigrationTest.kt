package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.datastore.preferences.core.preferencesOf
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.database.AcademicDatabase
import com.example.data.local.entity.CourseEntity
import com.example.domain.excel.ImportSourceType
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.ExamInfo
import com.example.domain.model.StudentProfile
import com.example.domain.model.WeekParity
import com.example.domain.planner.ConflictCheckMode
import com.example.domain.planner.SmartCourseOffering
import com.example.domain.planner.SmartCoursePlanner
import com.example.domain.planner.SmartExamSpec
import com.example.domain.planner.SmartOfferingImportParser
import com.example.domain.planner.SmartOfferingParseResult
import com.example.domain.planner.SmartPlanRequest
import com.example.domain.planner.SmartPlanResult
import com.example.domain.planner.SmartSessionSpec
import com.example.ui.screens.SmartCourseSelectionScreen
import com.example.ui.theme.ChartTahsiliTheme
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.SmartPlannerUiState
import com.example.widget.ExamWidgetConfigureScreen
import com.example.widget.UpcomingClassWidgetConfigureScreen
import com.example.widget.WidgetAppearancePrefs
import com.example.widget.WidgetFontSizeLevel
import com.example.widget.WidgetVisualRenderer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartPlannerAndMigrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `smart planner separates EXAM_ONLY CLASS_ONLY and CLASS_AND_EXAM conflict modes`() {
        val c1 = SmartCourseOffering(
            id = "o1",
            courseName = "هوش مصنوعی",
            credits = 3,
            sessions = listOf(SmartSessionSpec(dayOfWeek = 0, startMinutes = 8 * 60, endMinutes = 10 * 60)),
            exam = SmartExamSpec(jalaliYear = 1405, jalaliMonth = 10, jalaliDay = 20, timeMinutes = 9 * 60)
        )
        // Overlaps CLASS time with c1, different exam day
        val c2ClassClash = SmartCourseOffering(
            id = "o2",
            courseName = "پایگاه داده",
            credits = 3,
            sessions = listOf(SmartSessionSpec(dayOfWeek = 0, startMinutes = 9 * 60, endMinutes = 11 * 60)),
            exam = SmartExamSpec(jalaliYear = 1405, jalaliMonth = 10, jalaliDay = 24, timeMinutes = 9 * 60)
        )
        // Overlaps EXAM time with c1, different class day
        val c3ExamClash = SmartCourseOffering(
            id = "o3",
            courseName = "شبکه‌های کامپیوتری",
            credits = 3,
            sessions = listOf(SmartSessionSpec(dayOfWeek = 2, startMinutes = 10 * 60, endMinutes = 12 * 60)),
            exam = SmartExamSpec(jalaliYear = 1405, jalaliMonth = 10, jalaliDay = 20, timeMinutes = 10 * 60)
        )

        val examOnlyRes = SmartCoursePlanner.generatePlans(
            SmartPlanRequest(
                candidates = listOf(c1, c2ClassClash),
                minCredits = 6,
                maxCredits = 6,
                mode = ConflictCheckMode.EXAM_ONLY
            )
        )
        assertTrue("EXAM_ONLY should allow class overlap when exam differs", examOnlyRes is SmartPlanResult.Success)

        val classOnlyRes = SmartCoursePlanner.generatePlans(
            SmartPlanRequest(
                candidates = listOf(c1, c3ExamClash),
                minCredits = 6,
                maxCredits = 6,
                mode = ConflictCheckMode.CLASS_ONLY
            )
        )
        assertTrue("CLASS_ONLY should allow exam overlap when classes differ", classOnlyRes is SmartPlanResult.Success)

        val strictRes = SmartCoursePlanner.generatePlans(
            SmartPlanRequest(
                candidates = listOf(c1, c2ClassClash, c3ExamClash),
                minCredits = 9,
                maxCredits = 9,
                mode = ConflictCheckMode.CLASS_AND_EXAM
            )
        )
        assertTrue(strictRes is SmartPlanResult.EmptyOrImpossible)
        val fail = strictRes as SmartPlanResult.EmptyOrImpossible
        assertTrue(fail.conflictPairs.isNotEmpty())
        assertTrue(fail.reasons.isNotEmpty())
    }

    @Test
    fun `smart planner enforces prerequisites switches sections and ranks fewer attendance days first`() {
        val passedCourse = Course(
            id = 100L,
            name = "مبانی برنامه‌سازی",
            type = CourseType.BASIC,
            credits = 3,
            recommendedTerm = 1,
            actualTerm = 1,
            status = CourseStatus.PASSED,
            grade = 18.0
        )

        val advancedBlocked = SmartCourseOffering(
            id = "adv",
            courseName = "طراحی کامپایلر",
            credits = 3,
            prerequisites = listOf("ساختمان داده‌ها"), // Not passed!
            sessions = listOf(SmartSessionSpec(dayOfWeek = 0, startMinutes = 8 * 60, endMinutes = 10 * 60))
        )

        // Two sections of "ساختمان داده‌ها" (prereq met): section A on Sat 08-10 (same day), section B on Wed 14-16 (extra day)
        val dsSecA = SmartCourseOffering(
            id = "ds_a",
            courseName = "ساختمان داده‌ها",
            credits = 3,
            prerequisites = listOf("مبانی برنامه‌سازی"),
            sessions = listOf(SmartSessionSpec(dayOfWeek = 0, startMinutes = 8 * 60, endMinutes = 10 * 60)),
            exam = SmartExamSpec(1405, 10, 21, timeMinutes = 9 * 60)
        )
        val dsSecB = SmartCourseOffering(
            id = "ds_b",
            courseName = "ساختمان داده‌ها",
            credits = 3,
            prerequisites = listOf("مبانی برنامه‌سازی"),
            sessions = listOf(SmartSessionSpec(dayOfWeek = 4, startMinutes = 14 * 60, endMinutes = 16 * 60)),
            exam = SmartExamSpec(1405, 10, 21, timeMinutes = 9 * 60)
        )
        val algo = SmartCourseOffering(
            id = "algo",
            courseName = "طراحی الگوریتم",
            credits = 3,
            sessions = listOf(SmartSessionSpec(dayOfWeek = 0, startMinutes = 10 * 60, endMinutes = 12 * 60)),
            exam = SmartExamSpec(1405, 10, 25, timeMinutes = 9 * 60)
        )

        val res = SmartCoursePlanner.generatePlans(
            SmartPlanRequest(
                candidates = listOf(advancedBlocked, dsSecA, dsSecB, algo),
                minCredits = 6,
                maxCredits = 9,
                mode = ConflictCheckMode.CLASS_AND_EXAM,
                passedCourses = listOf(passedCourse),
                enforcePrerequisites = true
            )
        )
        assertTrue(res is SmartPlanResult.Success)
        val success = res as SmartPlanResult.Success
        assertEquals(1, success.blockedByPrerequisites.size)
        assertEquals("طراحی کامپایلر", success.blockedByPrerequisites.first().courseName)

        val bestPlan = success.plans.first()
        // Should pick ds_a + algo (1 attendance day, 0 idle gap), never both ds_a and ds_b
        assertEquals(1, bestPlan.attendanceDays)
        assertEquals(0, bestPlan.totalIdleGapMinutes)
        assertEquals(6, bestPlan.totalCredits)
        assertTrue(bestPlan.offerings.any { it.id == "ds_a" })
        assertFalse(bestPlan.offerings.any { it.id == "ds_b" })

        // Disabling prerequisite enforcement makes compiler eligible
        val relaxedRes = SmartCoursePlanner.generatePlans(
            SmartPlanRequest(
                candidates = listOf(advancedBlocked, dsSecB),
                minCredits = 6,
                maxCredits = 6,
                enforcePrerequisites = false
            )
        )
        assertTrue(relaxedRes is SmartPlanResult.Success)
    }

    @Test
    fun `smart planner flags uncertain same-day missing exam time and detects existing DB conflicts`() {
        val (clash, warning) = SmartCoursePlanner.evaluateExamConflict(
            a = SmartExamSpec(1405, 10, 20, timeMinutes = 9 * 60),
            b = SmartExamSpec(1405, 10, 20, timeMinutes = null),
            courseNameA = "ریاضی مهندسی",
            courseNameB = "آمار"
        )
        assertFalse("Missing exam time must warn instead of falsely asserting exact time conflict", clash)
        assertNotNull(warning)

        val dbCourse = Course(
            id = 50L,
            name = "معماری سیستم‌ها",
            type = CourseType.SPECIALIZED,
            credits = 3,
            recommendedTerm = 1,
            actualTerm = 1,
            status = CourseStatus.IN_PROGRESS
        )
        val dbSched = ClassSchedule(
            id = 1L,
            courseId = 50L,
            dayOfWeek = 1,
            startMinutes = 8 * 60,
            endMinutes = 10 * 60,
            weekParity = WeekParity.ALL
        )
        val planOffer = SmartCourseOffering(
            id = "new_1",
            courseName = "گرافیک کامپیوتری",
            credits = 3,
            sessions = listOf(SmartSessionSpec(dayOfWeek = 1, startMinutes = 9 * 60, endMinutes = 11 * 60))
        )
        val plan = com.example.domain.planner.SmartSchedulePlan(
            rank = 1,
            offerings = listOf(planOffer),
            totalCredits = 3,
            attendanceDays = 1,
            activeDayIndices = listOf(1),
            totalWeeklyMinutes = 120,
            totalDailySpanMinutes = 120,
            totalIdleGapMinutes = 0,
            warnings = emptyList(),
            missingInfoCount = 1
        )

        val appendConflicts = SmartCoursePlanner.checkConflictsWithExistingDb(
            plan = plan,
            existingCourses = listOf(dbCourse),
            existingSchedules = listOf(dbSched),
            existingExams = emptyList(),
            replaceActiveTermSchedules = false,
            activeTermNumber = 1
        )
        assertTrue(appendConflicts.isNotEmpty())

        val replaceConflicts = SmartCoursePlanner.checkConflictsWithExistingDb(
            plan = plan,
            existingCourses = listOf(dbCourse),
            existingSchedules = listOf(dbSched),
            existingExams = emptyList(),
            replaceActiveTermSchedules = true,
            activeTermNumber = 1
        )
        assertTrue(replaceConflicts.isEmpty())
    }

    @Test
    fun `smart offering import parser reads structured tables and headerless OCR lines with warnings`() {
        val tableRows = listOf(
            listOf("کد درس", "نام درس", "واحد", "روز", "ساعت کلاس", "تاریخ امتحان", "ساعت امتحان", "پیش نیاز"),
            listOf("77310", "مهندسی نرم‌افزار", "3", "شنبه", "08:00-10:00", "1405/10/20", "09:00", "مبانی برنامه‌سازی"),
            listOf("77311", "هوش مصنوعی", "3", "دوشنبه", "10:00 تا 12:00", "1405/10/25", "", "")
        )
        val structured = SmartOfferingImportParser.parseRows(tableRows, ImportSourceType.EXCEL)
        assertTrue(structured is SmartOfferingParseResult.Success)
        val sRows = (structured as SmartOfferingParseResult.Success).rows
        assertEquals(2, sRows.size)
        assertEquals(0, sRows[0].dayOfWeek)
        assertEquals(8 * 60, sRows[0].startMinutes)
        assertEquals(10 * 60, sRows[0].endMinutes)
        assertEquals(9 * 60, sRows[0].examTimeMinutes)
        assertNotNull("Second row lacks exam time so should emit explicit warning", sRows[1].warningMessage)

        val ocrFallback = SmartOfferingImportParser.parseExtractedDocument(
            pagesWordBoxes = emptyList(),
            fallbackLines = listOf("77320 | پایگاه داده‌ها | ۳ واحد | یکشنبه | 14:00-16:00 | 1405/10/22 10:30"),
            sourceType = ImportSourceType.IMAGE
        )
        assertTrue(ocrFallback is SmartOfferingParseResult.Success)
        val ocrRow = (ocrFallback as SmartOfferingParseResult.Success).rows.first()
        assertEquals("پایگاه داده‌ها", ocrRow.courseName)
        assertEquals(1, ocrRow.dayOfWeek)
        assertEquals(14 * 60, ocrRow.startMinutes)
        assertEquals(10 * 60 + 30, ocrRow.examTimeMinutes)
    }

    @Test
    fun `room MIGRATION_1_2 preserves existing v1 user data without destructive loss`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_${System.nanoTime()}.db"
        context.deleteDatabase(dbName)

        // 1. Create a genuine v1 SQLite database matching v1 schema (no prerequisites column)
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `student_profiles` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `firstName` TEXT NOT NULL, `lastName` TEXT NOT NULL, `studentNumber` TEXT NOT NULL,
                            `university` TEXT NOT NULL, `faculty` TEXT NOT NULL, `major` TEXT NOT NULL,
                            `majorCode` TEXT NOT NULL, `degreeLevel` TEXT NOT NULL, `admissionType` TEXT NOT NULL,
                            `entryTerm` TEXT NOT NULL, `currentTermNumber` INTEGER NOT NULL, `maxCreditsLimit` INTEGER NOT NULL,
                            `personalTargetGpa` REAL NOT NULL, `defaultTargetGpa` REAL NOT NULL,
                            `repeatCoursePolicy` TEXT NOT NULL, `countFailedInRemaining` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `terms` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `profileId` INTEGER NOT NULL,
                            `termNumber` INTEGER NOT NULL, `code` TEXT NOT NULL, `title` TEXT NOT NULL,
                            FOREIGN KEY(`profileId`) REFERENCES `student_profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_terms_profileId` ON `terms` (`profileId`)")
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `courses` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `profileId` INTEGER NOT NULL,
                            `courseCode` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL,
                            `credits` INTEGER NOT NULL, `recommendedTerm` INTEGER NOT NULL, `actualTerm` INTEGER NOT NULL,
                            `status` TEXT NOT NULL, `grade` REAL, `attemptCount` INTEGER NOT NULL,
                            `notes` TEXT NOT NULL, `professor` TEXT NOT NULL,
                            FOREIGN KEY(`profileId`) REFERENCES `student_profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_courses_profileId` ON `courses` (`profileId`)")
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `course_attempts` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `courseId` INTEGER NOT NULL,
                            `profileId` INTEGER NOT NULL, `termNumber` INTEGER NOT NULL, `attemptNumber` INTEGER NOT NULL,
                            `grade` REAL, `status` TEXT NOT NULL, `recordedAtMillis` INTEGER NOT NULL,
                            FOREIGN KEY(`courseId`) REFERENCES `courses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_course_attempts_courseId` ON `course_attempts` (`courseId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_course_attempts_profileId` ON `course_attempts` (`profileId`)")
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `class_schedules` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `profileId` INTEGER NOT NULL,
                            `courseId` INTEGER NOT NULL, `dayOfWeek` INTEGER NOT NULL, `startMinutes` INTEGER NOT NULL,
                            `endMinutes` INTEGER NOT NULL, `location` TEXT NOT NULL, `instructor` TEXT NOT NULL, `weekParity` TEXT NOT NULL,
                            FOREIGN KEY(`courseId`) REFERENCES `courses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_class_schedules_courseId` ON `class_schedules` (`courseId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_class_schedules_profileId` ON `class_schedules` (`profileId`)")
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `exams` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `profileId` INTEGER NOT NULL,
                            `courseId` INTEGER NOT NULL, `jalaliYear` INTEGER, `jalaliMonth` INTEGER, `jalaliDay` INTEGER,
                            `gregorianEpochDay` INTEGER, `timeMinutes` INTEGER, `seatNumber` TEXT NOT NULL,
                            `location` TEXT NOT NULL, `notes` TEXT NOT NULL,
                            FOREIGN KEY(`courseId`) REFERENCES `courses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_exams_courseId` ON `exams` (`courseId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_exams_profileId` ON `exams` (`profileId`)")
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `study_sessions` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `profileId` INTEGER NOT NULL,
                            `courseId` INTEGER, `durationMinutes` INTEGER NOT NULL, `gregorianEpochDay` INTEGER NOT NULL,
                            `notes` TEXT NOT NULL,
                            FOREIGN KEY(`profileId`) REFERENCES `student_profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_sessions_profileId` ON `study_sessions` (`profileId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_sessions_courseId` ON `study_sessions` (`courseId`)")

                    // Seed user records in v1 database
                    db.execSQL(
                        """
                        INSERT INTO `student_profiles` VALUES (
                            1, 'آسو', 'هیوا', '401001', 'دانشگاه ملی مهارت', 'فنی', 'نرم‌افزار',
                            '773', 'کارشناسی', 'روزانه', '051', 2, 20, 18.5, 17.0, 'LATEST_ONLY', 1
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        INSERT INTO `courses` VALUES (
                            10, 1, '77301', 'ساختمان داده‌ها', 'SPECIALIZED', 3, 1, 2, 'PASSED', 19.25, 1, 'عالی', 'دکتر رضایی'
                        )
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val rawHelper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
        rawHelper.writableDatabase.close()
        rawHelper.close()

        // 2. Open with Room v4 via the full migration chain and confirm all v1 records survive intact
        val migratedDb = Room.databaseBuilder(context, AcademicDatabase::class.java, dbName)
            .addMigrations(
                AcademicDatabase.MIGRATION_1_2,
                AcademicDatabase.MIGRATION_2_3,
                AcademicDatabase.MIGRATION_3_4
            )
            .setJournalMode(androidx.room.RoomDatabase.JournalMode.TRUNCATE)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = migratedDb.academicDao()
            val profiles = dao.getAllProfiles()
            assertEquals(1, profiles.size)
            assertEquals("آسو", profiles.first().firstName)

            val courses = dao.getCourses(1L)
            assertEquals(1, courses.size)
            assertEquals("ساختمان داده‌ها", courses.first().name)
            assertEquals(19.25, courses.first().grade ?: 0.0, 0.01)
            assertEquals("", courses.first().prerequisites)

            // Verify writing new course with prerequisites works in v2 schema
            dao.insertCourse(
                CourseEntity(
                    profileId = 1L,
                    name = "طراحی الگوریتم",
                    type = CourseType.SPECIALIZED,
                    credits = 3,
                    recommendedTerm = 2,
                    actualTerm = 2,
                    status = CourseStatus.NOT_TAKEN,
                    prerequisites = "ساختمان داده‌ها"
                )
            )
            assertEquals(2, dao.getCourses(1L).size)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `widget appearance prefs and glass configure screens work end to end`() {
        val prefs = preferencesOf(
            WidgetAppearancePrefs.KEY_FONT_SIZE_LEVEL to WidgetFontSizeLevel.EXTRA_LARGE.code,
            WidgetAppearancePrefs.KEY_BG_OPACITY_PERCENT to 55
        )
        val parsed = WidgetAppearancePrefs.fromPreferences(prefs)
        assertEquals(WidgetFontSizeLevel.EXTRA_LARGE, parsed.fontSizeLevel)
        assertEquals(1.30f, parsed.fontScale, 0.001f)
        assertEquals(55, parsed.bgOpacityPercent)

        val examBg = WidgetVisualRenderer.renderExamGlassBackground(55)
        val classBg = WidgetVisualRenderer.renderClassGlassBackground(75)
        assertTrue(examBg.width > 0 && examBg.height > 0)
        assertTrue(classBg.width > 0 && classBg.height > 0)

        var selectedCount = 3
        var selectedFont = WidgetFontSizeLevel.MEDIUM
        composeRule.setContent {
            ChartTahsiliTheme {
                UpcomingClassWidgetConfigureScreen(
                    displayCount = selectedCount,
                    fontSizeLevel = selectedFont,
                    opacityPercent = 88,
                    isSaving = false,
                    onSelectDisplayCount = { selectedCount = it },
                    onSelectFontSize = { selectedFont = it },
                    onOpacityChange = {},
                    onCancel = {},
                    onConfirm = {}
                )
            }
        }
        composeRule.onNodeWithTag("class_widget_option_1").performScrollTo().performClick()
        assertEquals(1, selectedCount)
        composeRule.onNodeWithTag("widget_font_size_2").performScrollTo().performClick()
        assertEquals(WidgetFontSizeLevel.LARGE, selectedFont)
    }

    @Test
    fun `smart course selection compose screen renders controls and executes plan generation`() {
        val offer = SmartCourseOffering(
            id = "ui_1",
            courseName = "شبکه‌های کامپیوتری",
            credits = 3,
            sessions = listOf(SmartSessionSpec(0, 8 * 60, 10 * 60))
        )
        var generated = false

        composeRule.setContent {
            ChartTahsiliTheme {
                SmartCourseSelectionScreen(
                    uiState = MainUiState(isLoading = false, activeProfile = StudentProfile(firstName = "سارا")),
                    plannerState = SmartPlannerUiState(
                        offerings = listOf(offer),
                        minCredits = 3,
                        maxCredits = 18
                    ),
                    onSyncDefaults = {},
                    onLoadRemainingCourses = {},
                    onUpsertOffering = {},
                    onRemoveOffering = {},
                    onToggleRequired = {},
                    onClearOfferings = {},
                    onMinCreditsChange = {},
                    onMaxCreditsChange = {},
                    onConflictModeChange = {},
                    onEnforcePrerequisitesChange = {},
                    onTargetTermChange = {},
                    onImportExcelBytes = {},
                    onImportPdfBytes = {},
                    onImportImageUri = {},
                    onTogglePreviewRow = {},
                    onUpdatePreviewRow = { _, _ -> },
                    onRemovePreviewRow = {},
                    onConfirmPreviewImport = {},
                    onDismissPreview = {},
                    onDismissImportError = {},
                    onGeneratePlans = { generated = true },
                    onSelectPlan = {},
                    onToggleCompareRank = {},
                    onRequestSavePlan = { _, _ -> },
                    onUpdatePendingReplaceMode = {},
                    onConfirmApplyPlan = {},
                    onDismissPendingSavePlan = {},
                    onShowMessage = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("smart_load_remaining_button").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_course_selection_list")
            .performScrollToNode(hasTestTag("conflict_mode_CLASS_AND_EXAM"))
        composeRule.onNodeWithTag("conflict_mode_CLASS_AND_EXAM").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_course_selection_list")
            .performScrollToNode(hasTestTag("smart_generate_button"))
        composeRule.onNodeWithTag("smart_generate_button").performClick()
        assertTrue(generated)
    }
}
