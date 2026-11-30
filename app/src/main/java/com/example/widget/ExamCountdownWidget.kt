package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity as actionStartIntentActivity
import androidx.glance.appwidget.provideContent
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RefreshExamWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        ExamCountdownWidget().update(context, glanceId)
    }
}

class ExamCountdownWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(180.dp, 95.dp),
            DpSize(250.dp, 120.dp),
            DpSize(310.dp, 200.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }
            .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        val isSystemRtl = WidgetVisualRenderer.isHostRtl(context)
        val payload = withContext(Dispatchers.IO) {
            WidgetDataLoader.loadExamWidgetPayload(context, maxCount = 2)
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
            val appearance = WidgetAppearancePrefs.fromPreferences(prefs)
            ExamCountdownWidgetContent(
                payload = payload,
                displayCount = displayCount,
                appearance = appearance,
                isSystemRtl = isSystemRtl,
                configIntent = configIntent,
                openExamsIntent = openExamsIntent
            )
        }
    }

    companion object {
        val KEY_EXAM_DISPLAY_COUNT = intPreferencesKey("exam_display_count")
        const val DEFAULT_DISPLAY_COUNT = 1
    }
}

@Composable
private fun ExamCountdownWidgetContent(
    payload: ExamWidgetPayload,
    displayCount: Int,
    appearance: WidgetAppearancePrefs,
    isSystemRtl: Boolean,
    configIntent: Intent,
    openExamsIntent: Intent
) {
    val size = LocalSize.current
    val isCompact = size.width < 220.dp
    val shownExams = payload.exams.take(displayCount)
    val fontScale = appearance.fontScale
    val bgBitmap = WidgetVisualRenderer.renderExamGlassBackground(appearance.bgOpacityPercent)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(bgBitmap))
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .clickable(actionStartIntentActivity(openExamsIntent))
    ) {
        // Header Row (Controls on physical LEFT, Title + Enlarged Icon on physical RIGHT)
        ExamWidgetHeaderRow(
            displayCount = displayCount,
            isCompact = isCompact,
            fontScale = fontScale,
            isSystemRtl = isSystemRtl,
            configIntent = configIntent
        )

        Spacer(modifier = GlanceModifier.height(6.dp))

        if (shownExams.isEmpty()) {
            val emptyTile = WidgetVisualRenderer.renderExamGlassTile(appearance.bgOpacityPercent, isPrimary = true)
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(emptyTile))
                    .padding(10.dp),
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
                            EmptyExamTextBlock(payload.hasAnyProfile, fontScale)
                        }
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Image(
                            provider = ImageProvider(R.drawable.img_widget_hourglass_3d),
                            contentDescription = null,
                            modifier = GlanceModifier.size(46.dp)
                        )
                    } else {
                        Image(
                            provider = ImageProvider(R.drawable.img_widget_hourglass_3d),
                            contentDescription = null,
                            modifier = GlanceModifier.size(46.dp)
                        )
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Column(
                            modifier = GlanceModifier.defaultWeight(),
                            horizontalAlignment = physicalRightHorizontalAlignment(false)
                        ) {
                            EmptyExamTextBlock(payload.hasAnyProfile, fontScale)
                        }
                    }
                }
            }
        } else if (shownExams.size == 1) {
            SingleExamShowcaseCard(
                item = shownExams.first(),
                isCompact = isCompact,
                usePersianDigits = payload.usePersianDigits,
                appearance = appearance,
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
                        item = item,
                        isPrimary = index == 0,
                        isCompact = isCompact,
                        usePersianDigits = payload.usePersianDigits,
                        appearance = appearance,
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
    displayCount: Int,
    isCompact: Boolean,
    fontScale: Float,
    isSystemRtl: Boolean,
    configIntent: Intent
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSystemRtl) {
            // Physical RIGHT on RTL: Icon + Title
            ExamHeaderTitleGroup(fontScale)
            Spacer(modifier = GlanceModifier.defaultWeight())
            // Physical LEFT on RTL: Pill + Refresh + Settings
            ExamHeaderActionGroup(displayCount, isCompact, fontScale, configIntent)
        } else {
            // Physical LEFT on LTR: Settings + Refresh + Pill
            ExamHeaderActionGroup(displayCount, isCompact, fontScale, configIntent)
            Spacer(modifier = GlanceModifier.defaultWeight())
            // Physical RIGHT on LTR: Title + Icon
            ExamHeaderTitleGroup(fontScale, iconOnRight = true)
        }
    }
}

