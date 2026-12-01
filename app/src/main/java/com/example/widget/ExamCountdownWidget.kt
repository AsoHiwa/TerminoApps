package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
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
import androidx.glance.appwidget.GlanceAppWidgetReceiver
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
import kotlinx.coroutines.withContext

private val PARAM_TOTAL_EXAMS = ActionParameters.Key<Int>("param_total_exams")
private val PARAM_PAGE_STEP = ActionParameters.Key<Int>("param_page_step")

class RefreshExamWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        ExamCountdownWidget().update(context, glanceId)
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
        updateAppWidgetState(
            context = context,
            definition = PreferencesGlanceStateDefinition,
            glanceId = glanceId
        ) { prefs ->
            prefs.toMutablePreferences().apply {
                val current = this[WidgetAppearancePrefs.KEY_EXAM_PAGE_INDEX] ?: 0
                val next = (((current + step) % total) + total) % total
                this[WidgetAppearancePrefs.KEY_EXAM_PAGE_INDEX] = next
            }
        }
        ExamCountdownWidget().update(context, glanceId)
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

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(110.dp, 90.dp),
            DpSize(220.dp, 120.dp),
            DpSize(300.dp, 200.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }
            .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        val isSystemRtl = WidgetVisualRenderer.isHostRtl(context)
        val payload = withContext(Dispatchers.IO) {
            WidgetDataLoader.loadExamWidgetPayload(context, maxCount = 30)
        }
        val configIntent = Intent(context, ExamWidgetConfigureActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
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
    val isCompact = size.width < 205.dp || size.height < 110.dp
    val isExpanded = size.width >= 285.dp && size.height >= 165.dp

    val effectiveCount = if (isCompact) 1 else displayCount.coerceIn(1, 2)
    val (resolvedIndex, shownExams) = resolveExamPageWindow(payload.exams, pageIndex, effectiveCount)
    val fontScale = appearance.fontScale
    val bgBitmap = WidgetVisualRenderer.renderExamGlassBackground(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark
    )
    val outerPadH = if (isCompact) 7.dp else 10.dp
    val outerPadV = if (isCompact) 6.dp else 9.dp
    val showPager = payload.exams.size > 1

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(bgBitmap))
            .padding(horizontal = outerPadH, vertical = outerPadV)
            .clickable(actionStartIntentActivity(openExamsIntent))
    ) {
        ExamWidgetHeaderRow(
            context = context,
            selectedFont = payload.selectedFont,
            totalExams = payload.exams.size,
            currentIndex = resolvedIndex,
            showPager = showPager,
            showReminderBadge = showReminderBadge && payload.examRemindersEnabled && !isCompact,
            isCompact = isCompact,
            isDark = isDark,
            fontScale = fontScale,
            isSystemRtl = isSystemRtl,
            usePersianDigits = payload.usePersianDigits,
            configIntent = configIntent
        )

        Spacer(modifier = GlanceModifier.height(if (isCompact) 4.dp else 6.dp))

        if (shownExams.isEmpty()) {
            val emptyTile = WidgetVisualRenderer.renderExamGlassTile(
                opacityPercent = appearance.bgOpacityPercent,
                isPrimary = true,
                isDark = isDark
            )
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(emptyTile))
                    .padding(if (isCompact) 7.dp else 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSystemRtl) {
                        Column(
                            modifier = GlanceModifier.defaultWeight(),
                            horizontalAlignment = physicalRightHorizontalAlignment(true)
                        ) {
                            EmptyExamTextBlock(context, payload.selectedFont, payload.hasAnyProfile, fontScale, isDark)
                        }
                        if (!isCompact) {
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Image(
                                provider = ImageProvider(R.drawable.img_widget_hourglass_3d),
                                contentDescription = null,
                                modifier = GlanceModifier.size(42.dp)
                            )
                        }
                    } else {
                        if (!isCompact) {
                            Image(
                                provider = ImageProvider(R.drawable.img_widget_hourglass_3d),
                                contentDescription = null,
                                modifier = GlanceModifier.size(42.dp)
                            )
                            Spacer(modifier = GlanceModifier.width(8.dp))
                        }
                        Column(
                            modifier = GlanceModifier.defaultWeight(),
                            horizontalAlignment = physicalRightHorizontalAlignment(false)
                        ) {
                            EmptyExamTextBlock(context, payload.selectedFont, payload.hasAnyProfile, fontScale, isDark)
                        }
                    }
                }
            }
        } else if (shownExams.size == 1) {
            SingleExamShowcaseCard(
                context = context,
                selectedFont = payload.selectedFont,
                item = shownExams.first(),
                isCompact = isCompact,
                isExpanded = isExpanded,
                showTime = showTime,
                showLocation = showLocation,
                showSeat = showSeat,
                usePersianDigits = payload.usePersianDigits,
                appearance = appearance,
                isDark = isDark,
                isSystemRtl = isSystemRtl,
                modifier = GlanceModifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.Top
            ) {
                shownExams.forEachIndexed { index, item ->
                    MultiExamRowCard(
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
    }
}

@Composable
private fun ExamWidgetHeaderRow(
    context: Context,
    selectedFont: AppFont,
    totalExams: Int,
    currentIndex: Int,
    showPager: Boolean,
    showReminderBadge: Boolean,
    isCompact: Boolean,
    isDark: Boolean,
    fontScale: Float,
    isSystemRtl: Boolean,
    usePersianDigits: Boolean,
    configIntent: Intent
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSystemRtl) {
            ExamHeaderTitleGroup(context, selectedFont, isCompact, isDark, fontScale, iconOnRight = false)
            Spacer(modifier = GlanceModifier.defaultWeight())
            ExamHeaderActionGroup(
                totalExams = totalExams,
                currentIndex = currentIndex,
                showPager = showPager,
                showReminderBadge = showReminderBadge,
                isCompact = isCompact,
                isDark = isDark,
                fontScale = fontScale,
                usePersianDigits = usePersianDigits,
                configIntent = configIntent
            )
        } else {
            ExamHeaderActionGroup(
                totalExams = totalExams,
                currentIndex = currentIndex,
                showPager = showPager,
                showReminderBadge = showReminderBadge,
                isCompact = isCompact,
                isDark = isDark,
                fontScale = fontScale,
                usePersianDigits = usePersianDigits,
                configIntent = configIntent
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            ExamHeaderTitleGroup(context, selectedFont, isCompact, isDark, fontScale, iconOnRight = true)
        }
    }
}

@Composable
private fun ExamHeaderTitleGroup(
    context: Context,
    selectedFont: AppFont,
    isCompact: Boolean,
    isDark: Boolean,
    fontScale: Float,
    iconOnRight: Boolean = false
) {
    val titleColor = if (isDark) ExamTextWarm else Color(0xFF4A044E)
    val titleBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = "امتحان بعدی",
        appFont = selectedFont,
        textSizeSp = ((if (isCompact) 11.5f else 13f) * fontScale).coerceIn(10f, 16f),
        colorArgb = titleColor.toArgb(),
        isBold = true,
        maxWidthDp = if (isCompact) 88 else 120
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!iconOnRight) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_exam),
                contentDescription = "امتحان بعدی",
                modifier = GlanceModifier.size(if (isCompact) 16.dp else 20.dp)
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
        }
        Image(
            provider = ImageProvider(titleBmp),
            contentDescription = "امتحان بعدی",
            modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
        )
        if (iconOnRight) {
            Spacer(modifier = GlanceModifier.width(4.dp))
            Image(
                provider = ImageProvider(R.drawable.ic_widget_exam),
                contentDescription = "امتحان بعدی",
                modifier = GlanceModifier.size(if (isCompact) 16.dp else 20.dp)
            )
        }
    }
}

