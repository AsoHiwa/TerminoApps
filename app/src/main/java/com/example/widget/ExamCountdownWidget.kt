package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity as actionStartIntentActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.layout.wrapContentHeight
import androidx.glance.layout.wrapContentWidth
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.domain.calculator.ExamUrgency
import com.example.domain.calculator.UpcomingExamWidgetItem
import com.example.domain.calendar.DigitFormatter
import com.example.domain.model.AppFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

private val PARAM_TOTAL_EXAMS = ActionParameters.Key<Int>("param_total_exams")
private val PARAM_PAGE_STEP = ActionParameters.Key<Int>("param_page_step")
private val PARAM_WIDGET_GENERATION = ActionParameters.Key<Long>("param_widget_generation")

class RefreshExamWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        WidgetUpdater.enqueueSingleUpdate(context, WidgetProvider.EXAM, glanceId)
    }
}

/**
 * Updates only the widget-local page index in Glance Preferences; never mutates Room database.
 */
class StepExamPageAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val total = (parameters[PARAM_TOTAL_EXAMS] ?: 1).coerceAtLeast(1)
        val step = parameters[PARAM_PAGE_STEP] ?: 0
        val expectedGeneration = parameters[PARAM_WIDGET_GENERATION]?.takeIf { it >= 0L }
        val updatedGeneration = WidgetStateCoordinator.withWidgetState(
            context,
            WidgetProvider.EXAM,
            glanceId,
            expectedGeneration
        ) { activeGlanceId, generation ->
            updateAppWidgetState(
                context = context,
                definition = PreferencesGlanceStateDefinition,
                glanceId = activeGlanceId
            ) { prefs ->
                prefs.toMutablePreferences().apply {
                    val current = this[WidgetAppearancePrefs.KEY_EXAM_PAGE_INDEX] ?: 0
                    val next = (((current + step) % total) + total) % total
                    this[WidgetAppearancePrefs.KEY_EXAM_PAGE_INDEX] = next
                    this[WidgetAppearancePrefs.KEY_STATE_REVISION] =
                        (this[WidgetAppearancePrefs.KEY_STATE_REVISION] ?: 0L) + 1L
                }
            }
            generation
        }
        if (updatedGeneration != null) {
            WidgetUpdater.enqueueSingleUpdate(
                context,
                WidgetProvider.EXAM,
                glanceId,
                updatedGeneration
            )
        }
    }
}

fun resolveExamPageWindow(
    exams: List<UpcomingExamWidgetItem>,
    rawIndex: Int,
    displayCount: Int
): Pair<Int, List<UpcomingExamWidgetItem>> {
    if (exams.isEmpty()) return 0 to emptyList()
    val safeIndex = ((rawIndex % exams.size) + exams.size) % exams.size
    val count = displayCount.coerceIn(1, 2).coerceAtMost(exams.size)
    val window = (0 until count).map { offset ->
        exams[(safeIndex + offset) % exams.size]
    }
    return safeIndex to window
}

class ExamCountdownWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetResponsiveSizes.SUPPORTED)

    override suspend fun onDelete(context: Context, glanceId: GlanceId) {
        withContext(NonCancellable) {
            val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
            WidgetStateCoordinator.markDeleting(WidgetProvider.EXAM, appWidgetId)
            try {
                super.onDelete(context, glanceId)
            } finally {
                WidgetStateCoordinator.finishDeleting(WidgetProvider.EXAM, appWidgetId)
            }
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val isSystemRtl = WidgetVisualRenderer.isHostRtl(context)
        val payload = withContext(Dispatchers.IO) {
            WidgetDataLoader.loadExamWidgetPayload(context, maxCount = 30)
        }
        val configIntent = Intent(context, ExamWidgetConfigureActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(
                EXTRA_WIDGET_GENERATION,
                WidgetStateCoordinator.currentGeneration(context, WidgetProvider.EXAM, appWidgetId) ?: -1L
            )
            data = Uri.parse("termino://widget/exam_config/$appWidgetId")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val openExamsIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_NAV_TARGET, MainActivity.NAV_TARGET_EXAMS)
            data = Uri.parse("termino://widget/open/exams")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        provideContent {
            val prefs = currentState<Preferences>()
            val displayCount = (prefs[KEY_EXAM_DISPLAY_COUNT] ?: DEFAULT_DISPLAY_COUNT).coerceIn(1, 2)
            val pageIndex = prefs[WidgetAppearancePrefs.KEY_EXAM_PAGE_INDEX] ?: 0
            val showTime = prefs[WidgetAppearancePrefs.KEY_EXAM_SHOW_TIME] ?: true
            val showLocation = prefs[WidgetAppearancePrefs.KEY_EXAM_SHOW_LOCATION] ?: true
            val showSeat = prefs[WidgetAppearancePrefs.KEY_EXAM_SHOW_SEAT] ?: true
            val showReminderBadge = prefs[WidgetAppearancePrefs.KEY_EXAM_SHOW_REMINDER_BADGE] ?: true
            val appearance = WidgetAppearancePrefs.fromPreferences(prefs)
            val isDark = appearance.themeMode.resolveDarkTheme(LocalContext.current)

            ExamCountdownWidgetContent(
                payload = payload,
                displayCount = displayCount,
                pageIndex = pageIndex,
                showTime = showTime,
                showLocation = showLocation,
                showSeat = showSeat,
                showReminderBadge = showReminderBadge,
                appearance = appearance,
                isDark = isDark,
                isSystemRtl = isSystemRtl,
                configIntent = configIntent,
                openExamsIntent = openExamsIntent
            )
        }
    }

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable
    ) {
        Log.e("ExamCountdownWidget", "Composition failed for AppWidgetId=$appWidgetId, GlanceId=$glanceId", throwable)
    }

    companion object {
        val KEY_EXAM_DISPLAY_COUNT = WidgetAppearancePrefs.KEY_EXAM_DISPLAY_COUNT
        const val DEFAULT_DISPLAY_COUNT = 1
    }
}

