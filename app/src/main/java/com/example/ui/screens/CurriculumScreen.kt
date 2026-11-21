package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.calendar.JalaliDate
import com.example.domain.model.Course
import com.example.domain.model.CourseAttempt
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.ExamInfo
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.CourseEditorDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradeEntryDialog
import com.example.ui.components.StatusBadge
import com.example.ui.theme.gpaTierColor
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.launch

private enum class CourseSortOption(val label: String) {
    DEFAULT("پیش‌فرض"),
    NAME("نام درس"),
    CREDITS_DESC("بیشترین واحد"),
    GRADE_DESC("بالاترین نمره")
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun CurriculumScreen(
    state: MainUiState,
    onSaveCourse: (Course) -> Unit,
    onDeleteCourse: (Course) -> Unit,
    onRecordGrade: (Long, Double?, Int?, Boolean) -> Unit,
    onUpdateStatus: (Long, CourseStatus) -> Unit,
    onMoveTerm: (Long, Int) -> Unit,
    onImportExcelXlsx: (ByteArray) -> Unit = {},
    onImportPdf: (ByteArray) -> Unit = {},
    onImportImage: (Uri) -> Unit = {},
    onShowMessage: (String, Boolean) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val usePersian = state.settings.usePersianDigits
    val pagerState = rememberPagerState(
        initialPage = (state.activeProfile.currentTermNumber - 1).coerceIn(0, 3),
        pageCount = { 4 }
    )
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf<CourseType?>(null) }
    var filterStatus by remember { mutableStateOf<CourseStatus?>(null) }
    var sortOption by remember { mutableStateOf(CourseSortOption.DEFAULT) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showImportMenu by remember { mutableStateOf(false) }

    val xlsxPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes != null) onImportExcelXlsx(bytes) else onShowMessage("خواندن فایل اکسل ناموفق بود", true)
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes != null) onImportPdf(bytes) else onShowMessage("خواندن فایل PDF ناموفق بود", true)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) onImportImage(uri)
    }

    var gradeDialogCourse by remember { mutableStateOf<Course?>(null) }
    var editingCourse by remember { mutableStateOf<Course?>(null) }
    var showAddCourseDialog by remember { mutableStateOf(false) }
    var deletingCourse by remember { mutableStateOf<Course?>(null) }
    var historyCourse by remember { mutableStateOf<Course?>(null) }

    val examsByCourse = remember(state.exams) { state.exams.associateBy { it.courseId } }
    val attemptsByCourse = remember(state.attempts) { state.attempts.groupBy { it.courseId } }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddCourseDialog = true },
                modifier = Modifier.testTag("add_course_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "افزودن درس")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = pagerState.currentPage) {
                (1..4).forEachIndexed { idx, termNum ->
                    val termLabel = state.terms.firstOrNull { it.termNumber == termNum }?.code ?: "$termNum"
                    Tab(
                        selected = pagerState.currentPage == idx,
                        onClick = { scope.launch { pagerState.animateScrollToPage(idx) } },
                        text = {
                            Text(
                                "ترم ${DigitFormatter.formatNumber(termNum, usePersian)} (${DigitFormatter.formatDigits(termLabel, usePersian)})",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    )
                }
            }

            // Search & Filter Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("جستجوی درس یا کد...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Box {
                        OutlinedButton(
                            onClick = { showImportMenu = true },
                            modifier = Modifier.testTag("curriculum_smart_import_button")
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ورود", style = MaterialTheme.typography.labelMedium)
                        }
                        DropdownMenu(expanded = showImportMenu, onDismissRequest = { showImportMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("ورود از فایل اکسل (XLSX)") },
                                leadingIcon = { Icon(Icons.Rounded.TableChart, contentDescription = null) },
                                onClick = {
                                    showImportMenu = false
                                    xlsxPicker.launch(
                                        arrayOf(
                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                            "*/*"
                                        )
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("ورود از فایل PDF") },
                                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null) },
                                onClick = {
                                    showImportMenu = false
                                    pdfPicker.launch(arrayOf("application/pdf"))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("ورود از تصویر / عکس (OCR)") },
                                leadingIcon = { Icon(Icons.Rounded.ImageSearch, contentDescription = null) },
                                onClick = {
                                    showImportMenu = false
                                    imagePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                        }
                    }
                    Box {
                        OutlinedButton(onClick = { showSortMenu = true }) {
                            Text(sortOption.label, style = MaterialTheme.typography.labelMedium)
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            CourseSortOption.entries.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt.label) },
                                    onClick = {
                                        sortOption = opt
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CourseType.entries.forEach { t ->
                        FilterChip(
                            selected = filterType == t,
                            onClick = { filterType = if (filterType == t) null else t },
                            label = { Text(t.titleFa, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    CourseStatus.entries.forEach { st ->
                        FilterChip(
                            selected = filterStatus == st,
                            onClick = { filterStatus = if (filterStatus == st) null else st },
                            label = { Text(st.titleFa, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val termNum = page + 1
                val termStats = AcademicCalculator.calculateTermStats(termNum, state.courses)
                val filteredCourses = remember(state.courses, termNum, searchQuery, filterType, filterStatus, sortOption) {
                    val base = state.courses.filter { c ->
                        c.actualTerm == termNum &&
                            (searchQuery.isBlank() || c.name.contains(searchQuery, ignoreCase = true) || c.courseCode.contains(searchQuery, ignoreCase = true)) &&
                            (filterType == null || c.type == filterType) &&
                            (filterStatus == null || c.status == filterStatus)
                    }
                    when (sortOption) {
                        CourseSortOption.DEFAULT -> base
                        CourseSortOption.NAME -> base.sortedBy { it.name }
                        CourseSortOption.CREDITS_DESC -> base.sortedByDescending { it.credits }
                        CourseSortOption.GRADE_DESC -> base.sortedByDescending { it.grade ?: -1.0 }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 84.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "جمع واحد ترم: ${DigitFormatter.formatNumber(termStats.totalCredits, usePersian)} واحد",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "معدل ترم: ${DigitFormatter.formatGpa(termStats.gpa, usePersian)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (filteredCourses.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Search,
                                title = "درسی یافت نشد",
                                subtitle = "فیلترها را تغییر دهید یا با دکمه + درس جدید اضافه کنید."
                            )
                        }
                    } else {
                        items(filteredCourses, key = { it.id }) { course ->
                            CourseRowCard(
                                course = course,
                                exam = examsByCourse[course.id],
                                attempts = attemptsByCourse[course.id].orEmpty(),
                                usePersian = usePersian,
                                onGradeClick = { gradeDialogCourse = course },
                                onEditClick = { editingCourse = course },
                                onDeleteClick = { deletingCourse = course },
                                onChangeStatus = { onUpdateStatus(course.id, it) },
                                onMoveTerm = { onMoveTerm(course.id, it) },
                                onShowHistory = { historyCourse = course }
                            )
                        }
                    }
                }
            }
        }
    }

    gradeDialogCourse?.let { course ->
        GradeEntryDialog(
            course = course,
            usePersianDigits = usePersian,
            onSave = { grade, asRetake ->
                onRecordGrade(course.id, grade, course.actualTerm, asRetake)
                gradeDialogCourse = null
            },
            onDismiss = { gradeDialogCourse = null }
        )
    }

    if (showAddCourseDialog) {
        CourseEditorDialog(
            initialCourse = null,
            profileId = state.activeProfile.id,
            defaultTerm = pagerState.currentPage + 1,
            usePersianDigits = usePersian,
            onSave = {
                onSaveCourse(it)
                showAddCourseDialog = false
            },
            onDismiss = { showAddCourseDialog = false }
        )
    }

    editingCourse?.let { course ->
        CourseEditorDialog(
            initialCourse = course,
            profileId = state.activeProfile.id,
            defaultTerm = course.actualTerm,
            usePersianDigits = usePersian,
            onSave = {
                onSaveCourse(it)
                editingCourse = null
            },
            onDismiss = { editingCourse = null }
        )
    }

    deletingCourse?.let { course ->
        ConfirmDeleteDialog(
            title = "حذف درس",
            message = "آیا از حذف درس «${course.name}» اطمینان دارید؟ برنامه کلاسی و امتحان مرتبط نیز حذف خواهند شد.",
            onConfirm = {
                onDeleteCourse(course)
                deletingCourse = null
            },
            onDismiss = { deletingCourse = null }
        )
    }

    historyCourse?.let { course ->
        val list = attemptsByCourse[course.id].orEmpty()
        AlertDialog(
            onDismissRequest = { historyCourse = null },
            title = { Text("سوابق اخذ درس: ${course.name}") },
            text = {
                if (list.isEmpty()) {
                    Text("هنوز سابقه‌ای ثبت نشده است.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        list.forEach { a ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("دفعه ${DigitFormatter.formatNumber(a.attemptNumber, usePersian)} (ترم ${DigitFormatter.formatNumber(a.termNumber, usePersian)})")
                                Text(
                                    "${DigitFormatter.formatGpa(a.grade, usePersian)} • ${a.status.titleFa}",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { historyCourse = null }) { Text("بستن") }
            }
        )
    }
}

@Composable
private fun CourseRowCard(
    course: Course,
    exam: ExamInfo?,
    attempts: List<CourseAttempt>,
    usePersian: Boolean,
    onGradeClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onChangeStatus: (CourseStatus) -> Unit,
    onMoveTerm: (Int) -> Unit,
    onShowHistory: () -> Unit
) {
    var showMoreMenu by remember { mutableStateOf(false) }
    var showMoveMenu by remember { mutableStateOf(false) }
    var showStatusMenu by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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
                    Text(
                        text = course.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val codePart = if (course.courseCode.isNotBlank()) "کد ${DigitFormatter.formatDigits(course.courseCode, usePersian)} • " else ""
                    Text(
                        text = "$codePart${course.type.titleFa} • ${DigitFormatter.formatNumber(course.credits, usePersian)} واحد",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (course.professor.isNotBlank()) {
                        Text(
                            text = "استاد: ${course.professor}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (course.grade != null) {
                        Surface(
                            color = gpaTierColor(course.grade).copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            onClick = onGradeClick
                        ) {
                            Text(
                                text = DigitFormatter.formatGpa(course.grade, usePersian),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = gpaTierColor(course.grade),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "گزینه‌های درس")
                        }
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("ثبت / ویرایش نمره") },
                                leadingIcon = { Icon(Icons.Rounded.Grade, contentDescription = null) },
                                onClick = { showMoreMenu = false; onGradeClick() }
                            )
                            DropdownMenuItem(
                                text = { Text("تغییر وضعیت") },
                                onClick = { showMoreMenu = false; showStatusMenu = true }
                            )
                            DropdownMenuItem(
                                text = { Text("انتقال به ترم دیگر") },
                                leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
                                onClick = { showMoreMenu = false; showMoveMenu = true }
                            )
                            DropdownMenuItem(
                                text = { Text("ویرایش مشخصات") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = { showMoreMenu = false; onEditClick() }
                            )
                            if (attempts.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("سوابق اخذ (${DigitFormatter.formatNumber(attempts.size, usePersian)})") },
                                    leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                                    onClick = { showMoreMenu = false; onShowHistory() }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("حذف درس", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { showMoreMenu = false; onDeleteClick() }
                            )
                        }

                        DropdownMenu(expanded = showStatusMenu, onDismissRequest = { showStatusMenu = false }) {
                            CourseStatus.entries.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text(st.titleFa) },
                                    onClick = { showStatusMenu = false; onChangeStatus(st) }
                                )
                            }
                        }

                        DropdownMenu(expanded = showMoveMenu, onDismissRequest = { showMoveMenu = false }) {
                            (1..4).forEach { termNum ->
                                DropdownMenuItem(
                                    text = { Text("انتقال به ترم ${DigitFormatter.formatNumber(termNum, usePersian)}") },
                                    onClick = { showMoveMenu = false; onMoveTerm(termNum) }
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(course.status)
                    if (exam != null && exam.hasDate) {
                        val jDate = JalaliDate(exam.jalaliYear!!, exam.jalaliMonth!!, exam.jalaliDay!!)
                        Text(
                            text = "امتحان: ${JalaliCalendar.formatJalali(jDate, usePersian)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onGradeClick) {
                    Text(if (course.grade == null) "ثبت نمره" else "تغییر نمره")
                }
            }
        }
    }
}