@Composable
private fun ExamHeaderActionGroup(
    totalExams: Int,
    currentIndex: Int,
    showPager: Boolean,
    showReminderBadge: Boolean,
    isCompact: Boolean,
    isDark: Boolean,
    fontScale: Float,
    usePersianDigits: Boolean,
    configIntent: Intent
) {
    val controlBg = if (isDark) R.drawable.widget_card_exam_secondary else R.drawable.widget_gold_pill
    val btnSize = if (isCompact) 22.dp else 25.dp
    val iconSize = if (isCompact) 12.dp else 14.dp
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = GlanceModifier
                .size(btnSize)
                .background(ImageProvider(controlBg))
                .clickable(actionStartIntentActivity(configIntent)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_settings),
                contentDescription = "تنظیمات ویجت",
                modifier = GlanceModifier.size(iconSize)
            )
        }
        Spacer(modifier = GlanceModifier.width(4.dp))
        if (showPager) {
            Box(
                modifier = GlanceModifier
                    .size(btnSize)
                    .background(ImageProvider(controlBg))
                    .clickable(
                        actionRunCallback<StepExamPageAction>(
                            actionParametersOf(
                                PARAM_TOTAL_EXAMS to totalExams,
                                PARAM_PAGE_STEP to -1
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_chevron_right),
                    contentDescription = "امتحان قبلی",
                    modifier = GlanceModifier.size(iconSize)
                )
            }
            if (!isCompact) {
                Spacer(modifier = GlanceModifier.width(3.dp))
                Text(
                    text = "${DigitFormatter.formatNumber(currentIndex + 1, usePersianDigits)}/${DigitFormatter.formatNumber(totalExams, usePersianDigits)}",
                    style = TextStyle(
                        color = ColorProvider(if (isDark) ExamTextGold else Color(0xFF7C2D12)),
                        fontSize = (9.5f * fontScale).coerceIn(8.5f, 12f).sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.width(3.dp))
            } else {
                Spacer(modifier = GlanceModifier.width(3.dp))
            }
            Box(
                modifier = GlanceModifier
                    .size(btnSize)
                    .background(ImageProvider(controlBg))
                    .clickable(
                        actionRunCallback<StepExamPageAction>(
                            actionParametersOf(
                                PARAM_TOTAL_EXAMS to totalExams,
                                PARAM_PAGE_STEP to 1
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_chevron_left),
                    contentDescription = "امتحان بعدی",
                    modifier = GlanceModifier.size(iconSize)
                )
            }
        } else {
            Box(
                modifier = GlanceModifier
                    .size(btnSize)
                    .background(ImageProvider(controlBg))
                    .clickable(actionRunCallback<RefreshExamWidgetAction>()),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = "به‌روزرسانی",
                    modifier = GlanceModifier.size(iconSize)
                )
            }
        }
        if (showReminderBadge && !isCompact) {
            Spacer(modifier = GlanceModifier.width(4.dp))
            Box(
                modifier = GlanceModifier
                    .background(ImageProvider(R.drawable.widget_emerald_pill))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "یادآوری فعال",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF4ADE80)),
                        fontSize = (8.5f * fontScale).coerceIn(8f, 11f).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun EmptyExamTextBlock(
    context: Context,
    selectedFont: AppFont,
    hasAnyProfile: Boolean,
    fontScale: Float,
    isDark: Boolean
) {
    val primaryColor = if (isDark) Color.White else Color(0xFF3B0764)
    val subColor = if (isDark) ExamTextMuted else Color(0xFF6B21A8)
    val title = if (hasAnyProfile) "امتحان بعدی ثبت نشده" else "پروفایلی یافت نشد"
    val bmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = title,
        appFont = selectedFont,
        textSizeSp = (12.5f * fontScale).coerceIn(11f, 16f),
        colorArgb = primaryColor.toArgb(),
        isBold = true,
        maxWidthDp = 175
    )
    Image(
        provider = ImageProvider(bmp),
        contentDescription = title,
        modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
    )
    Spacer(modifier = GlanceModifier.height(3.dp))
    Text(
        text = "برای ثبت تاریخ امتحان وارد ترمینو شوید",
        style = TextStyle(
            color = ColorProvider(subColor),
            fontSize = (9.5f * fontScale).coerceIn(8.5f, 12.5f).sp,
            textAlign = physicalRightTextAlign()
        ),
        maxLines = 2
    )
}

@Composable
private fun SingleExamShowcaseCard(
    context: Context,
    selectedFont: AppFont,
    item: UpcomingExamWidgetItem,
    isCompact: Boolean,
    isExpanded: Boolean,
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
        isPrimary = true,
        isDark = isDark
    )
    val ringSize = when {
        isCompact -> 46.dp
        isExpanded -> 68.dp
        else -> 58.dp
    }
    val ringBitmap = WidgetVisualRenderer.buildCountdownRingBitmap(
        daysRemaining = item.daysRemaining,
        px = 180,
        isDark = isDark
    )
    val daysMain = when (item.daysRemaining) {
        0L -> "امروز"
        1L -> "فردا"
        else -> DigitFormatter.formatNumber(item.daysRemaining.toInt(), usePersianDigits)
    }
    val daysSub = when (item.daysRemaining) {
        0L -> "روز آزمون"
        1L -> "نزدیک"
        else -> "روز مانده"
    }

    Row(
        modifier = modifier
            .background(ImageProvider(tileBitmap))
            .padding(horizontal = if (isCompact) 7.dp else 10.dp, vertical = if (isCompact) 5.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSystemRtl) {
            ExamSingleDetailsColumn(
                context = context,
                selectedFont = selectedFont,
                item = item,
                isCompact = isCompact,
                showTime = showTime,
                showLocation = showLocation,
                showSeat = showSeat,
                usePersianDigits = usePersianDigits,
                fontScale = fontScale,
                isDark = isDark,
                isSystemRtl = true,
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(modifier = GlanceModifier.width(if (isCompact) 5.dp else 8.dp))
            ExamCountdownBadgeColumn(
                context = context,
                selectedFont = selectedFont,
                item = item,
                daysMain = daysMain,
                daysSub = daysSub,
                ringSize = ringSize,
                ringBitmap = ringBitmap,
                isCompact = isCompact,
                isDark = isDark,
                fontScale = fontScale
            )
        } else {
            ExamCountdownBadgeColumn(
                context = context,
                selectedFont = selectedFont,
                item = item,
                daysMain = daysMain,
                daysSub = daysSub,
                ringSize = ringSize,
                ringBitmap = ringBitmap,
                isCompact = isCompact,
                isDark = isDark,
                fontScale = fontScale
            )
            Spacer(modifier = GlanceModifier.width(if (isCompact) 5.dp else 8.dp))
            ExamSingleDetailsColumn(
                context = context,
                selectedFont = selectedFont,
                item = item,
                isCompact = isCompact,
                showTime = showTime,
                showLocation = showLocation,
                showSeat = showSeat,
                usePersianDigits = usePersianDigits,
                fontScale = fontScale,
                isDark = isDark,
                isSystemRtl = false,
                modifier = GlanceModifier.defaultWeight()
            )
        }
    }
}

@Composable
private fun ExamCountdownBadgeColumn(
    context: Context,
    selectedFont: AppFont,
    item: UpcomingExamWidgetItem,
    daysMain: String,
    daysSub: String,
    ringSize: androidx.compose.ui.unit.Dp,
    ringBitmap: android.graphics.Bitmap,
    isCompact: Boolean,
    isDark: Boolean,
    fontScale: Float
) {
    val numberColor = when {
        item.urgency == ExamUrgency.TODAY || item.urgency == ExamUrgency.TOMORROW -> {
            if (isDark) Color(0xFFFCA5A5) else Color(0xFFBE123C)
        }
        isDark -> ExamTextGold
        else -> Color(0xFF9A3412)
    }
    val subColor = if (isDark) ExamTextMuted else Color(0xFF6B21A8)
    val mainSp = if (item.daysRemaining <= 1L) {
        ((if (isCompact) 12.5f else 15.5f) * fontScale).coerceIn(11f, 20f)
    } else {
        ((if (isCompact) 19f else 25f) * fontScale).coerceIn(16f, 32f)
    }
    val numberBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = daysMain,
        appFont = selectedFont,
        textSizeSp = mainSp,
        colorArgb = numberColor.toArgb(),
        isBold = true,
        maxWidthDp = if (isCompact) 56 else 78,
        centered = true
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
        modifier = GlanceModifier.width(if (isCompact) 58.dp else 80.dp)
    ) {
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
                provider = ImageProvider(R.drawable.img_widget_hourglass_3d),
                contentDescription = "ساعت شنی",
                modifier = GlanceModifier.size(if (isCompact) 22.dp else 32.dp)
            )
        }
        Spacer(modifier = GlanceModifier.height(1.dp))
        Image(
            provider = ImageProvider(numberBmp),
            contentDescription = daysMain,
            modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
        )
        Text(
            text = daysSub,
            style = TextStyle(
                color = ColorProvider(subColor),
                fontSize = ((if (isCompact) 8.5f else 9.5f) * fontScale).coerceIn(8f, 12.5f).sp,
                textAlign = TextAlign.Center
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun ExamSingleDetailsColumn(
    context: Context,
    selectedFont: AppFont,
    item: UpcomingExamWidgetItem,
    isCompact: Boolean,
    showTime: Boolean,
    showLocation: Boolean,
    showSeat: Boolean,
    usePersianDigits: Boolean,
    fontScale: Float,
    isDark: Boolean,
    isSystemRtl: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val courseColor = if (isDark) Color.White else Color(0xFF1E1B4B)
    val dateColor = if (isDark) ExamTextGold else Color(0xFFB45309)
    val metaColor = if (isDark) Color(0xFFE2E8F0) else Color(0xFF334155)
    val seatColor = if (isDark) Color(0xFFDDD6FE) else Color(0xFF5B21B6)

    val courseBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = item.courseName,
        appFont = selectedFont,
        textSizeSp = ((if (isCompact) 12.5f else 14.5f) * fontScale).coerceIn(11f, 19f),
        colorArgb = courseColor.toArgb(),
        isBold = true,
        maxWidthDp = if (isCompact) 110 else 190
    )

    Column(
        modifier = modifier,
        horizontalAlignment = physicalRightHorizontalAlignment(isSystemRtl),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            provider = ImageProvider(courseBmp),
            contentDescription = item.courseName,
            modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
        )
        Spacer(modifier = GlanceModifier.height(if (isCompact) 2.dp else 4.dp))

        val dateTimeText = if (showTime) {
            "${item.jalaliNumericDateText} (${item.dayName}) • ${item.timeText}"
        } else {
            "${item.jalaliNumericDateText} (${item.dayName})"
        }
        ExamRightAlignedMetaRow(
            iconRes = R.drawable.ic_widget_clock,
            text = dateTimeText,
            textColor = dateColor,
            fontSizeSp = ((if (isCompact) 9.5f else 10.5f) * fontScale).coerceIn(8.5f, 14f),
            isBold = true,
            isSystemRtl = isSystemRtl
        )

        if (showLocation) {
            Spacer(modifier = GlanceModifier.height(2.dp))
            ExamRightAlignedMetaRow(
                iconRes = R.drawable.ic_widget_location,
                text = item.location.ifBlank { "مکان ثبت نشده" },
                textColor = metaColor,
                fontSizeSp = ((if (isCompact) 9f else 10f) * fontScale).coerceIn(8.5f, 13.5f),
                isBold = false,
                isSystemRtl = isSystemRtl
            )
        }

        // Only display seat row when recorded AND toggle enabled AND not compact
        if (!isCompact && showSeat && item.seatNumber.isNotBlank()) {
            Spacer(modifier = GlanceModifier.height(2.dp))
            ExamRightAlignedMetaRow(
                iconRes = R.drawable.ic_widget_seat,
                text = "صندلی: ${DigitFormatter.formatDigits(item.seatNumber, usePersianDigits)}",
                textColor = seatColor,
                fontSizeSp = (10f * fontScale).coerceIn(8.5f, 13.5f),
                isBold = false,
                isSystemRtl = isSystemRtl
            )
        }
    }
}