@Composable
private fun ExamCountdownWidgetContent(
    payload: ExamWidgetPayload,
    displayCount: Int,
    pageIndex: Int,
    showTime: Boolean,
    showLocation: Boolean,
    showSeat: Boolean,
    showReminderBadge: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    isSystemRtl: Boolean,
    configIntent: Intent,
    openExamsIntent: Intent
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val sizeClass = resolveWidgetSizeClass(size)
    val isStrip4x1 = sizeClass == WidgetSizeClass.STRIP
    val isCompact = sizeClass == WidgetSizeClass.COMPACT
    val isExpanded = sizeClass == WidgetSizeClass.EXPANDED

    val effectiveCount = if (isCompact || isStrip4x1) 1 else displayCount.coerceIn(1, 2)
    val (resolvedIndex, shownExams) = resolveExamPageWindow(payload.exams, pageIndex, effectiveCount)
    val fontScale = appearance.fontScale
    val bgBitmap = WidgetVisualRenderer.renderExamGlassBackground(
        opacityPercent = appearance.bgOpacityPercent,
        widthPx = if (isStrip4x1) 380 else 320,
        heightPx = if (isStrip4x1) 95 else 150,
        isDark = isDark
    )
    val showPager = payload.exams.size > 1
    val outerPadH = when {
        isStrip4x1 -> 10.dp
        isCompact -> 8.dp
        else -> 12.dp
    }
    val outerPadV = when {
        isStrip4x1 -> 5.dp
        isCompact -> 7.dp
        else -> 10.dp
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(bgBitmap))
            .padding(horizontal = outerPadH, vertical = outerPadV)
            .clickable(actionStartIntentActivity(openExamsIntent))
    ) {
        when {
            shownExams.isEmpty() -> {
                EmptyExamAuroraState(
                    context = context,
                    payload = payload,
                    isCompact = isCompact || isStrip4x1,
                    isStrip4x1 = isStrip4x1,
                    isDark = isDark,
                    fontScale = fontScale,
                    isSystemRtl = isSystemRtl,
                    appearance = appearance,
                    configIntent = configIntent
                )
            }
            isStrip4x1 -> {
                Strip4x1ExamLayout(
                    context = context,
                    payload = payload,
                    item = shownExams.first(),
                    totalExams = payload.exams.size,
                    showPager = showPager,
                    showTime = showTime,
                    appearance = appearance,
                    isDark = isDark,
                    isSystemRtl = isSystemRtl,
                    maxTextWidthDp = stripTextWidthDp(size.width, 132.dp),
                    configIntent = configIntent
                )
            }
            shownExams.size == 1 && !isCompact -> {
                SingleExamAuroraHeroLayout(
                    context = context,
                    payload = payload,
                    item = shownExams.first(),
                    totalExams = payload.exams.size,
                    currentIndex = resolvedIndex,
                    showPager = showPager,
                    showReminderBadge = showReminderBadge && payload.examRemindersEnabled,
                    showTime = showTime,
                    showLocation = showLocation,
                    showSeat = showSeat,
                    isExpanded = isExpanded,
                    appearance = appearance,
                    isDark = isDark,
                    isSystemRtl = isSystemRtl,
                    configIntent = configIntent
                )
            }
            shownExams.size == 1 -> {
                CompactSingleExamLayout(
                    context = context,
                    payload = payload,
                    item = shownExams.first(),
                    totalExams = payload.exams.size,
                    showPager = showPager,
                    showTime = showTime,
                    appearance = appearance,
                    isDark = isDark,
                    isSystemRtl = isSystemRtl,
                    configIntent = configIntent
                )
            }
            else -> {
                MultiExamAuroraLayout(
                    context = context,
                    payload = payload,
                    shownExams = shownExams,
                    totalExams = payload.exams.size,
                    currentIndex = resolvedIndex,
                    showPager = showPager,
                    showReminderBadge = showReminderBadge && payload.examRemindersEnabled,
                    showTime = showTime,
                    showLocation = showLocation,
                    showSeat = showSeat,
                    isCompact = isCompact,
                    appearance = appearance,
                    isDark = isDark,
                    isSystemRtl = isSystemRtl,
                    configIntent = configIntent
                )
            }
        }
    }
}

@Composable
private fun SingleExamAuroraHeroLayout(
    context: Context,
    payload: ExamWidgetPayload,
    item: UpcomingExamWidgetItem,
    totalExams: Int,
    currentIndex: Int,
    showPager: Boolean,
    showReminderBadge: Boolean,
    showTime: Boolean,
    showLocation: Boolean,
    showSeat: Boolean,
    isExpanded: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    isSystemRtl: Boolean,
    configIntent: Intent
) {
    val fontScale = appearance.fontScale
    val heroArtSize = if (isExpanded) 122.dp else 92.dp
    val heroColWidth = if (isExpanded) 126.dp else 96.dp

    val heroArtwork: @Composable (GlanceModifier) -> Unit = { mod ->
        Box(
            modifier = mod.fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.img_widget_exam_hero_3d),
                contentDescription = "امتحان بعدی",
                modifier = GlanceModifier.size(heroArtSize)
            )
        }
    }

    val detailsSide: @Composable (GlanceModifier) -> Unit = { mod ->
        SingleExamAuroraRightZone(
            context = context,
            payload = payload,
            item = item,
            totalExams = totalExams,
            currentIndex = currentIndex,
            showPager = showPager,
            showReminderBadge = showReminderBadge,
            showTime = showTime,
            showLocation = showLocation,
            showSeat = showSeat,
            isExpanded = isExpanded,
            appearance = appearance,
            isDark = isDark,
            isSystemRtl = isSystemRtl,
            fontScale = fontScale,
            configIntent = configIntent,
            modifier = mod
        )
    }

    Row(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSystemRtl) {
            // RTL host: first child -> physical RIGHT; second child -> physical LEFT
            detailsSide(GlanceModifier.defaultWeight().fillMaxHeight())
            Spacer(modifier = GlanceModifier.width(4.dp))
            heroArtwork(GlanceModifier.width(heroColWidth))
        } else {
            // LTR host: first child -> physical LEFT; second child -> physical RIGHT
            heroArtwork(GlanceModifier.width(heroColWidth))
            Spacer(modifier = GlanceModifier.width(4.dp))
            detailsSide(GlanceModifier.defaultWeight().fillMaxHeight())
        }
    }
}

