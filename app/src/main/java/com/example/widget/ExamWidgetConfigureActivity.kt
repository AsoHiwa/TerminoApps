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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextAlign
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
import com.example.domain.calendar.DigitFormatter
import com.example.domain.model.AppFont
import com.example.domain.model.ThemeMode
import com.example.ui.components.CompactToggleRow
import com.example.ui.components.SlimChoicePillRow
import com.example.ui.components.TerminoSlimSlider
import com.example.ui.theme.ChartTahsiliTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt

class ExamWidgetConfigureActivity : ComponentActivity() {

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
                "ExamWidgetConfig",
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
            var selectedCount by remember { mutableIntStateOf(ExamCountdownWidget.DEFAULT_DISPLAY_COUNT) }
            var fontSizeLevel by remember { mutableStateOf(WidgetFontSizeLevel.MEDIUM) }
            var fontScale by remember { mutableFloatStateOf(WidgetFontSizeLevel.MEDIUM.scale) }
            var opacityPercent by remember { mutableIntStateOf(WidgetAppearancePrefs.DEFAULT_OPACITY_PERCENT) }
            var themeMode by remember { mutableStateOf(WidgetThemeMode.SYSTEM) }
            var showTime by remember { mutableStateOf(true) }
            var showLocation by remember { mutableStateOf(true) }
            var showSeat by remember { mutableStateOf(true) }
            var showReminderBadge by remember { mutableStateOf(true) }
            var isSaving by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(appWidgetId) {
                try {
                    val settings = SettingsDataStore(applicationContext).settingsFlow.first()
                    selectedFont = settings.selectedFont
                    appThemeMode = settings.themeMode
                    val manager = GlanceAppWidgetManager(this@ExamWidgetConfigureActivity)
                    val glanceId = manager.getGlanceIdBy(appWidgetId)
                    val prefs = getAppWidgetState<Preferences>(
                        this@ExamWidgetConfigureActivity,
                        PreferencesGlanceStateDefinition,
                        glanceId
                    )
                    selectedCount = (prefs[ExamCountdownWidget.KEY_EXAM_DISPLAY_COUNT]
                        ?: ExamCountdownWidget.DEFAULT_DISPLAY_COUNT).coerceIn(1, 2)
                    val appearance = WidgetAppearancePrefs.fromPreferences(prefs)
                    fontSizeLevel = appearance.fontSizeLevel
                    fontScale = appearance.fontScale
                    opacityPercent = appearance.bgOpacityPercent
                    themeMode = appearance.themeMode
                    showTime = prefs[WidgetAppearancePrefs.KEY_EXAM_SHOW_TIME] ?: true
                    showLocation = prefs[WidgetAppearancePrefs.KEY_EXAM_SHOW_LOCATION] ?: true
                    showSeat = prefs[WidgetAppearancePrefs.KEY_EXAM_SHOW_SEAT] ?: true
                    showReminderBadge = prefs[WidgetAppearancePrefs.KEY_EXAM_SHOW_REMINDER_BADGE] ?: true
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    reportWidgetConfigurationFailure(
                        this@ExamWidgetConfigureActivity,
                        "ExamWidgetConfig",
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
                ExamWidgetConfigureScreen(
                    selectedCount = selectedCount,
                    isSaving = isSaving,
                    onSelectCount = { selectedCount = it },
                    onCancel = {
                        setResult(RESULT_CANCELED)
                        finish()
                    },
                    onConfirm = {
                        if (isSaving) return@ExamWidgetConfigureScreen
                        isSaving = true
                        scope.launch {
                            saveSelectionAndFinish(
                                count = selectedCount,
                                fontSizeLevel = fontSizeLevel,
                                fontScale = fontScale,
                                opacityPercent = opacityPercent,
                                themeMode = themeMode,
                                showTime = showTime,
                                showLocation = showLocation,
                                showSeat = showSeat,
                                showReminderBadge = showReminderBadge,
                                onSaveFailed = { isSaving = false }
                            )
                        }
                    },
                    fontSizeLevel = fontSizeLevel,
                    fontScale = fontScale,
                    opacityPercent = opacityPercent,
                    themeMode = themeMode,
                    showTime = showTime,
                    showLocation = showLocation,
                    showSeat = showSeat,
                    showReminderBadge = showReminderBadge,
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
                    onShowTimeChange = { showTime = it },
                    onShowLocationChange = { showLocation = it },
                    onShowSeatChange = { showSeat = it },
                    onShowReminderBadgeChange = { showReminderBadge = it }
                )
            }
        }
    }