@Composable
private fun ExamRightAlignedMetaRow(
    iconRes: Int,
    text: String,
    textColor: Color,
    fontSizeSp: Float,
    isBold: Boolean,
    isSystemRtl: Boolean
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSystemRtl) {
            Image(
                provider = ImageProvider(iconRes),
                contentDescription = null,
                modifier = GlanceModifier.size(11.dp)
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            Text(
                text = text,
                style = TextStyle(
                    color = ColorProvider(textColor),
                    fontSize = fontSizeSp.sp,
                    fontWeight = if (isBold) FontWeight.Medium else FontWeight.Normal,
                    textAlign = physicalRightTextAlign()
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
        } else {
            Text(
                text = text,
                style = TextStyle(
                    color = ColorProvider(textColor),
                    fontSize = fontSizeSp.sp,
                    fontWeight = if (isBold) FontWeight.Medium else FontWeight.Normal,
                    textAlign = physicalRightTextAlign()
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            Image(
                provider = ImageProvider(iconRes),
                contentDescription = null,
                modifier = GlanceModifier.size(11.dp)
            )
        }
    }
}

@Composable
private fun MultiExamRowCard(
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
    val pillRes = when (item.urgency) {
        ExamUrgency.TODAY, ExamUrgency.TOMORROW -> R.drawable.widget_urgent_pill
        ExamUrgency.SOON -> R.drawable.widget_gold_pill
        ExamUrgency.NORMAL -> R.drawable.widget_emerald_pill
    }
    val pillTextColor = when (item.urgency) {
        ExamUrgency.TODAY, ExamUrgency.TOMORROW -> Color.White
        ExamUrgency.SOON -> Color(0xFF191200)
        ExamUrgency.NORMAL -> Color(0xFF4ADE80)
    }

    val metaParts = buildList {
        add(item.jalaliNumericDateText)
        if (showTime) add(item.timeText)
        if (!isCompact && showLocation && item.location.isNotBlank()) add(item.location)
        if (!isCompact && showSeat && item.seatNumber.isNotBlank()) {
            add("صندلی ${DigitFormatter.formatDigits(item.seatNumber, usePersianDigits)}")
        }
    }
    val metaLine = metaParts.joinToString(" • ")

    Row(
        modifier = modifier
            .background(ImageProvider(tileBitmap))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSystemRtl) {
            if (isPrimary) {
                MiniCountdownHourglass(item.daysRemaining, isDark)
                Spacer(modifier = GlanceModifier.width(7.dp))
            }
            Column(
                modifier = GlanceModifier.defaultWeight(),
                horizontalAlignment = physicalRightHorizontalAlignment(true)
            ) {
                MultiExamTextBlock(context, selectedFont, item.courseName, metaLine, isCompact, isDark, fontScale)
            }
            Spacer(modifier = GlanceModifier.width(6.dp))
            MultiExamBadgePill(item.countdownBadge, pillRes, pillTextColor, fontScale)
        } else {
            MultiExamBadgePill(item.countdownBadge, pillRes, pillTextColor, fontScale)
            Spacer(modifier = GlanceModifier.width(6.dp))
            Column(
                modifier = GlanceModifier.defaultWeight(),
                horizontalAlignment = physicalRightHorizontalAlignment(false)
            ) {
                MultiExamTextBlock(context, selectedFont, item.courseName, metaLine, isCompact, isDark, fontScale)
            }
            if (isPrimary) {
                Spacer(modifier = GlanceModifier.width(7.dp))
                MiniCountdownHourglass(item.daysRemaining, isDark)
            }
        }
    }
}

@Composable
private fun MiniCountdownHourglass(daysRemaining: Long, isDark: Boolean) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = GlanceModifier.size(36.dp)
    ) {
        Image(
            provider = ImageProvider(
                WidgetVisualRenderer.buildCountdownRingBitmap(daysRemaining, px = 116, isDark = isDark)
            ),
            contentDescription = null,
            modifier = GlanceModifier.fillMaxSize()
        )
        Image(
            provider = ImageProvider(R.drawable.img_widget_hourglass_3d),
            contentDescription = null,
            modifier = GlanceModifier.size(20.dp)
        )
    }
}