@Composable
private fun SingleExamAuroraRightZone(
    context: Context,
    payload: ExamWidgetPayload,
    item: UpcomingExamWidgetItem,
    totalExams: Int,
    currentIndex: Int,
    showPager: Boolean,
    showReminderBadge: Boolean,
    showTime: Boolean,
    showLocation: Boolean,
    showSeat: Boolean,
    isExpanded: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    isSystemRtl: Boolean,
    fontScale: Float,
    configIntent: Intent,
    modifier: GlanceModifier = GlanceModifier
) {
    val ringSize = if (isExpanded) 96.dp else 82.dp
    val ringInnerPad = if (isExpanded) 13.dp else 10.dp
    val ringBitmap = WidgetVisualRenderer.renderExamRingGlowBitmap(
        daysRemaining = item.daysRemaining,
        px = 240,
        isDark = isDark
    )
    val daysMain = when (item.daysRemaining) {
        0L -> "امروز"
        1L -> "فردا"
        else -> DigitFormatter.formatNumber(item.daysRemaining.toInt(), payload.usePersianDigits)
    }
    val headlineText = when (item.daysRemaining) {
        0L -> "امروز\nامتحان بعدی"
        1L -> "فردا\nامتحان بعدی"
        else -> "روز تا\nامتحان بعدی"
    }
    val ringNumColor = when {
        item.urgency == ExamUrgency.TODAY || item.urgency == ExamUrgency.TOMORROW ->
            if (isDark) Color(0xFFFDE047) else Color(0xFFBE123C)
        isDark -> Color.White
        else -> Color(0xFF4A044E)
    }
    val headlineColor = if (isDark) Color.White else Color(0xFF3B0764)
    val mainSp = if (item.daysRemaining <= 1L) {
        ((if (isExpanded) 18f else 16f) * fontScale).coerceIn(13f, 22f)
    } else {
        ((if (isExpanded) 34f else 30f) * fontScale).coerceIn(24f, 40f)
    }

    val ringNumBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = daysMain,
        appFont = payload.selectedFont,
        textSizeSp = mainSp,
        colorArgb = ringNumColor.toArgb(),
        isBold = true,
        maxWidthDp = if (isExpanded) 76 else 68,
        centered = true
    )
    val headlineBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = headlineText,
        appFont = payload.selectedFont,
        textSizeSp = ((if (isExpanded) 13.5f else 11.5f) * fontScale).coerceIn(10f, 16.5f),
        colorArgb = headlineColor.toArgb(),
        isBold = true,
        maxWidthDp = 120,
        maxLines = 2
    )

    val pillBg = WidgetVisualRenderer.renderAuroraPillBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        borderColorArgb = if (isDark) 0x55FFFFFF else 0x44C026D3,
        fillTopArgb = if (isDark) 0x8A2A1044.toInt() else 0xDDFDF2F8.toInt(),
        fillBottomArgb = if (isDark) 0xB818082E.toInt() else 0xDDF3E8FF.toInt(),
        widthPx = 360,
        heightPx = 56
    )
    val reminderPillBg = WidgetVisualRenderer.renderAuroraPillBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        borderColorArgb = if (isDark) 0x664ADE80 else 0x5516A34A,
        fillTopArgb = if (isDark) 0x88142E24.toInt() else 0xDDDCFCE7.toInt(),
        fillBottomArgb = if (isDark) 0xAA0C1E19.toInt() else 0xDDD1FAE5.toInt(),
        dotColorArgb = 0xFF22C55E.toInt(),
        dotOnRight = false,
        widthPx = 220,
        heightPx = 52
    )
    val circleBtnBg = WidgetVisualRenderer.renderCircleGlassButtonBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        accentColorArgb = if (isDark) 0xFFFDBA74.toInt() else 0xFFEA580C.toInt()
    )

    Column(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = physicalRightHorizontalAlignment(isSystemRtl)
    ) {
        // Top mini strip: Settings + reminder status badge + optional page counter
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val controlsBlock: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = GlanceModifier
                            .size(24.dp)
                            .background(ImageProvider(circleBtnBg))
                            .clickable(actionStartIntentActivity(configIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_settings),
                            contentDescription = "تنظیمات ویجت",
                            modifier = GlanceModifier.size(12.dp)
                        )
                    }
                    if (showPager) {
                        Spacer(modifier = GlanceModifier.width(4.dp))
                        Text(
                            text = "${DigitFormatter.formatNumber(currentIndex + 1, payload.usePersianDigits)}/${DigitFormatter.formatNumber(totalExams, payload.usePersianDigits)}",
                            style = TextStyle(
                                color = ColorProvider(if (isDark) ExamTextGold else Color(0xFF7C2D12)),
                                fontSize = (9.5f * fontScale).coerceIn(8.5f, 12f).sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            val reminderBlock: @Composable () -> Unit = {
                if (showReminderBadge) {
                    Box(
                        modifier = GlanceModifier
                            .background(ImageProvider(reminderPillBg))
                            .padding(start = 15.dp, end = 9.dp, top = 3.dp, bottom = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "یادآوری فعال",
                            style = TextStyle(
                                color = ColorProvider(if (isDark) Color(0xFFE2FBE8) else Color(0xFF14532D)),
                                fontSize = (9f * fontScale).coerceIn(8f, 11.5f).sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            if (isSystemRtl) {
                // RTL host: first child -> physical RIGHT (reminder badge)
                reminderBlock()
                Spacer(modifier = GlanceModifier.defaultWeight())
                controlsBlock()
            } else {
                controlsBlock()
                Spacer(modifier = GlanceModifier.defaultWeight())
                reminderBlock()
            }
        }

        Spacer(modifier = GlanceModifier.defaultWeight())

        // Middle Hero Row: Bold "روز تا امتحان بعدی" beside glowing countdown ring with numeral inside
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val ringComposable: @Composable () -> Unit = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = GlanceModifier.size(ringSize)
                ) {
                    Image(
                        provider = ImageProvider(ringBitmap),
                        contentDescription = null,
                        modifier = GlanceModifier.fillMaxSize()
                    )
                    Image(
                        provider = ImageProvider(ringNumBmp),
                        contentDescription = daysMain,
                        modifier = GlanceModifier
                            .padding(ringInnerPad)
                            .wrapContentWidth()
                            .wrapContentHeight()
                    )
                }
            }
            val headlineComposable: @Composable () -> Unit = {
                Image(
                    provider = ImageProvider(headlineBmp),
                    contentDescription = "روز تا امتحان بعدی",
                    modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
                )
            }

            if (isSystemRtl) {
                // RTL host: first child -> physical RIGHT (ring); beside it on physical LEFT: headline
                ringComposable()
                Spacer(modifier = GlanceModifier.width(8.dp))
                headlineComposable()
                Spacer(modifier = GlanceModifier.defaultWeight())
            } else {
                Spacer(modifier = GlanceModifier.defaultWeight())
                headlineComposable()
                Spacer(modifier = GlanceModifier.width(8.dp))
                ringComposable()
            }
        }

        Spacer(modifier = GlanceModifier.defaultWeight())

        // Bottom Frosted Pills: Course Title Pill + Date/Time Pill beside sleek circular pager button
        Column(
            modifier = GlanceModifier.fillMaxWidth(),
            horizontalAlignment = physicalRightHorizontalAlignment(isSystemRtl),
            verticalAlignment = Alignment.Bottom
        ) {
            val courseBmp = WidgetVisualRenderer.renderFontTextBitmap(
                context = context,
                text = item.courseName,
                appFont = payload.selectedFont,
                textSizeSp = ((if (isExpanded) 12.5f else 11.5f) * fontScale).coerceIn(10f, 15.5f),
                colorArgb = (if (isDark) Color.White else Color(0xFF1E1B4B)).toArgb(),
                isBold = true,
                maxWidthDp = 175
            )
            // Course name pill
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(ImageProvider(pillBg))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSystemRtl) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_graduation),
                        contentDescription = null,
                        modifier = GlanceModifier.size(14.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Image(
                        provider = ImageProvider(courseBmp),
                        contentDescription = item.courseName,
                        modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                } else {
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Image(
                        provider = ImageProvider(courseBmp),
                        contentDescription = item.courseName,
                        modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_graduation),
                        contentDescription = null,
                        modifier = GlanceModifier.size(14.dp)
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(4.dp))

            val dateTimeParts = buildList {
                add(item.jalaliNumericDateText)
                if (showTime) add(item.timeText)
                if (isExpanded && showLocation && item.location.isNotBlank()) add(item.location)
                if (isExpanded && showSeat && item.seatNumber.isNotBlank()) {
                    add("صندلی ${DigitFormatter.formatDigits(item.seatNumber, payload.usePersianDigits)}")
                }
            }
            val metaText = dateTimeParts.joinToString("  |  ")

            val metaTextBmp = WidgetVisualRenderer.renderFontTextBitmap(
                context = context,
                text = metaText,
                appFont = payload.selectedFont,
                textSizeSp = ((if (isExpanded) 13.2f else 12.2f) * fontScale).coerceIn(11f, 16f),
                colorArgb = (if (isDark) ExamTextWarm else Color(0xFF4A044E)).toArgb(),
                isBold = true,
                maxWidthDp = if (isExpanded) 172 else 140,
                maxLines = 1
            )

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pagerActionButton: @Composable () -> Unit = {
                    if (showPager) {
                        Box(
                            modifier = GlanceModifier
                                .size(26.dp)
                                .background(ImageProvider(circleBtnBg))
                                .clickable(
                                    actionRunCallback<StepExamPageAction>(
                                        actionParametersOf(
                                            PARAM_TOTAL_EXAMS to totalExams,
                                            PARAM_PAGE_STEP to 1,
                                            PARAM_WIDGET_GENERATION to configIntent.getLongExtra(
                                                EXTRA_WIDGET_GENERATION,
                                                -1L
                                            )
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_chevron_left),
                                contentDescription = "امتحان بعدی",
                                modifier = GlanceModifier.size(13.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = GlanceModifier
                                .size(26.dp)
                                .background(ImageProvider(circleBtnBg))
                                .clickable(actionRunCallback<RefreshExamWidgetAction>()),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_refresh),
                                contentDescription = "به‌روزرسانی",
                                modifier = GlanceModifier.size(13.dp)
                            )
                        }
                    }
                }

                val dateTimePill: @Composable (GlanceModifier) -> Unit = { pillMod ->
                    Row(
                        modifier = pillMod
                            .background(ImageProvider(pillBg))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSystemRtl) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_clock),
                                contentDescription = null,
                                modifier = GlanceModifier.size(13.dp)
                            )
                            Spacer(modifier = GlanceModifier.width(5.dp))
                            Image(
                                provider = ImageProvider(metaTextBmp),
                                contentDescription = metaText,
                                modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
                            )
                            Spacer(modifier = GlanceModifier.defaultWeight())
                        } else {
                            Spacer(modifier = GlanceModifier.defaultWeight())
                            Image(
                                provider = ImageProvider(metaTextBmp),
                                contentDescription = metaText,
                                modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
                            )
                            Spacer(modifier = GlanceModifier.width(5.dp))
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_clock),
                                contentDescription = null,
                                modifier = GlanceModifier.size(13.dp)
                            )
                        }
                    }
                }

                if (isSystemRtl) {
                    // Physical RIGHT: date/time pill; Physical LEFT: circular chevron button
                    dateTimePill(GlanceModifier.defaultWeight())
                    Spacer(modifier = GlanceModifier.width(5.dp))
                    pagerActionButton()
                } else {
                    // Physical LEFT: circular chevron button; Physical RIGHT: date/time pill
                    pagerActionButton()
                    Spacer(modifier = GlanceModifier.width(5.dp))
                    dateTimePill(GlanceModifier.defaultWeight())
                }
            }
        }
    }
}