@Composable
private fun ExamHeaderTitleGroup(
    fontScale: Float,
    iconOnRight: Boolean = false
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!iconOnRight) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_exam),
                contentDescription = "آزمون پیش رو",
                modifier = GlanceModifier.size(22.dp)
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
        }
        Text(
            text = "آزمون پیش رو",
            style = TextStyle(
                color = ColorProvider(ExamTextWarm),
                fontSize = (13f * fontScale).coerceIn(11f, 17f).sp,
                fontWeight = FontWeight.Bold,
                textAlign = physicalRightTextAlign()
            ),
            maxLines = 1
        )
        if (iconOnRight) {
            Spacer(modifier = GlanceModifier.width(6.dp))
            Image(
                provider = ImageProvider(R.drawable.ic_widget_exam),
                contentDescription = "آزمون پیش رو",
                modifier = GlanceModifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun ExamHeaderActionGroup(
    displayCount: Int,
    isCompact: Boolean,
    fontScale: Float,
    configIntent: Intent
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = GlanceModifier
                .size(26.dp)
                .background(ImageProvider(R.drawable.widget_card_exam_secondary))
                .clickable(actionStartIntentActivity(configIntent)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_settings),
                contentDescription = "تنظیمات ویجت",
                modifier = GlanceModifier.size(14.dp)
            )
        }
        Spacer(modifier = GlanceModifier.width(5.dp))
        Box(
            modifier = GlanceModifier
                .size(26.dp)
                .background(ImageProvider(R.drawable.widget_card_exam_secondary))
                .clickable(actionRunCallback<RefreshExamWidgetAction>()),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_refresh),
                contentDescription = "به‌روزرسانی",
                modifier = GlanceModifier.size(14.dp)
            )
        }
        if (!isCompact) {
            Spacer(modifier = GlanceModifier.width(5.dp))
            Box(
                modifier = GlanceModifier
                    .background(ImageProvider(R.drawable.widget_card_exam_secondary))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (displayCount == 2) "۲ آزمون" else "تک‌آزمون",
                    style = TextStyle(
                        color = ColorProvider(ExamTextGold),
                        fontSize = (10f * fontScale).coerceIn(9f, 13f).sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun EmptyExamTextBlock(hasAnyProfile: Boolean, fontScale: Float) {
    Text(
        text = if (hasAnyProfile) "آزمون پیش‌رویی ثبت نشده" else "پروفایلی یافت نشد",
        style = TextStyle(
            color = ColorProvider(Color.White),
            fontSize = (13f * fontScale).sp,
            fontWeight = FontWeight.Bold,
            textAlign = physicalRightTextAlign()
        ),
        maxLines = 1
    )
    Spacer(modifier = GlanceModifier.height(2.dp))
    Text(
        text = "برای ثبت تاریخ امتحان وارد ترمینو شوید",
        style = TextStyle(
            color = ColorProvider(ExamTextMuted),
            fontSize = (10f * fontScale).sp,
            textAlign = physicalRightTextAlign()
        ),
        maxLines = 1
    )
}

@Composable
private fun SingleExamShowcaseCard(
    item: UpcomingExamWidgetItem,
    isCompact: Boolean,
    usePersianDigits: Boolean,
    appearance: WidgetAppearancePrefs,
    isSystemRtl: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val fontScale = appearance.fontScale
    val tileBitmap = WidgetVisualRenderer.renderExamGlassTile(appearance.bgOpacityPercent, isPrimary = true)
    val ringSize = if (isCompact) 58.dp else 66.dp
    val ringBitmap = WidgetVisualRenderer.buildCountdownRingBitmap(item.daysRemaining)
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
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSystemRtl) {
            // RTL layout: First child = physical RIGHT (Course Details), Second child = physical LEFT (Ring + Large Countdown)
            ExamSingleDetailsColumn(
                item = item,
                isCompact = isCompact,
                usePersianDigits = usePersianDigits,
                fontScale = fontScale,
                isSystemRtl = true,
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            ExamCountdownBadgeColumn(
                item = item,
                daysMain = daysMain,
                daysSub = daysSub,
                ringSize = ringSize,
                ringBitmap = ringBitmap,
                isCompact = isCompact,
                fontScale = fontScale
            )
        } else {
            // LTR layout: First child = physical LEFT (Ring + Large Countdown), Second child = physical RIGHT (Course Details)
            ExamCountdownBadgeColumn(
                item = item,
                daysMain = daysMain,
                daysSub = daysSub,
                ringSize = ringSize,
                ringBitmap = ringBitmap,
                isCompact = isCompact,
                fontScale = fontScale
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            ExamSingleDetailsColumn(
                item = item,
                isCompact = isCompact,
                usePersianDigits = usePersianDigits,
                fontScale = fontScale,
                isSystemRtl = false,
                modifier = GlanceModifier.defaultWeight()
            )
        }
    }
}

@Composable
private fun ExamCountdownBadgeColumn(
    item: UpcomingExamWidgetItem,
    daysMain: String,
    daysSub: String,
    ringSize: androidx.compose.ui.unit.Dp,
    ringBitmap: android.graphics.Bitmap,
    isCompact: Boolean,
    fontScale: Float
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
        modifier = GlanceModifier.width(if (isCompact) 76.dp else 88.dp)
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
                modifier = GlanceModifier.size(if (isCompact) 30.dp else 36.dp)
            )
        }
        Spacer(modifier = GlanceModifier.height(1.dp))
        Text(
            text = daysMain,
            style = TextStyle(
                color = ColorProvider(
                    when (item.urgency) {
                        ExamUrgency.TODAY, ExamUrgency.TOMORROW -> Color(0xFFFCA5A5)
                        else -> ExamTextGold
                    }
                ),
                fontSize = if (item.daysRemaining <= 1L) {
                    (16f * fontScale).coerceIn(13f, 22f).sp
                } else {
                    (28f * fontScale).coerceIn(22f, 36f).sp
                },
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            ),
            maxLines = 1
        )
        Text(
            text = daysSub,
            style = TextStyle(
                color = ColorProvider(ExamTextMuted),
                fontSize = (9.5f * fontScale).coerceIn(8.5f, 13f).sp,
                textAlign = TextAlign.Center
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun ExamSingleDetailsColumn(
    item: UpcomingExamWidgetItem,
    isCompact: Boolean,
    usePersianDigits: Boolean,
    fontScale: Float,
    isSystemRtl: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = physicalRightHorizontalAlignment(isSystemRtl),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = item.courseName,
            style = TextStyle(
                color = ColorProvider(Color.White),
                fontSize = ((if (isCompact) 14f else 15.5f) * fontScale).coerceIn(12f, 21f).sp,
                fontWeight = FontWeight.Bold,
                textAlign = physicalRightTextAlign()
            ),
            maxLines = 1,
            modifier = GlanceModifier.fillMaxWidth()
        )
        Spacer(modifier = GlanceModifier.height(4.dp))

        ExamRightAlignedMetaRow(
            iconRes = R.drawable.ic_widget_clock,
            text = "${item.jalaliNumericDateText} (${item.dayName}) • ${item.timeText}",
            textColor = ExamTextGold,
            fontSizeSp = (11f * fontScale).coerceIn(9.5f, 15f),
            isBold = true,
            isSystemRtl = isSystemRtl
        )
        Spacer(modifier = GlanceModifier.height(3.dp))

        ExamRightAlignedMetaRow(
            iconRes = R.drawable.ic_widget_location,
            text = item.location.ifBlank { "مکان ثبت نشده" },
            textColor = Color(0xFFE2E8F0),
            fontSizeSp = (10.5f * fontScale).coerceIn(9f, 14.5f),
            isBold = false,
            isSystemRtl = isSystemRtl
        )
        Spacer(modifier = GlanceModifier.height(3.dp))

        val seatFormatted = if (item.seatNumber.isNotBlank()) {
            "صندلی: ${DigitFormatter.formatDigits(item.seatNumber, usePersianDigits)}"
        } else {
            "صندلی: نامشخص"
        }
        ExamRightAlignedMetaRow(
            iconRes = R.drawable.ic_widget_seat,
            text = seatFormatted,
            textColor = Color(0xFFDDD6FE),
            fontSizeSp = (10.5f * fontScale).coerceIn(9f, 14.5f),
            isBold = false,
            isSystemRtl = isSystemRtl
        )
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
                modifier = GlanceModifier.size(12.dp)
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
                modifier = GlanceModifier.size(12.dp)
            )
        }
    }
}

