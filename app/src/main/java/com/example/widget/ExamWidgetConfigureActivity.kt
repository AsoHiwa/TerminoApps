package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.domain.calendar.DigitFormatter
import com.example.domain.model.AppFont
import com.example.domain.model.ThemeMode
import com.example.ui.theme.ChartTahsiliTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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

        setContent {
            var selectedFont by remember { mutableStateOf(AppFont.VAZIRMATN) }
            var selectedCount by remember { mutableIntStateOf(ExamCountdownWidget.DEFAULT_DISPLAY_COUNT) }
            var fontSizeLevel by remember { mutableStateOf(WidgetFontSizeLevel.MEDIUM) }
            var opacityPercent by remember { mutableIntStateOf(WidgetAppearancePrefs.DEFAULT_OPACITY_PERCENT) }
            var isSaving by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(appWidgetId) {
                runCatching {
                    selectedFont = SettingsDataStore(applicationContext).settingsFlow.first().selectedFont
                }
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    runCatching {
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
                        opacityPercent = appearance.bgOpacityPercent
                    }
                }
            }

            ChartTahsiliTheme(
                themeMode = ThemeMode.DARK,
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
                            saveSelectionAndFinish(selectedCount, fontSizeLevel, opacityPercent)
                        }
                    },
                    fontSizeLevel = fontSizeLevel,
                    opacityPercent = opacityPercent,
                    onSelectFontSize = { fontSizeLevel = it },
                    onOpacityChange = { opacityPercent = it }
                )
            }
        }
    }

    private suspend fun saveSelectionAndFinish(
        count: Int,
        fontSizeLevel: WidgetFontSizeLevel,
        opacityPercent: Int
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
                        this[ExamCountdownWidget.KEY_EXAM_DISPLAY_COUNT] = count.coerceIn(1, 2)
                        this[WidgetAppearancePrefs.KEY_FONT_SIZE_LEVEL] = fontSizeLevel.code
                        this[WidgetAppearancePrefs.KEY_BG_OPACITY_PERCENT] = opacityPercent.coerceIn(
                            WidgetAppearancePrefs.MIN_OPACITY_PERCENT,
                            WidgetAppearancePrefs.MAX_OPACITY_PERCENT
                        )
                    }
                }
                ExamCountdownWidget().update(this, glanceId)
            }
        } else {
            WidgetUpdater.updateAllWidgets(this)
        }
        val resultIntent = Intent().apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        setResult(RESULT_OK, resultIntent)
        finish()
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
    onOpacityChange: (Int) -> Unit = {}
) {
    val alphaFactor = opacityPercent.coerceIn(35, 100) / 100f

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
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Identity Card
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.dp, Color(0x88FB923C)),
                shape = RoundedCornerShape(24.dp),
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
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = Color(0x33FFFFFF),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.EventNote,
                                contentDescription = null,
                                tint = Color(0xFFFFEDD5),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "تنظیمات ویجت آزمون پیش رو",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "تعداد آزمون‌ها، اندازه فونت و شفافیت پس‌زمینه را تنظیم کنید",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFF3E8FF)
                        )
                    }
                }
            }

            // Choice 1: Next 1 Exam
            WidgetCountOptionCard(
                title = "فقط امتحان بعدی (۱ امتحان)",
                subtitle = "نمایش متمرکز نزدیک‌ترین امتحان با جزئیات کامل تاریخ، ساعت، مکان و شماره صندلی",
                badgeText = "پیشنهادی برای ویجت کوچک",
                selected = selectedCount == 1,
                testTag = "widget_option_1_exam",
                onClick = { onSelectCount(1) }
            )

            // Choice 2: Next 2 Exams
            WidgetCountOptionCard(
                title = "دو امتحان آینده (۲ امتحان)",
                subtitle = "نمایش هم‌زمان دو امتحان پیش‌رو برای مدیریت فاصله زمانی و برنامه‌ریزی مطالعه",
                badgeText = "مناسب ویجت متوسط و بزرگ",
                selected = selectedCount == 2,
                testTag = "widget_option_2_exams",
                onClick = { onSelectCount(2) }
            )

            // Font size & Background transparency controls
            WidgetAppearanceConfigSection(
                fontSizeLevel = fontSizeLevel,
                opacityPercent = opacityPercent,
                onSelectFontSize = onSelectFontSize,
                onOpacityChange = onOpacityChange
            )

            // Live Preview reflecting selected font scale & background opacity
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.dp, Color(0x88FB923C)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFFE85D1A).copy(alpha = alphaFactor),
                                    Color(0xFFA2246F).copy(alpha = alphaFactor),
                                    Color(0xFF1F0B3F).copy(alpha = alphaFactor)
                                )
                            )
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "پیش‌نمایش زنده ویجت",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFFFEDD5),
                        fontWeight = FontWeight.Bold
                    )
                    PreviewExamRow(
                        title = "مهندسی نرم‌افزار",
                        meta = "۱۴۰۵/۱۰/۲۲ • ۰۹:۰۰",
                        badge = "۲ روز مانده",
                        highlighted = true,
                        fontScale = fontSizeLevel.scale
                    )
                    if (selectedCount == 2) {
                        PreviewExamRow(
                            title = "پایگاه داده‌ها",
                            meta = "۱۴۰۵/۱۰/۲۶ • ۱۳:۳۰",
                            badge = "۶ روز مانده",
                            highlighted = false,
                            fontScale = fontSizeLevel.scale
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
                        .height(50.dp),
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
                        .height(50.dp)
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
    onOpacityChange: (Int) -> Unit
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FormatSize,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "اندازه فونت ویجت",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WidgetFontSizeLevel.entries.forEach { level ->
                    FilterChip(
                        selected = fontSizeLevel == level,
                        onClick = { onSelectFontSize(level) },
                        label = { Text(level.labelFa) },
                        modifier = Modifier.testTag("widget_font_size_${level.code}")
                    )
                }
            }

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
                        modifier = Modifier.size(20.dp)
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

            Slider(
                value = opacityPercent.toFloat(),
                onValueChange = { onOpacityChange(it.roundToInt().coerceIn(35, 100)) },
                valueRange = 35f..100f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("widget_opacity_slider")
            )
            Text(
                text = "هرچه مقدار کمتر باشد، حالت شیشه‌ای شفاف‌تر و تصویر پس‌زمینه گوشی بیشتر نمایان می‌شود.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
            width = if (selected) 1.6.dp else 1.dp,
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
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp)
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
    highlighted: Boolean,
    fontScale: Float = 1f
) {
    Surface(
        color = Color(0xFF1F0B3F).copy(alpha = 0.55f),
        border = BorderStroke(1.dp, if (highlighted) Color(0x88F5B700) else Color(0x44FFFFFF)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    fontSize = (14f * fontScale).sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF8FAFC)
                )
                Text(
                    meta,
                    fontSize = (11f * fontScale).sp,
                    color = Color(0xFFE9D5FF)
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (highlighted) Color(0xFFF5B700) else Color(0xFF153425))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = badge,
                    fontSize = (11f * fontScale).sp,
                    fontWeight = FontWeight.Bold,
                    color = if (highlighted) Color(0xFF191200) else Color(0xFF4ADE80)
                )
            }
        }
    }
}
