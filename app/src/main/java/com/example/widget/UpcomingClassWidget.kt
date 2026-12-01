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
import com.example.domain.calculator.ClassDisplayMode
import com.example.domain.calculator.UpcomingClassWidgetItem
import com.example.domain.calculator.WidgetScheduleCalculator
import com.example.domain.model.AppFont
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
            DpSize(110.dp, 100.dp),
            DpSize(220.dp, 145.dp),
            DpSize(300.dp, 220.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }
            .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        val isSystemRtl = WidgetVisualRenderer.isHostRtl(context)
        val payload = withContext(Dispatchers.IO) {
            WidgetDataLoader.loadClassWidgetPayload(context, maxCount = 5)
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
            val displayMode = ClassDisplayMode.fromCode(prefs[WidgetAppearancePrefs.KEY_CLASS_DISPLAY_MODE])
            val showInstructor = prefs[WidgetAppearancePrefs.KEY_CLASS_SHOW_INSTRUCTOR] ?: true
            val showLocation = prefs[WidgetAppearancePrefs.KEY_CLASS_SHOW_LOCATION] ?: true
            val isDark = appearance.themeMode.resolveDarkTheme(LocalContext.current)

            UpcomingClassWidgetContent(
                payload = payload,
                configuredCount = configuredCount,
                displayMode = displayMode,
                showInstructor = showInstructor,
                showLocation = showLocation,
                appearance = appearance,
                isDark = isDark,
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
    displayMode: ClassDisplayMode,
    showInstructor: Boolean,
    showLocation: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    isSystemRtl: Boolean,
    configIntent: Intent,
    openScheduleIntent: Intent
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val isCompact = size.width < 205.dp || size.height < 120.dp
    val isExpanded = size.width >= 270.dp && size.height >= 195.dp
    val maxBySize = when {
        isCompact -> 1
        size.height < 170.dp -> 2
        else -> 3
    }
    val visibleClasses = WidgetScheduleCalculator.selectClassesForDisplay(
        upcoming = payload.classes,
        timeline = payload.timelineClasses,
        mode = displayMode,
        maxRows = minOf(configuredCount, maxBySize),
        allowFinishedToday = isExpanded
    )
    val hasOngoing = visibleClasses.any { it.isOngoing }
    val hasTodayClass = visibleClasses.any { it.isToday }
    val fontScale = appearance.fontScale
    val bgBitmap = WidgetVisualRenderer.renderClassGlassBackground(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark
    )
    val padH = if (isCompact) 7.dp else 10.dp
    val padV = if (isCompact) 6.dp else 9.dp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(bgBitmap))
            .padding(horizontal = padH, vertical = padV)
            .clickable(actionStartIntentActivity(openScheduleIntent))
    ) {
        ClassWidgetHeaderRow(
            context = context,
            selectedFont = payload.selectedFont,
            hasOngoing = hasOngoing,
            hasTodayClass = hasTodayClass,
            isCompact = isCompact,
            isDark = isDark,
            fontScale = fontScale,
            isSystemRtl = isSystemRtl,
            configIntent = configIntent
        )

        Spacer(modifier = GlanceModifier.height(if (isCompact) 4.dp else 6.dp))

        if (visibleClasses.isEmpty()) {
            val emptyTile = WidgetVisualRenderer.renderClassGlassTile(
                opacityPercent = appearance.bgOpacityPercent,
                isOngoing = false,
                isDark = isDark
            )
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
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
                            EmptyClassTextBlock(context, payload.selectedFont, payload.hasAnyProfile, fontScale, isDark)
                        }
                        if (!isCompact) {
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Image(
                                provider = ImageProvider(R.drawable.img_widget_books_3d),
                                contentDescription = null,
                                modifier = GlanceModifier.size(40.dp)
                            )
                        }
                    } else {
                        if (!isCompact) {
                            Image(
                                provider = ImageProvider(R.drawable.img_widget_books_3d),
                                contentDescription = null,
                                modifier = GlanceModifier.size(40.dp)
                            )
                            Spacer(modifier = GlanceModifier.width(8.dp))
                        }
                        Column(
                            modifier = GlanceModifier.defaultWeight(),
                            horizontalAlignment = physicalRightHorizontalAlignment(false)
                        ) {
                            EmptyClassTextBlock(context, payload.selectedFont, payload.hasAnyProfile, fontScale, isDark)
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
                verticalAlignment = Alignment.Top
            ) {
                visibleClasses.forEachIndexed { index, item ->
                    ClassScheduleWidgetRow(
                        context = context,
                        selectedFont = payload.selectedFont,
                        item = item,
                        isCompact = isCompact,
                        showInstructor = showInstructor,
                        showLocation = showLocation,
                        appearance = appearance,
                        isDark = isDark,
                        isSystemRtl = isSystemRtl,
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                    )
                    if (index < visibleClasses.lastIndex) {
                        Spacer(modifier = GlanceModifier.height(4.dp))
                    }
                }
            }
        }

        if (!isCompact && size.height >= 145.dp) {
            Spacer(modifier = GlanceModifier.height(5.dp))
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(
                        ImageProvider(
                            if (isDark) R.drawable.widget_card_class_glass else R.drawable.widget_slate_pill
                        )
                    )
                    .clickable(actionStartIntentActivity(openScheduleIntent))
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "مشاهده برنامه کامل",
                    style = TextStyle(
                        color = ColorProvider(if (isDark) Color(0xFFBAE6FD) else Color(0xFFE0F2FE)),
                        fontSize = (10f * fontScale).coerceIn(9f, 13f).sp,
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
private fun ClassWidgetHeaderRow(
    context: Context,
    selectedFont: AppFont,
    hasOngoing: Boolean,
    hasTodayClass: Boolean,
    isCompact: Boolean,
    isDark: Boolean,
    fontScale: Float,
    isSystemRtl: Boolean,
    configIntent: Intent
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSystemRtl) {
            ClassHeaderTitleGroup(context, selectedFont, isCompact, isDark, fontScale, iconOnRight = false)
            Spacer(modifier = GlanceModifier.defaultWeight())
            ClassHeaderActionGroup(hasOngoing, hasTodayClass, isCompact, isDark, fontScale, configIntent)
        } else {
            ClassHeaderActionGroup(hasOngoing, hasTodayClass, isCompact, isDark, fontScale, configIntent)
            Spacer(modifier = GlanceModifier.defaultWeight())
            ClassHeaderTitleGroup(context, selectedFont, isCompact, isDark, fontScale, iconOnRight = true)
        }
    }
}

