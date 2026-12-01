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
import com.example.domain.calendar.DigitFormatter
import com.example.domain.model.AppFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

class RefreshProgressWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        AcademicProgressWidget().update(context, glanceId)
    }
}

class AcademicProgressWidget : GlanceAppWidget() {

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
            WidgetDataLoader.loadProgressWidgetPayload(context)
        }
        val configIntent = Intent(context, AcademicProgressWidgetConfigureActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            data = Uri.parse("termino://widget/progress_config/$appWidgetId")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val openDashboardIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_NAV_TARGET, MainActivity.NAV_TARGET_DASHBOARD)
            data = Uri.parse("termino://widget/open/dashboard")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        provideContent {
            val prefs = currentState<Preferences>()
            val appearance = WidgetAppearancePrefs.fromPreferences(prefs)
            val showTermGpa = prefs[WidgetAppearancePrefs.KEY_PROGRESS_SHOW_TERM_GPA] ?: true
            val showCumulativeGpa = prefs[WidgetAppearancePrefs.KEY_PROGRESS_SHOW_CUMULATIVE_GPA] ?: true
            val showPercent = prefs[WidgetAppearancePrefs.KEY_PROGRESS_SHOW_PERCENT] ?: true
            val showCredits = prefs[WidgetAppearancePrefs.KEY_PROGRESS_SHOW_CREDITS] ?: true
            val isDark = appearance.themeMode.resolveDarkTheme(LocalContext.current)

            AcademicProgressWidgetContent(
                payload = payload,
                showTermGpa = showTermGpa,
                showCumulativeGpa = showCumulativeGpa,
                showPercent = showPercent,
                showCredits = showCredits,
                appearance = appearance,
                isDark = isDark,
                isSystemRtl = isSystemRtl,
                configIntent = configIntent,
                openDashboardIntent = openDashboardIntent
            )
        }
    }
}