@Composable
private fun Strip4x1ExamLayout(
    context: Context,
    payload: ExamWidgetPayload,
    item: UpcomingExamWidgetItem,
    totalExams: Int,
    showPager: Boolean,
    showTime: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    isSystemRtl: Boolean,
    maxTextWidthDp: Int,
    configIntent: Intent
) {
    val fontScale = appearance.fontScale
    val ringBmp = WidgetVisualRenderer.renderExamRingGlowBitmap(item.daysRemaining, px = 170, isDark = isDark)
    val daysMain = when (item.daysRemaining) {
        0L -> "امروز"
        1L -> "فردا"
        else -> DigitFormatter.formatNumber(item.daysRemaining.toInt(), payload.usePersianDigits)
    }
    val numSp = if (item.daysRemaining <= 1L) {
        (9.5f * fontScale).coerceIn(9f, 13f)
    } else {
        (14.5f * fontScale).coerceIn(13f, 18.5f)
    }
    val numColor = when {
        item.urgency == ExamUrgency.TODAY || item.urgency == ExamUrgency.TOMORROW ->
            if (isDark) Color(0xFFFDE047) else Color(0xFFBE123C)
        isDark -> Color.White
        else -> Color(0xFF4A044E)
    }
    val numBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = daysMain,
        appFont = payload.selectedFont,
        textSizeSp = numSp,
        colorArgb = numColor.toArgb(),
        isBold = true,
        maxWidthDp = 34,
        centered = true
    )
    val courseBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = item.courseName,
        appFont = payload.selectedFont,
        textSizeSp = (13.2f * fontScale).coerceIn(11.5f, 16.5f),
        colorArgb = (if (isDark) Color.White else Color(0xFF1E1B4B)).toArgb(),
        isBold = true,
        maxWidthDp = maxTextWidthDp
    )
    val dateTimeText = if (showTime) "${item.jalaliNumericDateText}  •  ${item.timeText}" else item.jalaliNumericDateText
    val dateTimeBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = dateTimeText,
        appFont = payload.selectedFont,
        textSizeSp = (12.2f * fontScale).coerceIn(11f, 15.5f),
        colorArgb = (if (isDark) ExamTextGold else Color(0xFF9A3412)).toArgb(),
        isBold = true,
        maxWidthDp = maxTextWidthDp
    )
    val circleBtnBg = WidgetVisualRenderer.renderCircleGlassButtonBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        accentColorArgb = if (isDark) 0xFFFDBA74.toInt() else 0xFFEA580C.toInt()
    )

    val actionButtons: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = GlanceModifier
                    .size(24.dp)
                    .background(ImageProvider(circleBtnBg))
                    .clickable(actionStartIntentActivity(configIntent)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_settings),
                    contentDescription = "تنظیمات ویجت",
                    modifier = GlanceModifier.size(12.dp)
                )
            }
            Spacer(modifier = GlanceModifier.width(4.dp))
            if (showPager) {
                Box(
                    modifier = GlanceModifier
                        .size(24.dp)
                        .background(ImageProvider(circleBtnBg))
                        .clickable(
                            actionRunCallback<StepExamPageAction>(
                                actionParametersOf(
                                    PARAM_TOTAL_EXAMS to totalExams,
                                    PARAM_PAGE_STEP to 1,
                                    PARAM_WIDGET_GENERATION to configIntent.getLongExtra(
                                        EXTRA_WIDGET_GENERATION,
                                        -1L
                                    )
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_chevron_left),
                        contentDescription = "امتحان بعدی",
                        modifier = GlanceModifier.size(12.dp)
                    )
                }
            } else {
                Box(
                    modifier = GlanceModifier
                        .size(24.dp)
                        .background(ImageProvider(circleBtnBg))
                        .clickable(actionRunCallback<RefreshExamWidgetAction>()),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_refresh),
                        contentDescription = "به‌روزرسانی",
                        modifier = GlanceModifier.size(12.dp)
                    )
                }
            }
        }
    }

    val ringBox: @Composable () -> Unit = {
        Box(
            contentAlignment = Alignment.Center,
            modifier = GlanceModifier.size(46.dp)
        ) {
            Image(provider = ImageProvider(ringBmp), contentDescription = null, modifier = GlanceModifier.fillMaxSize())
            Image(
                provider = ImageProvider(numBmp),
                contentDescription = daysMain,
                modifier = GlanceModifier.padding(7.dp).wrapContentWidth().wrapContentHeight()
            )
        }
    }

    val centerInfo: @Composable (GlanceModifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            horizontalAlignment = physicalRightHorizontalAlignment(isSystemRtl),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(courseBmp),
                contentDescription = item.courseName,
                modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isSystemRtl) {
                    Image(provider = ImageProvider(R.drawable.ic_widget_clock), contentDescription = null, modifier = GlanceModifier.size(12.dp))
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Image(provider = ImageProvider(dateTimeBmp), contentDescription = dateTimeText, modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
                } else {
                    Image(provider = ImageProvider(dateTimeBmp), contentDescription = dateTimeText, modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Image(provider = ImageProvider(R.drawable.ic_widget_clock), contentDescription = null, modifier = GlanceModifier.size(12.dp))
                }
            }
        }
    }

    Row(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSystemRtl) {
            ringBox()
            Spacer(modifier = GlanceModifier.width(8.dp))
            centerInfo(GlanceModifier.defaultWeight())
            Spacer(modifier = GlanceModifier.width(6.dp))
            actionButtons()
        } else {
            actionButtons()
            Spacer(modifier = GlanceModifier.width(6.dp))
            centerInfo(GlanceModifier.defaultWeight())
            Spacer(modifier = GlanceModifier.width(8.dp))
            ringBox()
        }
    }
}