@Composable
private fun MultiExamTextBlock(
    context: Context,
    selectedFont: AppFont,
    courseName: String,
    metaLine: String,
    isCompact: Boolean,
    isDark: Boolean,
    fontScale: Float
) {
    val titleColor = if (isDark) Color.White else Color(0xFF1E1B4B)
    val subColor = if (isDark) ExamTextMuted else Color(0xFF475569)
    val titleBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = courseName,
        appFont = selectedFont,
        textSizeSp = ((if (isCompact) 11.5f else 12.5f) * fontScale).coerceIn(10f, 16.5f),
        colorArgb = titleColor.toArgb(),
        isBold = true,
        maxWidthDp = 155
    )
    Image(
        provider = ImageProvider(titleBmp),
        contentDescription = courseName,
        modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
    )
    Spacer(modifier = GlanceModifier.height(1.dp))
    Text(
        text = metaLine,
        style = TextStyle(
            color = ColorProvider(subColor),
            fontSize = (9.5f * fontScale).coerceIn(8.5f, 13f).sp,
            textAlign = physicalRightTextAlign()
        ),
        maxLines = 1,
        modifier = GlanceModifier.fillMaxWidth()
    )
}

@Composable
private fun MultiExamBadgePill(
    badgeText: String,
    pillRes: Int,
    pillTextColor: Color,
    fontScale: Float
) {
    Box(
        modifier = GlanceModifier
            .background(ImageProvider(pillRes))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = badgeText,
            style = TextStyle(
                color = ColorProvider(pillTextColor),
                fontSize = (10f * fontScale).coerceIn(8.5f, 13.5f).sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            ),
            maxLines = 1
        )
    }
}

class ExamCountdownWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExamCountdownWidget()
}
