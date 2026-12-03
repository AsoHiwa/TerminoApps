package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.example.R
import com.example.data.local.preferences.SettingsDataStore
import com.example.domain.model.AppFont
import com.example.domain.model.ThemeMode
import com.example.ui.components.CompactToggleRow
import com.example.ui.theme.ChartTahsiliTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

class AcademicProgressWidgetConfigureActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setResult(RESULT_CANCELED)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            reportWidgetConfigurationFailure(
                this,
                "ProgressWidgetConfig",
                appWidgetId,
                "widget ID validation",
                IllegalArgumentException("Missing AppWidget ID")
            )
            finish()
            return
        }

        setContent {
            var selectedFont by remember { mutableStateOf(AppFont.VAZIRMATN) }
            var appThemeMode by remember { mutableStateOf(ThemeMode.DARK) }
            var showTermGpa by remember { mutableStateOf(true) }
            var showCumulativeGpa by remember { mutableStateOf(true) }
            var showPercent by remember { mutableStateOf(true) }
            var showCredits by remember { mutableStateOf(true) }
            var fontSizeLevel by remember { mutableStateOf(WidgetFontSizeLevel.MEDIUM) }
            var fontScale by remember { mutableFloatStateOf(WidgetFontSizeLevel.MEDIUM.scale) }
            var opacityPercent by remember { mutableIntStateOf(WidgetAppearancePrefs.DEFAULT_OPACITY_PERCENT) }
            var themeMode by remember { mutableStateOf(WidgetThemeMode.SYSTEM) }
            var isSaving by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(appWidgetId) {
                try {
                    val settings = SettingsDataStore(applicationContext).settingsFlow.first()
                    selectedFont = settings.selectedFont
                    appThemeMode = settings.themeMode
                    val manager = GlanceAppWidgetManager(this@AcademicProgressWidgetConfigureActivity)
                    val glanceId = manager.getGlanceIdBy(appWidgetId)
                    val prefs = getAppWidgetState<Preferences>(
                        this@AcademicProgressWidgetConfigureActivity,
                        PreferencesGlanceStateDefinition,
                        glanceId
                    )
                    val appearance = WidgetAppearancePrefs.fromPreferences(prefs)
                    fontSizeLevel = appearance.fontSizeLevel
                    fontScale = appearance.fontScale
                    opacityPercent = appearance.bgOpacityPercent
                    themeMode = appearance.themeMode
                    showTermGpa = prefs[WidgetAppearancePrefs.KEY_PROGRESS_SHOW_TERM_GPA] ?: true
                    showCumulativeGpa = prefs[WidgetAppearancePrefs.KEY_PROGRESS_SHOW_CUMULATIVE_GPA] ?: true
                    showPercent = prefs[WidgetAppearancePrefs.KEY_PROGRESS_SHOW_PERCENT] ?: true
                    showCredits = prefs[WidgetAppearancePrefs.KEY_PROGRESS_SHOW_CREDITS] ?: true
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    reportWidgetConfigurationFailure(
                        this@AcademicProgressWidgetConfigureActivity,
                        "ProgressWidgetConfig",
                        appWidgetId,
                        "load existing settings",
                        error
                    )
                    finish()
                }
            }

            ChartTahsiliTheme(
                themeMode = appThemeMode,
                selectedFont = selectedFont
            ) {
                AcademicProgressWidgetConfigureScreen(
                    showTermGpa = showTermGpa,
                    showCumulativeGpa = showCumulativeGpa,
                    showPercent = showPercent,
                    showCredits = showCredits,
                    fontSizeLevel = fontSizeLevel,
                    fontScale = fontScale,
                    opacityPercent = opacityPercent,
                    themeMode = themeMode,
                    isSaving = isSaving,
                    onShowTermGpaChange = { showTermGpa = it },
                    onShowCumulativeGpaChange = { showCumulativeGpa = it },
                    onShowPercentChange = { showPercent = it },
                    onShowCreditsChange = { showCredits = it },
                    onSelectFontSize = { level ->
                        fontSizeLevel = level
                        fontScale = level.scale
                    },
                    onFontScaleChange = { scale ->
                        fontScale = scale.coerceIn(WidgetAppearancePrefs.MIN_FONT_SCALE, WidgetAppearancePrefs.MAX_FONT_SCALE)
                        fontSizeLevel = WidgetFontSizeLevel.nearestForScale(fontScale)
                    },
                    onOpacityChange = { opacityPercent = it },
                    onThemeModeChange = { themeMode = it },
                    onCancel = {
                        setResult(RESULT_CANCELED)
                        finish()
                    },
                    onConfirm = {
                        if (isSaving) return@AcademicProgressWidgetConfigureScreen
                        isSaving = true
                        scope.launch {
                            saveAndFinish(
                                showTermGpa = showTermGpa,
                                showCumulativeGpa = showCumulativeGpa,
                                showPercent = showPercent,
                                showCredits = showCredits,
                                fontSizeLevel = fontSizeLevel,
                                fontScale = fontScale,
                                opacityPercent = opacityPercent,
                                themeMode = themeMode,
                                onSaveFailed = { isSaving = false }
                            )
                        }
                    }
                )
            }
        }
    }

    private suspend fun saveAndFinish(
        showTermGpa: Boolean,
        showCumulativeGpa: Boolean,
        showPercent: Boolean,
        showCredits: Boolean,
        fontSizeLevel: WidgetFontSizeLevel,
        fontScale: Float,
        opacityPercent: Int,
        themeMode: WidgetThemeMode,
        onSaveFailed: () -> Unit
    ) {
        var savedGlanceId: GlanceId? = null
        var previousPreferences: Preferences? = null
        try {
            check(appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) { "Missing AppWidget ID" }
            val manager = GlanceAppWidgetManager(this)
            val glanceId = manager.getGlanceIdBy(appWidgetId)
            savedGlanceId = glanceId
            previousPreferences = getAppWidgetState<Preferences>(
                this,
                PreferencesGlanceStateDefinition,
                glanceId
            )
            updateAppWidgetState(
                context = this,
                definition = PreferencesGlanceStateDefinition,
                glanceId = glanceId
            ) { prefs ->
                prefs.toMutablePreferences().apply {
                    this[WidgetAppearancePrefs.KEY_PROGRESS_SHOW_TERM_GPA] = showTermGpa
                    this[WidgetAppearancePrefs.KEY_PROGRESS_SHOW_CUMULATIVE_GPA] = showCumulativeGpa
                    this[WidgetAppearancePrefs.KEY_PROGRESS_SHOW_PERCENT] = showPercent
                    this[WidgetAppearancePrefs.KEY_PROGRESS_SHOW_CREDITS] = showCredits
                    this[WidgetAppearancePrefs.KEY_FONT_SIZE_LEVEL] = fontSizeLevel.code
                    this[WidgetAppearancePrefs.KEY_FONT_SCALE] = fontScale.coerceIn(
                        WidgetAppearancePrefs.MIN_FONT_SCALE,
                        WidgetAppearancePrefs.MAX_FONT_SCALE
                    )
                    this[WidgetAppearancePrefs.KEY_BG_OPACITY_PERCENT] = opacityPercent.coerceIn(
                        WidgetAppearancePrefs.MIN_OPACITY_PERCENT,
                        WidgetAppearancePrefs.MAX_OPACITY_PERCENT
                    )
                    this[WidgetAppearancePrefs.KEY_THEME_MODE] = themeMode.code
                }
            }
            WidgetUpdater.updateSingleProgressWidget(this, glanceId)
        } catch (error: CancellationException) {
            rollbackAfterFailure(savedGlanceId, previousPreferences, error)
            throw error
        } catch (error: Exception) {
            if (!isWidgetIdStillBound(this, appWidgetId)) {
                reportWidgetConfigurationFailure(
                    this,
                    "ProgressWidgetConfig",
                    appWidgetId,
                    "configuration aborted because the launcher removed this widget",
                    error
                )
                finish()
                return
            }
            rollbackAfterFailure(savedGlanceId, previousPreferences, error)
            reportWidgetConfigurationFailure(
                this,
                "ProgressWidgetConfig",
                appWidgetId,
                "save or refresh widget",
                error
            )
            onSaveFailed()
            return
        }
        val resultIntent = Intent().apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        setResult(RESULT_OK, resultIntent)
        finish()
    }

    private suspend fun rollbackAfterFailure(
        glanceId: GlanceId?,
        previousPreferences: Preferences?,
        error: Exception
    ) {
        if (glanceId == null || previousPreferences == null) return
        try {
            rollbackWidgetConfiguration(this, glanceId, previousPreferences) {
                WidgetUpdater.updateSingleProgressWidget(this, glanceId)
            }
        } catch (rollbackError: Exception) {
            error.addSuppressed(rollbackError)
        }
    }
}

