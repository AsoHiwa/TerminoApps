package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.AlarmScheduler
import com.example.data.export.BackupExportManager
import com.example.data.export.ScheduleImageExporter
import com.example.data.importexport.DocumentOcrExtractor
import com.example.data.local.database.AcademicDatabase
import com.example.data.local.entity.CourseEntity
import com.example.data.local.entity.StudentProfileEntity
import com.example.data.local.entity.TermEntity
import com.example.data.local.entity.toDomain
import com.example.data.local.entity.toEntity
import com.example.data.local.preferences.SettingsDataStore
import com.example.data.repository.AcademicRepository
import com.example.domain.calculator.AcademicCalculator
import com.example.domain.model.AppFont
import com.example.domain.model.Course
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.RepeatCoursePolicy
import com.example.domain.model.StudentProfile
import com.example.domain.model.TermCatalog
import com.example.domain.model.TermInfo
import com.example.domain.model.TermType
import com.example.domain.model.ThemeMode
import com.example.security.PinSecurityManager
import com.example.widget.WidgetRefreshManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TerminoSecurityAndMultiTermTest {

    @Test
    fun `extended terms are gated in DAO and course insertion cannot bypass progression`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AcademicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.academicDao()
            dao.insertProfile(StudentProfileEntity(firstName = "Test"))
            val baseCourses = (1..4).map { term ->
                CourseEntity(
                    profileId = 1L,
                    name = "Course $term",
                    type = CourseType.GENERAL,
                    credits = 1,
                    recommendedTerm = term,
                    actualTerm = term,
                    status = CourseStatus.IN_PROGRESS,
                    attemptCount = 1
                )
            }
            baseCourses.forEach { dao.insertCourse(it) }

            var termFiveRejected = false
            try {
                dao.insertTerm(TermEntity(profileId = 1L, termNumber = 5, code = "071", title = "Term 5"))
            } catch (_: IllegalStateException) {
                termFiveRejected = true
            }
            assertTrue(termFiveRejected)

            var courseInsertRejected = false
            try {
                dao.insertCourse(
                    CourseEntity(
                        profileId = 1L,
                        name = "Bypass",
                        type = CourseType.GENERAL,
                        credits = 1,
                        recommendedTerm = 5,
                        actualTerm = 5,
                        status = CourseStatus.PASSED,
                        attemptCount = 1
                    )
                )
            } catch (_: IllegalStateException) {
                courseInsertRejected = true
            }
            assertTrue(courseInsertRejected)

            dao.getCourses(1L).forEach { dao.updateCourse(it.copy(status = CourseStatus.PASSED, grade = 12.0)) }
            dao.insertTerm(TermEntity(profileId = 1L, termNumber = 5, code = "071", title = "Term 5"))

            var termSixRejected = false
            try {
                dao.insertTerm(TermEntity(profileId = 1L, termNumber = 6, code = "072", title = "Term 6"))
            } catch (_: IllegalStateException) {
                termSixRejected = true
            }
            assertTrue(termSixRejected)

            dao.insertCourse(
                CourseEntity(
                    profileId = 1L,
                    name = "Term 5 completion",
                    type = CourseType.GENERAL,
                    credits = 1,
                    recommendedTerm = 5,
                    actualTerm = 5,
                    status = CourseStatus.PASSED,
                    grade = 12.0,
                    attemptCount = 1
                )
            )
            dao.insertTerm(TermEntity(profileId = 1L, termNumber = 6, code = "072", title = "Term 6"))
            assertEquals(listOf(5, 6), dao.getTerms(1L).map { it.termNumber })
        } finally {
            db.close()
        }
    }

    @Test
    fun `PinSecurityManager hashes with unique random salt and verifies in constant time`() {
        val rec1 = PinSecurityManager.hashPin("4829")
        val rec2 = PinSecurityManager.hashPin("4829")

        assertNotEquals("Salts must be unique per hash", rec1.saltBase64, rec2.saltBase64)
        assertNotEquals("Hashes must differ with unique salts", rec1.hashBase64, rec2.hashBase64)
        assertFalse("Hash must never equal plaintext PIN", rec1.hashBase64.contains("4829"))
        assertEquals(PinSecurityManager.DEFAULT_ITERATIONS, rec1.iterations)

        assertTrue(PinSecurityManager.verifyPin("4829", rec1.hashBase64, rec1.saltBase64, rec1.iterations))
        assertTrue(PinSecurityManager.verifyPin("4829", rec2.hashBase64, rec2.saltBase64, rec2.iterations))
        assertFalse(PinSecurityManager.verifyPin("4828", rec1.hashBase64, rec1.saltBase64, rec1.iterations))
        assertFalse(PinSecurityManager.verifyPin("", rec1.hashBase64, rec1.saltBase64, rec1.iterations))
    }

    @Test
    fun `SettingsDataStore stores salted PBKDF2 hash and migrates legacy plaintext PIN only on valid unlock`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)

        // 1. Setting a new PIN saves hash + salt and leaves zero plaintext
        store.setAppLockPin("1937")
        assertTrue(store.settingsFlow.first().hasAppLockPin)
        assertEquals(4, store.settingsFlow.first().appLockPinLength)
        val (legacy1, hash1, salt1) = store.inspectPinStorageForTest()
        assertNull(legacy1)
        assertNotNull(hash1)
        assertNotNull(salt1)
        assertFalse(hash1!!.contains("1937"))
        assertTrue(store.verifyAndMigrateAppLockPin("1937"))
        assertFalse(store.verifyAndMigrateAppLockPin("0000"))

        // 2. Seed legacy plaintext PIN (simulating upgrade from older app version)
        store.seedLegacyPlaintextPinForTest("2468")
        assertTrue(store.settingsFlow.first().hasAppLockPin)

        // Wrong PIN must fail AND must not corrupt or remove legacy key
        assertFalse(store.verifyAndMigrateAppLockPin("9999"))
        val (legacyAfterWrong, hashAfterWrong, _) = store.inspectPinStorageForTest()
        assertEquals("2468", legacyAfterWrong)
        assertNull(hashAfterWrong)

        // Valid unlock verifies and atomically migrates to PBKDF2 hash + removes legacy plaintext key
        assertTrue(store.verifyAndMigrateAppLockPin("2468"))
        val (legacyAfterOk, hashAfterOk, saltAfterOk) = store.inspectPinStorageForTest()
        assertNull(legacyAfterOk)
        assertNotNull(hashAfterOk)
        assertNotNull(saltAfterOk)

        // Subsequent unlocks continue working using migrated hash
        assertTrue(store.verifyAndMigrateAppLockPin("2468"))
        assertFalse(store.verifyAndMigrateAppLockPin("1234"))

        // Clearing PIN removes hash, salt, and disables biometric lock
        store.setBiometricLockEnabled(true)
        store.setAppLockPin(null)
        val clearedSettings = store.settingsFlow.first()
        assertFalse(clearedSettings.hasAppLockPin)
        assertFalse(clearedSettings.biometricLockEnabled)
    }

    @Test
    fun `Room MIGRATION_2_3 preserves v2 data and supports EXTENDED and SUMMER terms`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_v2_v3_${System.nanoTime()}.db"
        context.deleteDatabase(dbName)

        // Create genuine v2 SQLite database (has prerequisites, lacks terms.termType)
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(2) {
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
                            `notes` TEXT NOT NULL, `professor` TEXT NOT NULL, `prerequisites` TEXT NOT NULL DEFAULT '',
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

                    db.execSQL(
                        """
                        INSERT INTO `student_profiles` VALUES (
                            1, 'مریم', 'اکبری', '401999', 'دانشگاه ملی مهارت', 'فنی', 'نرم‌افزار',
                            '773', 'کارشناسی ناپیوسته', 'روزانه', '051', 4, 20, 18.0, 17.0, 'LATEST_ONLY', 1
                        )
                        """.trimIndent()
                    )
                    db.execSQL("INSERT INTO `terms` VALUES (1, 1, 1, '051', '۰۵۱ – پاییز ۱۴۰۵')")
                    db.execSQL(
                        """
                        INSERT INTO `courses` VALUES (
                            1, 1, '77301', 'شبکه‌های کامپیوتری', 'SPECIALIZED', 3, 2, 1, 'PASSED', 17.75, 1, '', '', ''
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

        val migratedDb = Room.databaseBuilder(context, AcademicDatabase::class.java, dbName)
            .addMigrations(
                AcademicDatabase.MIGRATION_1_2,
                AcademicDatabase.MIGRATION_2_3,
                AcademicDatabase.MIGRATION_3_4
            )
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = migratedDb.academicDao()
            val terms = dao.getTerms(1L).map { it.toDomain() }
            assertEquals(1, terms.size)
            assertEquals(TermType.REGULAR, terms.first().termType)

            // Complete the missing preceding terms before adding Term 5.
            (2..4).forEach { termNumber ->
                dao.insertCourse(
                    CourseEntity(
                        profileId = 1L,
                        name = "درس ترم $termNumber",
                        type = CourseType.GENERAL,
                        credits = 1,
                        recommendedTerm = termNumber,
                        actualTerm = termNumber,
                        status = CourseStatus.PASSED,
                        grade = 12.0,
                        attemptCount = 1
                    )
                )
            }
            // Add Term 5 (EXTENDED) and Summer term (063)
            dao.insertTerm(TermEntity(profileId = 1L, termNumber = 5, code = "071", title = "۰۷۱ – سنوات اضافه ۱", termType = TermType.EXTENDED))
            dao.insertTerm(TermEntity(profileId = 1L, termNumber = 7, code = "063", title = "۰۶۳ – تابستان ۱۴۰۷", termType = TermType.SUMMER))

            val sorted = TermCatalog.sortTerms(dao.getTerms(1L).map { it.toDomain() })
            assertEquals(listOf(TermType.REGULAR, TermType.SUMMER, TermType.EXTENDED), sorted.map { it.termType })
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `SAF JSON backup export validate restore and corrupted file rejection preserve DB and exclude PIN secrets`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AcademicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.academicDao()
            val settings = SettingsDataStore(context)
            settings.setAppLockPin("7531")
            settings.setThemeMode(ThemeMode.LIGHT)
            settings.setSelectedFont(AppFont.IRAN_SANS)

            val pid = dao.insertProfile(
                StudentProfileEntity(
                    firstName = "آرش",
                    lastName = "کاظمی",
                    studentNumber = "402100",
                    university = "دانشگاه ملی مهارت",
                    faculty = "ارومیه",
                    major = "نرم‌افزار",
                    majorCode = "773",
                    degreeLevel = "کارشناسی ناپیوسته",
                    admissionType = "روزانه",
                    entryTerm = "051",
                    currentTermNumber = 5,
                    maxCreditsLimit = 20,
                    personalTargetGpa = 18.5,
                    defaultTargetGpa = 17.0,
                    repeatCoursePolicy = RepeatCoursePolicy.LATEST_ONLY,
                    countFailedInRemaining = true
                )
            )
            dao.insertTerms(
                listOf(
                    TermEntity(profileId = pid, termNumber = 1, code = "051", title = "۰۵۱", termType = TermType.REGULAR),
                    TermEntity(profileId = pid, termNumber = 2, code = "052", title = "۰۵۲", termType = TermType.REGULAR),
                    TermEntity(profileId = pid, termNumber = 3, code = "053", title = "۰۵۳", termType = TermType.REGULAR),
                    TermEntity(profileId = pid, termNumber = 4, code = "054", title = "۰۵۴", termType = TermType.REGULAR),
                    TermEntity(profileId = pid, termNumber = 5, code = "071", title = "سنوات ۱", termType = TermType.EXTENDED),
                    TermEntity(profileId = pid, termNumber = 7, code = "063", title = "تابستان", termType = TermType.SUMMER)
                )
            )
            (1..4).forEach { termNumber ->
                dao.insertCourse(
                    CourseEntity(
                        profileId = pid,
                        name = "درس ترم $termNumber",
                        type = CourseType.GENERAL,
                        credits = 1,
                        recommendedTerm = termNumber,
                        actualTerm = termNumber,
                        status = CourseStatus.PASSED,
                        grade = 12.0,
                        attemptCount = 1
                    )
                )
            }
            dao.insertCourse(
                CourseEntity(
                    profileId = pid,
                    courseCode = "77388",
                    name = "پروژه پایانی",
                    type = CourseType.SPECIALIZED,
                    credits = 3,
                    recommendedTerm = 4,
                    actualTerm = 5,
                    status = CourseStatus.PASSED,
                    grade = 19.0
                )
            )

            val manager = BackupExportManager(
                context = context,
                dao = dao,
                settingsDataStore = settings,
                alarmScheduler = AlarmScheduler(context, dao, settings),
                documentOcrExtractor = DocumentOcrExtractor(context),
                scheduleImageExporter = ScheduleImageExporter(context),
                widgetRefreshManager = WidgetRefreshManager(context)
            )

            // Export via SAF Uri backed by a local file
            val backupFile = File(context.cacheDir, "saf_test_backup.json")
            backupFile.delete()
            val saveRes = manager.saveJsonBackupToUri(Uri.fromFile(backupFile))
            assertTrue(saveRes.isSuccess)
            val savedJson = backupFile.readText(Charsets.UTF_8)
            assertFalse("PIN plaintext must never be exported", savedJson.contains("7531"))
            assertFalse("PIN hash must never be exported", savedJson.contains("appLockPinHash"))

            // Corrupt backup must fail validation WITHOUT modifying DB
            val corruptRes = manager.restoreJsonBackup("{ invalid json !!!")
            assertTrue(corruptRes.isFailure)
            assertEquals("آرش", dao.getAllProfiles().first().firstName)

            val badGradeRes = manager.restoreJsonBackup(savedJson.replace("19.0", "29.0"))
            assertTrue(badGradeRes.isFailure)
            assertEquals("آرش", dao.getAllProfiles().first().firstName)

            // Wipe & restore from real saved SAF file
            dao.deleteAllProfiles()
            assertTrue(dao.getAllProfiles().isEmpty())
            val restoreRes = manager.restoreJsonBackup(backupFile.readText(Charsets.UTF_8))
            assertTrue(restoreRes.exceptionOrNull()?.message ?: "Restore failed", restoreRes.isSuccess)
            val restoredProfiles = dao.getAllProfiles()
            assertEquals(1, restoredProfiles.size)
            assertEquals("آرش", restoredProfiles.first().firstName)
            assertEquals(5, restoredProfiles.first().currentTermNumber)

            val restoredTerms = dao.getTerms(restoredProfiles.first().id)
            assertTrue(restoredTerms.any { it.termType == TermType.EXTENDED && it.termNumber == 5 })
            assertTrue(restoredTerms.any { it.termType == TermType.SUMMER && it.termNumber == 7 })
            val restoredCourses = dao.getCourses(restoredProfiles.first().id)
            assertEquals(5, restoredCourses.size)
            assertTrue(restoredCourses.any { it.actualTerm == 5 })

            // Verify legacy "SAHEL" font and "EMERALD" theme names migrate gracefully
            val legacyFontJson = savedJson
                .replace("\"IRAN_SANS\"", "\"SAHEL\"")
                .replace("\"LIGHT\"", "\"EMERALD\"")
            assertTrue(manager.restoreJsonBackup(legacyFontJson).isSuccess)
            assertEquals(AppFont.VAZIRMATN, settings.settingsFlow.first().selectedFont)
            assertEquals(ThemeMode.CREAMY, settings.settingsFlow.first().themeMode)
        } finally {
            db.close()
        }
    }

    @Test
    fun `AcademicCalculator computes GPA across terms 5, 6 and Summer and deleteCurrentProfileCurriculum spares other profiles`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AcademicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.academicDao()
            val settings = SettingsDataStore(context)
            val repo = AcademicRepository(
                dao = dao,
                settingsDataStore = settings,
                alarmScheduler = AlarmScheduler(context, dao, settings),
                widgetRefreshManager = WidgetRefreshManager(context)
            )

            val p1 = dao.insertProfile(StudentProfile(firstName = "کاربر ۱", currentTermNumber = 5).toEntity())
            val p2 = dao.insertProfile(StudentProfile(firstName = "کاربر ۲", currentTermNumber = 2).toEntity())

            val t1 = TermInfo(id = 1, profileId = p1, termNumber = 1, code = "051", title = "۰۵۱", termType = TermType.REGULAR)
            val t5 = TermInfo(id = 2, profileId = p1, termNumber = 5, code = "071", title = "۰۷۱", termType = TermType.EXTENDED)
            val t6 = TermInfo(id = 3, profileId = p1, termNumber = 6, code = "072", title = "۰۷۲", termType = TermType.EXTENDED)
            val tSum = TermInfo(id = 4, profileId = p1, termNumber = 7, code = "063", title = "۰۶۳", termType = TermType.SUMMER)
            dao.insertTerms(listOf(t1, t5, t6, tSum).map { it.copy(id = 0).toEntity() })

            val c1 = Course(profileId = p1, name = "درس ۱", type = CourseType.GENERAL, credits = 2, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.PASSED, grade = 16.0)
            val c5 = Course(profileId = p1, name = "درس ترم ۵", type = CourseType.SPECIALIZED, credits = 3, recommendedTerm = 4, actualTerm = 5, status = CourseStatus.PASSED, grade = 18.0)
            val c6 = Course(profileId = p1, name = "درس ترم ۶", type = CourseType.SPECIALIZED, credits = 3, recommendedTerm = 4, actualTerm = 6, status = CourseStatus.PASSED, grade = 19.0)
            val cSum = Course(profileId = p1, name = "درس تابستان", type = CourseType.BASIC, credits = 2, recommendedTerm = 2, actualTerm = 7, status = CourseStatus.PASSED, grade = 20.0)
            dao.insertCourse(c1.toEntity())
            dao.insertCourse(c5.toEntity())
            dao.insertCourse(c6.toEntity())
            dao.insertCourse(cSum.toEntity())

            // Profile 2 also has a course
            dao.insertCourse(Course(profileId = p2, name = "درس کاربر ۲", type = CourseType.BASIC, credits = 3, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.PASSED, grade = 15.0).toEntity())

            val summary = AcademicCalculator.buildDashboardSummary(
                profile = dao.getProfileById(p1)!!.toDomain(),
                courses = dao.getCourses(p1).map { it.toDomain() },
                attempts = emptyList(),
                exams = emptyList(),
                todayEpochDay = java.time.LocalDate.now().toEpochDay(),
                terms = dao.getTerms(p1).map { it.toDomain() }
            )

            assertEquals(10, summary.passedCredits)
            assertTrue(summary.allTermStats.size >= 4)
            assertEquals(18.0, summary.allTermStats.first { it.termNumber == 5 }.gpa ?: 0.0, 0.01)
            assertEquals(19.0, summary.allTermStats.first { it.termNumber == 6 }.gpa ?: 0.0, 0.01)
            assertEquals(20.0, summary.allTermStats.first { it.termNumber == 7 }.gpa ?: 0.0, 0.01)
            // Expected weighted avg: (2*16 + 3*18 + 3*19 + 2*20) / 10 = 183 / 10 = 18.3
            assertEquals(18.3, summary.cumulativeGpa ?: 0.0, 0.01)

            // Delete ONLY Profile 1's curriculum
            repo.deleteCurrentProfileCurriculum(p1)
            assertTrue("Profile 1 courses must be deleted", dao.getCourses(p1).isEmpty())
            assertEquals(1, dao.getTerms(p1).size) // Extended/summer > 4 wiped, regular term preserved
            assertEquals(1, dao.getProfileById(p1)!!.currentTermNumber)

            // Profile 2 must be completely intact
            assertEquals(1, dao.getCourses(p2).size)
            assertEquals("درس کاربر ۲", dao.getCourses(p2).first().name)
        } finally {
            db.close()
        }
    }
}
