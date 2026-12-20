package com.example

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.runtime.mutableStateOf
import androidx.datastore.preferences.core.preferencesOf
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.preferences.SettingsDataStore
import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calculator.ClassDisplayMode
import com.example.domain.calculator.WidgetScheduleCalculator
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.model.AppFont
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.StudentProfile
import com.example.domain.model.TermInfo
import com.example.domain.model.TermType
import com.example.domain.model.WeekParity
import com.example.ui.screens.SectionGuide
import com.example.ui.screens.SectionGuideCatalog
import com.example.ui.screens.SectionGuideDialog
import com.example.ui.screens.SectionGuidesScreen
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.glance.appwidget.SizeMode
import com.example.widget.AcademicProgressWidget
import com.example.widget.AcademicProgressWidgetConfigureScreen
import com.example.widget.ExamCountdownWidget
import com.example.widget.ExamWidgetConfigureScreen
import com.example.widget.UpcomingClassWidget
import com.example.widget.UpcomingClassWidgetConfigureScreen
import com.example.widget.WidgetAppearancePrefs
import com.example.widget.WidgetDataLoader
import com.example.widget.WidgetFontSizeLevel
import com.example.widget.WidgetSizeClass
import com.example.widget.WidgetRefreshScheduler
import com.example.widget.WidgetResponsiveSizes
import com.example.widget.WidgetThemeMode
import com.example.widget.WidgetUpdater
import com.example.widget.WidgetVisualRenderer
import com.example.widget.resolveWidgetSizeClass
import com.example.widget.resolveExamPageWindow
import com.example.widget.stripTextWidthDp
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TerminoWidgetsResponsiveTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `thirty day countdown ring formula and glass bitmap renderers behave accurately`() {
        WidgetVisualRenderer.clearCache()

        assertEquals(0.0f, WidgetVisualRenderer.calculateThirtyDayRingFraction(0L), 0.0001f)
        assertEquals(1f / 30f, WidgetVisualRenderer.calculateThirtyDayRingFraction(1L), 0.0001f)
        assertEquals(0.5f, WidgetVisualRenderer.calculateThirtyDayRingFraction(15L), 0.0001f)
        assertEquals(1.0f, WidgetVisualRenderer.calculateThirtyDayRingFraction(30L), 0.0001f)
        assertEquals(1.0f, WidgetVisualRenderer.calculateThirtyDayRingFraction(45L), 0.0001f)

        val ring0 = WidgetVisualRenderer.buildCountdownRingBitmap(daysRemaining = 0L, px = 140, isDark = true)
        val ring15 = WidgetVisualRenderer.buildCountdownRingBitmap(daysRemaining = 15L, px = 140, isDark = false)
        val progRing = WidgetVisualRenderer.renderProgressRingBitmap(fraction = 0.72f, px = 140, isDark = true)
        val hbar = WidgetVisualRenderer.renderHorizontalProgressBarBitmap(fraction = 0.65f, isDark = false)
        val examLight = WidgetVisualRenderer.renderExamGlassBackground(80, isDark = false)
        val classLight = WidgetVisualRenderer.renderClassGlassBackground(80, isDark = false)
        val progDark = WidgetVisualRenderer.renderProgressGlassBackground(85, isDark = true)
        val progLight = WidgetVisualRenderer.renderProgressGlassBackground(85, isDark = false)

        assertTrue(ring0.width == 140 && ring15.height == 140)
        assertTrue(progRing.width == 140 && hbar.width > 0 && hbar.height > 0)
        assertEquals(320, examLight.width)
        assertEquals(150, examLight.height)
        assertEquals(280, classLight.width)
        assertEquals(190, classLight.height)
        assertEquals(280, progDark.width)
        assertEquals(190, progLight.height)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val fontResIds = listOf(
            R.font.vazirmatn_regular,
            R.font.iranans,
            R.font.aviny,
            R.font.koodk,
            R.font.maneli
        )
        fontResIds.forEach { resId ->
            assertNotNull("Font resource $resId must load", ResourcesCompat.getFont(context, resId))
        }

        val fontBitmaps = AppFont.entries.map { font ->
            WidgetVisualRenderer.renderFontTextBitmap(
                context = context,
                text = "۱۴۰۵/۱۰/۱۹ • ۰۹:۰۰ – ۱۰:۳۰",
                appFont = font,
                textSizeSp = 13f,
                colorArgb = android.graphics.Color.WHITE,
                isBold = font != AppFont.AVINY
            )
        }
        fontBitmaps.forEach { bmp ->
            assertTrue(bmp.width > 8 && bmp.height > 4)
            assertEquals(context.resources.displayMetrics.densityDpi, bmp.density)
        }

        val examGlowRing0 = WidgetVisualRenderer.renderExamRingGlowBitmap(daysRemaining = 0L, px = 180, isDark = true)
        val examGlowRing1 = WidgetVisualRenderer.renderExamRingGlowBitmap(daysRemaining = 1L, px = 180, isDark = false)
        val examGlowRing5 = WidgetVisualRenderer.renderExamRingGlowBitmap(daysRemaining = 5L, px = 180, isDark = true)
        val examGlowRing30 = WidgetVisualRenderer.renderExamRingGlowBitmap(daysRemaining = 30L, px = 180, isDark = true)
        val examRingRightEdge = 160
        assertTrue(
            "The exam-day ring must show zero progress rather than a full colored arc",
            examGlowRing0.getPixel(examRingRightEdge, 90) != examGlowRing30.getPixel(examRingRightEdge, 90)
        )
        val pillBmp = WidgetVisualRenderer.renderAuroraPillBitmap(opacityPercent = 88, isDark = true, dotColorArgb = 0xFF22C55E.toInt())
        val circleBtnBmp = WidgetVisualRenderer.renderCircleGlassButtonBitmap(opacityPercent = 88, isDark = true)
        val timelineBmp = WidgetVisualRenderer.renderClassTimelineNodeBitmap(0xFF22D3EE.toInt(), isFirst = true, isLast = false)
        val activeRowBmp = WidgetVisualRenderer.renderClassActiveRowBitmap(opacityPercent = 88, isDark = true)
        val termGlowCard = WidgetVisualRenderer.renderTermGpaGlowCardBitmap(opacityPercent = 88, isDark = true)
        val miniBarBmp = WidgetVisualRenderer.renderMiniBarChartBitmap(isDark = true)
        val checkBmp = WidgetVisualRenderer.renderCheckCircleBadgeBitmap()
        val thickBarBmp = WidgetVisualRenderer.renderThickGradientProgressBarBitmap(fraction = 0.75f, isDark = true)

        assertTrue(
            examGlowRing0.width == 180 &&
                examGlowRing1.width == 180 &&
                examGlowRing5.width == 180 &&
                examGlowRing30.width == 180
        )
        assertTrue(pillBmp.width > 0 && circleBtnBmp.width > 0)
        assertTrue(timelineBmp.height > 0 && activeRowBmp.width > 0 && termGlowCard.width > 0)
        assertTrue(miniBarBmp.width > 0 && checkBmp.width > 0 && thickBarBmp.width > 0)

        // All 3 widgets must expose a responsive 4x1 strip bucket (width >= 195dp, height < 90dp)
        listOf(
            ExamCountdownWidget().sizeMode,
            UpcomingClassWidget().sizeMode,
            AcademicProgressWidget().sizeMode
        ).forEach { mode ->
            val responsive = mode as SizeMode.Responsive
            assertTrue(
                "4x1 bucket DpSize(200.dp, 48.dp) must exist in responsive sizes",
                responsive.sizes.contains(DpSize(200.dp, 48.dp))
            )
            assertTrue(responsive.sizes.any { it.width >= 195.dp && it.height < 90.dp })
        }
    }

    @Test
    fun `responsive widget viewports select compact layouts and constrain strip text`() {
        assertEquals(WidgetSizeClass.STRIP, resolveWidgetSizeClass(DpSize(200.dp, 48.dp)))
        assertEquals(WidgetSizeClass.COMPACT, resolveWidgetSizeClass(DpSize(220.dp, 115.dp)))
        assertEquals(WidgetSizeClass.STANDARD, resolveWidgetSizeClass(DpSize(250.dp, 150.dp)))
        assertEquals(WidgetSizeClass.EXPANDED, resolveWidgetSizeClass(DpSize(290.dp, 175.dp)))

        assertEquals(68, stripTextWidthDp(200.dp, 132.dp))
        assertEquals(116, stripTextWidthDp(200.dp, 84.dp))

        listOf(
            ExamCountdownWidget().sizeMode,
            UpcomingClassWidget().sizeMode,
            AcademicProgressWidget().sizeMode
        ).forEach { mode ->
            val responsive = mode as SizeMode.Responsive
            assertEquals(WidgetResponsiveSizes.SUPPORTED, responsive.sizes)
        }
    }

    @Test
    fun `all widget providers request a full initial footprint and retain small resize bounds`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val providerXmlIds = listOf(
            Triple(R.xml.exam_countdown_widget_info, 4, 250f),
            Triple(R.xml.upcoming_class_widget_info, 4, 250f),
            Triple(R.xml.academic_progress_widget_info, 2, 110f)
        )
        val androidNamespace = "http://schemas.android.com/apk/res/android"

        providerXmlIds.forEach { (xmlId, targetWidth, minWidth) ->
            val parser = context.resources.getXml(xmlId)
            while (parser.eventType != org.xmlpull.v1.XmlPullParser.START_TAG) parser.next()
            assertEquals(targetWidth, parser.getAttributeIntValue(androidNamespace, "targetCellWidth", -1))
            assertEquals(2, parser.getAttributeIntValue(androidNamespace, "targetCellHeight", -1))
            assertEquals(minWidth, parseDpAttribute(parser.getAttributeValue(androidNamespace, "minWidth")), 0.1f)
            assertEquals(110f, parseDpAttribute(parser.getAttributeValue(androidNamespace, "minHeight")), 0.1f)
            assertEquals(110f, parseDpAttribute(parser.getAttributeValue(androidNamespace, "minResizeWidth")), 0.1f)
            assertEquals(40f, parseDpAttribute(parser.getAttributeValue(androidNamespace, "minResizeHeight")), 0.1f)
            parser.close()
        }
    }

    @Test
    fun `section guide catalog opens only after selection`() {
        val selectedGuide = mutableStateOf<SectionGuide?>(null)
        composeRule.setContent {
            val guide = selectedGuide.value
            if (guide == null) {
                SectionGuidesScreen(
                    seenGuideIds = setOf("dashboard"),
                    onOpenGuide = { selectedGuide.value = it }
                )
            } else {
                SectionGuideDialog(guide = guide, onDismiss = { selectedGuide.value = null })
            }
        }

        composeRule.onNodeWithTag("section_guide_dashboard").performClick()
        composeRule.runOnIdle { assertEquals("dashboard", selectedGuide.value?.id) }
        assertNotNull(SectionGuideCatalog.find("dashboard"))
        composeRule.onNodeWithTag("section_guide_dialog_dashboard").assertExists()
    }

    private fun parseDpAttribute(value: String?): Float {
        val raw = requireNotNull(value)
        return raw.removeSuffix("dip").removeSuffix("dp").toFloat()
    }

    @Test
    fun `section guide seen state persists across datastore reads`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        val guideId = "section-guide-persistence-test"
        store.markSectionGuideSeen(guideId)
        assertTrue(SettingsDataStore(context).settingsFlow.first().sectionGuideSeenIds.contains(guideId))
    }

    @Test
    fun `exam pagination window wraps cleanly in 1-exam and 2-exam modes`() {
        val jDate = JalaliCalendar.toJalali(LocalDate.now().plusDays(5))
        val items = listOf("ریاضی ۱", "فیزیک ۲", "ساختمان داده").mapIndexed { idx, title ->
            com.example.domain.calculator.UpcomingExamWidgetItem(
                courseName = title,
                jalaliDateText = "${jDate.day}",
                jalaliNumericDateText = "${jDate.year}/${jDate.month}/${jDate.day}",
                dayName = "شنبه",
                timeText = "۰۹:۰۰",
                location = "تالار $idx",
                seatNumber = "",
                daysRemaining = (idx + 2).toLong(),
                countdownBadge = "${idx + 2} روز مانده",
                urgency = com.example.domain.calculator.ExamUrgency.NORMAL
            )
        }

        val (idx0, single) = resolveExamPageWindow(items, rawIndex = 0, displayCount = 1)
        assertEquals(0, idx0)
        assertEquals(listOf("ریاضی ۱"), single.map { it.courseName })

        val (idxNeg, wrappedSingle) = resolveExamPageWindow(items, rawIndex = -1, displayCount = 1)
        assertEquals(2, idxNeg)
        assertEquals(listOf("ساختمان داده"), wrappedSingle.map { it.courseName })

        val (idxEnd, pairWrapped) = resolveExamPageWindow(items, rawIndex = 2, displayCount = 2)
        assertEquals(2, idxEnd)
        assertEquals(listOf("ساختمان داده", "ریاضی ۱"), pairWrapped.map { it.courseName })

        val (emptyIdx, emptyList) = resolveExamPageWindow(emptyList(), rawIndex = 4, displayCount = 2)
        assertEquals(0, emptyIdx)
        assertTrue(emptyList.isEmpty())
    }

    @Test
    fun `class timeline and display modes classify finished ongoing and upcoming classes accurately`() {
        val today = LocalDate.of(2026, 4, 18) // Saturday -> todayIr = 0
        val todayIr = JalaliCalendar.toIranianDayIndex(today.dayOfWeek)
        val coursesById = mapOf(
            1L to Course(id = 1L, name = "مدار منطقی", type = CourseType.SPECIALIZED, credits = 3, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.IN_PROGRESS),
            2L to Course(id = 2L, name = "پایگاه داده‌ها", type = CourseType.SPECIALIZED, credits = 3, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.IN_PROGRESS),
            3L to Course(id = 3L, name = "شبکه‌های کامپیوتری", type = CourseType.SPECIALIZED, credits = 3, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.IN_PROGRESS)
        )
        val schedules = listOf(
            ClassSchedule(id = 1L, courseId = 1L, dayOfWeek = todayIr, startMinutes = 8 * 60, endMinutes = 9 * 60 + 30, weekParity = WeekParity.ALL),
            ClassSchedule(id = 2L, courseId = 2L, dayOfWeek = todayIr, startMinutes = 10 * 60, endMinutes = 11 * 60 + 30, weekParity = WeekParity.ALL),
            ClassSchedule(id = 3L, courseId = 3L, dayOfWeek = todayIr, startMinutes = 14 * 60, endMinutes = 15 * 60 + 30, weekParity = WeekParity.ALL)
        )
        val nowTime = LocalTime.of(10, 30)

        val upcoming = WidgetScheduleCalculator.findUpcomingClasses(schedules, coursesById, today, nowTime, maxCount = 5)
        val timeline = WidgetScheduleCalculator.buildClassTimeline(schedules, coursesById, today, nowTime, maxUpcomingCount = 5)

        assertEquals("پایگاه داده‌ها", upcoming.first().courseName)
        assertTrue(upcoming.first().isOngoing)
        assertTrue(timeline.any { it.courseName == "مدار منطقی" && it.isFinishedToday })

        val allMode = WidgetScheduleCalculator.selectClassesForDisplay(
            upcoming = upcoming,
            timeline = timeline,
            mode = ClassDisplayMode.ALL_UPCOMING,
            maxRows = 3,
            allowFinishedToday = true
        )
        assertEquals(3, allMode.size)
        assertTrue(allMode.first().isFinishedToday)
        assertEquals("پایگاه داده‌ها", allMode[1].courseName)

        val currentOrNext = WidgetScheduleCalculator.selectClassesForDisplay(
            upcoming = upcoming,
            timeline = timeline,
            mode = ClassDisplayMode.CURRENT_OR_NEXT,
            maxRows = 3,
            allowFinishedToday = true
        )
        assertEquals(listOf("پایگاه داده‌ها"), currentOrNext.map { it.courseName })

        val nextOnly = WidgetScheduleCalculator.selectClassesForDisplay(
            upcoming = upcoming,
            timeline = timeline,
            mode = ClassDisplayMode.NEXT_ONLY,
            maxRows = 3,
            allowFinishedToday = true
        )
        assertEquals(listOf("شبکه‌های کامپیوتری"), nextOnly.map { it.courseName })
    }

    @Test
    fun `progress widget data loader computes GPA delta only with earlier graded term and respects active profile`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val entryPoint = EntryPointAccessors.fromApplication(context, com.example.widget.WidgetEntryPoint::class.java)
        val dao = entryPoint.academicDao()
        val settingsStore = SettingsDataStore(context)

        val prevActiveId = settingsStore.settingsFlow.first().activeProfileId
        val pId = dao.insertProfile(
            com.example.data.local.entity.StudentProfileEntity(
                firstName = "نگین",
                lastName = "اکبری",
                major = "مهندسی نرم‌افزار",
                currentTermNumber = 2
            )
        )
        settingsStore.setActiveProfileId(pId)
        dao.insertTerm(
            com.example.data.local.entity.TermEntity(
                profileId = pId,
                termNumber = 1,
                code = "051",
                title = "مهر ۱۴۰۵",
                termType = TermType.REGULAR
            )
        )
        dao.insertTerm(
            com.example.data.local.entity.TermEntity(
                profileId = pId,
                termNumber = 2,
                code = "052",
                title = "بهمن ۱۴۰۵",
                termType = TermType.REGULAR
            )
        )
        dao.insertCourse(
            com.example.data.local.entity.CourseEntity(
                profileId = pId,
                name = "برنامه‌سازی ۱",
                type = CourseType.BASIC,
                credits = 3,
                recommendedTerm = 1,
                actualTerm = 1,
                status = CourseStatus.PASSED,
                grade = 16.0
            )
        )
        dao.insertCourse(
            com.example.data.local.entity.CourseEntity(
                profileId = pId,
                name = "ساختمان داده",
                type = CourseType.SPECIALIZED,
                credits = 3,
                recommendedTerm = 2,
                actualTerm = 2,
                status = CourseStatus.PASSED,
                grade = 18.0
            )
        )

        val payload = WidgetDataLoader.loadProgressWidgetPayload(context)
        assertTrue(payload.hasAnyProfile)
        assertEquals("نگین اکبری", payload.profileName)
        assertEquals(18.0, payload.currentTermGpa ?: 0.0, 0.01)
        assertEquals(17.0, payload.cumulativeGpa ?: 0.0, 0.01)
        assertNotNull(payload.previousTermDelta)
        assertEquals(2.0, payload.previousTermDelta ?: 0.0, 0.01)

        // Pure verification: when term 1 has NO graded courses, delta must be null
        val summaryNoPrevGrade = AcademicCalculator.buildDashboardSummary(
            profile = StudentProfile(id = 1L, currentTermNumber = 2),
            courses = listOf(
                Course(id = 1L, name = "A", type = CourseType.SPECIALIZED, credits = 3, recommendedTerm = 1, actualTerm = 1, status = CourseStatus.IN_PROGRESS, grade = null),
                Course(id = 2L, name = "B", type = CourseType.SPECIALIZED, credits = 3, recommendedTerm = 2, actualTerm = 2, status = CourseStatus.PASSED, grade = 18.5)
            ),
            attempts = emptyList(),
            exams = emptyList(),
            todayEpochDay = LocalDate.now().toEpochDay(),
            terms = listOf(
                TermInfo(termNumber = 1, code = "051", title = "T1"),
                TermInfo(termNumber = 2, code = "052", title = "T2")
            )
        )
        assertEquals(18.5, summaryNoPrevGrade.currentTermStats.gpa ?: 0.0, 0.01)
        assertNull(summaryNoPrevGrade.allTermStats.first { it.termNumber == 1 }.gpa)

        // Ensure cleanup so other tests retain consistent active profile state
        dao.getProfileById(pId)?.let { dao.deleteProfile(it) }
        settingsStore.setActiveProfileId(prevActiveId)
    }

    @Test
    fun `widget boundary scheduler picks next class boundary before midnight or midnight fallback`() {
        val zone = ZoneId.of("Asia/Tehran")
        val dateTime = LocalDateTime.of(2026, 4, 18, 9, 0, 0) // Saturday, Ir=0
        val nowMillis = dateTime.atZone(zone).toInstant().toEpochMilli()

        val todayIr = JalaliCalendar.toIranianDayIndex(dateTime.toLocalDate().dayOfWeek)
        val sched = ClassSchedule(
            id = 1L,
            courseId = 1L,
            dayOfWeek = todayIr,
            startMinutes = 10 * 60 + 15,
            endMinutes = 11 * 60 + 45
        )
        val triggerClass = WidgetRefreshScheduler.computeNextRefreshMillis(listOf(sched), nowMillis, zone)
        val expectedClassStart = LocalDateTime.of(2026, 4, 18, 10, 15, 0)
            .atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedClassStart, triggerClass)

        val triggerMidnight = WidgetRefreshScheduler.computeNextRefreshMillis(emptyList(), nowMillis, zone)
        val expectedMidnight = LocalDateTime.of(2026, 4, 19, 0, 0, 5)
            .atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedMidnight, triggerMidnight)
    }

    @Test
    fun `independent widget preferences preserve backward compatibility and configure screens toggle all fields`() {
        val prefs = preferencesOf(
            WidgetAppearancePrefs.KEY_FONT_SCALE to 1.18f,
            WidgetAppearancePrefs.KEY_BG_OPACITY_PERCENT to 42,
            WidgetAppearancePrefs.KEY_THEME_MODE to WidgetThemeMode.LIGHT.code,
            WidgetAppearancePrefs.KEY_EXAM_SHOW_TIME to false
        )
        val parsed = WidgetAppearancePrefs.fromPreferences(prefs)
        assertEquals(1.18f, parsed.fontScale, 0.001f)
        assertEquals(WidgetFontSizeLevel.LARGE, parsed.fontSizeLevel)
        assertEquals(42, parsed.bgOpacityPercent)
        assertEquals(WidgetThemeMode.LIGHT, parsed.themeMode)
        assertFalse(prefs[WidgetAppearancePrefs.KEY_EXAM_SHOW_TIME] ?: true)

        val separateWidgetPrefs = preferencesOf(
            WidgetAppearancePrefs.KEY_FONT_SCALE to 0.9f,
            WidgetAppearancePrefs.KEY_BG_OPACITY_PERCENT to 75,
            WidgetAppearancePrefs.KEY_THEME_MODE to WidgetThemeMode.DARK.code,
            WidgetAppearancePrefs.KEY_EXAM_SHOW_TIME to true
        )
        val separateAppearance = WidgetAppearancePrefs.fromPreferences(separateWidgetPrefs)
        assertEquals(0.9f, separateAppearance.fontScale, 0.001f)
        assertEquals(75, separateAppearance.bgOpacityPercent)
        assertEquals(WidgetThemeMode.DARK, separateAppearance.themeMode)
        assertTrue(separateWidgetPrefs[WidgetAppearancePrefs.KEY_EXAM_SHOW_TIME] ?: false)

        var examTime = true
        var examTheme = WidgetThemeMode.SYSTEM
        var examFontScale = WidgetFontSizeLevel.MEDIUM.scale
        var examOpacity = WidgetAppearancePrefs.DEFAULT_OPACITY_PERCENT
        var classMode = ClassDisplayMode.ALL_UPCOMING
        var classInstructor = true
        var progPercent = true

        composeRule.setContent {
            com.example.ui.theme.ChartTahsiliTheme {
                ExamWidgetConfigureScreen(
                    selectedCount = 2,
                    isSaving = false,
                    onSelectCount = {},
                    onCancel = {},
                    onConfirm = {},
                    themeMode = examTheme,
                    showTime = examTime,
                    fontScale = examFontScale,
                    opacityPercent = examOpacity,
                    onThemeModeChange = { examTheme = it },
                    onShowTimeChange = { examTime = it },
                    onSelectFontSize = { examFontScale = it.scale },
                    onOpacityChange = { examOpacity = it }
                )
            }
        }
        composeRule.onNodeWithTag("widget_theme_LIGHT").performScrollTo().performClick()
        composeRule.onNodeWithTag("widget_font_size_2").performScrollTo().performClick()
        composeRule.onNodeWithTag("exam_toggle_time").performScrollTo().performClick()
        assertEquals(WidgetThemeMode.LIGHT, examTheme)
        assertEquals(WidgetFontSizeLevel.LARGE.scale, examFontScale)
        assertFalse(examTime)
    }

    @Test
    fun `class configure screen updates display modes and instructor toggle`() {
        var classMode = ClassDisplayMode.ALL_UPCOMING
        var showInstructor = true

        composeRule.setContent {
            com.example.ui.theme.ChartTahsiliTheme {
                UpcomingClassWidgetConfigureScreen(
                    displayMode = classMode,
                    showInstructor = showInstructor,
                    onDisplayModeChange = { classMode = it },
                    onShowInstructorChange = { showInstructor = it }
                )
            }
        }
        composeRule.onNodeWithTag("class_mode_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("class_toggle_instructor").performScrollTo().performClick()
        assertEquals(ClassDisplayMode.CURRENT_OR_NEXT, classMode)
        assertFalse(showInstructor)
    }

    @Test
    fun `progress configure screen updates visibility toggles`() {
        var showPercent = true
        var showCredits = true
        composeRule.setContent {
            com.example.ui.theme.ChartTahsiliTheme {
                AcademicProgressWidgetConfigureScreen(
                    showPercent = showPercent,
                    showCredits = showCredits,
                    onShowPercentChange = { showPercent = it },
                    onShowCreditsChange = { showCredits = it }
                )
            }
        }
        composeRule.onNodeWithTag("progress_toggle_percent").performScrollTo().performClick()
        composeRule.onNodeWithTag("progress_toggle_credits").performScrollTo().performClick()
        assertFalse(showPercent)
        assertFalse(showCredits)
    }
}
