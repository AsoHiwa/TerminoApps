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
            DpSize(110.dp, 88.dp),
            DpSize(200.dp, 48.dp),
            DpSize(220.dp, 115.dp),
            DpSize(290.dp, 175.dp)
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
    val isStrip4x1 = size.width >= 195.dp && size.height < 90.dp
    val isCompact = !isStrip4x1 && (size.width < 205.dp || size.height < 120.dp)
    val isExpanded = size.width >= 270.dp && size.height >= 175.dp
    val maxBySize = when {
        isStrip4x1 || isCompact -> 1
        size.height < 165.dp -> 2
        else -> 3
    }
    val visibleClasses = WidgetScheduleCalculator.selectClassesForDisplay(
        upcoming = payload.classes,
        timeline = payload.timelineClasses,
        mode = displayMode,
        maxRows = if (isStrip4x1) 1 else minOf(configuredCount, maxBySize),
        allowFinishedToday = isExpanded
    )
    val hasOngoing = visibleClasses.any { it.isOngoing }
    val hasTodayClass = visibleClasses.any { it.isToday }
    val fontScale = appearance.fontScale
    val bgBitmap = WidgetVisualRenderer.renderClassGlassBackground(
        opacityPercent = appearance.bgOpacityPercent,
        widthPx = if (isStrip4x1) 760 else 560,
        heightPx = if (isStrip4x1) 190 else 380,
        isDark = isDark
    )
    val padH = when {
        isStrip4x1 -> 10.dp
        isCompact -> 8.dp
        else -> 12.dp
    }
    val padV = when {
        isStrip4x1 -> 5.dp
        isCompact -> 7.dp
        else -> 10.dp
    }

    if (isStrip4x1) {
        Strip4x1ClassLayout(
            context = context,
            payload = payload,
            item = visibleClasses.firstOrNull(),
            showLocation = showLocation,
            appearance = appearance,
            isDark = isDark,
            fontScale = fontScale,
            isSystemRtl = isSystemRtl,
            bgBitmap = bgBitmap,
            configIntent = configIntent,
            openScheduleIntent = openScheduleIntent
        )
        return
    }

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
            appearance = appearance,
            isDark = isDark,
            fontScale = fontScale,
            isSystemRtl = isSystemRtl,
            configIntent = configIntent
        )

        Spacer(modifier = GlanceModifier.height(if (isCompact) 4.dp else 7.dp))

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
                    .padding(if (isCompact) 8.dp else 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val emptyText: @Composable (GlanceModifier) -> Unit = { mod ->
                        Column(
                            modifier = mod,
                            horizontalAlignment = physicalRightHorizontalAlignment(isSystemRtl)
                        ) {
                            EmptyClassTextBlock(context, payload.selectedFont, payload.hasAnyProfile, fontScale, isDark)
                        }
                    }
                    if (isSystemRtl) {
                        emptyText(GlanceModifier.defaultWeight())
                        if (!isCompact) {
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Image(
                                provider = ImageProvider(R.drawable.img_widget_class_desk_3d),
                                contentDescription = null,
                                modifier = GlanceModifier.size(58.dp)
                            )
                        }
                    } else {
                        if (!isCompact) {
                            Image(
                                provider = ImageProvider(R.drawable.img_widget_class_desk_3d),
                                contentDescription = null,
                                modifier = GlanceModifier.size(58.dp)
                            )
                            Spacer(modifier = GlanceModifier.width(8.dp))
                        }
                        emptyText(GlanceModifier.defaultWeight())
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
                    val isHighlighted = index == 0 && (item.isOngoing || (!item.isFinishedToday && item.minutesUntilStart <= 150))
                    ClassTimelineRow(
                        context = context,
                        selectedFont = payload.selectedFont,
                        item = item,
                        rowIndex = index,
                        isFirst = index == 0,
                        isLast = index == visibleClasses.lastIndex,
                        isHighlighted = isHighlighted,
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
                    if (index < visibleClasses.lastIndex && !isHighlighted) {
                        Box(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(if (isDark) Color(0x24FFFFFF) else Color(0x200284C7))
                        ) {}
                    } else if (index < visibleClasses.lastIndex) {
                        Spacer(modifier = GlanceModifier.height(3.dp))
                    }
                }
            }
        }

        if (!isCompact && size.height >= 145.dp) {
            Spacer(modifier = GlanceModifier.height(6.dp))
            ClassBottomFooterRow(
                appearance = appearance,
                isDark = isDark,
                fontScale = fontScale,
                isSystemRtl = isSystemRtl,
                showDeskArt = size.height >= 165.dp,
                openScheduleIntent = openScheduleIntent
            )
        }
    }
}

