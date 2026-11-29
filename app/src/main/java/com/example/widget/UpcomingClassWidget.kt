package com.example.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity as actionStartIntentActivity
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
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.domain.calculator.UpcomingClassWidgetItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RefreshClassWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        UpcomingClassWidget().update(context, glanceId)
    }
}

class UpcomingClassWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(180.dp, 120.dp),
            DpSize(250.dp, 180.dp),
            DpSize(310.dp, 240.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val payload = withContext(Dispatchers.IO) {
            WidgetDataLoader.loadClassWidgetPayload(context, maxCount = 3)
        }
        val openScheduleIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_NAV_TARGET, MainActivity.NAV_TARGET_SCHEDULE)
            data = Uri.parse("termino://widget/open/schedule")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        provideContent {
            UpcomingClassWidgetContent(
                payload = payload,
                openScheduleIntent = openScheduleIntent
            )
        }
    }
}

@Composable
private fun UpcomingClassWidgetContent(
    payload: ClassWidgetPayload,
    openScheduleIntent: Intent
) {
    val size = LocalSize.current
    val isCompactWidth = size.width < 220.dp
    val maxVisibleRows = if (size.height < 165.dp) 2 else 3
    val visibleClasses = payload.classes.take(maxVisibleRows)
    val hasOngoing = visibleClasses.any { it.isOngoing }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg_class_ocean))
            .padding(horizontal = 13.dp, vertical = 11.dp)
            .clickable(actionStartIntentActivity(openScheduleIntent))
    ) {
        // Header Row with subtle 3D books illustration + title + status chip + manual refresh
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.img_widget_books_3d),
                contentDescription = "کلاس‌های پیش‌رو",
                modifier = GlanceModifier.size(26.dp)
            )
            Spacer(modifier = GlanceModifier.width(7.dp))
            Text(
                text = "کلاس‌های پیش‌رو",
                style = TextStyle(
                    color = ColorProvider(Color(0xFFE0F2FE)),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.defaultWeight())

            if (!isCompactWidth) {
                Box(
                    modifier = GlanceModifier
                        .background(
                            ImageProvider(
                                if (hasOngoing) R.drawable.widget_active_green_pill else R.drawable.widget_card_class_glass
                            )
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (hasOngoing) "کلاس فعال" else "برنامه هفتگی",
                        style = TextStyle(
                            color = ColorProvider(if (hasOngoing) Color.White else Color(0xFFBAE6FD)),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
                Spacer(modifier = GlanceModifier.width(5.dp))
            }

            Box(
                modifier = GlanceModifier
                    .size(26.dp)
                    .background(ImageProvider(R.drawable.widget_card_class_glass))
                    .clickable(actionRunCallback<RefreshClassWidgetAction>()),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = "به‌روزرسانی",
                    modifier = GlanceModifier.size(13.dp)
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        if (visibleClasses.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(R.drawable.widget_card_class_glass))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        provider = ImageProvider(R.drawable.img_widget_books_3d),
                        contentDescription = null,
                        modifier = GlanceModifier.size(44.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    Column {
                        Text(
                            text = if (payload.hasAnyProfile) "کلاس هفتگی ثبت نشده" else "پروفایلی یافت نشد",
                            style = TextStyle(
                                color = ColorProvider(Color.White),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = "برای تنظیم برنامه هفتگی وارد ترمینو شوید",
                            style = TextStyle(
                                color = ColorProvider(Color(0xFFBAE6FD)),
                                fontSize = 10.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.Top
            ) {
                visibleClasses.forEachIndexed { index, item ->
                    ClassScheduleWidgetRow(
                        item = item,
                        isCompactWidth = isCompactWidth,
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                    )
                    if (index < visibleClasses.lastIndex) {
                        Spacer(modifier = GlanceModifier.height(6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassScheduleWidgetRow(
    item: UpcomingClassWidgetItem,
    isCompactWidth: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val cardBg = if (item.isOngoing) {
        R.drawable.widget_card_class_active
    } else {
        R.drawable.widget_card_class_glass
    }
    val dayPrefix = when {
        item.isOngoing -> "هم‌اکنون"
        item.isToday -> "امروز"
        item.isTomorrow -> "فردا"
        else -> item.dayName
    }

    Column(
        modifier = modifier
            .background(ImageProvider(cardBg))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Top Line: Course Name + Active/Countdown Pill
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.courseName,
                style = TextStyle(
                    color = ColorProvider(Color.White),
                    fontSize = if (isCompactWidth) 12.sp else 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(modifier = GlanceModifier.width(6.dp))

            val badgeBg = if (item.isOngoing) {
                R.drawable.widget_active_green_pill
            } else if (item.minutesUntilStart <= 90) {
                R.drawable.widget_gold_pill
            } else {
                R.drawable.widget_slate_pill
            }
            val badgeFg = when {
                item.isOngoing -> Color.White
                item.minutesUntilStart <= 90 -> Color(0xFF191200)
                else -> Color(0xFF7DD3FC)
            }

            Box(
                modifier = GlanceModifier
                    .background(ImageProvider(badgeBg))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = item.shortRemainingBadge,
                    style = TextStyle(
                        color = ColorProvider(badgeFg),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(4.dp))

        // Bottom Line: Time + Location + Instructor
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_clock),
                contentDescription = null,
                modifier = GlanceModifier.size(11.dp)
            )
            Spacer(modifier = GlanceModifier.width(3.dp))
            Text(
                text = "$dayPrefix • ${item.timeRangeText}",
                style = TextStyle(
                    color = ColorProvider(if (item.isOngoing) Color(0xFFBBF7D0) else Color(0xFFFDE68A)),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )

            if (item.location.isNotBlank()) {
                Spacer(modifier = GlanceModifier.width(8.dp))
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_location),
                    contentDescription = null,
                    modifier = GlanceModifier.size(11.dp)
                )
                Spacer(modifier = GlanceModifier.width(2.dp))
                Text(
                    text = item.location,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFE0F2FE)),
                        fontSize = 10.sp
                    ),
                    maxLines = 1
                )
            }

            if (!isCompactWidth && item.instructor.isNotBlank()) {
                Spacer(modifier = GlanceModifier.width(8.dp))
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_instructor),
                    contentDescription = null,
                    modifier = GlanceModifier.size(11.dp)
                )
                Spacer(modifier = GlanceModifier.width(2.dp))
                Text(
                    text = item.instructor,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFBAE6FD)),
                        fontSize = 10.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

class UpcomingClassWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UpcomingClassWidget()
}