@Composable
private fun AcademicProgressWidgetContent(
    payload: ProgressWidgetPayload,
    showTermGpa: Boolean,
    showCumulativeGpa: Boolean,
    showPercent: Boolean,
    showCredits: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    isSystemRtl: Boolean,
    configIntent: Intent,
    openDashboardIntent: Intent
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val isCompact = size.width < 205.dp || size.height < 120.dp
    val isExpanded = size.width >= 275.dp && size.height >= 185.dp
    val fontScale = appearance.fontScale

    val bgBitmap = WidgetVisualRenderer.renderProgressGlassBackground(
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
            .clickable(actionStartIntentActivity(openDashboardIntent))
    ) {
        ProgressWidgetHeaderRow(
            context = context,
            selectedFont = payload.selectedFont,
            currentTermLabel = payload.currentTermLabel,
            isCompact = isCompact,
            isDark = isDark,
            fontScale = fontScale,
            isSystemRtl = isSystemRtl,
            configIntent = configIntent
        )

        Spacer(modifier = GlanceModifier.height(if (isCompact) 4.dp else 6.dp))

        if (!payload.hasAnyProfile) {
            val emptyTile = WidgetVisualRenderer.renderProgressGlassTile(
                opacityPercent = appearance.bgOpacityPercent,
                highlighted = false,
                isDark = isDark
            )
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(emptyTile))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "برای مشاهده وضعیت تحصیلی، پروفایل خود را در ترمینو ایجاد کنید.",
                    style = TextStyle(
                        color = ColorProvider(if (isDark) Color.White else Color(0xFF0F172A)),
                        fontSize = (11.5f * fontScale).coerceIn(10f, 15f).sp,
                        textAlign = TextAlign.Center
                    )
                )
            }
            return@Column
        }

        val highlightTile = WidgetVisualRenderer.renderProgressGlassTile(
            opacityPercent = appearance.bgOpacityPercent,
            highlighted = true,
            isDark = isDark
        )
        val secondaryTile = WidgetVisualRenderer.renderProgressGlassTile(
            opacityPercent = appearance.bgOpacityPercent,
            highlighted = false,
            isDark = isDark
        )

        if (isCompact) {
            // Compact layout: single crisp glass card showing Term GPA / Cumulative GPA + Progress bar
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(highlightTile))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = physicalRightHorizontalAlignment(isSystemRtl)
            ) {
                val primaryGpa = if (showTermGpa && payload.currentTermGpa != null) {
                    payload.currentTermGpa
                } else {
                    payload.cumulativeGpa
                }
                val primaryLabel = if (showTermGpa && payload.currentTermGpa != null) {
                    "معدل ${payload.currentTermLabel}"
                } else {
                    "معدل کل"
                }
                val gpaText = DigitFormatter.formatGpa(primaryGpa, payload.usePersianDigits)
                val gpaBmp = WidgetVisualRenderer.renderFontTextBitmap(
                    context = context,
                    text = gpaText,
                    appFont = payload.selectedFont,
                    textSizeSp = (19f * fontScale).coerceIn(16f, 24f),
                    colorArgb = (if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E)).toArgb(),
                    isBold = true,
                    maxWidthDp = 120
                )
                Text(
                    text = primaryLabel,
                    style = TextStyle(
                        color = ColorProvider(if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)),
                        fontSize = (9.5f * fontScale).coerceIn(8.5f, 12f).sp,
                        textAlign = physicalRightTextAlign()
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Image(
                    provider = ImageProvider(gpaBmp),
                    contentDescription = gpaText,
                    modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
                )
                if (showPercent) {
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    val pctText = "${DigitFormatter.formatNumber(payload.progressPercent.roundToInt(), payload.usePersianDigits)}٪ پیشرفت"
                    Text(
                        text = pctText,
                        style = TextStyle(
                            color = ColorProvider(if (isDark) Color(0xFFE0F2FE) else Color(0xFF1E3A8A)),
                            fontSize = (9.5f * fontScale).coerceIn(8.5f, 12f).sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }
        } else {
            // Medium / Expanded layout: Ring for Term GPA + Delta pill + Cumulative GPA + Progress bar
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val statsPanel: @Composable (GlanceModifier) -> Unit = { mod ->
                    Column(
                        modifier = mod
                            .background(ImageProvider(secondaryTile))
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = physicalRightHorizontalAlignment(isSystemRtl)
                    ) {
                        if (showCumulativeGpa) {
                            val cumGpaStr = DigitFormatter.formatGpa(payload.cumulativeGpa, payload.usePersianDigits)
                            val cumBmp = WidgetVisualRenderer.renderFontTextBitmap(
                                context = context,
                                text = cumGpaStr,
                                appFont = payload.selectedFont,
                                textSizeSp = ((if (isExpanded) 17f else 15f) * fontScale).coerceIn(13f, 22f),
                                colorArgb = (if (isDark) Color.White else Color(0xFF1E1B4B)).toArgb(),
                                isBold = true,
                                maxWidthDp = 120
                            )
                            Text(
                                text = "معدل کل دوره",
                                style = TextStyle(
                                    color = ColorProvider(if (isDark) Color(0xFFA5B4FC) else Color(0xFF4338CA)),
                                    fontSize = (9.5f * fontScale).coerceIn(8.5f, 12.5f).sp,
                                    textAlign = physicalRightTextAlign()
                                ),
                                maxLines = 1
                            )
                            Image(
                                provider = ImageProvider(cumBmp),
                                contentDescription = cumGpaStr,
                                modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
                            )
                        }

                        if (showPercent || showCredits) {
                            Spacer(modifier = GlanceModifier.height(4.dp))
                            val pctInt = payload.progressPercent.roundToInt().coerceIn(0, 100)
                            val pctText = "${DigitFormatter.formatNumber(pctInt, payload.usePersianDigits)}٪"
                            val creditsText = "${DigitFormatter.formatNumber(payload.passedCredits, payload.usePersianDigits)} از ${DigitFormatter.formatNumber(payload.totalCurriculumCredits, payload.usePersianDigits)} واحد"
                            val summaryLine = when {
                                showPercent && showCredits -> "$pctText پیشرفت • $creditsText"
                                showPercent -> "$pctText پیشرفت تحصیلی"
                                else -> "$creditsText گذرانده"
                            }
                            Text(
                                text = summaryLine,
                                style = TextStyle(
                                    color = ColorProvider(if (isDark) Color(0xFF99F6E4) else Color(0xFF0F766E)),
                                    fontSize = (9.5f * fontScale).coerceIn(8.5f, 12.5f).sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = physicalRightTextAlign()
                                ),
                                maxLines = 1
                            )
                            if (showPercent) {
                                Spacer(modifier = GlanceModifier.height(4.dp))
                                val barBmp = WidgetVisualRenderer.renderHorizontalProgressBarBitmap(
                                    fraction = (payload.progressPercent / 100.0).toFloat(),
                                    widthPx = 320,
                                    heightPx = 14,
                                    isDark = isDark
                                )
                                Image(
                                    provider = ImageProvider(barBmp),
                                    contentDescription = "نوار پیشرفت تحصیلی",
                                    modifier = GlanceModifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                )
                            }
                        }
                    }
                }

                val termRingPanel: @Composable (GlanceModifier) -> Unit = { mod ->
                    TermGpaRingCard(
                        context = context,
                        payload = payload,
                        isExpanded = isExpanded,
                        fontScale = fontScale,
                        isDark = isDark,
                        tileBitmap = highlightTile,
                        modifier = mod
                    )
                }

                if (isSystemRtl) {
                    statsPanel(GlanceModifier.defaultWeight())
                    if (showTermGpa) {
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        termRingPanel(GlanceModifier.width(if (isExpanded) 118.dp else 102.dp))
                    }
                } else {
                    if (showTermGpa) {
                        termRingPanel(GlanceModifier.width(if (isExpanded) 118.dp else 102.dp))
                        Spacer(modifier = GlanceModifier.width(6.dp))
                    }
                    statsPanel(GlanceModifier.defaultWeight())
                }
            }
        }
    }
}

