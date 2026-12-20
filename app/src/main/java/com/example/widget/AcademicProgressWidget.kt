package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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
import com.example.domain.calendar.DigitFormatter
import com.example.domain.model.AppFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

class RefreshProgressWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        WidgetUpdater.enqueueSingleUpdate(context, WidgetProvider.PROGRESS, glanceId)
    }
}

class AcademicProgressWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetResponsiveSizes.SUPPORTED)

    override suspend fun onDelete(context: Context, glanceId: GlanceId) {
        withContext(NonCancellable) {
            val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
            WidgetStateCoordinator.markDeleting(WidgetProvider.PROGRESS, appWidgetId)
            try {
                super.onDelete(context, glanceId)
            } finally {
                WidgetStateCoordinator.finishDeleting(WidgetProvider.PROGRESS, appWidgetId)
            }
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val isSystemRtl = WidgetVisualRenderer.isHostRtl(context)
        val payload = withContext(Dispatchers.IO) {
            WidgetDataLoader.loadProgressWidgetPayload(context)
        }
        val configIntent = Intent(context, AcademicProgressWidgetConfigureActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(
                EXTRA_WIDGET_GENERATION,
                WidgetStateCoordinator.currentGeneration(context, WidgetProvider.PROGRESS, appWidgetId) ?: -1L
            )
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

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable
    ) {
        Log.e("AcademicProgressWidget", "Composition failed for AppWidgetId=$appWidgetId, GlanceId=$glanceId", throwable)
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
    val sizeClass = resolveWidgetSizeClass(size)
    val isStrip4x1 = sizeClass == WidgetSizeClass.STRIP
    val isCompact = sizeClass == WidgetSizeClass.COMPACT
    val isExpanded = sizeClass == WidgetSizeClass.EXPANDED
    val fontScale = appearance.fontScale

    val bgBitmap = WidgetVisualRenderer.renderProgressGlassBackground(
        opacityPercent = appearance.bgOpacityPercent,
        widthPx = if (isStrip4x1) 380 else 280,
        heightPx = if (isStrip4x1) 95 else 190,
        isDark = isDark
    )
    if (isStrip4x1) {
        Strip4x1ProgressLayout(
            context = context,
            payload = payload,
            showTermGpa = showTermGpa,
            showCumulativeGpa = showCumulativeGpa,
            showPercent = showPercent,
            appearance = appearance,
            isDark = isDark,
            fontScale = fontScale,
            isSystemRtl = isSystemRtl,
            bgBitmap = bgBitmap,
            configIntent = configIntent,
            openDashboardIntent = openDashboardIntent
        )
        return
    }

    val padH = if (isCompact) 8.dp else 12.dp
    val padV = if (isCompact) 7.dp else 10.dp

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
            isExpanded = isExpanded,
            appearance = appearance,
            isDark = isDark,
            fontScale = fontScale,
            isSystemRtl = isSystemRtl,
            configIntent = configIntent
        )

        Spacer(modifier = GlanceModifier.height(if (isCompact) 4.dp else 7.dp))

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

        if (isCompact) {
            CompactProgressCard(
                context = context,
                payload = payload,
                showTermGpa = showTermGpa,
                showCumulativeGpa = showCumulativeGpa,
                showPercent = showPercent,
                appearance = appearance,
                isDark = isDark,
                isSystemRtl = isSystemRtl,
                fontScale = fontScale,
                useWideLayout = size.width >= 195.dp
            )
        } else {
            // Two balanced GPA cards side-by-side + bottom wide progress bar card
            if (showTermGpa || showCumulativeGpa) {
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val termCard: @Composable (GlanceModifier) -> Unit = { mod ->
                        TermGpaGlowingCard(
                            context = context,
                            payload = payload,
                            isExpanded = isExpanded,
                            fontScale = fontScale,
                            appearance = appearance,
                            isDark = isDark,
                            modifier = mod.fillMaxHeight()
                        )
                    }
                    val cumulativeCard: @Composable (GlanceModifier) -> Unit = { mod ->
                        CumulativeGpaChartCard(
                            context = context,
                            payload = payload,
                            isExpanded = isExpanded,
                            fontScale = fontScale,
                            appearance = appearance,
                            isDark = isDark,
                            modifier = mod.fillMaxHeight()
                        )
                    }

                    if (isSystemRtl) {
                        if (showTermGpa) {
                            termCard(GlanceModifier.defaultWeight())
                            if (showCumulativeGpa) Spacer(modifier = GlanceModifier.width(7.dp))
                        }
                        if (showCumulativeGpa) {
                            cumulativeCard(GlanceModifier.defaultWeight())
                        }
                    } else {
                        if (showCumulativeGpa) {
                            cumulativeCard(GlanceModifier.defaultWeight())
                            if (showTermGpa) Spacer(modifier = GlanceModifier.width(7.dp))
                        }
                        if (showTermGpa) {
                            termCard(GlanceModifier.defaultWeight())
                        }
                    }
                }
            }

            if (showPercent || showCredits) {
                if (showTermGpa || showCumulativeGpa) {
                    Spacer(modifier = GlanceModifier.height(7.dp))
                }
                CreditsProgressBottomCard(
                    context = context,
                    payload = payload,
                    showPercent = showPercent,
                    showCredits = showCredits,
                    isExpanded = isExpanded,
                    fontScale = fontScale,
                    appearance = appearance,
                    isDark = isDark,
                    isSystemRtl = isSystemRtl
                )
            }
        }
    }
}

