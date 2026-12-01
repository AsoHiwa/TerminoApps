package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.example.data.local.preferences.SettingsDataStore
import com.example.domain.calculator.ClassDisplayMode
import com.example.domain.model.AppFont
import com.example.domain.model.ThemeMode
import com.example.ui.components.CompactToggleRow
import com.example.ui.components.SlimChoicePillRow
import com.example.ui.theme.ChartTahsiliTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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

        setContent {
            var selectedFont by remember { mutableStateOf(AppFont.VAZIRMATN) }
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
                runCatching {
                    selectedFont = SettingsDataStore(applicationContext).settingsFlow.first().selectedFont
                }
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    runCatching {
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
                    }
                }
            }

            ChartTahsiliTheme(
                themeMode = ThemeMode.DARK,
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
                                showLocation = showLocation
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
        showLocation: Boolean
    ) {
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            runCatching {
                val manager = GlanceAppWidgetManager(this)
                val glanceId = manager.getGlanceIdBy(appWidgetId)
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
            }
        } else {
            WidgetUpdater.updateClassWidgets(this)
        }
        val resultIntent = Intent().apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        setResult(RESULT_OK, resultIntent)
        finish()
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

            // Live Glass Preview
            val previewColors = if (previewDark) {
                listOf(
                    Color(0xFF0A396B).copy(alpha = alphaFactor),
                    Color(0xFF0D5E82).copy(alpha = alphaFactor),
                    Color(0xFF081734).copy(alpha = alphaFactor)
                )
            } else {
                listOf(
                    Color(0xFFF0F9FF).copy(alpha = (0.72f + 0.28f * alphaFactor).coerceAtMost(1f)),
                    Color(0xFFE0F2FE).copy(alpha = (0.72f + 0.28f * alphaFactor).coerceAtMost(1f)),
                    Color(0xFFDBEAFE).copy(alpha = (0.72f + 0.28f * alphaFactor).coerceAtMost(1f))
                )
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.dp, if (previewDark) Color(0x8838BDF8) else Color(0x880284C7)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(previewColors))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "پیش‌نمایش زنده ویجت",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (previewDark) Color(0xFFE0F2FE) else Color(0xFF0C4A6E),
                        fontWeight = FontWeight.Bold
                    )
                    val meta1 = buildList {
                        add("هم‌اکنون • ۱۰:۰۰-۰۸:۳۰")
                        if (showLocation) add("کلاس ۲۰۴")
                        if (showInstructor) add("دکتر احمدی")
                    }.joinToString(" • ")
                    PreviewClassRow(
                        name = "مهندسی نرم‌افزار",
                        meta = meta1,
                        badge = "در حال برگزاری",
                        isOngoing = true,
                        previewDark = previewDark,
                        fontScale = fontScale
                    )
                    if (displayCount > 1 && displayMode == ClassDisplayMode.ALL_UPCOMING) {
                        val meta2 = buildList {
                            add("امروز • ۱۴:۰۰-۱۲:۳۰")
                            if (showLocation) add("سایت ۱")
                            if (showInstructor) add("دکتر کریمی")
                        }.joinToString(" • ")
                        PreviewClassRow(
                            name = "پایگاه داده‌ها",
                            meta = meta2,
                            badge = "۲ ساعت مانده",
                            isOngoing = false,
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
    meta: String,
    badge: String,
    isOngoing: Boolean,
    previewDark: Boolean,
    fontScale: Float
) {
    val bgColor = when {
        isOngoing && previewDark -> Color(0x5516A34A)
        isOngoing -> Color(0xFFDCFCE7)
        previewDark -> Color(0x550B2545)
        else -> Color.White.copy(alpha = 0.85f)
    }
    Surface(
        color = bgColor,
        border = BorderStroke(
            1.dp,
            if (isOngoing) Color(0x994ADE80) else if (previewDark) Color(0x557DD3FC) else Color(0x440284C7)
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    fontSize = (13.5f * fontScale).sp,
                    fontWeight = FontWeight.Bold,
                    color = if (previewDark) Color.White else Color(0xFF0F172A)
                )
                Text(
                    text = meta,
                    fontSize = (10.5f * fontScale).sp,
                    color = when {
                        isOngoing && previewDark -> Color(0xFFBBF7D0)
                        isOngoing -> Color(0xFF15803D)
                        previewDark -> Color(0xFFFDE68A)
                        else -> Color(0xFF0369A1)
                    }
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isOngoing) Color(0xFF16A34A) else Color(0xFF1E293B))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = badge,
                    fontSize = (10f * fontScale).sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isOngoing) Color.White else Color(0xFF7DD3FC)
                )
            }
        }
    }
}
