package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.calendar.JalaliDate
import com.example.domain.model.Course
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.GpaLevel
import com.example.domain.model.MajorCatalog
import com.example.domain.model.StudentProfile
import com.example.domain.model.TermCatalog
import com.example.domain.model.TermInfo
import com.example.domain.model.TermStats
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.StatusFailedColor
import com.example.ui.theme.StatusInProgressColor
import com.example.ui.theme.StatusInProgressLight
import com.example.ui.theme.StatusNotTakenColor
import com.example.ui.theme.StatusPassedColor
import com.example.ui.theme.gpaLevelColor
import com.example.ui.theme.statusContainerColor
import com.example.ui.theme.statusForegroundColor
import java.time.LocalDate

@Composable
fun StatusBadge(status: CourseStatus, modifier: Modifier = Modifier) {
    val isDark = LocalIsDarkTheme.current
    val fg = statusForegroundColor(status, isDark)
    val bg = statusContainerColor(status, isDark)
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Text(
            text = status.titleFa,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun GpaLevelBadge(level: GpaLevel, modifier: Modifier = Modifier) {
    val color = gpaLevelColor(level)
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Text(
            text = if (level == GpaLevel.NONE) "نامشخص" else "${level.code} • ${level.titleFa}",
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text("حذف")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}

@Composable
fun GradeEntryDialog(
    course: Course,
    usePersianDigits: Boolean,
    onSave: (Double?, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var gradeText by remember(course.id) {
        mutableStateOf(
            course.grade?.let { DigitFormatter.formatGpa(it, usePersianDigits) } ?: ""
        )
    }
    var asRetake by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت نمره: ${course.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "نمره معتبر بین ۰ تا ۲۰ است. نمره کمتر از ۱۰ مشروط محسوب می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = gradeText,
                    onValueChange = {
                        gradeText = it
                        errorText = null
                    },
                    label = { Text("نمره (مثلاً ۱۷.۵ یا خالی)") },
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { err -> { Text(err) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grade_input_field")
                )
                if (course.attemptCount > 0 && course.grade != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { asRetake = !asRetake }
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("ثبت به عنوان اخذ مجدد", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "سابقه نمره قبلی حفظ می‌شود",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TerminoSwitch(checked = asRetake, onCheckedChange = { asRetake = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalized = DigitFormatter.normalizeToEnglishDigits(gradeText.trim())
                    if (normalized.isEmpty()) {
                        onSave(null, false)
                    } else {
                        val parsed = normalized.toDoubleOrNull()
                        if (parsed == null || !AcademicCalculator.isValidGrade(parsed)) {
                            errorText = "لطفاً عددی معتبر بین ۰ تا ۲۰ وارد کنید"
                        } else {
                            onSave(parsed, asRetake)
                        }
                    }
                },
                modifier = Modifier.testTag("save_grade_button")
            ) {
                Text("ثبت نمره")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (course.grade != null) {
                    TextButton(onClick = { onSave(null, false) }) {
                        Text("پاک کردن")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("انصراف")
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CourseEditorDialog(
    initialCourse: Course?,
    profileId: Long,
    defaultTerm: Int,
    usePersianDigits: Boolean,
    availableTerms: List<TermInfo> = (1..4).map { TermInfo(termNumber = it, code = "$it", title = "ترم $it") },
    onSave: (Course) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialCourse?.name ?: "") }
    var code by remember { mutableStateOf(initialCourse?.courseCode ?: "") }
    var creditsText by remember {
        mutableStateOf((initialCourse?.credits ?: 2).toString())
    }
    var selectedType by remember { mutableStateOf(initialCourse?.type ?: CourseType.SPECIALIZED) }
    var selectedTerm by remember { mutableIntStateOf(initialCourse?.actualTerm ?: defaultTerm) }
    var selectedStatus by remember { mutableStateOf(initialCourse?.status ?: CourseStatus.NOT_TAKEN) }
    var professor by remember { mutableStateOf(initialCourse?.professor ?: "") }
    var prerequisites by remember { mutableStateOf(initialCourse?.prerequisites ?: "") }
    var notes by remember { mutableStateOf(initialCourse?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialCourse == null) "افزودن درس جدید" else "ویرایش درس") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("نام درس *") },
                    singleLine = true,
                    isError = errorMsg != null,
                    supportingText = errorMsg?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("کد درس") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = creditsText,
                        onValueChange = { creditsText = it },
                        label = { Text("واحد") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.7f)
                    )
                }
                Text("نوع درس", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CourseType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(t.titleFa) }
                        )
                    }
                }
                Text("ترم", style = MaterialTheme.typography.labelMedium)
                val sortedTerms = remember(availableTerms) {
                    val base = if (availableTerms.isEmpty()) {
                        (1..4).map { TermInfo(termNumber = it, code = "$it", title = "ترم $it") }
                    } else availableTerms
                    TermCatalog.sortTerms(base)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    sortedTerms.forEach { termInfo ->
                        FilterChip(
                            selected = selectedTerm == termInfo.termNumber,
                            onClick = { selectedTerm = termInfo.termNumber },
                            label = {
                                Text(TermCatalog.shortLabel(termInfo, termInfo.termNumber, usePersianDigits))
                            }
                        )
                    }
                }
                Text("وضعیت", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CourseStatus.entries.forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(st.titleFa) }
                        )
                    }
                }
                OutlinedTextField(
                    value = professor,
                    onValueChange = { professor = it },
                    label = { Text("نام استاد") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = prerequisites,
                    onValueChange = { prerequisites = it },
                    label = { Text("پیش‌نیازها (با کاما یا خط تیره جدا کنید)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("یادداشت درس") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.isEmpty()) {
                        errorMsg = "نام درس الزامی است"
                        return@Button
                    }
                    val credits = DigitFormatter.normalizeToEnglishDigits(creditsText)
                        .toIntOrNull()?.coerceIn(1, 6) ?: 2
                    val updated = (initialCourse ?: Course(
                        profileId = profileId,
                        name = trimmedName,
                        type = selectedType,
                        credits = credits,
                        recommendedTerm = selectedTerm,
                        actualTerm = selectedTerm,
                        status = selectedStatus
                    )).copy(
                        name = trimmedName,
                        courseCode = code.trim(),
                        type = selectedType,
                        credits = credits,
                        actualTerm = selectedTerm,
                        status = selectedStatus,
                        professor = professor.trim(),
                        prerequisites = prerequisites.trim(),
                        notes = notes.trim(),
                        grade = if (selectedStatus == CourseStatus.NOT_TAKEN || selectedStatus == CourseStatus.IN_PROGRESS) {
                            null
                        } else {
                            initialCourse?.grade
                        }
                    )
                    onSave(updated)
                }
            ) {
                Text("ذخیره")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
fun JalaliDatePickerDialog(
    initialDate: JalaliDate?,
    usePersianDigits: Boolean,
    onConfirm: (JalaliDate) -> Unit,
    onDismiss: () -> Unit
) {
    val todayJalali = remember { JalaliCalendar.toJalali(LocalDate.now()) }
    var year by remember { mutableIntStateOf(initialDate?.year ?: todayJalali.year) }
    var month by remember { mutableIntStateOf(initialDate?.month ?: todayJalali.month) }
    var day by remember { mutableIntStateOf(initialDate?.day ?: todayJalali.day) }

    val maxDays = JalaliCalendar.daysInJalaliMonth(year, month)
    if (day > maxDays) day = maxDays

    val selectedDate = JalaliDate(year, month, day)
    val selectedGregorian = remember(year, month, day) { JalaliCalendar.toGregorian(selectedDate) }
    val selectedDayName = remember(selectedGregorian) {
        JalaliCalendar.dayName(JalaliCalendar.toIranianDayIndex(selectedGregorian.dayOfWeek))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("jalali_date_picker_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header Banner
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "تقویم شمسی • $selectedDayName",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = JalaliCalendar.formatJalaliWithMonthName(selectedDate, usePersianDigits),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "معادل میلادی: ${DigitFormatter.formatDigits(selectedGregorian.toString(), usePersianDigits)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    year = todayJalali.year
                                    month = todayJalali.month
                                    day = todayJalali.day
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("date_today_button")
                            ) {
                                Icon(Icons.Rounded.Today, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("امروز")
                            }
                        }
                    }

                    // Preserved +/- Stepper Controls for Year, Month, Day
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DateStepperRow(
                                label = "سال",
                                valueText = DigitFormatter.formatNumber(year, usePersianDigits),
                                minusTestTag = "date_year_minus",
                                plusTestTag = "date_year_plus",
                                onMinus = { if (year > 1395) year-- },
                                onPlus = { if (year < 1420) year++ }
                            )
                            DateStepperRow(
                                label = "ماه",
                                valueText = JalaliCalendar.monthNames[month - 1],
                                minusTestTag = "date_month_minus",
                                plusTestTag = "date_month_plus",
                                onMinus = { month = if (month > 1) month - 1 else 12 },
                                onPlus = { month = if (month < 12) month + 1 else 1 }
                            )
                            DateStepperRow(
                                label = "روز",
                                valueText = DigitFormatter.formatNumber(day, usePersianDigits),
                                minusTestTag = "date_day_minus",
                                plusTestTag = "date_day_plus",
                                onMinus = { day = if (day > 1) day - 1 else maxDays },
                                onPlus = { day = if (day < maxDays) day + 1 else 1 }
                            )
                        }
                    }
                }

                // Pinned Dialog Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("انصراف")
                    }
                    Button(
                        onClick = { onConfirm(JalaliDate(year, month, day)) },
                        modifier = Modifier
                            .weight(1.5f)
                            .testTag("date_confirm_button")
                    ) {
                        Text("تأیید تاریخ")
                    }
                }
            }
        }
    }
}