@Composable
private fun CompactSingleExamLayout(
    context: Context,
    payload: ExamWidgetPayload,
    item: UpcomingExamWidgetItem,
    totalExams: Int,
    showPager: Boolean,
    showTime: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    isSystemRtl: Boolean,
    configIntent: Intent
) {
    val fontScale = appearance.fontScale
    val ringBmp = WidgetVisualRenderer.renderExamRingGlowBitmap(item.daysRemaining, px = 176, isDark = isDark)
    val daysMain = when (item.daysRemaining) {
        0L -> "امروز"
        1L -> "فردا"
        else -> DigitFormatter.formatNumber(item.daysRemaining.toInt(), payload.usePersianDigits)
    }
    val numBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = daysMain,
        appFont = payload.selectedFont,
        textSizeSp = (if (item.daysRemaining <= 1L) 10f else 15.5f) * fontScale,
        colorArgb = (if (isDark) Color.White else Color(0xFF4A044E)).toArgb(),
        isBold = true,
        maxWidthDp = 36,
        centered = true
    )
    val courseBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = item.courseName,
        appFont = payload.selectedFont,
        textSizeSp = (12f * fontScale).coerceIn(10.5f, 15.5f),
        colorArgb = (if (isDark) Color.White else Color(0xFF1E1B4B)).toArgb(),
        isBold = true,
        maxWidthDp = 115
    )
    val dateTimeText = if (showTime) "${item.jalaliNumericDateText} • ${item.timeText}" else item.jalaliNumericDateText
    val dateTimeBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = dateTimeText,
        appFont = payload.selectedFont,
        textSizeSp = (11.5f * fontScale).coerceIn(10f, 14.5f),
        colorArgb = (if (isDark) ExamTextGold else Color(0xFF9A3412)).toArgb(),
        isBold = true,
        maxWidthDp = 115
    )
    val circleBtnBg = WidgetVisualRenderer.renderCircleGlassButtonBitmap(appearance.bgOpacityPercent, isDark)

    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .size(21.dp)
                    .background(ImageProvider(circleBtnBg))
                    .clickable(actionStartIntentActivity(configIntent)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_settings),
                    contentDescription = "تنظیمات ویجت",
                    modifier = GlanceModifier.size(11.dp)
                )
            }
            if (showPager) {
                Spacer(modifier = GlanceModifier.width(4.dp))
                Box(
                    modifier = GlanceModifier
                        .size(21.dp)
                        .background(ImageProvider(circleBtnBg))
                        .clickable(
                            actionRunCallback<StepExamPageAction>(
                                actionParametersOf(
                                    PARAM_TOTAL_EXAMS to totalExams,
                                    PARAM_PAGE_STEP to 1,
                                    PARAM_WIDGET_GENERATION to configIntent.getLongExtra(
                                        EXTRA_WIDGET_GENERATION,
                                        -1L
                                    )
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_chevron_left),
                        contentDescription = "امتحان بعدی",
                        modifier = GlanceModifier.size(11.dp)
                    )
                }
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "امتحان بعدی",
                style = TextStyle(
                    color = ColorProvider(if (isDark) ExamTextWarm else Color(0xFF4A044E)),
                    fontSize = (10.5f * fontScale).coerceIn(9.5f, 13.5f).sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }

        Spacer(modifier = GlanceModifier.defaultWeight())

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val ringBox: @Composable () -> Unit = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = GlanceModifier.size(50.dp)
                ) {
                    Image(provider = ImageProvider(ringBmp), contentDescription = null, modifier = GlanceModifier.fillMaxSize())
                    Image(
                        provider = ImageProvider(numBmp),
                        contentDescription = daysMain,
                        modifier = GlanceModifier.padding(7.dp).wrapContentWidth().wrapContentHeight()
                    )
                }
            }
            val metaCol: @Composable (GlanceModifier) -> Unit = { mod ->
                Column(
                    modifier = mod,
                    horizontalAlignment = physicalRightHorizontalAlignment(isSystemRtl)
                ) {
                    Image(provider = ImageProvider(courseBmp), contentDescription = item.courseName, modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Image(provider = ImageProvider(dateTimeBmp), contentDescription = dateTimeText, modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
                }
            }
            if (isSystemRtl) {
                ringBox()
                Spacer(modifier = GlanceModifier.width(6.dp))
                metaCol(GlanceModifier.defaultWeight())
            } else {
                metaCol(GlanceModifier.defaultWeight())
                Spacer(modifier = GlanceModifier.width(6.dp))
                ringBox()
            }
        }
    }
}