@Composable
private fun CompactProgressCard(
    context: Context,
    payload: ProgressWidgetPayload,
    showTermGpa: Boolean,
    showCumulativeGpa: Boolean,
    showPercent: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    isSystemRtl: Boolean,
    fontScale: Float,
    useWideLayout: Boolean
) {
    val cardBmp = WidgetVisualRenderer.renderTermGpaGlowCardBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark
    )
    if (useWideLayout) {
        val showFallbackTerm = !showTermGpa && !showCumulativeGpa && !showPercent
        val progressPercent = payload.progressPercent.roundToInt().coerceIn(0, 100)
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(cardBmp))
                .padding(horizontal = 5.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showTermGpa || showFallbackTerm) {
                    CompactProgressMetric(
                        context = context,
                        payload = payload,
                        label = "معدل ترم",
                        value = DigitFormatter.formatGpa(payload.currentTermGpa, payload.usePersianDigits),
                        isDark = isDark,
                        fontScale = fontScale,
                        modifier = GlanceModifier.defaultWeight()
                    )
                }
                if (showCumulativeGpa) {
                    CompactProgressMetric(
                        context = context,
                        payload = payload,
                        label = "معدل کل",
                        value = DigitFormatter.formatGpa(payload.cumulativeGpa, payload.usePersianDigits),
                        isDark = isDark,
                        fontScale = fontScale,
                        modifier = GlanceModifier.defaultWeight()
                    )
                }
                if (showPercent) {
                    CompactProgressMetric(
                        context = context,
                        payload = payload,
                        label = "پیشرفت",
                        value = "${DigitFormatter.formatNumber(progressPercent, payload.usePersianDigits)}٪",
                        isDark = isDark,
                        fontScale = fontScale,
                        modifier = GlanceModifier.defaultWeight()
                    )
                }
            }
            if (showPercent) {
                val barBmp = WidgetVisualRenderer.renderThickGradientProgressBarBitmap(
                    fraction = (payload.progressPercent / 100.0).toFloat(),
                    widthPx = 220,
                    heightPx = 12,
                    isDark = isDark
                )
                Image(
                    provider = ImageProvider(barBmp),
                    contentDescription = "نوار پیشرفت",
                    modifier = GlanceModifier.fillMaxWidth().height(5.dp)
                )
            }
        }
        return
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(cardBmp))
            .padding(9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val useTermGpa = showTermGpa && payload.currentTermGpa != null
        val useCumulativeGpa = !useTermGpa && showCumulativeGpa && payload.cumulativeGpa != null
        val primaryGpa = when {
            useTermGpa -> payload.currentTermGpa
            useCumulativeGpa -> payload.cumulativeGpa
            payload.currentTermGpa != null -> payload.currentTermGpa
            else -> payload.cumulativeGpa
        }
        val primaryLabel = when {
            useTermGpa -> "معدل ${payload.currentTermLabel}"
            useCumulativeGpa -> "معدل کل"
            payload.currentTermGpa != null -> "معدل ${payload.currentTermLabel}"
            else -> "معدل کل"
        }
        val gpaText = DigitFormatter.formatGpa(primaryGpa, payload.usePersianDigits)
        val gpaBmp = WidgetVisualRenderer.renderFontTextBitmap(
            context = context,
            text = gpaText,
            appFont = payload.selectedFont,
            textSizeSp = (19f * fontScale).coerceIn(16f, 24f),
            colorArgb = (if (isDark) Color.White else Color(0xFF0F766E)).toArgb(),
            isBold = true,
            maxWidthDp = 120,
            centered = true
        )
        Text(
            text = primaryLabel,
            style = TextStyle(
                color = ColorProvider(if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)),
                fontSize = (9.5f * fontScale).coerceIn(8.5f, 12f).sp,
                textAlign = TextAlign.Center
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
            val barBmp = WidgetVisualRenderer.renderThickGradientProgressBarBitmap(
                fraction = (payload.progressPercent / 100.0).toFloat(),
                widthPx = 220,
                heightPx = 16,
                isDark = isDark
            )
            Image(
                provider = ImageProvider(barBmp),
                contentDescription = "نوار پیشرفت",
                modifier = GlanceModifier.fillMaxWidth().height(8.dp)
            )
        }
    }
}