@Composable
private fun DateStepperRow(
    label: String,
    valueText: String,
    minusTestTag: String,
    plusTestTag: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onMinus,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag(minusTestTag)
            ) {
                Text("-", fontWeight = FontWeight.Bold)
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(86.dp)
            )
            OutlinedButton(
                onClick = onPlus,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag(plusTestTag)
            ) {
                Text("+", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun TermGpaTrendChart(
    termStats: List<TermStats>,
    usePersianDigits: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val lineColor = MaterialTheme.colorScheme.primary
    val inProgressChartColor = if (isDark) StatusInProgressColor else StatusInProgressLight
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val errorGridColor = MaterialTheme.colorScheme.error.copy(alpha = 0.28f)
    val surfaceBg = MaterialTheme.colorScheme.surface
    val pointColors = termStats.map { stats ->
        when {
            stats.gpa == null -> StatusNotTakenColor
            stats.gpa >= 17.0 -> StatusPassedColor
            stats.gpa >= 12.0 -> inProgressChartColor
            else -> MaterialTheme.colorScheme.error
        }
    }

    val recordedCount = termStats.count { it.gpa != null }
    val animProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (recordedCount > 0) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 700),
        label = "gpa_trend_reveal"
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Y-axis threshold labels
            Column(
                modifier = Modifier
                    .padding(end = 6.dp, top = 4.dp, bottom = 4.dp)
                    .height(152.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf(20, 17, 15, 12).forEach { lvl ->
                    Text(
                        text = DigitFormatter.formatNumber(lvl, usePersianDigits),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(152.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                val w = size.width
                val h = size.height
                val minScale = 10f
                val maxScale = 20f
                fun yFor(gpa: Float): Float {
                    val norm = ((gpa.coerceIn(minScale, maxScale) - minScale) / (maxScale - minScale))
                    return h - (norm * h)
                }

                val levels = listOf(20f, 17f, 15f, 12f, 10f)
                levels.forEach { lvl ->
                    val y = yFor(lvl)
                    drawLine(
                        color = if (lvl == 12f) errorGridColor else gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = if (lvl == 12f) 1.8f else 1.2f
                    )
                }

                val pts = termStats.mapIndexedNotNull { idx, stats ->
                    val gpa = stats.gpa ?: return@mapIndexedNotNull null
                    val x = if (termStats.size <= 1) w / 2f else (idx.toFloat() / (termStats.size - 1)) * w
                    val targetY = yFor(gpa.toFloat())
                    val animatedY = h - ((h - targetY) * animProgress)
                    Triple(idx, Offset(x, animatedY), gpa)
                }

                if (pts.size >= 2) {
                    val smoothPath = Path().apply {
                        moveTo(pts.first().second.x, pts.first().second.y)
                        for (i in 1 until pts.size) {
                            val prev = pts[i - 1].second
                            val curr = pts[i].second
                            val midX = (prev.x + curr.x) / 2f
                            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        }
                    }

                    val fillPath = Path().apply {
                        addPath(smoothPath)
                        lineTo(pts.last().second.x, h)
                        lineTo(pts.first().second.x, h)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(
                                lineColor.copy(alpha = if (isDark) 0.28f else 0.20f),
                                lineColor.copy(alpha = 0.01f)
                            )
                        )
                    )

                    drawPath(
                        path = smoothPath,
                        color = lineColor.copy(alpha = 0.22f),
                        style = Stroke(width = 11f, cap = StrokeCap.Round)
                    )
                    drawPath(
                        path = smoothPath,
                        color = lineColor,
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                }

                termStats.forEachIndexed { idx, stats ->
                    val x = if (termStats.size <= 1) w / 2f else (idx.toFloat() / (termStats.size - 1)) * w
                    if (stats.gpa != null) {
                        val targetY = yFor(stats.gpa.toFloat())
                        val y = h - ((h - targetY) * animProgress)
                        drawCircle(color = pointColors[idx].copy(alpha = 0.24f), radius = 13f, center = Offset(x, y))
                        drawCircle(color = surfaceBg, radius = 8.5f, center = Offset(x, y))
                        drawCircle(color = pointColors[idx], radius = 6f, center = Offset(x, y))
                    } else {
                        drawCircle(color = gridColor, radius = 4.5f, center = Offset(x, h - 6f))
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            termStats.forEachIndexed { idx, stats ->
                val badgeColor = pointColors[idx]
                Surface(
                    color = if (stats.gpa != null) {
                        badgeColor.copy(alpha = 0.10f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "ترم ${DigitFormatter.formatNumber(stats.termNumber, usePersianDigits)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = DigitFormatter.formatGpa(stats.gpa, usePersianDigits),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (stats.gpa != null) badgeColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CreditDistributionBar(
    passed: Int,
    inProgress: Int,
    failed: Int,
    notTaken: Int,
    usePersianDigits: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val inProgressBarColor = if (isDark) StatusInProgressColor else StatusInProgressLight
    val failedBarColor = MaterialTheme.colorScheme.error
    val total = (passed + inProgress + failed + notTaken).coerceAtLeast(1)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .clip(RoundedCornerShape(8.dp))
        ) {
            var curX = 0f
            val segments = listOf(
                passed to StatusPassedColor,
                inProgress to inProgressBarColor,
                failed to failedBarColor,
                notTaken to StatusNotTakenColor
            )
            for ((count, color) in segments) {
                if (count > 0) {
                    val segW = (count.toFloat() / total.toFloat()) * size.width
                    drawRect(
                        color = color,
                        topLeft = Offset(curX, 0f),
                        size = Size(segW, size.height)
                    )
                    curX += segW
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LegendDot("گذرانده", passed, StatusPassedColor, usePersianDigits)
            LegendDot("در حال اخذ", inProgress, inProgressBarColor, usePersianDigits)
            LegendDot("مشروط", failed, failedBarColor, usePersianDigits)
            LegendDot("اخذنشده", notTaken, StatusNotTakenColor, usePersianDigits)
        }
    }
}

@Composable
private fun LegendDot(label: String, count: Int, color: Color, usePersianDigits: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = "$label (${DigitFormatter.formatNumber(count, usePersianDigits)})",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSwitcherSheet(
    profiles: List<StudentProfile>,
    activeProfileId: Long,
    onSelect: (Long) -> Unit,
    onEditActive: (StudentProfile) -> Unit,
    onCreateNew: (StudentProfile, Boolean) -> Unit,
    onDelete: (StudentProfile) -> Unit,
    onDismiss: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<StudentProfile?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("پروفایل‌های دانشجویی", style = MaterialTheme.typography.titleLarge)
                TerminoAddActionButton(
                    label = "پروفایل جدید",
                    onClick = { showCreateDialog = true }
                )
            }

            profiles.forEach { profile ->
                val isActive = profile.id == activeProfileId
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(profile.id); onDismiss() }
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.School, contentDescription = null)
                            Column {
                                Text(profile.fullName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${profile.university} • ${profile.major}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TerminoEditButton(
                                onClick = { editingProfile = profile },
                                contentDescription = "ویرایش پروفایل"
                            )
                            if (profiles.size > 1) {
                                TerminoDeleteButton(
                                    onClick = { onDelete(profile) },
                                    contentDescription = "حذف پروفایل"
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showCreateDialog) {
        ProfileEditorDialog(
            initial = null,
            onSave = { prof, seed ->
                onCreateNew(prof, seed)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    editingProfile?.let { prof ->
        ProfileEditorDialog(
            initial = prof,
            onSave = { updated, _ ->
                onEditActive(updated)
                editingProfile = null
            },
            onDismiss = { editingProfile = null }
        )
    }
}

@Composable
fun ProfileEditorDialog(
    initial: StudentProfile?,
    onSave: (StudentProfile, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val resolvedInitialMajor = remember(initial?.major) {
        MajorCatalog.resolveOrDefault(initial?.major.orEmpty())
    }
    var firstName by remember { mutableStateOf(initial?.firstName ?: "") }
    var lastName by remember { mutableStateOf(initial?.lastName ?: "") }
    var studentNumber by remember { mutableStateOf(initial?.studentNumber ?: "") }
    var university by remember { mutableStateOf(initial?.university ?: "دانشگاه ملی مهارت") }
    var faculty by remember { mutableStateOf(initial?.faculty ?: "دانشکده پسران ارومیه") }
    var selectedMajor by remember { mutableStateOf(resolvedInitialMajor) }
    var majorCode by remember { mutableStateOf(initial?.majorCode ?: resolvedInitialMajor.majorCode) }
    var degreeLevel by remember { mutableStateOf(initial?.degreeLevel ?: resolvedInitialMajor.degreeLevel) }
    var admissionType by remember { mutableStateOf(initial?.admissionType ?: "روزانه") }
    var entryTerm by remember { mutableStateOf(initial?.entryTerm ?: "051") }
    var seedDefaultCurriculum by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "ایجاد پروفایل جدید" else "ویرایش مشخصات دانشجو") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = firstName,
                        onValueChange = { firstName = it },
                        label = { Text("نام") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lastName,
                        onValueChange = { lastName = it },
                        label = { Text("نام خانوادگی") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = studentNumber,
                    onValueChange = { studentNumber = it },
                    label = { Text("شماره دانشجویی") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = university,
                    onValueChange = { university = it },
                    label = { Text("دانشگاه") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = faculty,
                    onValueChange = { faculty = it },
                    label = { Text("دانشکده") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "انتخاب رشته تحصیلی",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MajorCatalog.options.forEach { option ->
                        val isSelected = selectedMajor.id == option.id
                        Surface(
                            color = when {
                                !option.isAvailable -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                width = if (isSelected && option.isAvailable) 1.5.dp else 1.dp,
                                color = if (isSelected && option.isAvailable) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (option.isAvailable) 1f else 0.58f)
                                .testTag("major_option_${option.id}")
                                .clickable(enabled = option.isAvailable) {
                                    selectedMajor = option
                                    majorCode = option.majorCode
                                    degreeLevel = option.degreeLevel
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (option.isAvailable) {
                                            if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.School
                                        } else {
                                            Icons.Rounded.Lock
                                        },
                                        contentDescription = null,
                                        tint = if (option.isAvailable && isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = option.displayTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (!option.isAvailable && option.badgeText != null) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = option.badgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = majorCode,
                        onValueChange = { majorCode = it },
                        label = { Text("کد رشته") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = entryTerm,
                        onValueChange = { entryTerm = it },
                        label = { Text("نیمسال ورود") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = degreeLevel,
                        onValueChange = { degreeLevel = it },
                        label = { Text("مقطع") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = admissionType,
                        onValueChange = { admissionType = it },
                        label = { Text("نوع پذیرش") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (initial == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { seedDefaultCurriculum = !seedDefaultCurriculum }
                    ) {
                        Text(
                            "بارگذاری چارت پیش‌فرض (۳۳ درس)",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        TerminoSwitch(checked = seedDefaultCurriculum, onCheckedChange = { seedDefaultCurriculum = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = (initial ?: StudentProfile()).copy(
                        firstName = firstName.trim(),
                        lastName = lastName.trim(),
                        studentNumber = studentNumber.trim(),
                        university = university.trim().ifEmpty { "دانشگاه ملی مهارت" },
                        faculty = faculty.trim().ifEmpty { "دانشکده پسران ارومیه" },
                        major = selectedMajor.majorName,
                        majorCode = majorCode.trim().ifEmpty { selectedMajor.majorCode },
                        degreeLevel = degreeLevel.trim().ifEmpty { selectedMajor.degreeLevel },
                        admissionType = admissionType.trim().ifEmpty { "روزانه" },
                        entryTerm = entryTerm.trim().ifEmpty { "051" }
                    )
                    onSave(result, seedDefaultCurriculum)
                },
                modifier = Modifier.testTag("save_profile_button")
            ) { Text("ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
