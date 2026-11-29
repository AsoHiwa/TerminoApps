package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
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
            ExamCountdownWidgetContent(
                payload = payload,
                displayCount = displayCount,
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
    configIntent: Intent,
    openExamsIntent: Intent
) {
    val size = LocalSize.current
    val isCompact = size.width < 220.dp
    val shownExams = payload.exams.take(displayCount)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg_exam_sunset))
            .padding(horizontal = 13.dp, vertical = 11.dp)
            .clickable(actionStartIntentActivity(openExamsIntent))
    ) {
        // Header Row
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_exam),
                contentDescription = "آزمون پیش رو",
                modifier = GlanceModifier.size(18.dp)
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = "آزمون پیش رو",
                style = TextStyle(
                    color = ColorProvider(Color(0xFFFFEDD5)),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.defaultWeight())

            if (!isCompact) {
                Box(
                    modifier = GlanceModifier
                        .background(ImageProvider(R.drawable.widget_card_exam_secondary))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (displayCount == 2) "۲ آزمون" else "تک‌آزمون",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFFDE68A)),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
                Spacer(modifier = GlanceModifier.width(5.dp))
            }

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
                    modifier = GlanceModifier.size(13.dp)
                )
            }
            Spacer(modifier = GlanceModifier.width(5.dp))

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
                    modifier = GlanceModifier.size(13.dp)
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        if (shownExams.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(R.drawable.widget_card_exam_glass))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        provider = ImageProvider(R.drawable.img_widget_hourglass_3d),
                        contentDescription = null,
                        modifier = GlanceModifier.size(44.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    Column {
                        Text(
                            text = if (payload.hasAnyProfile) "آزمون پیش‌رویی ثبت نشده" else "پروفایلی یافت نشد",
                            style = TextStyle(
                                color = ColorProvider(Color.White),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = "برای ثبت تاریخ امتحان وارد ترمینو شوید",
                            style = TextStyle(
                                color = ColorProvider(Color(0xFFE9D5FF)),
                                fontSize = 10.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        } else if (shownExams.size == 1) {
            SingleExamShowcaseCard(
                item = shownExams.first(),
                isCompact = isCompact,
                usePersianDigits = payload.usePersianDigits,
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
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                    )
                    if (index == 0) {
                        Spacer(modifier = GlanceModifier.height(6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleExamShowcaseCard(
    item: UpcomingExamWidgetItem,
    isCompact: Boolean,
    usePersianDigits: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val ringSize = if (isCompact) 54.dp else 64.dp
    val ringBitmap = buildCountdownRingBitmap(item.daysRemaining)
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
            .background(ImageProvider(R.drawable.widget_card_exam_glass))
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left/Start Visual: Circular Countdown Ring + 3D Hourglass + Large Remaining Days
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
            modifier = GlanceModifier.width(if (isCompact) 68.dp else 78.dp)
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
                    modifier = GlanceModifier.size(if (isCompact) 28.dp else 34.dp)
                )
            }
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = daysMain,
                style = TextStyle(
                    color = ColorProvider(
                        when (item.urgency) {
                            ExamUrgency.TODAY, ExamUrgency.TOMORROW -> Color(0xFFFCA5A5)
                            else -> Color(0xFFFDE68A)
                        }
                    ),
                    fontSize = if (item.daysRemaining <= 1L) 14.sp else 20.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                ),
                maxLines = 1
            )
            Text(
                text = daysSub,
                style = TextStyle(
                    color = ColorProvider(Color(0xFFE9D5FF)),
                    fontSize = 9.sp,
                    textAlign = TextAlign.Center
                ),
                maxLines = 1
            )
        }

        Spacer(modifier = GlanceModifier.width(10.dp))

        // Course & Venue Details
        Column(
            modifier = GlanceModifier.defaultWeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.courseName,
                style = TextStyle(
                    color = ColorProvider(Color.White),
                    fontSize = if (isCompact) 14.sp else 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.height(5.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_clock),
                    contentDescription = null,
                    modifier = GlanceModifier.size(12.dp)
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                Text(
                    text = "${item.jalaliNumericDateText} (${item.dayName}) • ${item.timeText}",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFFDE68A)),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }

            Spacer(modifier = GlanceModifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_location),
                    contentDescription = null,
                    modifier = GlanceModifier.size(12.dp)
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                val venueText = item.location.ifBlank { "مکان ثبت نشده" }
                Text(
                    text = venueText,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFE2E8F0)),
                        fontSize = 10.sp
                    ),
                    maxLines = 1
                )
            }

            Spacer(modifier = GlanceModifier.height(3.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_seat),
                    contentDescription = null,
                    modifier = GlanceModifier.size(12.dp)
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                val seatFormatted = if (item.seatNumber.isNotBlank()) {
                    "شماره صندلی: ${DigitFormatter.formatDigits(item.seatNumber, usePersianDigits)}"
                } else {
                    "صندلی: نامشخص"
                }
                Text(
                    text = seatFormatted,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFDDD6FE)),
                        fontSize = 10.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MultiExamRowCard(
    item: UpcomingExamWidgetItem,
    isPrimary: Boolean,
    isCompact: Boolean,
    usePersianDigits: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val bgRes = if (isPrimary) R.drawable.widget_card_exam_glass else R.drawable.widget_card_exam_secondary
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

    Row(
        modifier = modifier
            .background(ImageProvider(bgRes))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isPrimary) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = GlanceModifier.size(36.dp)
            ) {
                Image(
                    provider = ImageProvider(buildCountdownRingBitmap(item.daysRemaining, px = 110)),
                    contentDescription = null,
                    modifier = GlanceModifier.fillMaxSize()
                )
                Image(
                    provider = ImageProvider(R.drawable.img_widget_hourglass_3d),
                    contentDescription = null,
                    modifier = GlanceModifier.size(20.dp)
                )
            }
            Spacer(modifier = GlanceModifier.width(8.dp))
        }

        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = item.courseName,
                style = TextStyle(
                    color = ColorProvider(Color.White),
                    fontSize = if (isCompact) 12.sp else 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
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
            Text(
                text = metaLine,
                style = TextStyle(
                    color = ColorProvider(Color(0xFFE9D5FF)),
                    fontSize = 10.sp
                ),
                maxLines = 1
            )
        }

        Spacer(modifier = GlanceModifier.width(6.dp))

        Box(
            modifier = GlanceModifier
                .background(ImageProvider(pillRes))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = item.countdownBadge,
                style = TextStyle(
                    color = ColorProvider(pillTextColor),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }
}

