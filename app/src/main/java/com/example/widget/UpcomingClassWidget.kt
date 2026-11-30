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

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(180.dp, 120.dp),
            DpSize(250.dp, 180.dp),
            DpSize(310.dp, 240.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }
            .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        val isSystemRtl = WidgetVisualRenderer.isHostRtl(context)
        val payload = withContext(Dispatchers.IO) {
            WidgetDataLoader.loadClassWidgetPayload(context, maxCount = 3)
        }
        val configIntent = Intent(context, UpcomingClassWidgetConfigureActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            data = Uri.parse("termino://widget/class_config/$appWidgetId")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val openScheduleIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_NAV_TARGET, MainActivity.NAV_TARGET_SCHEDULE)
            data = Uri.parse("termino://widget/open/schedule")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        provideContent {
            val prefs = currentState<Preferences>()
            val appearance = WidgetAppearancePrefs.fromPreferences(prefs)
            val configuredCount = (prefs[WidgetAppearancePrefs.KEY_CLASS_DISPLAY_COUNT]
                ?: WidgetAppearancePrefs.DEFAULT_CLASS_DISPLAY_COUNT).coerceIn(1, 3)

            UpcomingClassWidgetContent(
                payload = payload,
                configuredCount = configuredCount,
                appearance = appearance,
                isSystemRtl = isSystemRtl,
                configIntent = configIntent,
                openScheduleIntent = openScheduleIntent
            )
        }
    }
}