    private suspend fun saveSelectionAndFinish(
        count: Int,
        fontSizeLevel: WidgetFontSizeLevel,
        fontScale: Float,
        opacityPercent: Int,
        themeMode: WidgetThemeMode,
        showTime: Boolean,
        showLocation: Boolean,
        showSeat: Boolean,
        showReminderBadge: Boolean,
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
                    this[ExamCountdownWidget.KEY_EXAM_DISPLAY_COUNT] = count.coerceIn(1, 2)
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
                    this[WidgetAppearancePrefs.KEY_EXAM_SHOW_TIME] = showTime
                    this[WidgetAppearancePrefs.KEY_EXAM_SHOW_LOCATION] = showLocation
                    this[WidgetAppearancePrefs.KEY_EXAM_SHOW_SEAT] = showSeat
                    this[WidgetAppearancePrefs.KEY_EXAM_SHOW_REMINDER_BADGE] = showReminderBadge
                }
            }
            WidgetUpdater.updateSingleExamWidget(this, glanceId)
        } catch (error: CancellationException) {
            rollbackAfterFailure(savedGlanceId, previousPreferences, error)
            throw error
        } catch (error: Exception) {
            if (!isWidgetIdStillBound(this, appWidgetId)) {
                reportWidgetConfigurationFailure(
                    this,
                    "ExamWidgetConfig",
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
                "ExamWidgetConfig",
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
                WidgetUpdater.updateSingleExamWidget(this, glanceId)
            }
        } catch (rollbackError: Exception) {
            error.addSuppressed(rollbackError)
        }
    }
}