@Composable
private fun ClassBottomFooterRow(
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    fontScale: Float,
    isSystemRtl: Boolean,
    showDeskArt: Boolean,
    openScheduleIntent: Intent
) {
    val ctaPillBmp = WidgetVisualRenderer.renderAuroraPillBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        borderColorArgb = if (isDark) 0x5538BDF8 else 0x550284C7,
        fillTopArgb = if (isDark) 0x88082348.toInt() else 0xDDE0F2FE.toInt(),
        fillBottomArgb = if (isDark) 0xAA051530.toInt() else 0xDDBAF6FD.toInt(),
        widthPx = 380,
        heightPx = 56
    )

    val ctaButton: @Composable (GlanceModifier) -> Unit = { mod ->
        Row(
            modifier = mod
                .background(ImageProvider(ctaPillBmp))
                .clickable(actionStartIntentActivity(openScheduleIntent))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isSystemRtl) {
                Text(
                    text = "مشاهده برنامه کامل",
                    style = TextStyle(
                        color = ColorProvider(if (isDark) Color(0xFFE0F2FE) else Color(0xFF0C4A6E)),
                        fontSize = (10.5f * fontScale).coerceIn(9.5f, 13.5f).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_class),
                    contentDescription = null,
                    modifier = GlanceModifier.size(13.dp)
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_chevron_left),
                    contentDescription = null,
                    modifier = GlanceModifier.size(11.dp)
                )
            } else {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_chevron_left),
                    contentDescription = null,
                    modifier = GlanceModifier.size(11.dp)
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_class),
                    contentDescription = null,
                    modifier = GlanceModifier.size(13.dp)
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = "مشاهده برنامه کامل",
                    style = TextStyle(
                        color = ColorProvider(if (isDark) Color(0xFFE0F2FE) else Color(0xFF0C4A6E)),
                        fontSize = (10.5f * fontScale).coerceIn(9.5f, 13.5f).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    maxLines = 1
                )
            }
        }
    }

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSystemRtl) {
            if (showDeskArt) {
                Image(
                    provider = ImageProvider(R.drawable.img_widget_class_desk_3d),
                    contentDescription = null,
                    modifier = GlanceModifier.size(46.dp)
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
            }
            ctaButton(GlanceModifier.defaultWeight())
        } else {
            ctaButton(GlanceModifier.defaultWeight())
            if (showDeskArt) {
                Spacer(modifier = GlanceModifier.width(8.dp))
                Image(
                    provider = ImageProvider(R.drawable.img_widget_class_desk_3d),
                    contentDescription = null,
                    modifier = GlanceModifier.size(46.dp)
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
    appearance: WidgetAppearancePrefs,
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
            ClassHeaderTitleGroup(context, selectedFont, isCompact, appearance, isDark, fontScale, iconOnRight = false)
            Spacer(modifier = GlanceModifier.defaultWeight())
            ClassHeaderActionGroup(hasOngoing, hasTodayClass, isCompact, appearance, isDark, fontScale, configIntent)
        } else {
            ClassHeaderActionGroup(hasOngoing, hasTodayClass, isCompact, appearance, isDark, fontScale, configIntent)
            Spacer(modifier = GlanceModifier.defaultWeight())
            ClassHeaderTitleGroup(context, selectedFont, isCompact, appearance, isDark, fontScale, iconOnRight = true)
        }
    }
}

@Composable
private fun ClassHeaderTitleGroup(
    context: Context,
    selectedFont: AppFont,
    isCompact: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    fontScale: Float,
    iconOnRight: Boolean
) {
    val titleColor = if (isDark) Color.White else Color(0xFF0C4A6E)
    val titleBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = "کلاس‌های پیش‌رو",
        appFont = selectedFont,
        textSizeSp = ((if (isCompact) 11.5f else 13.5f) * fontScale).coerceIn(10f, 16.5f),
        colorArgb = titleColor.toArgb(),
        isBold = true,
        maxWidthDp = if (isCompact) 105 else 145
    )
    val iconBadgeBg = WidgetVisualRenderer.renderCircleGlassButtonBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        accentColorArgb = 0xFF38BDF8.toInt()
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!iconOnRight) {
            Box(
                modifier = GlanceModifier
                    .size(if (isCompact) 22.dp else 28.dp)
                    .background(ImageProvider(iconBadgeBg)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_class),
                    contentDescription = "کلاس‌های پیش‌رو",
                    modifier = GlanceModifier.size(if (isCompact) 13.dp else 16.dp)
                )
            }
            Spacer(modifier = GlanceModifier.width(6.dp))
        }
        Image(
            provider = ImageProvider(titleBmp),
            contentDescription = "کلاس‌های پیش‌رو",
            modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
        )
        if (iconOnRight) {
            Spacer(modifier = GlanceModifier.width(6.dp))
            Box(
                modifier = GlanceModifier
                    .size(if (isCompact) 22.dp else 28.dp)
                    .background(ImageProvider(iconBadgeBg)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_class),
                    contentDescription = "کلاس‌های پیش‌رو",
                    modifier = GlanceModifier.size(if (isCompact) 13.dp else 16.dp)
                )
            }
        }
    }
}

