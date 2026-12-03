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
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.domain.calculator.ClassDisplayMode
import com.example.domain.model.AppFont
import com.example.domain.model.ThemeMode
import com.example.ui.components.CompactToggleRow
import com.example.ui.components.SlimChoicePillRow
import com.example.ui.theme.ChartTahsiliTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

class UpcomingClassWidgetConfigureActivity : ComponentActivity() {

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
                "ClassWidgetConfig",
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
            var displayCount by remember { mutableIntStateOf(WidgetAppearancePrefs.DEFAULT_CLASS_DISPLAY_COUNT) }
            var displayMode by remember { mutableStateOf(ClassDisplayMode.ALL_UPCOMING) }
            var fontSizeLevel by remember { mutableStateOf(WidgetFontSizeLevel.MEDIUM) }
            var fontScale by remember { mutableFloatStateOf(WidgetFontSizeLevel.MEDIUM.scale) }
            var opacityPercent by remember { mutableIntStateOf(WidgetAppearancePrefs.DEFAULT_OPACITY_PERCENT) }
            var themeMode by remember { mutableStateOf(WidgetThemeMode.SYSTEM) }
            var showInstructor by remember { mutableStateOf(true) }
            var showLocation by remember { mutableStateOf(true) }
            var isSaving by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(appWidgetId) {
                try {
                    val settings = SettingsDataStore(applicationContext).settingsFlow.first()
                    selectedFont = settings.selectedFont
                    appThemeMode = settings.themeMode
                    val manager = GlanceAppWidgetManager(this@UpcomingClassWidgetConfigureActivity)
                    val glanceId = manager.getGlanceIdBy(appWidgetId)
                    val prefs = getAppWidgetState<Preferences>(
                        this@UpcomingClassWidgetConfigureActivity,
                        PreferencesGlanceStateDefinition,
                        glanceId
                    )
                    displayCount = (prefs[WidgetAppearancePrefs.KEY_CLASS_DISPLAY_COUNT]
                        ?: WidgetAppearancePrefs.DEFAULT_CLASS_DISPLAY_COUNT).coerceIn(1, 3)
                    displayMode = ClassDisplayMode.fromCode(prefs[WidgetAppearancePrefs.KEY_CLASS_DISPLAY_MODE])
                    val appearance = WidgetAppearancePrefs.fromPreferences(prefs)
                    fontSizeLevel = appearance.fontSizeLevel
                    fontScale = appearance.fontScale
                    opacityPercent = appearance.bgOpacityPercent
                    themeMode = appearance.themeMode
                    showInstructor = prefs[WidgetAppearancePrefs.KEY_CLASS_SHOW_INSTRUCTOR] ?: true
                    showLocation = prefs[WidgetAppearancePrefs.KEY_CLASS_SHOW_LOCATION] ?: true
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    reportWidgetConfigurationFailure(
                        this@UpcomingClassWidgetConfigureActivity,
                        "ClassWidgetConfig",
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
                UpcomingClassWidgetConfigureScreen(
                    displayCount = displayCount,
                    fontSizeLevel = fontSizeLevel,
                    opacityPercent = opacityPercent,
                    isSaving = isSaving,
                    onSelectDisplayCount = { displayCount = it },
                    onSelectFontSize = { level ->
                        fontSizeLevel = level
                        fontScale = level.scale
                    },
                    onOpacityChange = { opacityPercent = it },
                    onCancel = {
                        setResult(RESULT_CANCELED)
                        finish()
                    },
                    onConfirm = {
                        if (isSaving) return@UpcomingClassWidgetConfigureScreen
                        isSaving = true
                        scope.launch {
                            saveAndFinish(
                                count = displayCount,
                                displayMode = displayMode,
                                fontSizeLevel = fontSizeLevel,
                                fontScale = fontScale,
                                opacityPercent = opacityPercent,
                                themeMode = themeMode,
                                showInstructor = showInstructor,
                                showLocation = showLocation,
                                onSaveFailed = { isSaving = false }
                            )
                        }
                    },
                    fontScale = fontScale,
                    themeMode = themeMode,
                    displayMode = displayMode,
                    showInstructor = showInstructor,
                    showLocation = showLocation,
                    onFontScaleChange = { scale ->
                        fontScale = scale.coerceIn(WidgetAppearancePrefs.MIN_FONT_SCALE, WidgetAppearancePrefs.MAX_FONT_SCALE)
                        fontSizeLevel = WidgetFontSizeLevel.nearestForScale(fontScale)
                    },
                    onThemeModeChange = { themeMode = it },
                    onDisplayModeChange = { displayMode = it },
                    onShowInstructorChange = { showInstructor = it },
                    onShowLocationChange = { showLocation = it }
                )
            }
        }
    }