@Composable
private fun MultiExamRowCard(
    item: UpcomingExamWidgetItem,
    isPrimary: Boolean,
    isCompact: Boolean,
    usePersianDigits: Boolean,
    appearance: WidgetAppearancePrefs,
    isSystemRtl: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val fontScale = appearance.fontScale
    val tileBitmap = WidgetVisualRenderer.renderExamGlassTile(appearance.bgOpacityPercent, isPrimary = isPrimary)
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

    val venueSuffix = buildList {
        if (item.location.isNotBlank()) add(item.location)
        if (item.seatNumber.isNotBlank()) {
            add("صندلی ${DigitFormatter.formatDigits(item.seatNumber, usePersianDigits)}")
        }
    }.joinToString(" • ")
    val metaLine = if (venueSuffix.isNotEmpty() && !isCompact) {
        "${item.jalaliNumericDateText} • ${item.timeText} • $venueSuffix"
    } else {
        "${item.jalaliNumericDateText} • ${item.timeText}"
    }

    Row(
        modifier = modifier
            .background(ImageProvider(tileBitmap))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSystemRtl) {
            if (isPrimary) {
                MiniCountdownHourglass(item.daysRemaining)
                Spacer(modifier = GlanceModifier.width(7.dp))
            }
            Column(
                modifier = GlanceModifier.defaultWeight(),
                horizontalAlignment = physicalRightHorizontalAlignment(true)
            ) {
                MultiExamTextBlock(item.courseName, metaLine, isCompact, fontScale)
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
                MultiExamTextBlock(item.courseName, metaLine, isCompact, fontScale)
            }
            if (isPrimary) {
                Spacer(modifier = GlanceModifier.width(7.dp))
                MiniCountdownHourglass(item.daysRemaining)
            }
        }
    }
}

