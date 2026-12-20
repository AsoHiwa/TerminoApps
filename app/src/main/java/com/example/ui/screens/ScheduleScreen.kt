package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.WeekParity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.components.TerminoAddFab
import com.example.ui.components.TerminoDeleteButton
import com.example.ui.components.TerminoEditButton
import com.example.ui.components.TerminoSwitch
import com.example.ui.viewmodel.MainUiState
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    state: MainUiState,
    onSaveSchedule: (ClassSchedule) -> Unit,
    onDeleteSchedule: (ClassSchedule) -> Unit,
    onShareScheduleImage: () -> Unit = {},
    onSaveScheduleImageToGallery: () -> Unit = {}
) {
    val usePersian = state.settings.usePersianDigits
    val todayDayIdx = remember { JalaliCalendar.toIranianDayIndex(LocalDate.now().dayOfWeek) }
    var selectedDayFilter by remember { mutableStateOf<Int?>(null) } // null = کل هفته, -1 = امروز, 6 = جمعه
    var selectedWeekParity by remember { mutableStateOf(WeekParity.ALL) }
    var includeFridayInWeek by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<ClassSchedule?>(null) }
    var deletingSchedule by remember { mutableStateOf<ClassSchedule?>(null) }

    val coursesById = remember(state.courses) { state.courses.associateBy { it.id } }
    val hasFridayClasses = remember(state.schedules) { state.schedules.any { it.dayOfWeek == 6 } }

    val activeFilterCount = (if (selectedWeekParity != WeekParity.ALL) 1 else 0) +
        (if (includeFridayInWeek || selectedDayFilter == 6) 1 else 0)

    val visibleSchedules = remember(
        state.schedules,
        selectedDayFilter,
        selectedWeekParity,
        includeFridayInWeek,
        todayDayIdx
    ) {
        state.schedules.filter { s ->
            val dayOk = when (selectedDayFilter) {
                null -> includeFridayInWeek || s.dayOfWeek != 6
                -1 -> if (s.specificEpochDay != null) {
                    s.specificEpochDay == LocalDate.now().toEpochDay()
                } else {
                    s.dayOfWeek == todayDayIdx
                }
                else -> s.dayOfWeek == selectedDayFilter
            }
            val parityOk = selectedWeekParity == WeekParity.ALL ||
                s.specificEpochDay != null ||
                s.weekParity == WeekParity.ALL ||
                s.weekParity == selectedWeekParity
            dayOk && parityOk
        }
    }

    val groupedByDay = remember(visibleSchedules) {
        visibleSchedules.groupBy { it.dayOfWeek }.toSortedMap()
    }

    Scaffold(
        floatingActionButton = {
            TerminoAddFab(
                onClick = { showAddDialog = true },
                contentDescription = "افزودن جلسه کلاسی",
                modifier = Modifier.testTag("add_schedule_fab")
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
            // Conflict Warning Banner
            if (state.scheduleConflicts.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    "تداخل در برنامه کلاسی شناسایی شد!",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            state.scheduleConflicts.forEach { conflict ->
                                Text(
                                    "• ${JalaliCalendar.dayName(conflict.dayOfWeek)}: «${conflict.firstCourseName}» و «${conflict.secondCourseName}» هم‌پوشانی زمانی دارند.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }

            // Day Filter Row (Saturday..Thursday ONLY; Friday moved to Filters) + Filters Button
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.testTag("schedule_day_strip")
                    ) {
                        item {
                            FilterChip(
                                selected = selectedDayFilter == null,
                                onClick = { selectedDayFilter = null },
                                label = { Text("کل هفته") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedDayFilter == -1,
                                onClick = { selectedDayFilter = -1 },
                                label = { Text("امروز (${JalaliCalendar.dayName(todayDayIdx)})") }
                            )
                        }
                        items((0..5).toList()) { dayIdx ->
                            FilterChip(
                                selected = selectedDayFilter == dayIdx,
                                onClick = { selectedDayFilter = dayIdx },
                                label = { Text(JalaliCalendar.dayName(dayIdx)) },
                                modifier = Modifier.testTag("day_chip_$dayIdx")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showFilterSheet = true },
                                border = BorderStroke(
                                    1.dp,
                                    if (activeFilterCount > 0) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("schedule_filters_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (activeFilterCount > 0) {
                                            Badge {
                                                Text(DigitFormatter.formatNumber(activeFilterCount, usePersian))
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.Tune,
                                        contentDescription = "فیلترها",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("فیلترها")
                            }

                            if (selectedDayFilter == 6) {
                                FilterChip(
                                    selected = true,
                                    onClick = { selectedDayFilter = null },
                                    label = { Text("فقط جمعه ✕") }
                                )
                            } else if (selectedWeekParity != WeekParity.ALL) {
                                FilterChip(
                                    selected = true,
                                    onClick = { selectedWeekParity = WeekParity.ALL },
                                    label = { Text("${selectedWeekParity.titleFa} ✕") }
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (hasFridayClasses && !includeFridayInWeek && selectedDayFilter == null) {
                                TextButton(onClick = { showFilterSheet = true }) {
                                    Text("جمعه در فیلترها")
                                }
                            }
                            Box {
                                OutlinedButton(
                                    onClick = { showExportMenu = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("schedule_export_image_button")
                                ) {
                                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("خروجی تصویر")
                                }
                                DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("اشتراک‌گذاری تصویر برنامه") },
                                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                        onClick = {
                                            showExportMenu = false
                                            onShareScheduleImage()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("ذخیره تصویر در گالری") },
                                        leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                        onClick = {
                                            showExportMenu = false
                                            onSaveScheduleImageToGallery()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (groupedByDay.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Schedule,
                        title = "کلاسی برای نمایش وجود ندارد",
                        subtitle = "برای این روز یا هفته کلاسی ثبت نشده است. برای مشاهده روز جمعه یا هفته زوج/فرد از «فیلترها» استفاده کنید یا با دکمه + کلاس جدید اضافه کنید."
                    )
                }
            } else {
                groupedByDay.forEach { (dayIdx, daySchedules) ->
                    item(key = "day_header_$dayIdx") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text(
                                text = JalaliCalendar.dayName(dayIdx),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (dayIdx == todayDayIdx) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "امروز",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    items(daySchedules, key = { it.id }) { sched ->
                        val course = coursesById[sched.courseId]
                        val hasConflict = state.scheduleConflicts.any { it.first.id == sched.id || it.second.id == sched.id }
                        ScheduleCard(
                            schedule = sched,
                            courseName = course?.name ?: "درس حذف‌شده",
                            hasConflict = hasConflict,
                            usePersian = usePersian,
                            onEdit = { editingSchedule = sched },
                            onDelete = { deletingSchedule = sched }
                        )
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        val filterSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = filterSheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "فیلترهای برنامه هفتگی",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("نوع هفته", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WeekParity.entries.forEach { parity ->
                            FilterChip(
                                selected = selectedWeekParity == parity,
                                onClick = { selectedWeekParity = parity },
                                label = { Text(parity.titleFa) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("برنامه‌های روز جمعه", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { includeFridayInWeek = !includeFridayInWeek },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "نمایش روز جمعه در نمای کل هفته",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        TerminoSwitch(
                            checked = includeFridayInWeek,
                            onCheckedChange = { includeFridayInWeek = it },
                            modifier = Modifier.testTag("filter_include_friday_switch")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedDayFilter == 6,
                            onClick = {
                                selectedDayFilter = if (selectedDayFilter == 6) null else 6
                                showFilterSheet = false
                            },
                            label = { Text("مشاهده فقط روز جمعه") },
                            modifier = Modifier.testTag("filter_friday_chip")
                        )
                        if (activeFilterCount > 0 || selectedDayFilter != null) {
                            TextButton(
                                onClick = {
                                    selectedWeekParity = WeekParity.ALL
                                    includeFridayInWeek = false
                                    if (selectedDayFilter == 6) selectedDayFilter = null
                                    showFilterSheet = false
                                }
                            ) {
                                Text("بازنشانی فیلترها")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showAddDialog) {
        ScheduleEditorDialog(
            initial = null,
            profileId = state.activeProfile.id,
            courses = state.courses,
            usePersian = usePersian,
            onSave = { onSaveSchedule(it); showAddDialog = false },
            onDismiss = { showAddDialog = false }
        )
    }

    editingSchedule?.let { sched ->
        ScheduleEditorDialog(
            initial = sched,
            profileId = state.activeProfile.id,
            courses = state.courses,
            usePersian = usePersian,
            onSave = { onSaveSchedule(it); editingSchedule = null },
            onDismiss = { editingSchedule = null }
        )
    }

    deletingSchedule?.let { sched ->
        ConfirmDeleteDialog(
            title = "حذف جلسه کلاسی",
            message = "آیا از حذف این جلسه کلاسی اطمینان دارید؟",
            onConfirm = { onDeleteSchedule(sched); deletingSchedule = null },
            onDismiss = { deletingSchedule = null }
        )
    }
}

@Composable
private fun ScheduleCard(
    schedule: ClassSchedule,
    courseName: String,
    hasConflict: Boolean,
    usePersian: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (hasConflict) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            1.dp,
            if (hasConflict) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "${DigitFormatter.formatTime(schedule.startMinutes, usePersian)} تا ${DigitFormatter.formatTime(schedule.endMinutes, usePersian)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (schedule.weekParity != WeekParity.ALL) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = schedule.weekParity.titleFa,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(courseName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                schedule.specificEpochDay?.let { epochDay ->
                    val date = JalaliCalendar.toJalali(LocalDate.ofEpochDay(epochDay))
                    Text(
                        "کلاس جبرانی • ${JalaliCalendar.formatJalaliWithMonthName(date, usePersian)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (schedule.location.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.width(14.dp))
                            Text(schedule.location, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (schedule.instructor.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.width(14.dp))
                            Text(schedule.instructor, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TerminoEditButton(onClick = onEdit, contentDescription = "ویرایش کلاس")
                TerminoDeleteButton(onClick = onDelete, contentDescription = "حذف کلاس")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ScheduleEditorDialog(
    initial: ClassSchedule?,
    profileId: Long,
    courses: List<Course>,
    usePersian: Boolean,
    onSave: (ClassSchedule) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCourseId by remember { mutableStateOf(initial?.courseId ?: courses.firstOrNull()?.id ?: 0L) }
    var courseDropdownExpanded by remember { mutableStateOf(false) }
    var dayOfWeek by remember { mutableIntStateOf(initial?.dayOfWeek ?: 0) }
    var startHour by remember { mutableIntStateOf((initial?.startMinutes ?: 480) / 60) }
    var startMin by remember { mutableIntStateOf((initial?.startMinutes ?: 480) % 60) }
    var endHour by remember { mutableIntStateOf((initial?.endMinutes ?: 600) / 60) }
    var endMin by remember { mutableIntStateOf((initial?.endMinutes ?: 600) % 60) }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var instructor by remember {
        mutableStateOf(
            initial?.instructor ?: courses.firstOrNull { it.id == selectedCourseId }?.professor ?: ""
        )
    }
    var weekParity by remember { mutableStateOf(initial?.weekParity ?: WeekParity.ALL) }
    var isOneOff by remember(initial) { mutableStateOf(initial?.isOneOff == true) }
    var selectedJalaliDate by remember(initial) {
        mutableStateOf(
            initial?.specificEpochDay?.let { JalaliCalendar.toJalali(LocalDate.ofEpochDay(it)) }
                ?: JalaliCalendar.toJalali(LocalDate.now())
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "افزودن کلاس" else "ویرایش کلاس") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = courseDropdownExpanded,
                    onExpandedChange = { courseDropdownExpanded = it }
                ) {
                    val selectedName = courses.firstOrNull { it.id == selectedCourseId }?.name ?: "انتخاب درس"
                    OutlinedTextField(
                        value = selectedName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("درس") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = courseDropdownExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = courseDropdownExpanded,
                        onDismissRequest = { courseDropdownExpanded = false }
                    ) {
                        courses.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.name) },
                                onClick = {
                                    selectedCourseId = c.id
                                    if (instructor.isBlank()) instructor = c.professor
                                    courseDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("کلاس جبرانیِ یک‌روزه", style = MaterialTheme.typography.labelLarge)
                    TerminoSwitch(checked = isOneOff, onCheckedChange = { isOneOff = it })
                }
                if (isOneOff) {
                    OutlinedButton(onClick = { showDatePicker = true }) {
                        Text(
                            "تاریخ: ${JalaliCalendar.formatJalaliWithMonthName(selectedJalaliDate, usePersian)}"
                        )
                    }
                } else {
                    Text("روز هفته", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (0..6).forEach { idx ->
                            FilterChip(
                                selected = dayOfWeek == idx,
                                onClick = { dayOfWeek = idx },
                                label = { Text(JalaliCalendar.dayName(idx), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                TimeAdjustRow("ساعت شروع", startHour, startMin, usePersian) { h, m ->
                    startHour = h; startMin = m; errorMsg = null
                }
                TimeAdjustRow("ساعت پایان", endHour, endMin, usePersian) { h, m ->
                    endHour = h; endMin = m; errorMsg = null
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("مکان / شماره کلاس") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = instructor,
                    onValueChange = { instructor = it },
                    label = { Text("نام استاد") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!isOneOff) {
                    Text("وضعیت هفته", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WeekParity.entries.forEach { p ->
                            FilterChip(
                                selected = weekParity == p,
                                onClick = { weekParity = p },
                                label = { Text(p.titleFa) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val startTotal = startHour * 60 + startMin
                    val endTotal = endHour * 60 + endMin
                    if (selectedCourseId == 0L) {
                        errorMsg = "درسی انتخاب نشده است"
                        return@Button
                    }
                    if (endTotal <= startTotal) {
                        errorMsg = "ساعت پایان باید بعد از ساعت شروع باشد"
                        return@Button
                    }
                    val selectedGregorian = JalaliCalendar.toGregorian(selectedJalaliDate)
                    val selectedDay = if (isOneOff) {
                        JalaliCalendar.toIranianDayIndex(selectedGregorian.dayOfWeek)
                    } else {
                        dayOfWeek
                    }
                    onSave(
                        (initial ?: ClassSchedule(
                            profileId = profileId,
                            courseId = selectedCourseId,
                            dayOfWeek = selectedDay,
                            startMinutes = startTotal,
                            endMinutes = endTotal
                        )).copy(
                            courseId = selectedCourseId,
                            dayOfWeek = selectedDay,
                            startMinutes = startTotal,
                            endMinutes = endTotal,
                            location = location.trim(),
                            instructor = instructor.trim(),
                            weekParity = if (isOneOff) WeekParity.ALL else weekParity,
                            specificEpochDay = if (isOneOff) selectedGregorian.toEpochDay() else null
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
            initialDate = selectedJalaliDate,
            usePersianDigits = usePersian,
            onConfirm = {
                selectedJalaliDate = it
                dayOfWeek = JalaliCalendar.toIranianDayIndex(
                    JalaliCalendar.toGregorian(it).dayOfWeek
                )
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
private fun TimeAdjustRow(
    label: String,
    hour: Int,
    minute: Int,
    usePersian: Boolean,
    onChange: (Int, Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(onClick = {
                val total = (hour * 60 + minute - 15).coerceAtLeast(6 * 60)
                onChange(total / 60, total % 60)
            }) { Text("-۱۵") }
            Text(
                text = DigitFormatter.formatTime(hour * 60 + minute, usePersian),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            OutlinedButton(onClick = {
                val total = (hour * 60 + minute + 15).coerceAtMost(22 * 60)
                onChange(total / 60, total % 60)
            }) { Text("+۱۵") }
        }
    }
}