    private suspend fun saveAndFinish(
        count: Int,
        displayMode: ClassDisplayMode,
        fontSizeLevel: WidgetFontSizeLevel,
        fontScale: Float,
        opacityPercent: Int,
        themeMode: WidgetThemeMode,
        showInstructor: Boolean,
        showLocation: Boolean,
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
                    this[WidgetAppearancePrefs.KEY_CLASS_DISPLAY_COUNT] = count.coerceIn(1, 3)
                    this[WidgetAppearancePrefs.KEY_CLASS_DISPLAY_MODE] = displayMode.code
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
                    this[WidgetAppearancePrefs.KEY_CLASS_SHOW_INSTRUCTOR] = showInstructor
                    this[WidgetAppearancePrefs.KEY_CLASS_SHOW_LOCATION] = showLocation
                }
            }
            WidgetUpdater.updateSingleClassWidget(this, glanceId)
        } catch (error: CancellationException) {
            rollbackAfterFailure(savedGlanceId, previousPreferences, error)
            throw error
        } catch (error: Exception) {
            if (!isWidgetIdStillBound(this, appWidgetId)) {
                reportWidgetConfigurationFailure(
                    this,
                    "ClassWidgetConfig",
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
                "ClassWidgetConfig",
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
                WidgetUpdater.updateSingleClassWidget(this, glanceId)
            }
        } catch (rollbackError: Exception) {
            error.addSuppressed(rollbackError)
        }
    }
}