@Composable
private fun MultiExamAuroraLayout(
    context: Context,
    payload: ExamWidgetPayload,
    shownExams: List<UpcomingExamWidgetItem>,
    totalExams: Int,
    currentIndex: Int,
    showPager: Boolean,
    showReminderBadge: Boolean,
    showTime: Boolean,
    showLocation: Boolean,
    showSeat: Boolean,
    isCompact: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    isSystemRtl: Boolean,
    configIntent: Intent
) {
    val fontScale = appearance.fontScale
    val circleBtnBg = WidgetVisualRenderer.renderCircleGlassButtonBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        accentColorArgb = if (isDark) 0xFFFDBA74.toInt() else 0xFFEA580C.toInt()
    )
    val reminderPillBg = WidgetVisualRenderer.renderAuroraPillBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        borderColorArgb = if (isDark) 0x664ADE80 else 0x5516A34A,
        fillTopArgb = if (isDark) 0x88142E24.toInt() else 0xDDDCFCE7.toInt(),
        fillBottomArgb = if (isDark) 0xAA0C1E19.toInt() else 0xDDD1FAE5.toInt(),
        dotColorArgb = 0xFF22C55E.toInt(),
        dotOnRight = false,
        widthPx = 210,
        heightPx = 50
    )
    val titleColor = if (isDark) ExamTextWarm else Color(0xFF4A044E)
    val titleBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = "امتحان‌های پیش‌رو",
        appFont = payload.selectedFont,
        textSizeSp = (12.5f * fontScale).coerceIn(10.5f, 16f),
        colorArgb = titleColor.toArgb(),
        isBold = true,
        maxWidthDp = 140
    )

    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.Top
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val actionsBlock: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = GlanceModifier
                            .size(24.dp)
                            .background(ImageProvider(circleBtnBg))
                            .clickable(actionStartIntentActivity(configIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_settings),
                            contentDescription = "تنظیمات ویجت",
                            modifier = GlanceModifier.size(12.dp)
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    if (showPager) {
                        Box(
                            modifier = GlanceModifier
                                .size(24.dp)
                                .background(ImageProvider(circleBtnBg))
                                .clickable(
                                    actionRunCallback<StepExamPageAction>(
                                        actionParametersOf(
                                            PARAM_TOTAL_EXAMS to totalExams,
                                            PARAM_PAGE_STEP to -1,
                                            PARAM_WIDGET_GENERATION to configIntent.getLongExtra(
                                                EXTRA_WIDGET_GENERATION,
                                                -1L
                                            )
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(provider = ImageProvider(R.drawable.ic_widget_chevron_right), contentDescription = "امتحان قبلی", modifier = GlanceModifier.size(12.dp))
                        }
                        Spacer(modifier = GlanceModifier.width(3.dp))
                        Text(
                            text = "${DigitFormatter.formatNumber(currentIndex + 1, payload.usePersianDigits)}/${DigitFormatter.formatNumber(totalExams, payload.usePersianDigits)}",
                            style = TextStyle(
                                color = ColorProvider(if (isDark) ExamTextGold else Color(0xFF7C2D12)),
                                fontSize = (9.5f * fontScale).coerceIn(8.5f, 12f).sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.width(3.dp))
                        Box(
                            modifier = GlanceModifier
                                .size(24.dp)
                                .background(ImageProvider(circleBtnBg))
                                .clickable(
                                    actionRunCallback<StepExamPageAction>(
                                        actionParametersOf(
                                            PARAM_TOTAL_EXAMS to totalExams,
                                            PARAM_PAGE_STEP to 1,
                                            PARAM_WIDGET_GENERATION to configIntent.getLongExtra(
                                                EXTRA_WIDGET_GENERATION,
                                                -1L
                                            )
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(provider = ImageProvider(R.drawable.ic_widget_chevron_left), contentDescription = "امتحان بعدی", modifier = GlanceModifier.size(12.dp))
                        }
                    } else {
                        Box(
                            modifier = GlanceModifier
                                .size(24.dp)
                                .background(ImageProvider(circleBtnBg))
                                .clickable(actionRunCallback<RefreshExamWidgetAction>()),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(provider = ImageProvider(R.drawable.ic_widget_refresh), contentDescription = "به‌روزرسانی", modifier = GlanceModifier.size(12.dp))
                        }
                    }
                    if (showReminderBadge) {
                        Spacer(modifier = GlanceModifier.width(5.dp))
                        Box(
                            modifier = GlanceModifier
                                .background(ImageProvider(reminderPillBg))
                                .padding(start = 14.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "یادآوری فعال",
                                style = TextStyle(
                                    color = ColorProvider(if (isDark) Color(0xFFE2FBE8) else Color(0xFF14532D)),
                                    fontSize = (8.5f * fontScale).coerceIn(8f, 11f).sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            val titleBlock: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isSystemRtl) {
                        Image(provider = ImageProvider(titleBmp), contentDescription = "امتحان‌های پیش‌رو", modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
                        Spacer(modifier = GlanceModifier.width(5.dp))
                        Image(provider = ImageProvider(R.drawable.ic_widget_exam), contentDescription = null, modifier = GlanceModifier.size(18.dp))
                    } else {
                        Image(provider = ImageProvider(R.drawable.ic_widget_exam), contentDescription = null, modifier = GlanceModifier.size(18.dp))
                        Spacer(modifier = GlanceModifier.width(5.dp))
                        Image(provider = ImageProvider(titleBmp), contentDescription = "امتحان‌های پیش‌رو", modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
                    }
                }
            }

            if (isSystemRtl) {
                titleBlock()
                Spacer(modifier = GlanceModifier.defaultWeight())
                actionsBlock()
            } else {
                actionsBlock()
                Spacer(modifier = GlanceModifier.defaultWeight())
                titleBlock()
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        shownExams.forEachIndexed { index, item ->
            MultiExamAuroraRow(
                context = context,
                selectedFont = payload.selectedFont,
                item = item,
                isPrimary = index == 0,
                isCompact = isCompact,
                showTime = showTime,
                showLocation = showLocation,
                showSeat = showSeat,
                usePersianDigits = payload.usePersianDigits,
                appearance = appearance,
                isDark = isDark,
                isSystemRtl = isSystemRtl,
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
            )
            if (index == 0) {
                Spacer(modifier = GlanceModifier.height(5.dp))
            }
        }
    }
}

@Composable
private fun MultiExamAuroraRow(
    context: Context,
    selectedFont: AppFont,
    item: UpcomingExamWidgetItem,
    isPrimary: Boolean,
    isCompact: Boolean,
    showTime: Boolean,
    showLocation: Boolean,
    showSeat: Boolean,
    usePersianDigits: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    isSystemRtl: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val fontScale = appearance.fontScale
    val tileBitmap = WidgetVisualRenderer.renderExamGlassTile(
        opacityPercent = appearance.bgOpacityPercent,
        isPrimary = isPrimary,
        isDark = isDark
    )
    val ringBmp = WidgetVisualRenderer.renderExamRingGlowBitmap(item.daysRemaining, px = 160, isDark = isDark)
    val daysNumText = when (item.daysRemaining) {
        0L -> "۰"
        else -> DigitFormatter.formatNumber(item.daysRemaining.toInt(), usePersianDigits)
    }
    val ringNumBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = daysNumText,
        appFont = selectedFont,
        textSizeSp = (12.5f * fontScale).coerceIn(10.5f, 16f),
        colorArgb = (if (isDark) Color.White else Color(0xFF4A044E)).toArgb(),
        isBold = true,
        maxWidthDp = 30,
        centered = true
    )

    val dotColor = when (item.urgency) {
        ExamUrgency.TODAY, ExamUrgency.TOMORROW -> 0xFFF43F5E.toInt()
        ExamUrgency.SOON -> 0xFFFBBF24.toInt()
        ExamUrgency.NORMAL -> 0xFF4ADE80.toInt()
    }
    val badgePillBmp = WidgetVisualRenderer.renderAuroraPillBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        borderColorArgb = dotColor,
        dotColorArgb = dotColor,
        dotOnRight = false,
        widthPx = 190,
        heightPx = 48
    )

    val metaParts = buildList {
        add(item.jalaliNumericDateText)
        if (showTime) add(item.timeText)
        if (!isCompact && showLocation && item.location.isNotBlank()) add(item.location)
        if (!isCompact && showSeat && item.seatNumber.isNotBlank()) {
            add("صندلی ${DigitFormatter.formatDigits(item.seatNumber, usePersianDigits)}")
        }
    }
    val metaLine = metaParts.joinToString(" • ")

    val titleColor = if (isDark) Color.White else Color(0xFF1E1B4B)
    val subColor = if (isDark) ExamTextWarm else Color(0xFF475569)
    val titleBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = item.courseName,
        appFont = selectedFont,
        textSizeSp = (12.5f * fontScale).coerceIn(10.5f, 15.5f),
        colorArgb = titleColor.toArgb(),
        isBold = true,
        maxWidthDp = 165
    )
    val metaBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = metaLine,
        appFont = selectedFont,
        textSizeSp = (11.5f * fontScale).coerceIn(10.5f, 14.5f),
        colorArgb = subColor.toArgb(),
        isBold = false,
        maxWidthDp = 165
    )

    Row(
        modifier = modifier
            .background(ImageProvider(tileBitmap))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val ringView: @Composable () -> Unit = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = GlanceModifier.size(42.dp)
            ) {
                Image(provider = ImageProvider(ringBmp), contentDescription = null, modifier = GlanceModifier.fillMaxSize())
                Image(
                    provider = ImageProvider(ringNumBmp),
                    contentDescription = daysNumText,
                    modifier = GlanceModifier.padding(6.dp).wrapContentWidth().wrapContentHeight()
                )
            }
        }
        val textCol: @Composable (GlanceModifier) -> Unit = { colMod ->
            Column(
                modifier = colMod,
                horizontalAlignment = physicalRightHorizontalAlignment(isSystemRtl)
            ) {
                Image(provider = ImageProvider(titleBmp), contentDescription = item.courseName, modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
                Spacer(modifier = GlanceModifier.height(2.dp))
                Image(provider = ImageProvider(metaBmp), contentDescription = metaLine, modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
            }
        }
        val badgeView: @Composable () -> Unit = {
            Box(
                modifier = GlanceModifier
                    .background(ImageProvider(badgePillBmp))
                    .padding(start = 14.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.countdownBadge,
                    style = TextStyle(
                        color = ColorProvider(if (isDark) Color.White else Color(0xFF1E1B4B)),
                        fontSize = (9.5f * fontScale).coerceIn(8.5f, 12.5f).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    maxLines = 1
                )
            }
        }

        if (isSystemRtl) {
            ringView()
            Spacer(modifier = GlanceModifier.width(7.dp))
            textCol(GlanceModifier.defaultWeight())
            Spacer(modifier = GlanceModifier.width(6.dp))
            badgeView()
        } else {
            badgeView()
            Spacer(modifier = GlanceModifier.width(6.dp))
            textCol(GlanceModifier.defaultWeight())
            Spacer(modifier = GlanceModifier.width(7.dp))
            ringView()
        }
    }
}

@Composable
private fun EmptyExamAuroraState(
    context: Context,
    payload: ExamWidgetPayload,
    isCompact: Boolean,
    isStrip4x1: Boolean = false,
    isDark: Boolean,
    fontScale: Float,
    isSystemRtl: Boolean,
    appearance: WidgetAppearancePrefs,
    configIntent: Intent
) {
    val circleBtnBg = WidgetVisualRenderer.renderCircleGlassButtonBitmap(appearance.bgOpacityPercent, isDark)
    val primaryColor = if (isDark) Color.White else Color(0xFF3B0764)
    val subColor = if (isDark) ExamTextWarm else Color(0xFF6B21A8)
    val title = if (payload.hasAnyProfile) "امتحان بعدی ثبت نشده" else "پروفایلی یافت نشد"
    val bmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = title,
        appFont = payload.selectedFont,
        textSizeSp = (13f * fontScale).coerceIn(11f, 16f),
        colorArgb = primaryColor.toArgb(),
        isBold = true,
        maxWidthDp = 175
    )

    if (isStrip4x1) {
        Row(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .size(24.dp)
                    .background(ImageProvider(circleBtnBg))
                    .clickable(actionStartIntentActivity(configIntent)),
                contentAlignment = Alignment.Center
            ) {
                Image(provider = ImageProvider(R.drawable.ic_widget_settings), contentDescription = "تنظیمات ویجت", modifier = GlanceModifier.size(12.dp))
            }
            Spacer(modifier = GlanceModifier.width(8.dp))
            Column(
                modifier = GlanceModifier.defaultWeight(),
                horizontalAlignment = physicalRightHorizontalAlignment(isSystemRtl)
            ) {
                Image(provider = ImageProvider(bmp), contentDescription = title, modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
                Text(
                    text = "برای ثبت تاریخ امتحان وارد ترمینو شوید",
                    style = TextStyle(
                        color = ColorProvider(subColor),
                        fontSize = (10.5f * fontScale).coerceIn(9.5f, 13f).sp,
                        textAlign = physicalRightTextAlign()
                    ),
                    maxLines = 1
                )
            }
        }
        return
    }

    Column(modifier = GlanceModifier.fillMaxSize()) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .size(24.dp)
                    .background(ImageProvider(circleBtnBg))
                    .clickable(actionStartIntentActivity(configIntent)),
                contentAlignment = Alignment.Center
            ) {
                Image(provider = ImageProvider(R.drawable.ic_widget_settings), contentDescription = "تنظیمات ویجت", modifier = GlanceModifier.size(12.dp))
            }
            Spacer(modifier = GlanceModifier.width(4.dp))
            Box(
                modifier = GlanceModifier
                    .size(24.dp)
                    .background(ImageProvider(circleBtnBg))
                    .clickable(actionRunCallback<RefreshExamWidgetAction>()),
                contentAlignment = Alignment.Center
            ) {
                Image(provider = ImageProvider(R.drawable.ic_widget_refresh), contentDescription = "به‌روزرسانی", modifier = GlanceModifier.size(12.dp))
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
        }

        Row(
            modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val textBlock: @Composable (GlanceModifier) -> Unit = { mod ->
                Column(modifier = mod, horizontalAlignment = physicalRightHorizontalAlignment(isSystemRtl)) {
                    Image(provider = ImageProvider(bmp), contentDescription = title, modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    Text(
                        text = "برای ثبت تاریخ امتحان وارد ترمینو شوید",
                        style = TextStyle(
                            color = ColorProvider(subColor),
                            fontSize = (10.5f * fontScale).coerceIn(9.5f, 13.5f).sp,
                            textAlign = physicalRightTextAlign()
                        ),
                        maxLines = 2
                    )
                }
            }
            if (isSystemRtl) {
                textBlock(GlanceModifier.defaultWeight())
                if (!isCompact) {
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Image(provider = ImageProvider(R.drawable.img_widget_exam_hero_3d), contentDescription = null, modifier = GlanceModifier.size(76.dp))
                }
            } else {
                if (!isCompact) {
                    Image(provider = ImageProvider(R.drawable.img_widget_exam_hero_3d), contentDescription = null, modifier = GlanceModifier.size(76.dp))
                    Spacer(modifier = GlanceModifier.width(8.dp))
                }
                textBlock(GlanceModifier.defaultWeight())
            }
        }
    }
}

class ExamCountdownWidgetReceiver : SerializedWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExamCountdownWidget()

    override suspend fun updateWidgets(context: Context, appWidgetIds: IntArray) {
        WidgetUpdater.updateExamWidgets(context, appWidgetIds)
    }
}