@Composable
fun AcademicProgressWidgetConfigureScreen(
    showTermGpa: Boolean = true,
    showCumulativeGpa: Boolean = true,
    showPercent: Boolean = true,
    showCredits: Boolean = true,
    fontSizeLevel: WidgetFontSizeLevel = WidgetFontSizeLevel.MEDIUM,
    fontScale: Float = fontSizeLevel.scale,
    opacityPercent: Int = WidgetAppearancePrefs.DEFAULT_OPACITY_PERCENT,
    themeMode: WidgetThemeMode = WidgetThemeMode.SYSTEM,
    isSaving: Boolean = false,
    onShowTermGpaChange: (Boolean) -> Unit = {},
    onShowCumulativeGpaChange: (Boolean) -> Unit = {},
    onShowPercentChange: (Boolean) -> Unit = {},
    onShowCreditsChange: (Boolean) -> Unit = {},
    onSelectFontSize: (WidgetFontSizeLevel) -> Unit = {},
    onFontScaleChange: (Float) -> Unit = { onSelectFontSize(WidgetFontSizeLevel.nearestForScale(it)) },
    onOpacityChange: (Int) -> Unit = {},
    onThemeModeChange: (WidgetThemeMode) -> Unit = {},
    onCancel: () -> Unit = {},
    onConfirm: () -> Unit = {}
) {
    val alphaFactor = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100) / 100f
    val previewDark = when (themeMode) {
        WidgetThemeMode.DARK -> true
        WidgetThemeMode.LIGHT -> false
        WidgetThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.dp, Color(0x885EEAD4)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF311B6B), Color(0xFF11356B), Color(0xFF0B4F6C))
                            )
                        )
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = Color(0x33FFFFFF),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = Color(0xFF5EEAD4),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "تنظیمات ویجت معدل و پیشرفت",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "معدل ترم، معدل کل، درصد پیشرفت، واحدها و ظاهر شیشه‌ای ویجت",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA7F3D0)
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "بخش‌های قابل نمایش",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    CompactToggleRow(
                        title = "نمایش معدل ترم جاری و مقایسه با ترم قبل",
                        checked = showTermGpa,
                        testTag = "progress_toggle_term_gpa",
                        onCheckedChange = onShowTermGpaChange
                    )
                    CompactToggleRow(
                        title = "نمایش معدل کل دوره",
                        checked = showCumulativeGpa,
                        testTag = "progress_toggle_cumulative_gpa",
                        onCheckedChange = onShowCumulativeGpaChange
                    )
                    CompactToggleRow(
                        title = "نمایش درصد و نوار پیشرفت تحصیلی",
                        checked = showPercent,
                        testTag = "progress_toggle_percent",
                        onCheckedChange = onShowPercentChange
                    )
                    CompactToggleRow(
                        title = "نمایش واحدهای گذرانده از کل",
                        checked = showCredits,
                        testTag = "progress_toggle_credits",
                        onCheckedChange = onShowCreditsChange
                    )
                }
            }

            WidgetAppearanceConfigSection(
                fontSizeLevel = fontSizeLevel,
                fontScale = fontScale,
                opacityPercent = opacityPercent,
                themeMode = themeMode,
                onSelectFontSize = onSelectFontSize,
                onFontScaleChange = onFontScaleChange,
                onOpacityChange = onOpacityChange,
                onThemeModeChange = onThemeModeChange
            )

            val previewBg = if (previewDark) {
                listOf(
                    Color(0xFF280D57).copy(alpha = alphaFactor),
                    Color(0xFF141E5A).copy(alpha = alphaFactor),
                    Color(0xFF0A4372).copy(alpha = alphaFactor)
                )
            } else {
                listOf(
                    Color(0xFFF5F3FF).copy(alpha = (0.76f + 0.24f * alphaFactor).coerceAtMost(1f)),
                    Color(0xFFE0F2FE).copy(alpha = (0.76f + 0.24f * alphaFactor).coerceAtMost(1f)),
                    Color(0xFFCCFBF1).copy(alpha = (0.76f + 0.24f * alphaFactor).coerceAtMost(1f))
                )
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.2.dp, if (previewDark) Color(0xAA22D3EE) else Color(0x880D9488)),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(previewBg))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "پیش‌نمایش زنده ویجت",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (previewDark) Color.White else Color(0xFF1E1B4B),
                            fontWeight = FontWeight.Bold
                        )
                        Image(
                            painter = painterResource(R.drawable.img_widget_grad_cap_3d),
                            contentDescription = null,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    if (showTermGpa || showCumulativeGpa) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (showTermGpa) {
                                Surface(
                                    color = if (previewDark) Color(0xAA0A2A4A) else Color.White.copy(alpha = 0.88f),
                                    border = BorderStroke(2.dp, Color(0xCC2DD4BF)),
                                    shape = RoundedCornerShape(26.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "معدل ترم جاری",
                                            fontSize = (10f * fontScale).sp,
                                            color = if (previewDark) Color(0xFFCBD5E1) else Color(0xFF334155)
                                        )
                                        Text(
                                            text = "۱۸٫۷۵",
                                            fontSize = (19f * fontScale).sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (previewDark) Color.White else Color(0xFF064E3B)
                                        )
                                        Text(
                                            text = "↑ +۰٫۲۵",
                                            fontSize = (10f * fontScale).sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (previewDark) Color(0xFF4ADE80) else Color(0xFF15803D)
                                        )
                                    }
                                }
                            }
                            if (showCumulativeGpa) {
                                Surface(
                                    color = if (previewDark) Color(0x6613224A) else Color.White.copy(alpha = 0.88f),
                                    border = BorderStroke(1.dp, if (previewDark) Color(0x55818CF8) else Color(0x446366F1)),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "معدل کل",
                                            fontSize = (10f * fontScale).sp,
                                            color = if (previewDark) Color(0xFFC7D2FE) else Color(0xFF4338CA)
                                        )
                                        Text(
                                            text = "۱۷٫۸۹",
                                            fontSize = (19f * fontScale).sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (previewDark) Color.White else Color(0xFF1E1B4B)
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            verticalAlignment = Alignment.Bottom
                                        ) {
                                            Box(Modifier.width(4.dp).height(7.dp).clip(CircleShape).background(Color(0xFF60A5FA)))
                                            Box(Modifier.width(4.dp).height(11.dp).clip(CircleShape).background(Color(0xFF8B5CF6)))
                                            Box(Modifier.width(4.dp).height(15.dp).clip(CircleShape).background(Color(0xFF22D3EE)))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (showPercent || showCredits) {
                        Surface(
                            color = if (previewDark) Color(0x6613224A) else Color.White.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, if (previewDark) Color(0x55818CF8) else Color(0x446366F1)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "پیشرفت واحدها",
                                        fontSize = (10f * fontScale).sp,
                                        color = if (previewDark) Color(0xFFCBD5E1) else Color(0xFF475569)
                                    )
                                    if (showCredits) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "۴۸ از ۷۱ واحد",
                                                fontSize = (10f * fontScale).sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (previewDark) Color.White else Color(0xFF0F172A)
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = Color(0xFF10B981),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                                if (showPercent) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "۶۸٪",
                                            fontSize = (15f * fontScale).sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (previewDark) Color.White else Color(0xFF0F172A)
                                        )
                                        LinearProgressIndicator(
                                            progress = { 0.68f },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(8.dp)
                                                .clip(CircleShape),
                                            color = Color(0xFF22D3EE),
                                            trackColor = if (previewDark) Color(0x44080D2B) else Color(0x220F172A)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("انصراف")
                }
                Button(
                    onClick = onConfirm,
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("progress_widget_config_save_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (isSaving) "در حال ذخیره..." else "تایید و اعمال ویجت",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