@Composable
private fun CompactProgressMetric(
    context: Context,
    payload: ProgressWidgetPayload,
    label: String,
    value: String,
    isDark: Boolean,
    fontScale: Float,
    modifier: GlanceModifier
) {
    val valueBitmap = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = value,
        appFont = payload.selectedFont,
        textSizeSp = (14f * fontScale).coerceIn(12f, 17f),
        colorArgb = (if (isDark) Color.White else Color(0xFF0F172A)).toArgb(),
        isBold = true,
        maxWidthDp = 60,
        centered = true
    )
    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = ColorProvider(if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)),
                fontSize = (9f * fontScale).coerceIn(8f, 11f).sp,
                textAlign = TextAlign.Center
            ),
            maxLines = 1
        )
        Image(
            provider = ImageProvider(valueBitmap),
            contentDescription = value,
            modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
        )
    }
}

@Composable
private fun TermGpaGlowingCard(
    context: Context,
    payload: ProgressWidgetPayload,
    isExpanded: Boolean,
    fontScale: Float,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val cardBmp = WidgetVisualRenderer.renderTermGpaGlowCardBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark
    )
    val gpaText = DigitFormatter.formatGpa(payload.currentTermGpa, payload.usePersianDigits)
    val gpaBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = gpaText,
        appFont = payload.selectedFont,
        textSizeSp = ((if (isExpanded) 21f else 18f) * fontScale).coerceIn(15f, 26f),
        colorArgb = (if (isDark) Color.White else Color(0xFF064E3B)).toArgb(),
        isBold = true,
        maxWidthDp = 115,
        centered = true
    )

    Column(
        modifier = modifier
            .background(ImageProvider(cardBmp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "معدل ترم جاری",
            style = TextStyle(
                color = ColorProvider(if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155)),
                fontSize = (10.5f * fontScale).coerceIn(9.5f, 13f).sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            ),
            maxLines = 1
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Image(
            provider = ImageProvider(gpaBmp),
            contentDescription = gpaText,
            modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
        )
        payload.previousTermDelta?.let { delta ->
            Spacer(modifier = GlanceModifier.height(2.dp))
            val arrow = if (delta >= 0.0) "↑ +" else "↓ −"
            val formatted = DigitFormatter.formatGpa(abs(delta), payload.usePersianDigits)
            val deltaColor = if (delta >= 0.0) {
                if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
            } else {
                if (isDark) Color(0xFFFDA4AF) else Color(0xFFBE123C)
            }
            Text(
                text = "$arrow$formatted",
                style = TextStyle(
                    color = ColorProvider(deltaColor),
                    fontSize = (10f * fontScale).coerceIn(8.5f, 13f).sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CumulativeGpaChartCard(
    context: Context,
    payload: ProgressWidgetPayload,
    isExpanded: Boolean,
    fontScale: Float,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val tileBmp = WidgetVisualRenderer.renderProgressGlassTile(
        opacityPercent = appearance.bgOpacityPercent,
        highlighted = false,
        isDark = isDark
    )
    val gpaText = DigitFormatter.formatGpa(payload.cumulativeGpa, payload.usePersianDigits)
    val gpaBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = gpaText,
        appFont = payload.selectedFont,
        textSizeSp = ((if (isExpanded) 21f else 18f) * fontScale).coerceIn(15f, 26f),
        colorArgb = (if (isDark) Color.White else Color(0xFF1E1B4B)).toArgb(),
        isBold = true,
        maxWidthDp = 115,
        centered = true
    )
    val miniChartBmp = WidgetVisualRenderer.renderMiniBarChartBitmap(
        currentTermGpa = payload.currentTermGpa,
        previousTermDelta = payload.previousTermDelta,
        cumulativeGpa = payload.cumulativeGpa,
        isDark = isDark,
        widthPx = 156,
        heightPx = 72
    )
    val gpaProgressRing = WidgetVisualRenderer.renderProgressRingBitmap(
        fraction = ((payload.cumulativeGpa ?: 0.0) / 20.0).toFloat(),
        px = 144,
        isDark = isDark
    )

    Column(
        modifier = modifier
            .background(ImageProvider(tileBmp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "معدل کل",
            style = TextStyle(
                color = ColorProvider(if (isDark) Color(0xFFC7D2FE) else Color(0xFF4338CA)),
                fontSize = (10.5f * fontScale).coerceIn(9.5f, 13f).sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            ),
            maxLines = 1
        )
        Spacer(modifier = GlanceModifier.height(3.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = GlanceModifier.size(if (isExpanded) 46.dp else 40.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(gpaProgressRing),
                    contentDescription = "حلقه معدل کل",
                    modifier = GlanceModifier.fillMaxSize()
                )
                Image(
                    provider = ImageProvider(gpaBmp),
                    contentDescription = gpaText,
                    modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
                )
            }
            Spacer(modifier = GlanceModifier.width(5.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "روند معدل",
                    style = TextStyle(
                        color = ColorProvider(if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155)),
                        fontSize = (8.5f * fontScale).coerceIn(7.5f, 10.5f).sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    ),
                    maxLines = 1
                )
                Image(
                    provider = ImageProvider(miniChartBmp),
                    contentDescription = "مقایسه معدل ترم قبل، ترم جاری و معدل کل",
                    modifier = GlanceModifier.width(if (isExpanded) 54.dp else 48.dp).height(23.dp)
                )
                Text(
                    text = "قبل  •  ترم  •  کل",
                    style = TextStyle(
                        color = ColorProvider(if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)),
                        fontSize = (7.5f * fontScale).coerceIn(7f, 9.5f).sp,
                        textAlign = TextAlign.Center
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CreditsProgressBottomCard(
    context: Context,
    payload: ProgressWidgetPayload,
    showPercent: Boolean,
    showCredits: Boolean,
    isExpanded: Boolean,
    fontScale: Float,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    isSystemRtl: Boolean
) {
    val tileBmp = WidgetVisualRenderer.renderProgressGlassTile(
        opacityPercent = appearance.bgOpacityPercent,
        highlighted = false,
        widthPx = 520,
        heightPx = 120,
        isDark = isDark
    )
    val checkBmp = WidgetVisualRenderer.renderCheckCircleBadgeBitmap()
    val pctInt = payload.progressPercent.roundToInt().coerceIn(0, 100)
    val pctLabel = "${DigitFormatter.formatNumber(pctInt, payload.usePersianDigits)}٪"
    val pctBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = pctLabel,
        appFont = payload.selectedFont,
        textSizeSp = ((if (isExpanded) 17f else 15f) * fontScale).coerceIn(13f, 22f),
        colorArgb = (if (isDark) Color.White else Color(0xFF0F172A)).toArgb(),
        isBold = true,
        maxWidthDp = 64
    )
    val creditsText = "${DigitFormatter.formatNumber(payload.passedCredits, payload.usePersianDigits)} از ${DigitFormatter.formatNumber(payload.totalCurriculumCredits, payload.usePersianDigits)} واحد"
    val barBmp = WidgetVisualRenderer.renderThickGradientProgressBarBitmap(
        fraction = (payload.progressPercent / 100.0).toFloat(),
        widthPx = 400,
        heightPx = 22,
        isDark = isDark
    )

    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(ImageProvider(tileBmp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val creditsGroup: @Composable () -> Unit = {
                if (showCredits) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isSystemRtl) {
                            Text(
                                text = creditsText,
                                style = TextStyle(
                                    color = ColorProvider(if (isDark) Color.White else Color(0xFF0F172A)),
                                    fontSize = (11f * fontScale).coerceIn(9.5f, 14f).sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                            Spacer(modifier = GlanceModifier.width(5.dp))
                            Image(provider = ImageProvider(checkBmp), contentDescription = null, modifier = GlanceModifier.size(16.dp))
                        } else {
                            Image(provider = ImageProvider(checkBmp), contentDescription = null, modifier = GlanceModifier.size(16.dp))
                            Spacer(modifier = GlanceModifier.width(5.dp))
                            Text(
                                text = creditsText,
                                style = TextStyle(
                                    color = ColorProvider(if (isDark) Color.White else Color(0xFF0F172A)),
                                    fontSize = (11f * fontScale).coerceIn(9.5f, 14f).sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            val labelGroup: @Composable () -> Unit = {
                Text(
                    text = "پیشرفت واحدها",
                    style = TextStyle(
                        color = ColorProvider(if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)),
                        fontSize = (10.8f * fontScale).coerceIn(9.5f, 13.5f).sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }

            if (isSystemRtl) {
                creditsGroup()
                Spacer(modifier = GlanceModifier.defaultWeight())
                labelGroup()
            } else {
                labelGroup()
                Spacer(modifier = GlanceModifier.defaultWeight())
                creditsGroup()
            }
        }

        if (showPercent) {
            Spacer(modifier = GlanceModifier.height(5.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSystemRtl) {
                    Image(
                        provider = ImageProvider(barBmp),
                        contentDescription = "نوار پیشرفت تحصیلی",
                        modifier = GlanceModifier.defaultWeight().height(10.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Image(
                        provider = ImageProvider(pctBmp),
                        contentDescription = pctLabel,
                        modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
                    )
                } else {
                    Image(
                        provider = ImageProvider(pctBmp),
                        contentDescription = pctLabel,
                        modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Image(
                        provider = ImageProvider(barBmp),
                        contentDescription = "نوار پیشرفت تحصیلی",
                        modifier = GlanceModifier.defaultWeight().height(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgressWidgetHeaderRow(
    context: Context,
    selectedFont: AppFont,
    currentTermLabel: String,
    isCompact: Boolean,
    isExpanded: Boolean,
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
            ProgressHeaderTitleGroup(context, selectedFont, isCompact, isExpanded, isDark, fontScale, iconOnRight = false)
            Spacer(modifier = GlanceModifier.defaultWeight())
            ProgressHeaderActionGroup(currentTermLabel, isCompact, appearance, isDark, fontScale, configIntent)
        } else {
            ProgressHeaderActionGroup(currentTermLabel, isCompact, appearance, isDark, fontScale, configIntent)
            Spacer(modifier = GlanceModifier.defaultWeight())
            ProgressHeaderTitleGroup(context, selectedFont, isCompact, isExpanded, isDark, fontScale, iconOnRight = true)
        }
    }
}

@Composable
private fun ProgressHeaderTitleGroup(
    context: Context,
    selectedFont: AppFont,
    isCompact: Boolean,
    isExpanded: Boolean,
    isDark: Boolean,
    fontScale: Float,
    iconOnRight: Boolean
) {
    val titleColor = if (isDark) Color.White else Color(0xFF1E1B4B)
    val titleText = if (isCompact) "پیشرفت تحصیلی" else "معدل و پیشرفت تحصیلی"
    val titleBmp = WidgetVisualRenderer.renderFontTextBitmap(
        context = context,
        text = titleText,
        appFont = selectedFont,
        textSizeSp = ((if (isCompact) 11f else 12.8f) * fontScale).coerceIn(9.5f, 16f),
        colorArgb = titleColor.toArgb(),
        isBold = true,
        maxWidthDp = if (isCompact) 95 else 150
    )
    val capRes = if (isCompact) R.drawable.ic_widget_graduation else R.drawable.img_widget_grad_cap_3d
    val capSize = when {
        isCompact -> 18.dp
        isExpanded -> 34.dp
        else -> 28.dp
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!iconOnRight) {
            Image(
                provider = ImageProvider(capRes),
                contentDescription = titleText,
                modifier = GlanceModifier.size(capSize)
            )
            Spacer(modifier = GlanceModifier.width(5.dp))
        }
        Image(
            provider = ImageProvider(titleBmp),
            contentDescription = titleText,
            modifier = GlanceModifier.wrapContentWidth().wrapContentHeight()
        )
        if (iconOnRight) {
            Spacer(modifier = GlanceModifier.width(5.dp))
            Image(
                provider = ImageProvider(capRes),
                contentDescription = titleText,
                modifier = GlanceModifier.size(capSize)
            )
        }
    }
}

@Composable
private fun ProgressHeaderActionGroup(
    currentTermLabel: String,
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
        accentColorArgb = 0xFF818CF8.toInt()
    )
    val termPillBg = WidgetVisualRenderer.renderAuroraPillBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        borderColorArgb = if (isDark) 0x55818CF8 else 0x446366F1,
        fillTopArgb = if (isDark) 0x881F1D57.toInt() else 0xDDE0E7FF.toInt(),
        fillBottomArgb = if (isDark) 0xAA0F1942.toInt() else 0xDDCFFAFE.toInt(),
        widthPx = 150,
        heightPx = 46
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
                    .background(ImageProvider(termPillBg))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = currentTermLabel,
                    style = TextStyle(
                        color = ColorProvider(if (isDark) Color.White else Color(0xFF1E1B4B)),
                        fontSize = (10.5f * fontScale).coerceIn(9.5f, 13.5f).sp,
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
private fun Strip4x1ProgressLayout(
    context: Context,
    payload: ProgressWidgetPayload,
    showTermGpa: Boolean,
    showCumulativeGpa: Boolean,
    showPercent: Boolean,
    appearance: WidgetAppearancePrefs,
    isDark: Boolean,
    fontScale: Float,
    isSystemRtl: Boolean,
    bgBitmap: android.graphics.Bitmap,
    configIntent: Intent,
    openDashboardIntent: Intent
) {
    val circleBtnBg = WidgetVisualRenderer.renderCircleGlassButtonBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        accentColorArgb = 0xFF818CF8.toInt()
    )
    val tileBmp = WidgetVisualRenderer.renderProgressGlassTile(
        opacityPercent = appearance.bgOpacityPercent,
        highlighted = false,
        widthPx = 220,
        heightPx = 110,
        isDark = isDark
    )
    val termCardBmp = WidgetVisualRenderer.renderTermGpaGlowCardBitmap(
        opacityPercent = appearance.bgOpacityPercent,
        isDark = isDark,
        widthPx = 220,
        heightPx = 110
    )

    val settingsBtn: @Composable () -> Unit = {
        Box(
            modifier = GlanceModifier
                .size(24.dp)
                .background(ImageProvider(circleBtnBg))
                .clickable(actionStartIntentActivity(configIntent)),
            contentAlignment = Alignment.Center
        ) {
            Image(provider = ImageProvider(R.drawable.ic_widget_settings), contentDescription = "تنظیمات ویجت", modifier = GlanceModifier.size(12.dp))
        }
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(bgBitmap))
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .clickable(actionStartIntentActivity(openDashboardIntent)),
        contentAlignment = Alignment.Center
    ) {
        if (!payload.hasAnyProfile) {
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val emptyText = "برای مشاهده وضعیت تحصیلی، پروفایل ایجاد کنید."
                if (isSystemRtl) {
                    Text(
                        text = emptyText,
                        style = TextStyle(color = ColorProvider(if (isDark) Color.White else Color(0xFF0F172A)), fontSize = (11.5f * fontScale).coerceIn(10f, 14f).sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    settingsBtn()
                } else {
                    settingsBtn()
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = emptyText,
                        style = TextStyle(color = ColorProvider(if (isDark) Color.White else Color(0xFF0F172A)), fontSize = (11.5f * fontScale).coerceIn(10f, 14f).sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight()
                    )
                }
            }
            return@Box
        }

        val termGpaStr = DigitFormatter.formatGpa(payload.currentTermGpa, payload.usePersianDigits)
        val cumGpaStr = DigitFormatter.formatGpa(payload.cumulativeGpa, payload.usePersianDigits)
        val pctInt = payload.progressPercent.roundToInt().coerceIn(0, 100)
        val pctStr = "${DigitFormatter.formatNumber(pctInt, payload.usePersianDigits)}٪"

        val termBmp = WidgetVisualRenderer.renderFontTextBitmap(
            context = context,
            text = termGpaStr,
            appFont = payload.selectedFont,
            textSizeSp = (15.5f * fontScale).coerceIn(13.5f, 19.5f),
            colorArgb = (if (isDark) Color.White else Color(0xFF064E3B)).toArgb(),
            isBold = true,
            maxWidthDp = 76,
            centered = true
        )
        val cumBmp = WidgetVisualRenderer.renderFontTextBitmap(
            context = context,
            text = cumGpaStr,
            appFont = payload.selectedFont,
            textSizeSp = (15.5f * fontScale).coerceIn(13.5f, 19.5f),
            colorArgb = (if (isDark) Color.White else Color(0xFF1E1B4B)).toArgb(),
            isBold = true,
            maxWidthDp = 76,
            centered = true
        )
        val pctBmp = WidgetVisualRenderer.renderFontTextBitmap(
            context = context,
            text = pctStr,
            appFont = payload.selectedFont,
            textSizeSp = (14.5f * fontScale).coerceIn(12.5f, 18.5f),
            colorArgb = (if (isDark) Color.White else Color(0xFF0F172A)).toArgb(),
            isBold = true,
            maxWidthDp = 64,
            centered = true
        )
        val barBmp = WidgetVisualRenderer.renderThickGradientProgressBarBitmap(
            fraction = (payload.progressPercent / 100.0).toFloat(),
            widthPx = 220,
            heightPx = 14,
            isDark = isDark
        )

        val termBlock: @Composable (GlanceModifier) -> Unit = { mod ->
            Column(
                modifier = mod
                    .fillMaxHeight()
                    .background(ImageProvider(termCardBmp))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "معدل ترم",
                    style = TextStyle(color = ColorProvider(if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155)), fontSize = (8.5f * fontScale).coerceIn(8f, 10f).sp, fontWeight = FontWeight.Medium),
                    maxLines = 1
                )
                Image(provider = ImageProvider(termBmp), contentDescription = termGpaStr, modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
            }
        }
        val cumBlock: @Composable (GlanceModifier) -> Unit = { mod ->
            Column(
                modifier = mod
                    .fillMaxHeight()
                    .background(ImageProvider(tileBmp))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "معدل کل",
                    style = TextStyle(color = ColorProvider(if (isDark) Color(0xFFC7D2FE) else Color(0xFF4338CA)), fontSize = (8.5f * fontScale).coerceIn(8f, 10f).sp, fontWeight = FontWeight.Medium),
                    maxLines = 1
                )
                Image(provider = ImageProvider(cumBmp), contentDescription = cumGpaStr, modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
            }
        }
        val pctBlock: @Composable (GlanceModifier) -> Unit = { mod ->
            Column(
                modifier = mod
                    .fillMaxHeight()
                    .background(ImageProvider(tileBmp))
                    .padding(horizontal = 3.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "پیشرفت",
                    style = TextStyle(color = ColorProvider(if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)), fontSize = (8.5f * fontScale).coerceIn(8f, 10.5f).sp),
                    maxLines = 1
                )
                Image(provider = ImageProvider(pctBmp), contentDescription = pctStr, modifier = GlanceModifier.wrapContentWidth().wrapContentHeight())
                Image(provider = ImageProvider(barBmp), contentDescription = "پیشرفت واحدها", modifier = GlanceModifier.fillMaxWidth().height(5.dp))
            }
        }

        Row(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSystemRtl) {
                if (showTermGpa || (!showCumulativeGpa && !showPercent)) {
                    termBlock(GlanceModifier.defaultWeight())
                    Spacer(modifier = GlanceModifier.width(5.dp))
                }
                if (showCumulativeGpa) {
                    cumBlock(GlanceModifier.defaultWeight())
                    Spacer(modifier = GlanceModifier.width(5.dp))
                }
                if (showPercent) {
                    pctBlock(GlanceModifier.defaultWeight())
                    Spacer(modifier = GlanceModifier.width(5.dp))
                }
                settingsBtn()
            } else {
                settingsBtn()
                if (showPercent) {
                    Spacer(modifier = GlanceModifier.width(5.dp))
                    pctBlock(GlanceModifier.defaultWeight())
                }
                if (showCumulativeGpa) {
                    Spacer(modifier = GlanceModifier.width(5.dp))
                    cumBlock(GlanceModifier.defaultWeight())
                }
                if (showTermGpa || (!showCumulativeGpa && !showPercent)) {
                    Spacer(modifier = GlanceModifier.width(5.dp))
                    termBlock(GlanceModifier.defaultWeight())
                }
            }
        }
    }
}

class AcademicProgressWidgetReceiver : SerializedWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AcademicProgressWidget()

    override suspend fun updateWidgets(context: Context, appWidgetIds: IntArray) {
        WidgetUpdater.updateProgressWidgets(context, appWidgetIds)
    }
}