private fun buildCountdownRingBitmap(daysRemaining: Long, px: Int = 160): Bitmap {
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val strokeWidth = px * 0.105f
    val pad = strokeWidth / 2f + 4f
    val rect = RectF(pad, pad, px - pad, px - pad)

    val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.strokeWidth = strokeWidth
        color = android.graphics.Color.argb(68, 255, 255, 255)
        strokeCap = Paint.Cap.ROUND
    }
    canvas.drawArc(rect, 0f, 360f, false, trackPaint)

    val progressFraction = when {
        daysRemaining <= 0L -> 1.0f
        daysRemaining == 1L -> 0.92f
        daysRemaining <= 3L -> 0.78f
        daysRemaining <= 7L -> 0.62f
        daysRemaining <= 14L -> 0.45f
        else -> (1f - (daysRemaining / 45f)).coerceIn(0.20f, 0.40f)
    }

    val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.strokeWidth = strokeWidth
        strokeCap = Paint.Cap.ROUND
        shader = SweepGradient(
            px / 2f,
            px / 2f,
            intArrayOf(
                android.graphics.Color.parseColor("#FFFB923C"),
                android.graphics.Color.parseColor("#FFF43F5E"),
                android.graphics.Color.parseColor("#FFC084FC"),
                android.graphics.Color.parseColor("#FFFDE047")
            ),
            null
        )
    }
    canvas.drawArc(rect, -90f, 360f * progressFraction, false, sweepPaint)
    return bmp
}

class ExamCountdownWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExamCountdownWidget()
}