@Composable
private fun TermGpaRingCard(
    context: Context,
    payload: ProgressWidgetPayload,
    isExpanded: Boolean,
    fontScale: Float,
    isDark: Boolean,
    tileBitmap: android.graphics.Bitmap,
    modifier: GlanceModifier
) {
    val ringSize = if (isExpanded) 68.dp else 56.dp
    val ringFraction = ((payload.currentTermGpa ?: 0.0) / 20.0).toFloat().coerceIn(0f, 1f)
    val ringBmp = WidgetVisualRenderer.renderProgressRingBitmap(
        fraction = ringFraction,
        px = 180,
        isDark = isDark
    )
    val gpaText = DigitFormatter.formatGpa(payload.currentTermGpa, payload.usePersianDigits)
    val gpaBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = gpaText,
        appFont = payload.selectedFont,
        textSizeSp = ((if (isExpanded) 14f else 12.5f) * fontScale).coerceIn(11f, 18f),
        colorArgb = (if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E)).toArgb(),
        isBold = true,
        maxWidthDp = 64,
        centered = true
    )

    Column(
        modifier = modifier
            .background(ImageProvider(tileBitmap))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = GlanceModifier.size(ringSize)
        ) {
            Image(
                provider = ImageProvider(ringBmp),
                contentDescription = null,
                modifier = GlanceModifier.fillMaxSize()
            )
            Image(
                provider = ImageProvider(gpaBmp),
                contentDescription = gpaText,
                modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
            )
        }
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = "معدل ${payload.currentTermLabel}",
            style = TextStyle(
                color = ColorProvider(if (isDark) Color(0xFFE0F2FE) else Color(0xFF0F172A)),
                fontSize = (9f * fontScale).coerceIn(8f, 11.5f).sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            ),
            maxLines = 1
        )
        payload.previousTermDelta?.let { delta ->
            val sign = if (delta >= 0.0) "+" else "−"
            val formatted = DigitFormatter.formatGpa(abs(delta), payload.usePersianDigits)
            val deltaColor = if (delta >= 0.0) {
                if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
            } else {
                if (isDark) Color(0xFFFDA4AF) else Color(0xFFBE123C)
            }
            Text(
                text = "$sign$formatted از ترم قبل",
                style = TextStyle(
                    color = ColorProvider(deltaColor),
                    fontSize = (8.5f * fontScale).coerceIn(7.5f, 11f).sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ProgressWidgetHeaderRow(
    context: Context,
    selectedFont: AppFont,
    currentTermLabel: String,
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
            ProgressHeaderTitleGroup(context, selectedFont, isCompact, isDark, fontScale, iconOnRight = false)
            Spacer(modifier = GlanceModifier.defaultWeight())
            ProgressHeaderActionGroup(currentTermLabel, isCompact, isDark, fontScale, configIntent)
        } else {
            ProgressHeaderActionGroup(currentTermLabel, isCompact, isDark, fontScale, configIntent)
            Spacer(modifier = GlanceModifier.defaultWeight())
            ProgressHeaderTitleGroup(context, selectedFont, isCompact, isDark, fontScale, iconOnRight = true)
        }
    }
}

@Composable
private fun ProgressHeaderTitleGroup(
    context: Context,
    selectedFont: AppFont,
    isCompact: Boolean,
    isDark: Boolean,
    fontScale: Float,
    iconOnRight: Boolean
) {
    val titleColor = if (isDark) Color(0xFFE0F2FE) else Color(0xFF1E1B4B)
    val titleText = if (isCompact) "پیشرفت تحصیلی" else "معدل و پیشرفت تحصیلی"
    val titleBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = titleText,
        appFont = selectedFont,
        textSizeSp = ((if (isCompact) 11f else 12.5f) * fontScale).coerceIn(9.5f, 15.5f),
        colorArgb = titleColor.toArgb(),
        isBold = true,
        maxWidthDp = if (isCompact) 95 else 155
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!iconOnRight) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_graduation),
                contentDescription = titleText,
                modifier = GlanceModifier.size(if (isCompact) 16.dp else 20.dp)
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
        }
        Image(
            provider = ImageProvider(titleBmp),
            contentDescription = titleText,
            modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
        )
        if (iconOnRight) {
            Spacer(modifier = GlanceModifier.width(4.dp))
            Image(
                provider = ImageProvider(R.drawable.ic_widget_graduation),
                contentDescription = titleText,
                modifier = GlanceModifier.size(if (isCompact) 16.dp else 20.dp)
            )
        }
    }
}

@Composable
private fun ProgressHeaderActionGroup(
    currentTermLabel: String,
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
                .clickable(actionRunCallback<RefreshProgressWidgetAction>()),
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
            Box(
                modifier = GlanceModifier
                    .background(ImageProvider(controlBg))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = currentTermLabel,
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontSize = (9f * fontScale).coerceIn(8f, 12f).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

class AcademicProgressWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AcademicProgressWidget()
}
