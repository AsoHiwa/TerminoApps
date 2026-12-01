package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.calendar.JalaliDate
import com.example.domain.model.WeekParity
import com.example.domain.planner.ParsedSmartOfferingRow
import com.example.domain.planner.SmartCourseOffering
import com.example.domain.planner.SmartCoursePlanner
import com.example.domain.planner.SmartExamSpec
import com.example.domain.planner.SmartSchedulePlan
import com.example.domain.planner.SmartSessionSpec
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.components.TerminoDeleteButton
import com.example.ui.components.TerminoEditButton
import com.example.ui.theme.StatusPassedColor
import com.example.ui.viewmodel.SmartOfferingPreviewUiState
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartOfferingEditorDialog(
    initial: SmartCourseOffering?,
    usePersianDigits: Boolean,
    onSave: (SmartCourseOffering) -> Unit,
    onDismiss: () -> Unit
) {
    val firstSession = initial?.sessions?.firstOrNull()
    var courseName by remember { mutableStateOf(initial?.courseName.orEmpty()) }
    var courseCode by remember { mutableStateOf(initial?.courseCode.orEmpty()) }
    var creditsText by remember { mutableStateOf((initial?.credits ?: 3).toString()) }
    var prereqText by remember { mutableStateOf(initial?.prerequisites?.joinToString("، ").orEmpty()) }
    var instructor by remember { mutableStateOf(initial?.instructor.orEmpty()) }
    var classLocation by remember { mutableStateOf(firstSession?.location.orEmpty()) }

    var hasClassSession by remember { mutableStateOf(firstSession != null || initial == null) }
    var selectedDay by remember { mutableIntStateOf(firstSession?.dayOfWeek ?: 0) }
    var startTimeText by remember {
        mutableStateOf(
            firstSession?.let { DigitFormatter.formatTime(it.startMinutes, false) } ?: "08:00"
        )
    }
    var endTimeText by remember {
        mutableStateOf(
            firstSession?.let { DigitFormatter.formatTime(it.endMinutes, false) } ?: "10:00"
        )
    }
    var selectedParity by remember { mutableStateOf(firstSession?.weekParity ?: WeekParity.ALL) }

    var examDate by remember {
        mutableStateOf(
            initial?.exam?.let { ex ->
                if (ex.jalaliYear != null && ex.jalaliMonth != null && ex.jalaliDay != null) {
                    JalaliDate(ex.jalaliYear, ex.jalaliMonth, ex.jalaliDay)
                } else null
            }
        )
    }
    var examTimeText by remember {
        mutableStateOf(
            initial?.exam?.timeMinutes?.let { DigitFormatter.formatTime(it, false) } ?: ""
        )
    }
    var examLocation by remember { mutableStateOf(initial?.exam?.location.orEmpty()) }
    var seatNumber by remember { mutableStateOf(initial?.exam?.seatNumber.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("smart_offering_editor_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (initial == null) "افزودن ارائه درسی" else "ویرایش ارائه درسی",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = courseName,
                        onValueChange = { courseName = it; errorMsg = null },
                        label = { Text("نام درس *") },
                        singleLine = true,
                        isError = errorMsg != null,
                        supportingText = errorMsg?.let { { Text(it) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_editor_name_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = courseCode,
                            onValueChange = { courseCode = it },
                            label = { Text("کد درس") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = creditsText,
                            onValueChange = { creditsText = it },
                            label = { Text("واحد (۱ تا ۶)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(0.8f)
                        )
                    }

                    OutlinedTextField(
                        value = prereqText,
                        onValueChange = { prereqText = it },
                        label = { Text("پیش‌نیازها (با کاما یا خط تیره جدا کنید)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = instructor,
                            onValueChange = { instructor = it },
                            label = { Text("نام استاد") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = classLocation,
                            onValueChange = { classLocation = it },
                            label = { Text("مکان کلاس") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("زمان تشکیل کلاس هفتگی", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        FilterChip(
                            selected = hasClassSession,
                            onClick = { hasClassSession = !hasClassSession },
                            label = { Text(if (hasClassSession) "ثبت زمان کلاس" else "بدون ساعت کلاس") }
                        )
                    }

                    if (hasClassSession) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            JalaliCalendar.weekDayNames.forEachIndexed { idx, dayName ->
                                FilterChip(
                                    selected = selectedDay == idx,
                                    onClick = { selectedDay = idx },
                                    label = { Text(dayName) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = startTimeText,
                                onValueChange = { startTimeText = it; errorMsg = null },
                                label = { Text("شروع (مثال 08:00)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = endTimeText,
                                onValueChange = { endTimeText = it; errorMsg = null },
                                label = { Text("پایان (مثال 10:00)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            WeekParity.entries.forEach { p ->
                                FilterChip(
                                    selected = selectedParity == p,
                                    onClick = { selectedParity = p },
                                    label = { Text(p.titleFa) }
                                )
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Text("اطلاعات امتحان (اختیاری)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                examDate?.let { JalaliCalendar.formatJalali(it, usePersianDigits) }
                                    ?: "انتخاب تاریخ امتحان"
                            )
                        }
                        if (examDate != null) {
                            IconButton(onClick = { examDate = null }) {
                                Icon(Icons.Rounded.Close, contentDescription = "پاک کردن تاریخ امتحان")
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = examTimeText,
                            onValueChange = { examTimeText = it },
                            label = { Text("ساعت امتحان (09:00)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = examLocation,
                            onValueChange = { examLocation = it },
                            label = { Text("مکان امتحان") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = seatNumber,
                        onValueChange = { seatNumber = it },
                        label = { Text("شماره صندلی") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("انصراف") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        modifier = Modifier.testTag("smart_editor_save_button"),
                        onClick = {
                            val trimmed = courseName.trim()
                            if (trimmed.isEmpty()) {
                                errorMsg = "نام درس نمی‌تواند خالی باشد"
                                return@Button
                            }
                            val credits = DigitFormatter.normalizeToEnglishDigits(creditsText)
                                .toIntOrNull()?.coerceIn(1, 6) ?: 3

                            val sessions = if (hasClassSession) {
                                val startMin = parseHhMm(startTimeText)
                                val endMin = parseHhMm(endTimeText)
                                if (startMin == null || endMin == null || endMin <= startMin) {
                                    errorMsg = "بازه ساعت کلاس معتبر نیست (مثلاً 08:00 تا 10:00)"
                                    return@Button
                                }
                                listOf(
                                    SmartSessionSpec(
                                        dayOfWeek = selectedDay,
                                        startMinutes = startMin,
                                        endMinutes = endMin,
                                        weekParity = selectedParity,
                                        location = classLocation.trim(),
                                        instructor = instructor.trim()
                                    )
                                )
                            } else emptyList()

                            val parsedExamTime = parseHhMm(examTimeText)
                            val examSpec = if (examDate != null || parsedExamTime != null || examLocation.isNotBlank() || seatNumber.isNotBlank()) {
                                SmartExamSpec(
                                    jalaliYear = examDate?.year,
                                    jalaliMonth = examDate?.month,
                                    jalaliDay = examDate?.day,
                                    timeMinutes = parsedExamTime,
                                    location = examLocation.trim(),
                                    seatNumber = seatNumber.trim()
                                )
                            } else null

                            onSave(
                                SmartCourseOffering(
                                    id = initial?.id ?: "manual_${UUID.randomUUID()}",
                                    matchedCourseId = initial?.matchedCourseId,
                                    courseCode = courseCode.trim(),
                                    courseName = trimmed,
                                    credits = credits,
                                    type = initial?.type ?: com.example.domain.model.CourseType.SPECIALIZED,
                                    recommendedTerm = initial?.recommendedTerm ?: 1,
                                    prerequisites = SmartCoursePlanner.parsePrerequisiteTokens(prereqText),
                                    sessions = sessions,
                                    exam = examSpec,
                                    instructor = instructor.trim(),
                                    sourceType = initial?.sourceType,
                                    isRequiredInPlan = initial?.isRequiredInPlan ?: false
                                )
                            )
                        }
                    ) {
                        Text("ذخیره ارائه")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initialDate = examDate,
            usePersianDigits = usePersianDigits,
            onConfirm = {
                examDate = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
fun SmartOfferingPreviewDialog(
    previewState: SmartOfferingPreviewUiState,
    usePersianDigits: Boolean,
    onToggleRow: (Int) -> Unit,
    onUpdateRow: (Int, ParsedSmartOfferingRow) -> Unit,
    onRemoveRow: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    val selectedCount = previewState.rows.count { it.isSelected && it.isValidCandidate }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .testTag("smart_import_preview_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "پیش‌نمایش و ویرایش دروس استخراج‌شده",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = previewState.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "اطلاعات استخراج‌شده از ${previewState.sourceType.titleFa} پیش از ثبت در فهرست برنامه‌ریزی قابل ویرایش هستند و مستقیم در دیتابیس ذخیره نمی‌شوند.",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(previewState.rows, key = { idx, r -> "${r.id}_$idx" }) { index, row ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Checkbox(
                                    checked = row.isSelected,
                                    onCheckedChange = { onToggleRow(index) }
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = row.courseName.ifBlank { "بدون نام" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val dayLabel = row.dayOfWeek?.let { JalaliCalendar.dayName(it) } ?: "روز نامشخص"
                                    val timeLabel = if (row.startMinutes != null && row.endMinutes != null) {
                                        "${DigitFormatter.formatTime(row.startMinutes, usePersianDigits)}-${DigitFormatter.formatTime(row.endMinutes, usePersianDigits)}"
                                    } else "ساعت نامشخص"
                                    Text(
                                        text = "${DigitFormatter.formatNumber(row.credits, usePersianDigits)} واحد • $dayLabel • $timeLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (row.hasValidExamDate) {
                                        val jTxt = JalaliCalendar.formatJalali(
                                            JalaliDate(row.jalaliYear!!, row.jalaliMonth!!, row.jalaliDay!!),
                                            usePersianDigits
                                        )
                                        val tTxt = row.examTimeMinutes?.let { " ساعت ${DigitFormatter.formatTime(it, usePersianDigits)}" }.orEmpty()
                                        Text(
                                            text = "امتحان: $jTxt$tTxt",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (!row.warningMessage.isNullOrBlank()) {
                                        Text(
                                            text = row.warningMessage,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                TerminoEditButton(
                                    onClick = { editingIndex = index },
                                    contentDescription = "ویرایش ردیف"
                                )
                                TerminoDeleteButton(
                                    onClick = { onRemoveRow(index) },
                                    contentDescription = "حذف ردیف"
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("انصراف") }
                    Button(
                        enabled = selectedCount > 0,
                        onClick = onConfirm,
                        modifier = Modifier.testTag("smart_preview_confirm_button")
                    ) {
                        Text("افزودن ${DigitFormatter.formatNumber(selectedCount, usePersianDigits)} ارائه")
                    }
                }
            }
        }
    }

    val idxToEdit = editingIndex
    if (idxToEdit != null && idxToEdit in previewState.rows.indices) {
        val row = previewState.rows[idxToEdit]
        val tempOffering = row.toSmartCourseOffering(emptyList(), previewState.sourceType)
        SmartOfferingEditorDialog(
            initial = tempOffering,
            usePersianDigits = usePersianDigits,
            onSave = { edited ->
                val s = edited.sessions.firstOrNull()
                val ex = edited.exam
                onUpdateRow(
                    idxToEdit,
                    row.copy(
                        courseCode = edited.courseCode,
                        courseName = edited.courseName,
                        credits = edited.credits,
                        dayOfWeek = s?.dayOfWeek,
                        startMinutes = s?.startMinutes,
                        endMinutes = s?.endMinutes,
                        weekParity = s?.weekParity ?: WeekParity.ALL,
                        instructor = edited.instructor,
                        classLocation = s?.location.orEmpty(),
                        jalaliYear = ex?.jalaliYear,
                        jalaliMonth = ex?.jalaliMonth,
                        jalaliDay = ex?.jalaliDay,
                        examTimeMinutes = ex?.timeMinutes,
                        examLocation = ex?.location.orEmpty(),
                        seatNumber = ex?.seatNumber.orEmpty(),
                        prerequisites = edited.prerequisites.joinToString("، "),
                        warningMessage = edited.collectMissingDataWarnings().takeIf { it.isNotEmpty() }?.joinToString(" • ")
                    )
                )
                editingIndex = null
            },
            onDismiss = { editingIndex = null }
        )
    }
}

@Composable
fun SmartPlanCompareDialog(
    planA: SmartSchedulePlan,
    planB: SmartSchedulePlan,
    usePersianDigits: Boolean,
    onSelectPlan: (SmartSchedulePlan) -> Unit,
    onDismiss: () -> Unit
) {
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
                .padding(14.dp)
                .testTag("smart_plan_compare_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "مقایسه دو پیشنهاد برنامه‌ریزی",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompareColumnCard(
                        plan = planA,
                        usePersianDigits = usePersianDigits,
                        onChoose = { onSelectPlan(planA) },
                        modifier = Modifier.weight(1f)
                    )
                    CompareColumnCard(
                        plan = planB,
                        usePersianDigits = usePersianDigits,
                        onChoose = { onSelectPlan(planB) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("بستن") }
                }
            }
        }
    }
}

@Composable
private fun CompareColumnCard(
    plan: SmartSchedulePlan,
    usePersianDigits: Boolean,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "پیشنهاد ${DigitFormatter.formatNumber(plan.rank, usePersianDigits)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text("واحد: ${DigitFormatter.formatNumber(plan.totalCredits, usePersianDigits)}", style = MaterialTheme.typography.bodySmall)
            Text("روزهای حضور: ${DigitFormatter.formatNumber(plan.attendanceDays, usePersianDigits)} روز", style = MaterialTheme.typography.bodySmall)
            Text("فاصله خالی: ${DigitFormatter.formatNumber(plan.totalIdleGapMinutes, usePersianDigits)} دقیقه", style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            plan.offerings.forEach { offer ->
                Text(
                    text = "• ${offer.courseName} (${DigitFormatter.formatNumber(offer.credits, usePersianDigits)} و)",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (plan.warnings.isNotEmpty()) {
                Text(
                    text = "هشدارها: ${DigitFormatter.formatNumber(plan.warnings.size, usePersianDigits)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Button(
                onClick = onChoose,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("انتخاب", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun SmartPlanSaveConfirmDialog(
    plan: SmartSchedulePlan,
    targetTermNumber: Int,
    replaceActiveTerm: Boolean,
    dbConflicts: List<String>,
    usePersianDigits: Boolean,
    onChangeReplaceMode: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusPassedColor)
                Text("ثبت در چارت و برنامه ترم ${DigitFormatter.formatNumber(targetTermNumber, usePersianDigits)}")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "تعداد ${DigitFormatter.formatNumber(plan.offerings.size, usePersianDigits)} درس (${DigitFormatter.formatNumber(plan.totalCredits, usePersianDigits)} واحد) برای ترم ${DigitFormatter.formatNumber(targetTermNumber, usePersianDigits)} آماده ثبت است.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RadioButton(
                        selected = !replaceActiveTerm,
                        onClick = { onChangeReplaceMode(false) }
                    )
                    Text(
                        text = "افزودن یا به‌روزرسانی در برنامه فعلی ترم",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RadioButton(
                        selected = replaceActiveTerm,
                        onClick = { onChangeReplaceMode(true) }
                    )
                    Text(
                        text = "جایگزینی با دروس «در حال اخذ» فعلی ترم ${DigitFormatter.formatNumber(targetTermNumber, usePersianDigits)}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (dbConflicts.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                Text("هشدار تداخل با برنامه موجود در دیتابیس:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                            dbConflicts.forEach { warn ->
                                Text("• $warn", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("smart_confirm_apply_button")
            ) {
                Text("ثبت نهایی")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

private fun parseHhMm(raw: String): Int? {
    val eng = DigitFormatter.normalizeToEnglishDigits(raw).trim()
    if (eng.isEmpty()) return null
    val parts = eng.split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}
