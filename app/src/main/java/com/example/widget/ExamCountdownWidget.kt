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
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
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

class ExamCountdownWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(140.dp, 95.dp),
            DpSize(240.dp, 120.dp),
            DpSize(300.dp, 195.dp)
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

        provideContent {
            val prefs = currentState<Preferences>()
            val displayCount = (prefs[KEY_EXAM_DISPLAY_COUNT] ?: DEFAULT_DISPLAY_COUNT).coerceIn(1, 2)
            ExamCountdownWidgetContent(
                payload = payload,
                displayCount = displayCount,
                configIntent = configIntent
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
    configIntent: Intent
) {
    val size = LocalSize.current
    val isCompact = size.width < 210.dp
    val shownExams = payload.exams.take(displayCount)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg_obsidian))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .clickable(actionStartActivity<MainActivity>())
    ) {
        // Header Row
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_exam),
                contentDescription = "امتحانات",
                modifier = GlanceModifier.size(18.dp)
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = if (isCompact) "امتحانات" else "شمارش معکوس امتحانات",
                style = TextStyle(
                    color = ColorProvider(Color(0xFFF5B700)),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.defaultWeight())

            if (!isCompact) {
                Box(
                    modifier = GlanceModifier
                        .background(ImageProvider(R.drawable.widget_slate_pill))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (displayCount == 2) "۲ امتحان" else "امتحان بعدی",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFCBD5E1)),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
                Spacer(modifier = GlanceModifier.width(6.dp))
            }

            Box(
                modifier = GlanceModifier
                    .size(26.dp)
                    .background(ImageProvider(R.drawable.widget_slate_pill))
                    .clickable(actionStartIntentActivity(configIntent)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_settings),
                    contentDescription = "تنظیمات ویجت",
                    modifier = GlanceModifier.size(14.dp)
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        if (shownExams.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(R.drawable.widget_card_surface))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (payload.hasAnyProfile) "امتحان پیش‌رویی ثبت نشده" else "پروفایلی یافت نشد",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFF3F4F6)),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    )
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    Text(
                        text = "برای افزودن تاریخ امتحان وارد ترمینو شوید",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF94A3B8)),
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        ),
                        maxLines = 1
                    )
                }
            }
        } else if (shownExams.size == 1) {
            SingleExamHeroCard(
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
                    CompactExamRowCard(
                        item = item,
                        isPrimary = index == 0,
                        isCompact = isCompact,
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
private fun SingleExamHeroCard(
    item: UpcomingExamWidgetItem,
    isCompact: Boolean,
    usePersianDigits: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val cardDrawable = if (item.urgency == ExamUrgency.TODAY || item.urgency == ExamUrgency.TOMORROW || item.urgency == ExamUrgency.SOON) {
        R.drawable.widget_card_surface_gold
    } else {
        R.drawable.widget_card_surface
    }
    val pillDrawable = when (item.urgency) {
        ExamUrgency.TODAY, ExamUrgency.TOMORROW -> R.drawable.widget_urgent_pill
        ExamUrgency.SOON -> R.drawable.widget_gold_pill
        ExamUrgency.NORMAL -> R.drawable.widget_emerald_pill
    }
    val pillTextColor = when (item.urgency) {
        ExamUrgency.TODAY, ExamUrgency.TOMORROW -> Color.White
        ExamUrgency.SOON -> Color(0xFF191200)
        ExamUrgency.NORMAL -> Color(0xFF4ADE80)
    }

    Column(
        modifier = modifier
            .background(ImageProvider(cardDrawable))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .background(ImageProvider(pillDrawable))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = item.countdownBadge,
                    style = TextStyle(
                        color = ColorProvider(pillTextColor),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = item.dayName,
                style = TextStyle(
                    color = ColorProvider(Color(0xFFE2E8F0)),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
        }

        Spacer(modifier = GlanceModifier.height(7.dp))

        Text(
            text = item.courseName,
            style = TextStyle(
                color = ColorProvider(Color(0xFFF8FAFC)),
                fontSize = if (isCompact) 14.sp else 16.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )

        Spacer(modifier = GlanceModifier.height(5.dp))

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_clock),
                contentDescription = null,
                modifier = GlanceModifier.size(13.dp)
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            Text(
                text = "${item.jalaliDateText} • ساعت ${item.timeText}",
                style = TextStyle(
                    color = ColorProvider(Color(0xFFA7B0BE)),
                    fontSize = 11.sp
                ),
                maxLines = 1
            )
        }

        if (!isCompact && (item.location.isNotBlank() || item.seatNumber.isNotBlank())) {
            Spacer(modifier = GlanceModifier.height(3.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_location),
                    contentDescription = null,
                    modifier = GlanceModifier.size(13.dp)
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                val venueParts = buildList {
                    if (item.location.isNotBlank()) add(item.location)
                    if (item.seatNumber.isNotBlank()) add("صندلی ${DigitFormatter.formatDigits(item.seatNumber, usePersianDigits)}")
                }.joinToString(" • ")
                Text(
                    text = venueParts,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF94A3B8)),
                        fontSize = 10.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CompactExamRowCard(
    item: UpcomingExamWidgetItem,
    isPrimary: Boolean,
    isCompact: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val pillDrawable = when (item.urgency) {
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
            .background(ImageProvider(if (isPrimary) R.drawable.widget_card_surface_gold else R.drawable.widget_card_surface))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = item.courseName,
                style = TextStyle(
                    color = ColorProvider(Color(0xFFF8FAFC)),
                    fontSize = if (isCompact) 12.sp else 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = "${item.jalaliDateText} • ${item.timeText}",
                style = TextStyle(
                    color = ColorProvider(Color(0xFFA7B0BE)),
                    fontSize = 10.sp
                ),
                maxLines = 1
            )
        }
        Spacer(modifier = GlanceModifier.width(8.dp))
        Box(
            modifier = GlanceModifier
                .background(ImageProvider(pillDrawable))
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

class ExamCountdownWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExamCountdownWidget()
}
