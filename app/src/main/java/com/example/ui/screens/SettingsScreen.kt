package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.alarm.NotificationHelper
import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.model.AppFont
import com.example.domain.model.ReminderSettings
import com.example.domain.model.RepeatCoursePolicy
import com.example.domain.model.StudentProfile
import com.example.domain.model.TermCatalog
import com.example.domain.model.TermInfo
import com.example.domain.model.ThemeMode
import com.example.ui.components.TerminoAddActionButton
import com.example.ui.components.TerminoSlimSlider
import com.example.ui.components.TerminoSwitch
import com.example.ui.theme.fontFamilyFor
import com.example.ui.viewmodel.MainUiState
import java.time.LocalDate
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: MainUiState,
    onUpdateProfile: (StudentProfile) -> Unit,
    onOpenProfiles: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetSelectedFont: (AppFont) -> Unit,
    onSetUsePersianDigits: (Boolean) -> Unit,
    onSetFontScale: (Float) -> Unit,
    onSetAppLockPin: (String?) -> Unit,
    onSetBiometricEnabled: (Boolean) -> Unit,
    onUpdateReminderSettings: (ReminderSettings) -> Unit,
    onExportJsonBackup: () -> Unit,
    onSaveBackupToUri: (Uri) -> Unit = {},
    onRestoreJsonBackup: (String) -> Unit,
    onExportExcelXlsx: () -> Unit,
    onImportExcelXlsx: (ByteArray) -> Unit,
    onImportPdf: (ByteArray) -> Unit = {},
    onImportImage: (Uri) -> Unit = {},
    onDeleteCurrentCurriculum: () -> Unit = {},
    onAddExtendedTerm: (Int) -> Unit = {},
    onAddSummerTerm: (Int?) -> Unit = {},
    onReplayOnboarding: () -> Unit = {},
    onOpenSectionGuides: () -> Unit = {},
    onOpenAbout: () -> Unit,
    onShowMessage: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val profile = state.activeProfile
    val settings = state.settings
    val usePersian = settings.usePersianDigits
    val reminder = settings.reminderSettings

    var personalTargetText by remember(profile.id, profile.personalTargetGpa) {
        mutableStateOf(profile.personalTargetGpa.toString())
    }
    var defaultTargetText by remember(profile.id, profile.defaultTargetGpa) {
        mutableStateOf(profile.defaultTargetGpa.toString())
    }

    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showDeleteCurriculumDialog by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onShowMessage("مجوز ارسال اعلان فعال شد", false)
        } else {
            onShowMessage("مجوز اعلان رد شد؛ یادآوری‌ها نمایش داده نمی‌شوند", true)
        }
    }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            onSaveBackupToUri(uri)
        }
    }

    val jsonPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text != null) {
                pendingRestoreJson = text
            } else {
                onShowMessage("خواندن فایل پشتیبان ناموفق بود", true)
            }
        }
    }

    val xlsxPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes != null) {
                onImportExcelXlsx(bytes)
            } else {
                onShowMessage("خواندن فایل اکسل ناموفق بود", true)
            }
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes != null) {
                onImportPdf(bytes)
            } else {
                onShowMessage("خواندن فایل PDF ناموفق بود", true)
            }
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportImage(uri)
        }
    }

    val canExpandTo24 = state.dashboardSummary?.canExpandTo24Credits == true
    val maxAllowedUpper = if (canExpandTo24) 24 else 20

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Academic & Term Settings
        item {
            SettingsSectionCard(title = "تنظیمات تحصیلی و معدل") {
                OutlinedButton(
                    onClick = onOpenProfiles,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("مدیریت و ویرایش پروفایل (${profile.fullName})")
                }

                Text("ترم جاری", style = MaterialTheme.typography.labelLarge)
                val availableTerms = remember(state.terms, profile.id) {
                    val base = if (state.terms.isNotEmpty()) state.terms else {
                        (1..4).map { TermInfo(profileId = profile.id, termNumber = it, code = "$it", title = "ترم $it") }
                    }
                    TermCatalog.sortTerms(base)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    availableTerms.forEach { termInfo ->
                        FilterChip(
                            selected = profile.currentTermNumber == termInfo.termNumber,
                            onClick = { onUpdateProfile(profile.copy(currentTermNumber = termInfo.termNumber)) },
                            label = { Text(TermCatalog.shortLabel(termInfo, termInfo.termNumber, usePersian)) }
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (availableTerms.none { it.termNumber == 5 }) {
                        TerminoAddActionButton(
                            label = "افزودن ترم ۵ (سنوات)",
                            onClick = { onAddExtendedTerm(5) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    if (availableTerms.none { it.termNumber == 6 }) {
                        TerminoAddActionButton(
                            label = "افزودن ترم ۶ (سنوات)",
                            onClick = { onAddExtendedTerm(6) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    TerminoAddActionButton(
                        label = "افزودن ترم تابستان",
                        icon = Icons.Rounded.WbSunny,
                        onClick = { onAddSummerTerm(profile.currentTermNumber) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Text(
                    "سقف مجاز انتخاب واحد: ${DigitFormatter.formatNumber(profile.maxCreditsLimit.coerceAtMost(maxAllowedUpper), usePersian)} واحد",
                    style = MaterialTheme.typography.labelLarge
                )
                TerminoSlimSlider(
                    value = profile.maxCreditsLimit.coerceIn(12, maxAllowedUpper).toFloat(),
                    onValueChange = {
                        onUpdateProfile(profile.copy(maxCreditsLimit = it.roundToInt().coerceIn(12, maxAllowedUpper)))
                    },
                    valueRange = 12f..maxAllowedUpper.toFloat(),
                    steps = maxAllowedUpper - 12 - 1
                )
                if (!canExpandTo24) {
                    Text(
                        "افزایش سقف به ۲۴ واحد زمانی فعال می‌شود که معدل ترم قبل ۱۷ یا بالاتر باشد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = defaultTargetText,
                        onValueChange = { defaultTargetText = it },
                        label = { Text("هدف پیش‌فرض") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = personalTargetText,
                        onValueChange = { personalTargetText = it },
                        label = { Text("هدف شخصی") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        val defVal = DigitFormatter.normalizeToEnglishDigits(defaultTargetText).toDoubleOrNull()
                        val perVal = DigitFormatter.normalizeToEnglishDigits(personalTargetText).toDoubleOrNull()
                        if (defVal != null && perVal != null && AcademicCalculator.isValidGrade(defVal) && AcademicCalculator.isValidGrade(perVal)) {
                            onUpdateProfile(profile.copy(defaultTargetGpa = defVal, personalTargetGpa = perVal))
                            onShowMessage("اهداف معدل ذخیره شدند", false)
                        } else {
                            onShowMessage("مقدار هدف باید بین ۰ تا ۲۰ باشد", true)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("ذخیره اهداف معدل")
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("نحوه محاسبه درس تکراری در معدل کل", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RepeatCoursePolicy.entries.forEach { policy ->
                        FilterChip(
                            selected = profile.repeatCoursePolicy == policy,
                            onClick = { onUpdateProfile(profile.copy(repeatCoursePolicy = policy)) },
                            label = { Text(policy.titleFa) }
                        )
                    }
                }

                SettingsSwitchRow(
                    title = "شمارش دروس مشروط در واحدهای باقیمانده",
                    checked = profile.countFailedInRemaining,
                    onCheckedChange = { onUpdateProfile(profile.copy(countFailedInRemaining = it)) }
                )
            }
        }

        // 2. Appearance, Persian Fonts, Digits & Scale
        item {
            SettingsSectionCard(title = "ظاهر، فونت فارسی و نمایش اعداد") {
                Text("تم برنامه", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        val swatchColor = when (mode) {
                            ThemeMode.SYSTEM -> MaterialTheme.colorScheme.secondary
                            ThemeMode.LIGHT -> Color(0xFF0E5A6A)
                            ThemeMode.DARK -> Color(0xFFF5B700)
                            ThemeMode.OCEAN -> Color(0xFF38BDF8)
                            ThemeMode.CREAMY -> Color(0xFF9B1B30)
                        }
                        val swatchBg = when (mode) {
                            ThemeMode.CREAMY -> Color(0xFFFAF3E8)
                            ThemeMode.LIGHT -> Color(0xFFF3F7F8)
                            ThemeMode.DARK -> Color(0xFF14171C)
                            ThemeMode.OCEAN -> Color(0xFF0C1A2E)
                            ThemeMode.SYSTEM -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(swatchBg)
                                        .padding(2.5.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                )
                            },
                            label = { Text(mode.titleFa) },
                            modifier = Modifier.testTag("theme_chip_${mode.name}")
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.FontDownload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("انتخاب فونت برنامه", style = MaterialTheme.typography.labelLarge)
                }
                Text(
                    "فونت انتخاب‌شده بلافاصله در کل صفحات، نمودارها، ویجت‌ها، Dialogها و خروجی PDF/تصویر اعمال و ذخیره می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFont.entries.forEach { font ->
                        val isSelected = settings.selectedFont == font
                        val previewFamily = remember(font) { fontFamilyFor(font) }
                        Surface(
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("font_option_${font.name}")
                                .clickable {
                                    onSetSelectedFont(font)
                                    onShowMessage("فونت «${font.titleFa}» فعال و ذخیره شد", false)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = font.titleFa,
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = previewFamily),
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${font.subtitleFa} • نمونه: گچ‌پژ ۱۲۳۴۵",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = previewFamily),
                                        fontWeight = FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "انتخاب‌شده",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                SettingsSwitchRow(
                    title = "نمایش ارقام فارسی (۰ تا ۹)",
                    checked = settings.usePersianDigits,
                    onCheckedChange = onSetUsePersianDigits
                )

                Text(
                    "اندازه فونت: ${DigitFormatter.formatNumber((settings.fontScale * 100).roundToInt(), usePersian)}٪",
                    style = MaterialTheme.typography.labelLarge
                )
                TerminoSlimSlider(
                    value = settings.fontScale,
                    onValueChange = onSetFontScale,
                    valueRange = 0.85f..1.25f
                )
            }
        }

        // 3. Notifications, Alarms & Quiet Hours
        item {
            SettingsSectionCard(title = "یادآورها و آلارم") {
                if (!NotificationHelper.hasNotificationPermission(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Button(
                        onClick = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("فعال‌سازی مجوز اعلان (اندروید ۱۳+)")
                    }
                }

                if (!state.canScheduleExactAlarms && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Text(
                        "مجوز آلارم دقیق فعال نیست؛ یادآوری‌ها با دقت استاندارد زمان‌بندی می‌شوند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("تنظیم مجوز آلارم دقیق")
                    }
                }

                SettingsSwitchRow(
                    title = "یادآوری امتحانات (۷، ۳، ۱ روز، شب قبل، ۲ ساعت قبل)",
                    checked = reminder.examRemindersEnabled,
                    onCheckedChange = { onUpdateReminderSettings(reminder.copy(examRemindersEnabled = it)) }
                )
                SettingsSwitchRow(
                    title = "یادآوری کلاس‌ها (${DigitFormatter.formatNumber(reminder.classReminderMinutesBefore, usePersian)} دقیقه قبل)",
                    checked = reminder.classRemindersEnabled,
                    onCheckedChange = { onUpdateReminderSettings(reminder.copy(classRemindersEnabled = it)) }
                )

                // Configurable Class Alarm Lead Time (Default: 30 minutes, adjustable 5..180)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "زمان هشدار قبل از شروع کلاس",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val next = (reminder.classReminderMinutesBefore - 5).coerceIn(5, 180)
                                        onUpdateReminderSettings(reminder.copy(classReminderMinutesBefore = next))
                                    },
                                    enabled = reminder.classRemindersEnabled && reminder.classReminderMinutesBefore > 5,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("class_alarm_minus")
                                ) { Text("-۵") }

                                Text(
                                    text = "${DigitFormatter.formatNumber(reminder.classReminderMinutesBefore, usePersian)} دقیقه",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("class_alarm_value")
                                )

                                OutlinedButton(
                                    onClick = {
                                        val next = (reminder.classReminderMinutesBefore + 5).coerceIn(5, 180)
                                        onUpdateReminderSettings(reminder.copy(classReminderMinutesBefore = next))
                                    },
                                    enabled = reminder.classRemindersEnabled && reminder.classReminderMinutesBefore < 180,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("class_alarm_plus")
                                ) { Text("+۵") }
                            }
                        }

                        val presets = listOf(10, 15, 30, 45, 60, 90, 120)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            presets.forEach { mins ->
                                FilterChip(
                                    selected = reminder.classReminderMinutesBefore == mins,
                                    enabled = reminder.classRemindersEnabled,
                                    onClick = {
                                        onUpdateReminderSettings(reminder.copy(classReminderMinutesBefore = mins))
                                    },
                                    label = {
                                        Text(
                                            text = if (mins == 30) {
                                                "${DigitFormatter.formatNumber(mins, usePersian)} دقیقه (پیش‌فرض)"
                                            } else {
                                                "${DigitFormatter.formatNumber(mins, usePersian)} دقیقه"
                                            },
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    modifier = Modifier.testTag("class_alarm_preset_$mins")
                                )
                            }
                        }
                    }
                }

                SettingsSwitchRow(
                    title = "یادآوری ثبت نمره پس از امتحان",
                    checked = reminder.gradeRemindersEnabled,
                    onCheckedChange = { onUpdateReminderSettings(reminder.copy(gradeRemindersEnabled = it)) }
                )
                SettingsSwitchRow(
                    title = "پخش صدای آلارم اعلان",
                    checked = reminder.alarmSoundEnabled,
                    onCheckedChange = { onUpdateReminderSettings(reminder.copy(alarmSoundEnabled = it)) }
                )
                SettingsSwitchRow(
                    title = "ساعت سکوت (۲۳:۰۰ تا ۰۷:۰۰)",
                    checked = reminder.quietHoursEnabled,
                    onCheckedChange = { onUpdateReminderSettings(reminder.copy(quietHoursEnabled = it)) }
                )
            }
        }

        // 4. App Lock Security
        item {
            SettingsSectionCard(title = "امنیت و قفل برنامه") {
                val hasPin = settings.hasAppLockPin
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (hasPin) "قفل با رمز عبور (رمزنگاری امن PBKDF2) فعال است" else "قفل برنامه غیرفعال است",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { showPinDialog = true }) {
                        Icon(Icons.Rounded.Lock, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (hasPin) "تغییر / حذف رمز" else "تنظیم رمز")
                    }
                }
                if (hasPin) {
                    SettingsSwitchRow(
                        title = "باز کردن قفل با اثر انگشت / بیومتریک",
                        checked = settings.biometricLockEnabled,
                        onCheckedChange = onSetBiometricEnabled
                    )
                }
            }
        }

        // 5. Smart Import (Excel, PDF, Image OCR) & Backup/Restore
        item {
            SettingsSectionCard(title = "ورود هوشمند، اکسل و پشتیبان‌گیری (آفلاین)") {
                Text(
                    "فایل پشتیبان شامل تمامی پروفایل‌ها، چارت‌های درسی، ترم‌ها، نمرات، برنامه کلاس‌ها، امتحانات و تنظیمات است (PIN قفل در خروجی ذخیره نمی‌شود).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        val dateTag = JalaliCalendar.formatJalali(JalaliCalendar.toJalali(LocalDate.now()), false).replace("/", "-")
                        saveBackupLauncher.launch("termino_backup_$dateTag.json")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_backup_storage_button")
                ) {
                    Icon(Icons.Rounded.SaveAlt, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("ذخیره فایل پشتیبان در حافظه گوشی (JSON)")
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onExportJsonBackup, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("اشتراک JSON")
                    }
                    OutlinedButton(
                        onClick = { jsonPickerLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("restore_backup_json_button")
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("بازیابی JSON")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onExportExcelXlsx, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("خروجی اکسل XLSX")
                    }
                    OutlinedButton(
                        onClick = {
                            xlsxPickerLauncher.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "*/*"
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_excel_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("ورود اکسل XLSX")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("ورود از PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            imagePickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_image_button")
                    ) {
                        Icon(Icons.Rounded.ImageSearch, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("ورود از تصویر (OCR)")
                    }
                }
            }
        }

        // 6. Curriculum Reset (Active Profile Only)
        item {
            SettingsSectionCard(title = "مدیریت چارت درسی فعلی") {
                Text(
                    "می‌توانید چارت درسی و دروس پروفایل «${profile.fullName}» را به‌طور کامل حذف کنید. سایر پروفایل‌ها و اطلاعات آن‌ها دست‌نخورده باقی می‌مانند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { showDeleteCurriculumDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delete_curriculum_button")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("حذف کامل چارت درسی فعلی")
                }
            }
        }

        // 7. Help, About Termino & Creator
        item {
            SettingsSectionCard(title = "راهنما، درباره برنامه و سازنده") {
                OutlinedButton(
                    onClick = onOpenSectionGuides,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_section_guides_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("راهنمای مستقل بخش‌های برنامه")
                }

                OutlinedButton(
                    onClick = onReplayOnboarding,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("replay_onboarding_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("مشاهده مجدد راهنمای اولیه برنامه")
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_about_screen_card")
                        .clickable { onOpenAbout() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_termino_logo),
                                contentDescription = "لوگوی ترمینو",
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column {
                                Text(
                                    text = "ترمینو (Termino) – نسخه ${DigitFormatter.formatDigits(BuildConfig.VERSION_NAME, usePersian)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "ساخته‌شده توسط Aso Hiwa • مشاهده جزئیات و ارتباط",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "باز کردن صفحه درباره سازنده",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (showDeleteCurriculumDialog) {
        val courseCount = DigitFormatter.formatNumber(state.courses.size, usePersian)
        val scheduleCount = DigitFormatter.formatNumber(state.schedules.size, usePersian)
        val examCount = DigitFormatter.formatNumber(state.exams.size, usePersian)
        val attemptCount = DigitFormatter.formatNumber(state.attempts.size, usePersian)
        AlertDialog(
            onDismissRequest = { showDeleteCurriculumDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("حذف کامل چارت درسی فعلی") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "با تأیید این عملیات، تمامی داده‌های چارت پروفایل «${profile.fullName}» حذف می‌شوند:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "• $courseCount درس و نمرات ثبت‌شده\n" +
                            "• $attemptCount سابقه اخذ درس\n" +
                            "• $scheduleCount جلسه برنامه کلاسی و یادآورهای آن\n" +
                            "• $examCount امتحان ثبت‌شده و آلارم‌های آن\n" +
                            "• ترم‌های اضافه و تابستان همین پروفایل",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "سایر پروفایل‌ها حفظ می‌شوند. پیشنهاد می‌شود پیش از حذف، پشتیبان تهیه کنید.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedButton(
                        onClick = {
                            val dateTag = JalaliCalendar.formatJalali(JalaliCalendar.toJalali(LocalDate.now()), false).replace("/", "-")
                            saveBackupLauncher.launch("termino_before_delete_$dateTag.json")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تهیه پشتیبان قبل از حذف")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCurrentCurriculum()
                        showDeleteCurriculumDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_curriculum_button")
                ) {
                    Text("بله، حذف کامل چارت")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteCurriculumDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }

    pendingRestoreJson?.let { rawJson ->
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null },
            title = { Text("تأیید بازیابی اطلاعات") },
            text = {
                Text("بازیابی فایل پشتیبان، اطلاعات فعلی را جایگزین می‌کند. پیش از جایگزینی، ساختار فایل به‌طور کامل بررسی می‌شود و در صورت خرابی فایل، اطلاعات قبلی حفظ خواهند شد. آیا ادامه می‌دهید؟")
            },
            confirmButton = {
                Button(onClick = {
                    onRestoreJsonBackup(rawJson)
                    pendingRestoreJson = null
                }) { Text("بازیابی") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreJson = null }) { Text("انصراف") }
            }
        )
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("تنظیم رمز عبور برنامه") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter { ch -> ch.isDigit() }.take(8) },
                    label = { Text("رمز عددی جدید (۴ تا ۸ رقم)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPin.length >= 4) {
                            onSetAppLockPin(newPin)
                            showPinDialog = false
                        }
                    },
                    enabled = newPin.length >= 4
                ) { Text("ذخیره رمز") }
            },
            dismissButton = {
                Row {
                    if (settings.hasAppLockPin) {
                        TextButton(onClick = {
                            onSetAppLockPin(null)
                            showPinDialog = false
                        }) {
                            Text("حذف رمز", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { showPinDialog = false }) { Text("انصراف") }
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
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
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        TerminoSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
