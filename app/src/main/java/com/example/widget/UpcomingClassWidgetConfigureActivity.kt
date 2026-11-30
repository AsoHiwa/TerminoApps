package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import com.example.domain.model.AppFont
import com.example.domain.model.ThemeMode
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
                        val manager = GlanceAppWidgetManager(this@UpcomingClassWidgetConfigureActivity)
                        val glanceId = manager.getGlanceIdBy(appWidgetId)
                        val prefs = getAppWidgetState<Preferences>(
                            this@UpcomingClassWidgetConfigureActivity,
                            PreferencesGlanceStateDefinition,
                            glanceId
                        )
                        displayCount = (prefs[WidgetAppearancePrefs.KEY_CLASS_DISPLAY_COUNT]
                            ?: WidgetAppearancePrefs.DEFAULT_CLASS_DISPLAY_COUNT).coerceIn(1, 3)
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
                UpcomingClassWidgetConfigureScreen(
                    displayCount = displayCount,
                    fontSizeLevel = fontSizeLevel,
                    opacityPercent = opacityPercent,
                    isSaving = isSaving,
                    onSelectDisplayCount = { displayCount = it },
                    onSelectFontSize = { fontSizeLevel = it },
                    onOpacityChange = { opacityPercent = it },
                    onCancel = {
                        setResult(RESULT_CANCELED)
                        finish()
                    },
                    onConfirm = {
                        if (isSaving) return@UpcomingClassWidgetConfigureScreen
                        isSaving = true
                        scope.launch {
                            saveAndFinish(displayCount, fontSizeLevel, opacityPercent)
                        }
                    }
                )
            }
        }
    }

    private suspend fun saveAndFinish(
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
                        this[WidgetAppearancePrefs.KEY_CLASS_DISPLAY_COUNT] = count.coerceIn(1, 3)
                        this[WidgetAppearancePrefs.KEY_FONT_SIZE_LEVEL] = fontSizeLevel.code
                        this[WidgetAppearancePrefs.KEY_BG_OPACITY_PERCENT] = opacityPercent.coerceIn(
                            WidgetAppearancePrefs.MIN_OPACITY_PERCENT,
                            WidgetAppearancePrefs.MAX_OPACITY_PERCENT
                        )
                    }
                }
                UpcomingClassWidget().update(this, glanceId)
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
fun UpcomingClassWidgetConfigureScreen(
    displayCount: Int = WidgetAppearancePrefs.DEFAULT_CLASS_DISPLAY_COUNT,
    fontSizeLevel: WidgetFontSizeLevel = WidgetFontSizeLevel.MEDIUM,
    opacityPercent: Int = WidgetAppearancePrefs.DEFAULT_OPACITY_PERCENT,
    isSaving: Boolean = false,
    onSelectDisplayCount: (Int) -> Unit = {},
    onSelectFontSize: (WidgetFontSizeLevel) -> Unit = {},
    onOpacityChange: (Int) -> Unit = {},
    onCancel: () -> Unit = {},
    onConfirm: () -> Unit = {}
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
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.dp, Color(0x8838BDF8)),
                shape = RoundedCornerShape(24.dp),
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
                                imageVector = Icons.Rounded.School,
                                contentDescription = null,
                                tint = Color(0xFFE0F2FE),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "تنظیمات ویجت کلاس‌های پیش‌رو",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "تعداد کلاس‌ها، اندازه فونت و شفافیت شیشه‌ای ویجت را تنظیم کنید",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFBAE6FD)
                        )
                    }
                }
            }

            WidgetCountOptionCard(
                title = "فقط کلاس پیش‌رو (۱ کلاس)",
                subtitle = "نمایش متمرکز نزدیک‌ترین کلاس بعدی یا کلاس در حال برگزاری",
                badgeText = "مناسب ویجت فشرده",
                selected = displayCount == 1,
                testTag = "class_widget_option_1",
                onClick = { onSelectDisplayCount(1) }
            )

            WidgetCountOptionCard(
                title = "فهرست کامل (تا ۳ کلاس)",
                subtitle = "نمایش تا ۳ کلاس متوالی همراه با استاد، مکان، ساعت و وضعیت برگزاری",
                badgeText = "پیشنهادی برای نمایش کامل",
                selected = displayCount == 3,
                testTag = "class_widget_option_3",
                onClick = { onSelectDisplayCount(3) }
            )

            WidgetAppearanceConfigSection(
                fontSizeLevel = fontSizeLevel,
                opacityPercent = opacityPercent,
                onSelectFontSize = onSelectFontSize,
                onOpacityChange = onOpacityChange
            )

            // Live Glass Preview
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.dp, Color(0x8838BDF8)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF0A396B).copy(alpha = alphaFactor),
                                    Color(0xFF0D5E82).copy(alpha = alphaFactor),
                                    Color(0xFF081734).copy(alpha = alphaFactor)
                                )
                            )
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "پیش‌نمایش زنده ویجت",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFE0F2FE),
                        fontWeight = FontWeight.Bold
                    )
                    PreviewClassRow(
                        name = "مهندسی نرم‌افزار",
                        meta = "هم‌اکنون • ۱۰:۰۰-۰۸:۳۰ • کلاس ۲۰۴ • دکتر احمدی",
                        badge = "در حال برگزاری",
                        isOngoing = true,
                        fontScale = fontSizeLevel.scale
                    )
                    if (displayCount > 1) {
                        PreviewClassRow(
                            name = "پایگاه داده‌ها",
                            meta = "امروز • ۱۴:۰۰-۱۲:۳۰ • سایت ۱ • دکتر کریمی",
                            badge = "۲ ساعت مانده",
                            isOngoing = false,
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
    fontScale: Float
) {
    Surface(
        color = if (isOngoing) Color(0x5516A34A) else Color(0x550B2545),
        border = BorderStroke(1.dp, if (isOngoing) Color(0x994ADE80) else Color(0x557DD3FC)),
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
                    text = name,
                    fontSize = (13.5f * fontScale).sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = meta,
                    fontSize = (10.5f * fontScale).sp,
                    color = if (isOngoing) Color(0xFFBBF7D0) else Color(0xFFFDE68A)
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