@Composable
private fun ClassHeaderActionGroup(
    hasOngoing: Boolean,
    hasTodayClass: Boolean,
    isCompact: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    fontScale: Float,
    configIntent: Intent
) {
    val btnSize = if (isCompact) 22.dp else 24.dp
    val iconSize = if (isCompact) 11.dp else 13.dp
    val circleBtnBg = WidgetVisualRenderer.renderCircleGlassButtonBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        accentColorArgb = 0xFF38BDF8.toInt()
    )
    val statusDotColor = when {
        hasOngoing -> 0xFF22C55E.toInt()
        hasTodayClass -> 0xFF10B981.toInt()
        else -> 0xFF38BDF8.toInt()
    }
    val statusPillBmp = WidgetVisualRenderer.renderAuroraPillBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        borderColorArgb = if (hasOngoing) 0x7722C55E else 0x5538BDF8,
        fillTopArgb = if (isDark) 0x88082348.toInt() else 0xDDE0F2FE.toInt(),
        fillBottomArgb = if (isDark) 0xAA051530.toInt() else 0xDDDCFCE7.toInt(),
        dotColorArgb = statusDotColor,
        dotOnRight = false,
        widthPx = 180,
        heightPx = 48
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = GlanceModifier
                .size(btnSize)
                .background(ImageProvider(circleBtnBg))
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
                .background(ImageProvider(circleBtnBg))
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
            Spacer(modifier = GlanceModifier.width(5.dp))
            val pillLabel = when {
                hasOngoing -> "در حال برگزاری"
                hasTodayClass -> "امروز"
                else -> "برنامه هفتگی"
            }
            Box(
                modifier = GlanceModifier
                    .background(ImageProvider(statusPillBmp))
                    .padding(start = 15.dp, end = 9.dp, top = 3.dp, bottom = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = pillLabel,
                    style = TextStyle(
                        color = ColorProvider(if (isDark) Color(0xFFE0F2FE) else Color(0xFF0C4A6E)),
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
private fun ClassTimelineRow(
    context: Context,
    selectedFont: AppFont,
    item: UpcomingClassWidgetItem,
    rowIndex: Int,
    isFirst: Boolean,
    isLast: Boolean,
    isHighlighted: Boolean,
    isCompact: Boolean,
    showInstructor: Boolean,
    showLocation: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    isSystemRtl: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val fontScale = appearance.fontScale
    val nodeColors = intArrayOf(
        0xFF22D3EE.toInt(),
        0xFFA855F7.toInt(),
        0xFFF59E0B.toInt()
    )
    val nodeColor = if (item.isFinishedToday) 0xFF64748B.toInt() else nodeColors[rowIndex.coerceIn(0, 2)]
    val nextLineColor = if (rowIndex == 0) 0xFFA855F7.toInt() else 0xFFF59E0B.toInt()
    val timelineBmp = WidgetVisualRenderer.renderClassTimelineNodeBitmap(
        nodeColorArgb = nodeColor,
        isFirst = isFirst,
        isLast = isLast,
        lineColorTopArgb = nodeColor,
        lineColorBottomArgb = nextLineColor
    )

    val rowBgMod = if (isHighlighted) {
        val activeBmp = WidgetVisualRenderer.renderClassActiveRowBitmap(
            opacityPercent = appearance.bgOpacityPercent,
            isDark = isDark,
            isOngoing = item.isOngoing
        )
        modifier
            .background(ImageProvider(activeBmp))
            .padding(horizontal = if (isCompact) 7.dp else 10.dp, vertical = if (isCompact) 5.dp else 6.dp)
    } else {
        modifier
            .padding(horizontal = if (isCompact) 7.dp else 10.dp, vertical = if (isCompact) 4.dp else 5.dp)
    }

    val titleColor = when {
        item.isFinishedToday && isDark -> Color(0xFF94A3B8)
        item.isFinishedToday -> Color(0xFF64748B)
        isDark -> Color.White
        else -> Color(0xFF0F172A)
    }
    val subColor = when {
        item.isOngoing && isDark -> Color(0xFFBAE6FD)
        item.isOngoing -> Color(0xFF0369A1)
        item.isFinishedToday -> Color(0xFF94A3B8)
        isDark -> Color(0xFF93C5FD)
        else -> Color(0xFF0284C7)
    }
    val courseBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = item.courseName,
        appFont = selectedFont,
        textSizeSp = ((if (isCompact) 11.5f else 12.8f) * fontScale).coerceIn(10f, 16.5f),
        colorArgb = titleColor.toArgb(),
        isBold = !item.isFinishedToday,
        maxWidthDp = if (isCompact) 110 else 155
    )

    val subDetails = buildList {
        if (showLocation && item.location.isNotBlank() && !item.isFinishedToday) add(item.location)
        if (showInstructor && item.instructor.isNotBlank() && !item.isFinishedToday) add(item.instructor)
        if (isEmpty() && item.isFinishedToday) add("برگزار شده")
    }.joinToString(" • ")

    val dayBadge = when {
        item.isOngoing -> "در حال برگزاری"
        item.isToday -> item.shortRemainingBadge
        item.isTomorrow -> "فردا"
        else -> item.dayName
    }
    val statusDotColor = when {
        item.isOngoing -> 0xFFFACC15.toInt()
        item.minutesUntilStart <= 90 -> 0xFF22D3EE.toInt()
        else -> 0xFF38BDF8.toInt()
    }
    val activePillBmp = WidgetVisualRenderer.renderAuroraPillBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        borderColorArgb = if (item.isOngoing) 0x8822C55E.toInt() else 0x6638BDF8,
        fillTopArgb = if (isDark) 0xAA0C4A3E.toInt() else 0xDDDCFCE7.toInt(),
        fillBottomArgb = if (isDark) 0xCC062B28.toInt() else 0xDDD1FAE5.toInt(),
        dotColorArgb = statusDotColor,
        dotOnRight = false,
        widthPx = 195,
        heightPx = 48
    )

    Row(
        modifier = rowBgMod,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val timelineAxis: @Composable () -> Unit = {
            Image(
                provider = ImageProvider(timelineBmp),
                contentDescription = null,
                modifier = GlanceModifier
                    .width(16.dp)
                    .fillMaxHeight()
            )
        }
        val timeColor = when {
            item.isFinishedToday -> Color(0xFF94A3B8)
            isDark -> Color(0xFFE0F2FE)
            else -> Color(0xFF0C4A6E)
        }
        val timeBmp = WidgetVisualRenderer.renderFontTextBitmap(
            context = context,
            text = item.timeRangeText,
            appFont = selectedFont,
            textSizeSp = ((if (isCompact) 11.8f else 12.8f) * fontScale).coerceIn(10.5f, 16f),
            colorArgb = timeColor.toArgb(),
            isBold = true,
            maxWidthDp = 102
        )
        val timeColumn: @Composable () -> Unit = {
            Column(
                horizontalAlignment = Alignment.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(timeBmp),
                    contentDescription = item.timeRangeText,
                    modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
                )
                if (!item.isToday && !item.isOngoing) {
                    Text(
                        text = item.dayName,
                        style = TextStyle(
                            color = ColorProvider(subColor),
                            fontSize = (10.5f * fontScale).coerceIn(9.5f, 13.5f).sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
            }
        }
        val courseInfoColumn: @Composable (GlanceModifier) -> Unit = { colMod ->
            Column(
                modifier = colMod,
                horizontalAlignment = physicalRightHorizontalAlignment(isSystemRtl),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(courseBmp),
                    contentDescription = item.courseName,
                    modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
                )
                if (subDetails.isNotBlank()) {
                    Spacer(modifier = GlanceModifier.height(1.dp))
                    Text(
                        text = subDetails,
                        style = TextStyle(
                            color = ColorProvider(subColor),
                            fontSize = (9.8f * fontScale).coerceIn(8.8f, 12.5f).sp,
                            textAlign = physicalRightTextAlign()
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier.fillMaxWidth()
                    )
                }
            }
        }
        val statusPillView: @Composable () -> Unit = {
            Box(
                modifier = GlanceModifier
                    .background(ImageProvider(activePillBmp))
                    .padding(start = 14.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = dayBadge,
                    style = TextStyle(
                        color = ColorProvider(if (isDark) Color.White else Color(0xFF064E3B)),
                        fontSize = (9.2f * fontScale).coerceIn(8.2f, 12f).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    maxLines = 1
                )
            }
        }

        if (!isSystemRtl) {
            // Physical LEFT -> RIGHT: Timeline dot + Time | Status pill (if highlighted) | Course + meta on RIGHT
            timelineAxis()
            Spacer(modifier = GlanceModifier.width(5.dp))
            timeColumn()
            if (isHighlighted && !isCompact) {
                Spacer(modifier = GlanceModifier.width(6.dp))
                statusPillView()
            }
            Spacer(modifier = GlanceModifier.width(6.dp))
            courseInfoColumn(GlanceModifier.defaultWeight())
        } else {
            // RTL host: first child -> physical RIGHT (Course + meta), middle Status/Time, last -> physical LEFT (Timeline)
            courseInfoColumn(GlanceModifier.defaultWeight())
            if (isHighlighted && !isCompact) {
                Spacer(modifier = GlanceModifier.width(6.dp))
                statusPillView()
            }
            Spacer(modifier = GlanceModifier.width(6.dp))
            timeColumn()
            Spacer(modifier = GlanceModifier.width(5.dp))
            timelineAxis()
        }
    }
}

@Composable
private fun Strip4x1ClassLayout(
    context: Context,
    payload: ClassWidgetPayload,
    item: UpcomingClassWidgetItem?,
    showLocation: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    fontScale: Float,
    isSystemRtl: Boolean,
    bgBitmap: android.graphics.Bitmap,
    configIntent: Intent,
    openScheduleIntent: Intent
) {
    val circleBtnBg = WidgetVisualRenderer.renderCircleGlassButtonBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        accentColorArgb = 0xFF38BDF8.toInt()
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
                Image(provider = ImageProvider(R.drawable.ic_widget_settings), contentDescription = "تنظیمات ویجت", modifier = GlanceModifier.size(12.dp))
            }
            Spacer(modifier = GlanceModifier.width(4.dp))
            Box(
                modifier = GlanceModifier
                    .size(24.dp)
                    .background(ImageProvider(circleBtnBg))
                    .clickable(actionRunCallback<RefreshClassWidgetAction>()),
                contentAlignment = Alignment.Center
            ) {
                Image(provider = ImageProvider(R.drawable.ic_widget_refresh), contentDescription = "به‌روزرسانی", modifier = GlanceModifier.size(12.dp))
            }
        }
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(bgBitmap))
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .clickable(actionStartIntentActivity(openScheduleIntent)),
        contentAlignment = Alignment.Center
    ) {
        if (item == null) {
            val emptyTitle = if (payload.hasAnyProfile) "امروز کلاسی ثبت نشده" else "پروفایلی یافت نشد"
            val emptyBmp = WidgetVisualRenderer.renderFontTextBitmap(
                context = context,
                text = emptyTitle,
                appFont = payload.selectedFont,
                textSizeSp = (13f * fontScale).coerceIn(11f, 16f),
                colorArgb = (if (isDark) Color.White else Color(0xFF0C4A6E)).toArgb(),
                isBold = true,
                maxWidthDp = 185
            )
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSystemRtl) {
                    Image(provider = ImageProvider(emptyBmp), contentDescription = emptyTitle, modifier = GlanceModifier.defaultWeight().wrapContentHeight())
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    actionButtons()
                } else {
                    actionButtons()
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Image(provider = ImageProvider(emptyBmp), contentDescription = emptyTitle, modifier = GlanceModifier.defaultWeight().wrapContentHeight())
                }
            }
        } else {
            val courseBmp = WidgetVisualRenderer.renderFontTextBitmap(
                context = context,
                text = item.courseName,
                appFont = payload.selectedFont,
                textSizeSp = (13.2f * fontScale).coerceIn(11.5f, 16.5f),
                colorArgb = (if (isDark) Color.White else Color(0xFF0F172A)).toArgb(),
                isBold = true,
                maxWidthDp = 155
            )
            val timeText = if (item.isToday || item.isOngoing) {
                item.timeRangeText
            } else {
                "${item.dayName} • ${item.timeRangeText}"
            }
            val timeBmp = WidgetVisualRenderer.renderFontTextBitmap(
                context = context,
                text = timeText,
                appFont = payload.selectedFont,
                textSizeSp = (12.5f * fontScale).coerceIn(11f, 15.5f),
                colorArgb = (if (isDark) Color(0xFFE0F2FE) else Color(0xFF0C4A6E)).toArgb(),
                isBold = true,
                maxWidthDp = 135
            )
            val badgeText = when {
                item.isOngoing -> "در حال برگزاری"
                showLocation && item.location.isNotBlank() -> item.location
                item.isToday -> item.shortRemainingBadge
                else -> ""
            }
            val ongoingPillBmp = if (item.isOngoing) {
                WidgetVisualRenderer.renderAuroraPillBitmap(
                    opacityPercent = appearance.bgOpacityPercent,
                    isDark = isDark,
                    borderColorArgb = 0x8822C55E.toInt(),
                    fillTopArgb = if (isDark) 0xAA0C4A3E.toInt() else 0xDDDCFCE7.toInt(),
                    fillBottomArgb = if (isDark) 0xCC062B28.toInt() else 0xDDD1FAE5.toInt(),
                    dotColorArgb = 0xFFFACC15.toInt(),
                    dotOnRight = false,
                    widthPx = 185,
                    heightPx = 46
                )
            } else null

            val infoCol: @Composable (GlanceModifier) -> Unit = { mod ->
                Column(
                    modifier = mod,
                    horizontalAlignment = physicalRightHorizontalAlignment(isSystemRtl),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(provider = ImageProvider(courseBmp), contentDescription = item.courseName, modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isSystemRtl) {
                            Image(provider = ImageProvider(timeBmp), contentDescription = timeText, modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
                            if (badgeText.isNotBlank() && !item.isOngoing) {
                                Spacer(modifier = GlanceModifier.width(6.dp))
                                Text(
                                    text = badgeText,
                                    style = TextStyle(
                                        color = ColorProvider(if (isDark) Color(0xFF93C5FD) else Color(0xFF0284C7)),
                                        fontSize = (10.5f * fontScale).coerceIn(9.5f, 13f).sp
                                    ),
                                    maxLines = 1
                                )
                            }
                        } else {
                            if (badgeText.isNotBlank() && !item.isOngoing) {
                                Text(
                                    text = badgeText,
                                    style = TextStyle(
                                        color = ColorProvider(if (isDark) Color(0xFF93C5FD) else Color(0xFF0284C7)),
                                        fontSize = (10.5f * fontScale).coerceIn(9.5f, 13f).sp
                                    ),
                                    maxLines = 1
                                )
                                Spacer(modifier = GlanceModifier.width(6.dp))
                            }
                            Image(provider = ImageProvider(timeBmp), contentDescription = timeText, modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
                        }
                    }
                }
            }

            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSystemRtl) {
                    infoCol(GlanceModifier.defaultWeight())
                    if (ongoingPillBmp != null) {
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier
                                .background(ImageProvider(ongoingPillBmp))
                                .padding(start = 13.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "در حال برگزاری",
                                style = TextStyle(
                                    color = ColorProvider(if (isDark) Color.White else Color(0xFF064E3B)),
                                    fontSize = (9.5f * fontScale).coerceIn(8.5f, 12f).sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    actionButtons()
                } else {
                    actionButtons()
                    if (ongoingPillBmp != null) {
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier
                                .background(ImageProvider(ongoingPillBmp))
                                .padding(start = 13.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "در حال برگزاری",
                                style = TextStyle(
                                    color = ColorProvider(if (isDark) Color.White else Color(0xFF064E3B)),
                                    fontSize = (9.5f * fontScale).coerceIn(8.5f, 12f).sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    infoCol(GlanceModifier.defaultWeight())
                }
            }
        }
    }
}

class UpcomingClassWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UpcomingClassWidget()
}