@Composable
private fun ClassHeaderTitleGroup(
    context: Context,
    selectedFont: AppFont,
    isCompact: Boolean,
    isDark: Boolean,
    fontScale: Float,
    iconOnRight: Boolean
) {
    val titleColor = if (isDark) Color(0xFFE0F2FE) else Color(0xFF0C4A6E)
    val titleBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = "کلاس‌های بعدی",
        appFont = selectedFont,
        textSizeSp = ((if (isCompact) 11.5f else 13f) * fontScale).coerceIn(10f, 16f),
        colorArgb = titleColor.toArgb(),
        isBold = true,
        maxWidthDp = if (isCompact) 95 else 135
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!iconOnRight) {
            Image(
                provider = ImageProvider(if (isCompact) R.drawable.ic_widget_class else R.drawable.img_widget_books_3d),
                contentDescription = "کلاس‌های بعدی",
                modifier = GlanceModifier.size(if (isCompact) 18.dp else 26.dp)
            )
            Spacer(modifier = GlanceModifier.width(5.dp))
        }
        Image(
            provider = ImageProvider(titleBmp),
            contentDescription = "کلاس‌های بعدی",
            modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
        )
        if (iconOnRight) {
            Spacer(modifier = GlanceModifier.width(5.dp))
            Image(
                provider = ImageProvider(if (isCompact) R.drawable.ic_widget_class else R.drawable.img_widget_books_3d),
                contentDescription = "کلاس‌های بعدی",
                modifier = GlanceModifier.size(if (isCompact) 18.dp else 26.dp)
            )
        }
    }
}