@Composable
fun UpcomingClassWidgetConfigureScreen(
    displayCount: Int = WidgetAppearancePrefs.DEFAULT_CLASS_DISPLAY_COUNT,
    fontSizeLevel: WidgetFontSizeLevel = WidgetFontSizeLevel.MEDIUM,
    opacityPercent: Int = WidgetAppearancePrefs.DEFAULT_OPACITY_PERCENT,
    isSaving: Boolean = false,
    onSelectDisplayCount: (Int) -> Unit = {},
    onSelectFontSize: (WidgetFontSizeLevel) -> Unit = {},
    onOpacityChange: (Int) -> Unit = {},
    onCancel: () -> Unit = {},
    onConfirm: () -> Unit = {},
    fontScale: Float = fontSizeLevel.scale,
    themeMode: WidgetThemeMode = WidgetThemeMode.SYSTEM,
    displayMode: ClassDisplayMode = ClassDisplayMode.ALL_UPCOMING,
    showInstructor: Boolean = true,
    showLocation: Boolean = true,
    onFontScaleChange: (Float) -> Unit = { onSelectFontSize(WidgetFontSizeLevel.nearestForScale(it)) },
    onThemeModeChange: (WidgetThemeMode) -> Unit = {},
    onDisplayModeChange: (ClassDisplayMode) -> Unit = {},
    onShowInstructorChange: (Boolean) -> Unit = {},
    onShowLocationChange: (Boolean) -> Unit = {}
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
                border = BorderStroke(1.dp, Color(0x8838BDF8)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0A396B), Color(0xFF0D5E82), Color(0xFF081734))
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
                                imageVector = Icons.Rounded.School,
                                contentDescription = null,
                                tint = Color(0xFFE0F2FE),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "تنظیمات ویجت کلاس‌های بعدی",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "حالت نمایش، تعداد کلاس‌ها، استاد و مکان، فونت و شفافیت شیشه‌ای",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFBAE6FD)
                        )
                    }
                }
            }

            WidgetCountOptionCard(
                title = "فقط ۱ کلاس (فشرده)",
                subtitle = "نمایش متمرکز نزدیک‌ترین کلاس بعدی یا کلاس در حال برگزاری",
                badgeText = "مناسب ویجت فشرده",
                selected = displayCount == 1,
                testTag = "class_widget_option_1",
                onClick = { onSelectDisplayCount(1) }
            )

            WidgetCountOptionCard(
                title = "فهرست کامل (تا ۳ کلاس)",
                subtitle = "نمایش خط زمانی تا ۳ کلاس با وضعیت برگزاری، استاد و مکان",
                badgeText = "پیشنهادی برای نمایش کامل",
                selected = displayCount == 3,
                testTag = "class_widget_option_3",
                onClick = { onSelectDisplayCount(3) }
            )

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
                    Text(
                        text = "حالت نمایش برنامه کلاس",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    SlimChoicePillRow(
                        items = ClassDisplayMode.entries,
                        selectedItem = displayMode,
                        labelProvider = { it.titleFa },
                        tagProvider = { "class_mode_${it.code}" },
                        onSelect = onDisplayModeChange
                    )
                    CompactToggleRow(
                        title = "نمایش نام استاد",
                        checked = showInstructor,
                        testTag = "class_toggle_instructor",
                        onCheckedChange = onShowInstructorChange
                    )
                    CompactToggleRow(
                        title = "نمایش مکان و کلاس",
                        checked = showLocation,
                        testTag = "class_toggle_location",
                        onCheckedChange = onShowLocationChange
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

            // Live Aurora Glass Preview matching Reference Image 2
            val previewColors = if (previewDark) {
                listOf(
                    Color(0xFF04122E).copy(alpha = alphaFactor),
                    Color(0xFF082E61).copy(alpha = alphaFactor),
                    Color(0xFF0B4E7E).copy(alpha = alphaFactor)
                )
            } else {
                listOf(
                    Color(0xFFF0F9FF).copy(alpha = (0.76f + 0.24f * alphaFactor).coerceAtMost(1f)),
                    Color(0xFFE0F2FE).copy(alpha = (0.76f + 0.24f * alphaFactor).coerceAtMost(1f)),
                    Color(0xFFDBEAFE).copy(alpha = (0.76f + 0.24f * alphaFactor).coerceAtMost(1f))
                )
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.2.dp, if (previewDark) Color(0xAA22D3EE) else Color(0x880284C7)),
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
                            color = if (previewDark) Color.White else Color(0xFF0C4A6E),
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = if (previewDark) Color(0x88082348) else Color(0xFFE0F2FE),
                            border = BorderStroke(1.dp, Color(0x6622C55E)),
                            shape = CircleShape
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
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
                                    text = "امروز",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (previewDark) Color(0xFFE0F2FE) else Color(0xFF0C4A6E),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    val meta1 = buildList {
                        if (showLocation) add("سالن ۲۰۴")
                        if (showInstructor) add("دکتر احمدی")
                    }.joinToString(" • ")
                    PreviewClassRow(
                        name = "ساختمان داده‌ها",
                        time = "۰۹:۰۰ - ۱۰:۳۰",
                        meta = meta1,
                        badge = "در حال برگزاری",
                        dotColor = Color(0xFF22D3EE),
                        isOngoing = true,
                        previewDark = previewDark,
                        fontScale = fontScale
                    )
                    if (displayCount > 1 && displayMode == ClassDisplayMode.ALL_UPCOMING) {
                        val meta2 = buildList {
                            if (showLocation) add("سایت ۱")
                            if (showInstructor) add("دکتر رضایی")
                        }.joinToString(" • ")
                        PreviewClassRow(
                            name = "پایگاه داده‌ها",
                            time = "۱۳:۰۰ - ۱۴:۳۰",
                            meta = meta2,
                            badge = "",
                            dotColor = Color(0xFFA855F7),
                            isOngoing = false,
                            previewDark = previewDark,
                            fontScale = fontScale
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = if (previewDark) Color(0x88082348) else Color(0xFFE0F2FE),
                            border = BorderStroke(1.dp, if (previewDark) Color(0x5538BDF8) else Color(0x550284C7)),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "📅 مشاهده برنامه کامل",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (previewDark) Color(0xFFE0F2FE) else Color(0xFF0C4A6E),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Image(
                            painter = painterResource(R.drawable.img_widget_class_desk_3d),
                            contentDescription = null,
                            modifier = Modifier.size(44.dp)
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
                        .testTag("class_widget_config_save_button"),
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

@Composable
private fun PreviewClassRow(
    name: String,
    time: String,
    meta: String,
    badge: String,
    dotColor: Color,
    isOngoing: Boolean,
    previewDark: Boolean,
    fontScale: Float
) {
    val bgColor = when {
        isOngoing && previewDark -> Color(0x550E7490)
        isOngoing -> Color(0xFFE0F2FE)
        else -> Color.Transparent
    }
    Surface(
        color = bgColor,
        border = if (isOngoing) BorderStroke(1.2.dp, Color(0xCC22D3EE)) else null,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = time,
                fontSize = (10f * fontScale).sp,
                fontWeight = FontWeight.Bold,
                color = if (previewDark) Color(0xFFE0F2FE) else Color(0xFF0C4A6E)
            )
            if (badge.isNotBlank()) {
                Surface(
                    color = if (previewDark) Color(0xAA0C4A3E) else Color(0xFFDCFCE7),
                    border = BorderStroke(1.dp, Color(0x8822C55E)),
                    shape = CircleShape
                ) {
                    Text(
                        text = badge,
                        fontSize = (9f * fontScale).sp,
                        fontWeight = FontWeight.Bold,
                        color = if (previewDark) Color.White else Color(0xFF064E3B),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = name,
                    fontSize = (12.5f * fontScale).sp,
                    fontWeight = FontWeight.Bold,
                    color = if (previewDark) Color.White else Color(0xFF0F172A)
                )
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        fontSize = (9.5f * fontScale).sp,
                        color = if (previewDark) Color(0xFF93C5FD) else Color(0xFF0284C7)
                    )
                }
            }
        }
    }
}
