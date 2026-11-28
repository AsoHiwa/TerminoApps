package com.example.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.background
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UpcomingClassWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(140.dp, 95.dp),
            DpSize(240.dp, 120.dp),
            DpSize(300.dp, 180.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val payload = withContext(Dispatchers.IO) {
            WidgetDataLoader.loadClassWidgetPayload(context)
        }
        provideContent {
            UpcomingClassWidgetContent(payload = payload)
        }
    }
}

@Composable
private fun UpcomingClassWidgetContent(payload: ClassWidgetPayload) {
    val size = LocalSize.current
    val isCompact = size.width < 210.dp
    val upcoming = payload.upcomingClass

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
                provider = ImageProvider(R.drawable.ic_widget_class),
                contentDescription = "کلاس پیش‌رو",
                modifier = GlanceModifier.size(18.dp)
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = "کلاس پیش‌رو",
                style = TextStyle(
                    color = ColorProvider(Color(0xFFF5B700)),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            if (upcoming != null) {
                val dayChip = when {
                    upcoming.isToday -> "امروز • ${upcoming.dayName}"
                    upcoming.isTomorrow -> "فردا • ${upcoming.dayName}"
                    else -> upcoming.dayName
                }
                Box(
                    modifier = GlanceModifier
                        .background(ImageProvider(R.drawable.widget_slate_pill))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = dayChip,
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFE2E8F0)),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        if (upcoming == null) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(R.drawable.widget_card_surface))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (payload.hasAnyProfile) "کلاس هفتگی ثبت نشده" else "پروفایلی یافت نشد",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFF3F4F6)),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    )
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    Text(
                        text = "برای تنظیم برنامه هفتگی وارد ترمینو شوید",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF94A3B8)),
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        ),
                        maxLines = 1
                    )
                }
            }
        } else {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(R.drawable.widget_card_surface_gold))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = upcoming.courseName,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFF8FAFC)),
                        fontSize = if (isCompact) 14.sp else 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )

                Spacer(modifier = GlanceModifier.height(7.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .background(ImageProvider(R.drawable.widget_gold_pill))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isCompact) upcoming.startTimeText else "شروع ${upcoming.startTimeText}",
                            style = TextStyle(
                                color = ColorProvider(Color(0xFF191200)),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(6.dp))

                    val countdownBg = if (upcoming.minutesUntilStart <= 90) {
                        R.drawable.widget_urgent_pill
                    } else {
                        R.drawable.widget_emerald_pill
                    }
                    val countdownFg = if (upcoming.minutesUntilStart <= 90) {
                        Color.White
                    } else {
                        Color(0xFF4ADE80)
                    }

                    Box(
                        modifier = GlanceModifier
                            .background(ImageProvider(countdownBg))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isCompact) upcoming.shortRemainingBadge else upcoming.remainingText,
                            style = TextStyle(
                                color = ColorProvider(countdownFg),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }

                if (!isCompact && (upcoming.location.isNotBlank() || upcoming.instructor.isNotBlank())) {
                    Spacer(modifier = GlanceModifier.height(6.dp))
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
                        val meta = buildList {
                            if (upcoming.location.isNotBlank()) add(upcoming.location)
                            if (upcoming.instructor.isNotBlank()) add(upcoming.instructor)
                        }.joinToString(" • ")
                        Text(
                            text = meta,
                            style = TextStyle(
                                color = ColorProvider(Color(0xFFA7B0BE)),
                                fontSize = 10.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

class UpcomingClassWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UpcomingClassWidget()
}