@Composable
private fun MiniCountdownHourglass(daysRemaining: Long) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = GlanceModifier.size(38.dp)
    ) {
        Image(
            provider = ImageProvider(WidgetVisualRenderer.buildCountdownRingBitmap(daysRemaining, px = 116)),
            contentDescription = null,
            modifier = GlanceModifier.fillMaxSize()
        )
        Image(
            provider = ImageProvider(R.drawable.img_widget_hourglass_3d),
            contentDescription = null,
            modifier = GlanceModifier.size(22.dp)
        )
    }
}

@Composable
private fun MultiExamTextBlock(
    courseName: String,
    metaLine: String,
    isCompact: Boolean,
    fontScale: Float
) {
    Text(
        text = courseName,
        style = TextStyle(
            color = ColorProvider(Color.White),
            fontSize = ((if (isCompact) 12f else 13f) * fontScale).coerceIn(10f, 17f).sp,
            fontWeight = FontWeight.Bold,
            textAlign = physicalRightTextAlign()
        ),
        maxLines = 1,
        modifier = GlanceModifier.fillMaxWidth()
    )
    Spacer(modifier = GlanceModifier.height(1.dp))
    Text(
        text = metaLine,
        style = TextStyle(
            color = ColorProvider(ExamTextMuted),
            fontSize = (10f * fontScale).coerceIn(8.5f, 13.5f).sp,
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
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = badgeText,
            style = TextStyle(
                color = ColorProvider(pillTextColor),
                fontSize = (10.5f * fontScale).coerceIn(9f, 14f).sp,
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
