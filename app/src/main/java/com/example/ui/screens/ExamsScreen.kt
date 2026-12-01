package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.calendar.JalaliDate
import com.example.domain.model.Course
import com.example.domain.model.ExamCountdownItem
import com.example.domain.model.ExamInfo
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.components.TerminoAddFab
import com.example.ui.components.TerminoDeleteButton
import com.example.ui.components.TerminoEditButton
import com.example.ui.components.TerminoSwitch
import com.example.ui.theme.StatusPassedColor
import com.example.ui.viewmodel.MainUiState

@Composable
fun ExamsScreen(
    state: MainUiState,
    onSaveExam: (ExamInfo) -> Unit,
    onDeleteExam: (ExamInfo) -> Unit,
    onShareExamsImage: () -> Unit = {},
    onSaveExamsImageToGallery: () -> Unit = {}
) {
    val usePersian = state.settings.usePersianDigits
    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ExamCountdownItem?>(null) }
    var deletingExam by remember { mutableStateOf<ExamInfo?>(null) }
    var showExportMenu by remember { mutableStateOf(false) }

    val hasDenseExams = remember(state.datedExams) {
        state.datedExams.any { it.daysGapFromPrevious != null && it.daysGapFromPrevious <= 1L }
    }

    Scaffold(
        floatingActionButton = {
            TerminoAddFab(
                onClick = { showAddDialog = true },
                contentDescription = "افزودن امتحان",
                modifier = Modifier.testTag("add_exam_fab")
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (hasDenseExams) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "هشدار امتحانات فشرده: برخی امتحانات با فاصله ۱ روز یا کمتر از هم برنامه‌ریزی شده‌اند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (state.datedExams.isNotEmpty() || state.undatedExams.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${DigitFormatter.formatNumber(state.datedExams.size + state.undatedExams.size, usePersian)} امتحان ثبت‌شده",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box {
                            OutlinedButton(
                                onClick = { showExportMenu = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("exams_export_image_button")
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("خروجی تصویر")
                            }
                            DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("اشتراک‌گذاری تصویر امتحانات") },
                                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                    onClick = {
                                        showExportMenu = false
                                        onShareExamsImage()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("ذخیره تصویر در گالری") },
                                    leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                    onClick = {
                                        showExportMenu = false
                                        onSaveExamsImageToGallery()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (state.datedExams.isEmpty() && state.undatedExams.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Rounded.EventNote,
                        title = "امتحانی ثبت نشده است",
                        subtitle = "برای ثبت تاریخ، ساعت و شماره صندلی امتحانات، دکمه + را بزنید."
                    )
                }
            }

            if (state.datedExams.isNotEmpty()) {
                item {
                    Text(
                        "امتحانات دارای تاریخ (به ترتیب زمانی)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(state.datedExams, key = { it.exam.id }) { item ->
                    ExamCard(
                        item = item,
                        usePersian = usePersian,
                        onEdit = { editingItem = item },
                        onDelete = { deletingExam = item.exam }
                    )
                }
            }

            if (state.undatedExams.isNotEmpty()) {
                item {
                    Text(
                        "امتحانات بدون تاریخ (تاریخ اعلام‌نشده)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(state.undatedExams, key = { it.exam.id }) { item ->
                    ExamCard(
                        item = item,
                        usePersian = usePersian,
                        onEdit = { editingItem = item },
                        onDelete = { deletingExam = item.exam }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        ExamEditorDialog(
            initial = null,
            profileId = state.activeProfile.id,
            courses = state.courses,
            usePersian = usePersian,
            onSave = { onSaveExam(it); showAddDialog = false },
            onDismiss = { showAddDialog = false }
        )
    }

    editingItem?.let { item ->
        ExamEditorDialog(
            initial = item.exam,
            profileId = state.activeProfile.id,
            courses = state.courses,
            usePersian = usePersian,
            onSave = { onSaveExam(it); editingItem = null },
            onDismiss = { editingItem = null }
        )
    }

    deletingExam?.let { exam ->
        ConfirmDeleteDialog(
            title = "حذف امتحان",
            message = "آیا از حذف این امتحان و لغو یادآورهای آن اطمینان دارید؟",
            onConfirm = { onDeleteExam(exam); deletingExam = null },
            onDismiss = { deletingExam = null }
        )
    }
}

@Composable
private fun ExamCard(
    item: ExamCountdownItem,
    usePersian: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val exam = item.exam
    val isDense = item.daysGapFromPrevious != null && item.daysGapFromPrevious <= 1L

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isDense) 1.25.dp else 1.dp,
            color = if (isDense) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.50f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
            }
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.course.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (exam.hasDate) {
                        val jDate = JalaliDate(exam.jalaliYear!!, exam.jalaliMonth!!, exam.jalaliDay!!)
                        val dateStr = JalaliCalendar.formatJalaliWithMonthName(jDate, usePersian)
                        val timeStr = exam.timeMinutes?.let { DigitFormatter.formatTime(it, usePersian) } ?: "اعلام‌نشده"
                        Text(
                            text = "تاریخ: $dateStr • ساعت $timeStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "تاریخ امتحان هنوز اعلام نشده است",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (exam.hasDate && item.daysRemaining != null) {
                        val badgeText = when {
                            item.daysRemaining < 0 -> "برگزار شده"
                            item.daysRemaining == 0L -> "امروز"
                            item.daysRemaining == 1L -> "فردا"
                            else -> "${DigitFormatter.formatNumber(item.daysRemaining.toInt(), usePersian)} روز مانده"
                        }
                        val badgeColor = if (item.isPast) MaterialTheme.colorScheme.outline else StatusPassedColor
                        Surface(
                            color = badgeColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    TerminoEditButton(onClick = onEdit, contentDescription = "ویرایش امتحان")
                    TerminoDeleteButton(onClick = onDelete, contentDescription = "حذف امتحان")
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (exam.seatNumber.isNotBlank()) {
                    Text(
                        "صندلی: ${DigitFormatter.formatDigits(exam.seatNumber, usePersian)}",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                if (exam.location.isNotBlank()) {
                    Text("مکان: ${exam.location}", style = MaterialTheme.typography.labelMedium)
                }
                if (item.daysGapFromPrevious != null) {
                    Text(
                        text = "فاصله از امتحان قبلی: ${DigitFormatter.formatNumber(item.daysGapFromPrevious.toInt(), usePersian)} روز",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDense) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (exam.notes.isNotBlank()) {
                Text(
                    text = "یادداشت: ${exam.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExamEditorDialog(
    initial: ExamInfo?,
    profileId: Long,
    courses: List<Course>,
    usePersian: Boolean,
    onSave: (ExamInfo) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCourseId by remember { mutableStateOf(initial?.courseId ?: courses.firstOrNull()?.id ?: 0L) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var hasDate by remember { mutableStateOf(initial?.hasDate ?: true) }
    var jalaliDate by remember {
        mutableStateOf(
            if (initial?.jalaliYear != null && initial.jalaliMonth != null && initial.jalaliDay != null) {
                JalaliDate(initial.jalaliYear, initial.jalaliMonth, initial.jalaliDay)
            } else {
                JalaliDate(1405, 10, 20)
            }
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var timeHour by remember { mutableIntStateOf((initial?.timeMinutes ?: (10 * 60 + 30)) / 60) }
    var timeMin by remember { mutableIntStateOf((initial?.timeMinutes ?: (10 * 60 + 30)) % 60) }
    var seatNumber by remember { mutableStateOf(initial?.seatNumber ?: "") }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "افزودن امتحان" else "ویرایش اطلاعات امتحان") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = { dropdownExpanded = it }
                ) {
                    val selectedName = courses.firstOrNull { it.id == selectedCourseId }?.name ?: "انتخاب درس"
                    OutlinedTextField(
                        value = selectedName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("درس") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        courses.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.name) },
                                onClick = { selectedCourseId = c.id; dropdownExpanded = false }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { hasDate = !hasDate },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("تاریخ امتحان مشخص است", style = MaterialTheme.typography.bodyMedium)
                    TerminoSwitch(checked = hasDate, onCheckedChange = { hasDate = it })
                }

                if (hasDate) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("تاریخ: ${JalaliCalendar.formatJalali(jalaliDate, usePersian)}")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ساعت امتحان:", style = MaterialTheme.typography.labelLarge)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = {
                                val t = (timeHour * 60 + timeMin - 30).coerceAtLeast(7 * 60)
                                timeHour = t / 60; timeMin = t % 60
                            }) { Text("-۳۰") }
                            Text(
                                DigitFormatter.formatTime(timeHour * 60 + timeMin, usePersian),
                                modifier = Modifier.padding(horizontal = 8.dp),
                                style = MaterialTheme.typography.titleMedium
                            )
                            OutlinedButton(onClick = {
                                val t = (timeHour * 60 + timeMin + 30).coerceAtMost(20 * 60)
                                timeHour = t / 60; timeMin = t % 60
                            }) { Text("+۳۰") }
                        }
                    }
                }

                OutlinedTextField(
                    value = seatNumber,
                    onValueChange = { seatNumber = it },
                    label = { Text("شماره صندلی") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("محل برگزاری امتحان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("یادداشت امتحان (منابع، نکات...)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val epochDay = if (hasDate) JalaliCalendar.toGregorian(jalaliDate).toEpochDay() else null
                    onSave(
                        (initial ?: ExamInfo(
                            profileId = profileId,
                            courseId = selectedCourseId
                        )).copy(
                            courseId = selectedCourseId,
                            jalaliYear = if (hasDate) jalaliDate.year else null,
                            jalaliMonth = if (hasDate) jalaliDate.month else null,
                            jalaliDay = if (hasDate) jalaliDate.day else null,
                            gregorianEpochDay = epochDay,
                            timeMinutes = if (hasDate) timeHour * 60 + timeMin else null,
                            seatNumber = seatNumber.trim(),
                            location = location.trim(),
                            notes = notes.trim()
                        )
                    )
                }
            ) { Text("ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initialDate = jalaliDate,
            usePersianDigits = usePersian,
            onConfirm = { jalaliDate = it; showDatePicker = false },
            onDismiss = { showDatePicker = false }
        )
    }
}