@Composable
private fun UpcomingClassWidgetContent(
    payload: ClassWidgetPayload,
    configuredCount: Int,
    appearance: WidgetAppearancePrefs,
    isSystemRtl: Boolean,
    configIntent: Intent,
    openScheduleIntent: Intent
) {
    val size = LocalSize.current
    val isCompactWidth = size.width < 220.dp
    val maxByHeight = if (size.height < 165.dp) 2 else 3
    val visibleClasses = payload.classes.take(minOf(configuredCount, maxByHeight))
    val hasOngoing = visibleClasses.any { it.isOngoing }
    val fontScale = appearance.fontScale
    val bgBitmap = WidgetVisualRenderer.renderClassGlassBackground(appearance.bgOpacityPercent)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(bgBitmap))
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .clickable(actionStartIntentActivity(openScheduleIntent))
    ) {
        ClassWidgetHeaderRow(
            hasOngoing = hasOngoing,
            isCompactWidth = isCompactWidth,
            fontScale = fontScale,
            isSystemRtl = isSystemRtl,
            configIntent = configIntent
        )

        Spacer(modifier = GlanceModifier.height(6.dp))

        if (visibleClasses.isEmpty()) {
            val emptyTile = WidgetVisualRenderer.renderClassGlassTile(
                opacityPercent = appearance.bgOpacityPercent,
                isOngoing = false
            )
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
                            EmptyClassTextBlock(payload.hasAnyProfile, fontScale)
                        }
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Image(
                            provider = ImageProvider(R.drawable.img_widget_books_3d),
                            contentDescription = null,
                            modifier = GlanceModifier.size(46.dp)
                        )
                    } else {
                        Image(
                            provider = ImageProvider(R.drawable.img_widget_books_3d),
                            contentDescription = null,
                            modifier = GlanceModifier.size(46.dp)
                        )
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Column(
                            modifier = GlanceModifier.defaultWeight(),
                            horizontalAlignment = physicalRightHorizontalAlignment(false)
                        ) {
                            EmptyClassTextBlock(payload.hasAnyProfile, fontScale)
                        }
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
                        appearance = appearance,
                        isSystemRtl = isSystemRtl,
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                    )
                    if (index < visibleClasses.lastIndex) {
                        Spacer(modifier = GlanceModifier.height(5.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassWidgetHeaderRow(
    hasOngoing: Boolean,
    isCompactWidth: Boolean,
    fontScale: Float,
    isSystemRtl: Boolean,
    configIntent: Intent
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSystemRtl) {
            ClassHeaderTitleGroup(fontScale, iconOnRight = false)
            Spacer(modifier = GlanceModifier.defaultWeight())
            ClassHeaderActionGroup(hasOngoing, isCompactWidth, fontScale, configIntent)
        } else {
            ClassHeaderActionGroup(hasOngoing, isCompactWidth, fontScale, configIntent)
            Spacer(modifier = GlanceModifier.defaultWeight())
            ClassHeaderTitleGroup(fontScale, iconOnRight = true)
        }
    }
}

@Composable
private fun ClassHeaderTitleGroup(fontScale: Float, iconOnRight: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!iconOnRight) {
            Image(
                provider = ImageProvider(R.drawable.img_widget_books_3d),
                contentDescription = "کلاس‌های پیش‌رو",
                modifier = GlanceModifier.size(30.dp)
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
        }
        Text(
            text = "کلاس‌های پیش‌رو",
            style = TextStyle(
                color = ColorProvider(Color(0xFFE0F2FE)),
                fontSize = (13f * fontScale).coerceIn(11f, 17f).sp,
                fontWeight = FontWeight.Bold,
                textAlign = physicalRightTextAlign()
            ),
            maxLines = 1
        )
        if (iconOnRight) {
            Spacer(modifier = GlanceModifier.width(6.dp))
            Image(
                provider = ImageProvider(R.drawable.img_widget_books_3d),
                contentDescription = "کلاس‌های پیش‌رو",
                modifier = GlanceModifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun ClassHeaderActionGroup(
    hasOngoing: Boolean,
    isCompactWidth: Boolean,
    fontScale: Float,
    configIntent: Intent
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = GlanceModifier
                .size(26.dp)
                .background(ImageProvider(R.drawable.widget_card_class_glass))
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
                .background(ImageProvider(R.drawable.widget_card_class_glass))
                .clickable(actionRunCallback<RefreshClassWidgetAction>()),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_refresh),
                contentDescription = "به‌روزرسانی",
                modifier = GlanceModifier.size(14.dp)
            )
        }
        if (!isCompactWidth) {
            Spacer(modifier = GlanceModifier.width(5.dp))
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
                    text = if (hasOngoing) "در حال برگزاری" else "برنامه هفتگی",
                    style = TextStyle(
                        color = ColorProvider(if (hasOngoing) Color.White else Color(0xFFBAE6FD)),
                        fontSize = (9.5f * fontScale).coerceIn(8.5f, 13f).sp,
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
private fun EmptyClassTextBlock(hasAnyProfile: Boolean, fontScale: Float) {
    Text(
        text = if (hasAnyProfile) "کلاس هفتگی ثبت نشده" else "پروفایلی یافت نشد",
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
        text = "برای تنظیم برنامه هفتگی وارد ترمینو شوید",
        style = TextStyle(
            color = ColorProvider(Color(0xFFBAE6FD)),
            fontSize = (10f * fontScale).sp,
            textAlign = physicalRightTextAlign()
        ),
        maxLines = 1
    )
}

@Composable
private fun ClassScheduleWidgetRow(
    item: UpcomingClassWidgetItem,
    isCompactWidth: Boolean,
    appearance: WidgetAppearancePrefs,
    isSystemRtl: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val fontScale = appearance.fontScale
    val tileBitmap = WidgetVisualRenderer.renderClassGlassTile(
        opacityPercent = appearance.bgOpacityPercent,
        isOngoing = item.isOngoing
    )
    val dayPrefix = when {
        item.isOngoing -> "هم‌اکنون"
        item.isToday -> "امروز"
        item.isTomorrow -> "فردا"
        else -> item.dayName
    }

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

    Column(
        modifier = modifier
            .background(ImageProvider(tileBitmap))
            .padding(horizontal = 9.dp, vertical = 6.dp),
        horizontalAlignment = physicalRightHorizontalAlignment(isSystemRtl),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Top Line: Course Name on physical RIGHT, Active/Countdown Pill on physical LEFT
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSystemRtl) {
                Text(
                    text = item.courseName,
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontSize = ((if (isCompactWidth) 12f else 13.5f) * fontScale).coerceIn(10f, 18f).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = physicalRightTextAlign()
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight()
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                ClassStatusBadgePill(item.shortRemainingBadge, badgeBg, badgeFg, fontScale)
            } else {
                ClassStatusBadgePill(item.shortRemainingBadge, badgeBg, badgeFg, fontScale)
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = item.courseName,
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontSize = ((if (isCompactWidth) 12f else 13.5f) * fontScale).coerceIn(10f, 18f).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = physicalRightTextAlign()
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight()
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(3.dp))

        // Bottom Line: Time + Location + Instructor all physically right-aligned
        val metaSummary = buildString {
            append("$dayPrefix • ${item.timeRangeText}")
            if (item.location.isNotBlank()) append(" • ${item.location}")
            if (!isCompactWidth && item.instructor.isNotBlank()) append(" • ${item.instructor}")
        }
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSystemRtl) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_clock),
                    contentDescription = null,
                    modifier = GlanceModifier.size(11.dp)
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                Text(
                    text = metaSummary,
                    style = TextStyle(
                        color = ColorProvider(if (item.isOngoing) Color(0xFFBBF7D0) else Color(0xFFFDE68A)),
                        fontSize = (10f * fontScale).coerceIn(8.5f, 13.5f).sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = physicalRightTextAlign()
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight()
                )
            } else {
                Text(
                    text = metaSummary,
                    style = TextStyle(
                        color = ColorProvider(if (item.isOngoing) Color(0xFFBBF7D0) else Color(0xFFFDE68A)),
                        fontSize = (10f * fontScale).coerceIn(8.5f, 13.5f).sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = physicalRightTextAlign()
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight()
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_clock),
                    contentDescription = null,
                    modifier = GlanceModifier.size(11.dp)
                )
            }
        }
    }
}

@Composable
private fun ClassStatusBadgePill(
    label: String,
    badgeBg: Int,
    badgeFg: Color,
    fontScale: Float
) {
    Box(
        modifier = GlanceModifier
            .background(ImageProvider(badgeBg))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = ColorProvider(badgeFg),
                fontSize = (9.5f * fontScale).coerceIn(8.5f, 13f).sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            ),
            maxLines = 1
        )
    }
}

class UpcomingClassWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UpcomingClassWidget()
}