@Composable
fun ExamWidgetConfigureScreen(
    selectedCount: Int,
    isSaving: Boolean,
    onSelectCount: (Int) -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    fontSizeLevel: WidgetFontSizeLevel = WidgetFontSizeLevel.MEDIUM,
    opacityPercent: Int = WidgetAppearancePrefs.DEFAULT_OPACITY_PERCENT,
    onSelectFontSize: (WidgetFontSizeLevel) -> Unit = {},
    onOpacityChange: (Int) -> Unit = {},
    fontScale: Float = fontSizeLevel.scale,
    themeMode: WidgetThemeMode = WidgetThemeMode.SYSTEM,
    showTime: Boolean = true,
    showLocation: Boolean = true,
    showSeat: Boolean = true,
    showReminderBadge: Boolean = true,
    onFontScaleChange: (Float) -> Unit = { onSelectFontSize(WidgetFontSizeLevel.nearestForScale(it)) },
    onThemeModeChange: (WidgetThemeMode) -> Unit = {},
    onShowTimeChange: (Boolean) -> Unit = {},
    onShowLocationChange: (Boolean) -> Unit = {},
    onShowSeatChange: (Boolean) -> Unit = {},
    onShowReminderBadgeChange: (Boolean) -> Unit = {}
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
                .windowInsetsPadding(WindowInsets(0))
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.dp, Color(0x88FB923C)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFE65817), Color(0xFF9B266D), Color(0xFF230E45))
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
                                imageVector = Icons.AutoMirrored.Rounded.EventNote,
                                contentDescription = null,
                                tint = Color(0xFFFFEDD5),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "تنظیمات ویجت امتحان بعدی",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "تعداد امتحان، اندازه فونت، شفافیت، تم و جزئیات نمایشی",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFF3E8FF)
                        )
                    }
                }
            }

            WidgetCountOptionCard(
                title = "فقط امتحان بعدی (۱ امتحان)",
                subtitle = "نمایش متمرکز نزدیک‌ترین امتحان با حلقه ۳۰ روزه، ساعت و جزئیات",
                badgeText = "پیشنهادی برای ویجت کوچک",
                selected = selectedCount == 1,
                testTag = "widget_option_1_exam",
                onClick = { onSelectCount(1) }
            )

            WidgetCountOptionCard(
                title = "دو امتحان آینده (۲ امتحان)",
                subtitle = "نمایش هم‌زمان دو امتحان بعدی برای برنامه‌ریزی فاصله مطالعه",
                badgeText = "مناسب ویجت متوسط و بزرگ",
                selected = selectedCount == 2,
                testTag = "widget_option_2_exams",
                onClick = { onSelectCount(2) }
            )

            // Appearance: Font Scale Slider, Opacity Slider, Theme Selector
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

            // Exam Content Toggles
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
                        text = "اطلاعات قابل نمایش",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    CompactToggleRow(
                        title = "نمایش ساعت امتحان",
                        checked = showTime,
                        testTag = "exam_toggle_time",
                        onCheckedChange = onShowTimeChange
                    )
                    CompactToggleRow(
                        title = "نمایش مکان برگزاری",
                        checked = showLocation,
                        testTag = "exam_toggle_location",
                        onCheckedChange = onShowLocationChange
                    )
                    CompactToggleRow(
                        title = "نمایش شماره صندلی (در صورت ثبت)",
                        checked = showSeat,
                        testTag = "exam_toggle_seat",
                        onCheckedChange = onShowSeatChange
                    )
                    CompactToggleRow(
                        title = "نمایش نشان «یادآوری فعال»",
                        checked = showReminderBadge,
                        testTag = "exam_toggle_reminder",
                        onCheckedChange = onShowReminderBadgeChange
                    )
                }
            }

            // Live Preview matching Reference Image 2
            val previewColors = if (previewDark) {
                listOf(
                    Color(0xFF1A0736).copy(alpha = alphaFactor),
                    Color(0xFF4B1248).copy(alpha = alphaFactor),
                    Color(0xFF9C2955).copy(alpha = alphaFactor)
                )
            } else {
                listOf(
                    Color(0xFFFFF7ED).copy(alpha = (0.76f + 0.24f * alphaFactor).coerceAtMost(1f)),
                    Color(0xFFFDF2F8).copy(alpha = (0.76f + 0.24f * alphaFactor).coerceAtMost(1f)),
                    Color(0xFFF3E8FF).copy(alpha = (0.76f + 0.24f * alphaFactor).coerceAtMost(1f))
                )
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.2.dp, if (previewDark) Color(0xAAFB923C) else Color(0x88EA580C)),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(previewColors))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "پیش‌نمایش زنده ویجت",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (previewDark) Color(0xFFFFEDD5) else Color(0xFF4A044E),
                            fontWeight = FontWeight.Bold
                        )
                        if (showReminderBadge) {
                            Surface(
                                color = if (previewDark) Color(0x88142E24) else Color(0xFFDCFCE7),
                                border = BorderStroke(1.dp, Color(0x6622C55E)),
                                shape = CircleShape
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF22C55E))
                                    )
                                    Text(
                                        text = "یادآوری فعال",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (previewDark) Color(0xFFE2FBE8) else Color(0xFF14532D),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (selectedCount == 1) {
                        val meta1 = buildList {
                            add("۱۴۰۵/۱۰/۲۲")
                            if (showTime) add("۰۹:۰۰")
                            if (showLocation) add("سالن ۱۰۲")
                            if (showSeat) add("صندلی ۱۲")
                        }.joinToString(" | ")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(if (previewDark) Color(0x66280B45) else Color.White.copy(alpha = 0.85f))
                                            .border(
                                                width = 4.dp,
                                                brush = Brush.sweepGradient(
                                                    listOf(Color(0xFFFDE047), Color(0xFFFB923C), Color(0xFFF43F5E), Color(0xFFC026D3), Color(0xFFFDE047))
                                                ),
                                                shape = CircleShape
                                            )
                                    ) {
                                        Text(
                                            text = "۵",
                                            fontSize = (22f * fontScale).sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (previewDark) Color.White else Color(0xFF4A044E)
                                        )
                                    }
                                    Text(
                                        text = "روز تا\nامتحان بعدی",
                                        fontSize = (13f * fontScale).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (previewDark) Color.White else Color(0xFF3B0764)
                                    )
                                }
                                Surface(
                                    color = if (previewDark) Color(0x8A2A1044) else Color.White.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, if (previewDark) Color(0x44FFFFFF) else Color(0x44C026D3)),
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "🎓 مهندسی نرم‌افزار",
                                        fontSize = (12f * fontScale).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (previewDark) Color.White else Color(0xFF1E1B4B),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    color = if (previewDark) Color(0x8A2A1044) else Color.White.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, if (previewDark) Color(0x44FFFFFF) else Color(0x44C026D3)),
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = meta1,
                                        fontSize = (10f * fontScale).sp,
                                        color = if (previewDark) Color(0xFFFFEDD5) else Color(0xFF4A044E),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Image(
                                painter = painterResource(R.drawable.img_widget_exam_hero_3d),
                                contentDescription = null,
                                modifier = Modifier.size(84.dp)
                            )
                        }
                    } else {
                        val meta1 = buildList {
                            add("۱۴۰۵/۱۰/۲۲")
                            if (showTime) add("۰۹:۰۰")
                            if (showLocation) add("سالن ۱۰۲")
                            if (showSeat) add("صندلی ۱۲")
                        }.joinToString(" • ")
                        PreviewExamRow(
                            title = "مهندسی نرم‌افزار",
                            meta = meta1,
                            badge = "۵ روز مانده",
                            daysNum = "۵",
                            highlighted = true,
                            previewDark = previewDark,
                            fontScale = fontScale
                        )
                        val meta2 = buildList {
                            add("۱۴۰۵/۱۰/۲۶")
                            if (showTime) add("۱۳:۳۰")
                            if (showLocation) add("ساختمان فنی")
                        }.joinToString(" • ")
                        PreviewExamRow(
                            title = "پایگاه داده‌ها",
                            meta = meta2,
                            badge = "۹ روز مانده",
                            daysNum = "۹",
                            highlighted = false,
                            previewDark = previewDark,
                            fontScale = fontScale
                        )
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
                        .testTag("widget_config_save_button"),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetAppearanceConfigSection(
    fontSizeLevel: WidgetFontSizeLevel,
    opacityPercent: Int,
    onSelectFontSize: (WidgetFontSizeLevel) -> Unit,
    onOpacityChange: (Int) -> Unit,
    fontScale: Float = fontSizeLevel.scale,
    themeMode: WidgetThemeMode = WidgetThemeMode.SYSTEM,
    onFontScaleChange: (Float) -> Unit = { onSelectFontSize(WidgetFontSizeLevel.nearestForScale(it)) },
    onThemeModeChange: (WidgetThemeMode) -> Unit = {}
) {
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FormatSize,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "اندازه فونت ویجت",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${DigitFormatter.formatNumber((fontScale * 100f).roundToInt(), true)}٪",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            TerminoSlimSlider(
                value = fontScale.coerceIn(WidgetAppearancePrefs.MIN_FONT_SCALE, WidgetAppearancePrefs.MAX_FONT_SCALE),
                onValueChange = onFontScaleChange,
                valueRange = WidgetAppearancePrefs.MIN_FONT_SCALE..WidgetAppearancePrefs.MAX_FONT_SCALE,
                modifier = Modifier.testTag("widget_font_scale_slider")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WidgetFontSizeLevel.entries.forEach { level ->
                    val isSelected = fontSizeLevel == level
                    Surface(
                        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(
                            width = if (isSelected) 1.2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .testTag("widget_font_size_${level.code}")
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectFontSize(level) }
                    ) {
                        Text(
                            text = level.labelFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Opacity,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "شفافیت پس‌زمینه",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${DigitFormatter.formatNumber(opacityPercent, true)}٪",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            TerminoSlimSlider(
                value = opacityPercent.toFloat(),
                onValueChange = {
                    onOpacityChange(
                        it.roundToInt().coerceIn(
                            WidgetAppearancePrefs.MIN_OPACITY_PERCENT,
                            WidgetAppearancePrefs.MAX_OPACITY_PERCENT
                        )
                    )
                },
                valueRange = WidgetAppearancePrefs.MIN_OPACITY_PERCENT.toFloat()..WidgetAppearancePrefs.MAX_OPACITY_PERCENT.toFloat(),
                modifier = Modifier.testTag("widget_opacity_slider")
            )
            Text(
                text = "هرچه مقدار کمتر باشد، حالت شیشه‌ای شفاف‌تر و تصویر پس‌زمینه گوشی بیشتر نمایان می‌شود.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Brightness6,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = "حالت نمایش ویجت",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            SlimChoicePillRow(
                items = WidgetThemeMode.entries,
                selectedItem = themeMode,
                labelProvider = { it.labelFa },
                tagProvider = { "widget_theme_${it.name}" },
                onSelect = onThemeModeChange
            )
        }
    }
}

@Composable
fun WidgetCountOptionCard(
    title: String,
    subtitle: String,
    badgeText: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewExamRow(
    title: String,
    meta: String,
    badge: String,
    daysNum: String,
    highlighted: Boolean,
    previewDark: Boolean,
    fontScale: Float = 1f
) {
    Surface(
        color = if (previewDark) Color(0xFF210B3D).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.85f),
        border = BorderStroke(
            1.dp,
            when {
                highlighted && previewDark -> Color(0x88FB923C)
                highlighted -> Color(0x88EA580C)
                previewDark -> Color(0x44FFFFFF)
                else -> Color(0x337C3AED)
            }
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .border(
                        width = 2.5.dp,
                        brush = Brush.sweepGradient(
                            listOf(Color(0xFFFDE047), Color(0xFFFB923C), Color(0xFFF43F5E), Color(0xFFFDE047))
                        ),
                        shape = CircleShape
                    )
            ) {
                Text(
                    text = daysNum,
                    fontSize = (12.5f * fontScale).sp,
                    fontWeight = FontWeight.Bold,
                    color = if (previewDark) Color.White else Color(0xFF4A044E)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = (13f * fontScale).sp,
                    fontWeight = FontWeight.Bold,
                    color = if (previewDark) Color(0xFFF8FAFC) else Color(0xFF1E1B4B)
                )
                Text(
                    text = meta,
                    fontSize = (10f * fontScale).sp,
                    color = if (previewDark) Color(0xFFFFEDD5) else Color(0xFF475569)
                )
            }
            Surface(
                color = if (previewDark) Color(0x88140C2E) else Color(0xFFF3E8FF),
                border = BorderStroke(1.dp, if (highlighted) Color(0xFFFBBF24) else Color(0xFF4ADE80)),
                shape = CircleShape
            ) {
                Text(
                    text = badge,
                    fontSize = (9.5f * fontScale).sp,
                    fontWeight = FontWeight.Bold,
                    color = if (previewDark) Color.White else Color(0xFF1E1B4B),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}