@Composable
private fun ClassHeaderActionGroup(
    hasOngoing: Boolean,
    hasTodayClass: Boolean,
    isCompact: Boolean,
    isDark: Boolean,
    fontScale: Float,
    configIntent: Intent
) {
    val btnSize = if (isCompact) 22.dp else 25.dp
    val iconSize = if (isCompact) 12.dp else 14.dp
    val controlBg = if (isDark) R.drawable.widget_card_class_glass else R.drawable.widget_slate_pill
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
        Box(
            modifier = GlanceModifier
                .size(btnSize)
                .background(ImageProvider(controlBg))
                .clickable(actionRunCallback<RefreshClassWidgetAction>()),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_refresh),
                contentDescription = "به‌روزرسانی",
                modifier = GlanceModifier.size(iconSize)
            )
        }
        if (!isCompact) {
            Spacer(modifier = GlanceModifier.width(4.dp))
            val pillLabel = when {
                hasOngoing -> "در حال برگزاری"
                hasTodayClass -> "امروز"
                else -> "برنامه هفتگی"
            }
            Box(
                modifier = GlanceModifier
                    .background(
                        ImageProvider(
                            if (hasOngoing) R.drawable.widget_active_green_pill else controlBg
                        )
                    )
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = pillLabel,
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontSize = (9f * fontScale).coerceIn(8.5f, 12f).sp,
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
private fun EmptyClassTextBlock(
    context: Context,
    selectedFont: AppFont,
    hasAnyProfile: Boolean,
    fontScale: Float,
    isDark: Boolean
) {
    val primaryColor = if (isDark) Color.White else Color(0xFF0C4A6E)
    val subColor = if (isDark) Color(0xFFBAE6FD) else Color(0xFF0369A1)
    val title = if (hasAnyProfile) "امروز کلاسی ثبت نشده" else "پروفایلی یافت نشد"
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
    Spacer(modifier = GlanceModifier.height(2.dp))
    Text(
        text = "برای تنظیم برنامه هفتگی وارد ترمینو شوید",
        style = TextStyle(
            color = ColorProvider(subColor),
            fontSize = (9.5f * fontScale).coerceIn(8.5f, 12.5f).sp,
            textAlign = physicalRightTextAlign()
        ),
        maxLines = 2
    )
}

@Composable
private fun ClassScheduleWidgetRow(
    context: Context,
    selectedFont: AppFont,
    item: UpcomingClassWidgetItem,
    isCompact: Boolean,
    showInstructor: Boolean,
    showLocation: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    isSystemRtl: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val fontScale = appearance.fontScale
    val tileBitmap = WidgetVisualRenderer.renderClassGlassTile(
        opacityPercent = appearance.bgOpacityPercent,
        isOngoing = item.isOngoing,
        isFinishedToday = item.isFinishedToday,
        isDark = isDark
    )
    val dayPrefix = when {
        item.isOngoing -> "هم‌اکنون"
        item.isFinishedToday -> "امروز"
        item.isToday -> "امروز"
        item.isTomorrow -> "فردا"
        else -> item.dayName
    }

    val badgeBg = when {
        item.isOngoing -> R.drawable.widget_active_green_pill
        item.isFinishedToday -> R.drawable.widget_slate_pill
        item.minutesUntilStart <= 90 -> R.drawable.widget_gold_pill
        else -> R.drawable.widget_slate_pill
    }
    val badgeFg = when {
        item.isOngoing -> Color.White
        item.isFinishedToday -> Color(0xFFCBD5E1)
        item.minutesUntilStart <= 90 -> Color(0xFF191200)
        else -> Color(0xFF7DD3FC)
    }

    val timelineAccent = when {
        item.isOngoing -> Color(0xFF4ADE80)
        item.isFinishedToday -> Color(0xFF64748B)
        else -> Color(0xFF38BDF8)
    }
    val titleColor = when {
        item.isFinishedToday && isDark -> Color(0xFF94A3B8)
        item.isFinishedToday -> Color(0xFF64748B)
        isDark -> Color.White
        else -> Color(0xFF0F172A)
    }
    val metaColor = when {
        item.isOngoing && isDark -> Color(0xFFBBF7D0)
        item.isOngoing -> Color(0xFF15803D)
        item.isFinishedToday -> Color(0xFF94A3B8)
        isDark -> Color(0xFFFDE68A)
        else -> Color(0xFF0369A1)
    }

    val courseBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = item.courseName,
        appFont = selectedFont,
        textSizeSp = ((if (isCompact) 11.5f else 13f) * fontScale).coerceIn(10f, 17f),
        colorArgb = titleColor.toArgb(),
        isBold = !item.isFinishedToday,
        maxWidthDp = if (isCompact) 115 else 185
    )

    val metaSummary = buildList {
        add("$dayPrefix • ${item.timeRangeText}")
        if (showLocation && item.location.isNotBlank() && !item.isFinishedToday) add(item.location)
        if (!isCompact && showInstructor && item.instructor.isNotBlank() && !item.isFinishedToday) {
            add(item.instructor)
        }
    }.joinToString(" • ")

    Row(
        modifier = modifier
            .background(ImageProvider(tileBitmap))
            .padding(horizontal = if (isCompact) 7.dp else 9.dp, vertical = if (isCompact) 4.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!isSystemRtl) {
            // Physical LEFT on LTR
            Column(
                modifier = GlanceModifier.defaultWeight(),
                horizontalAlignment = physicalRightHorizontalAlignment(false),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ClassStatusBadgePill(item.shortRemainingBadge, badgeBg, badgeFg, fontScale)
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Image(
                        provider = ImageProvider(courseBmp),
                        contentDescription = item.courseName,
                        modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
                    )
                }
                Spacer(modifier = GlanceModifier.height(2.dp))
                ClassMetaRow(metaSummary, metaColor, fontScale, isSystemRtl = false)
            }
            Spacer(modifier = GlanceModifier.width(6.dp))
            Box(
                modifier = GlanceModifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(timelineAccent)
            ) {}
        } else {
            // Physical RIGHT on RTL: vertical timeline stripe first
            Box(
                modifier = GlanceModifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(timelineAccent)
            ) {}
            Spacer(modifier = GlanceModifier.width(6.dp))
            Column(
                modifier = GlanceModifier.defaultWeight(),
                horizontalAlignment = physicalRightHorizontalAlignment(true),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(courseBmp),
                        contentDescription = item.courseName,
                        modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    ClassStatusBadgePill(item.shortRemainingBadge, badgeBg, badgeFg, fontScale)
                }
                Spacer(modifier = GlanceModifier.height(2.dp))
                ClassMetaRow(metaSummary, metaColor, fontScale, isSystemRtl = true)
            }
        }
    }
}

@Composable
private fun ClassMetaRow(
    metaSummary: String,
    metaColor: Color,
    fontScale: Float,
    isSystemRtl: Boolean
) {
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
                    color = ColorProvider(metaColor),
                    fontSize = (9.5f * fontScale).coerceIn(8.5f, 13f).sp,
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
                    color = ColorProvider(metaColor),
                    fontSize = (9.5f * fontScale).coerceIn(8.5f, 13f).sp,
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
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = ColorProvider(badgeFg),
                fontSize = (9f * fontScale).coerceIn(8f, 12.5f).sp,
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
