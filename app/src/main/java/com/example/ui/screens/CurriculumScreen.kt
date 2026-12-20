package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.WbSunny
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
import androidx.compose.material3.ScrollableTabRow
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
import com.example.domain.model.TermCatalog
import com.example.domain.model.TermInfo
import com.example.domain.model.TermProgressPolicy
import com.example.domain.model.TermType
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.CourseEditorDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradeEntryDialog
import com.example.ui.components.StatusBadge
import com.example.ui.components.TerminoAddActionButton
import com.example.ui.components.TerminoAddFab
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
    onAddExtendedTerm: (Int) -> Unit = {},
    onAddSummerTerm: (Int?) -> Unit = {},
    onDeleteExtendedTerm: (TermInfo) -> Unit = {},
    onDismissOcrTip: () -> Unit = {},
    onShowMessage: (String, Boolean) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val usePersian = state.settings.usePersianDigits

    val sortedTerms = remember(state.terms, state.courses, state.activeProfile.id, state.activeProfile.currentTermNumber, usePersian) {
        val existingByNum = state.terms.associateBy { it.termNumber }
        val neededNumbers = ((1..4) + state.terms.map { it.termNumber } + state.courses.map { it.actualTerm } + state.activeProfile.currentTermNumber)
            .filter { it >= 1 }
            .distinct()
        val combined = neededNumbers.map { num ->
            existingByNum[num] ?: TermInfo(
                profileId = state.activeProfile.id,
                termNumber = num,
                code = when (num) {
                    5 -> "071"
                    6 -> "072"
                    in 7..20 -> "063"
                    else -> "$num"
                },
                title = TermCatalog.shortLabel(null, num, usePersian),
                termType = when (num) {
                    5, 6 -> TermType.EXTENDED
                    in 7..20 -> TermType.SUMMER
                    else -> TermType.REGULAR
                }
            )
        }
        TermCatalog.sortTerms(combined)
    }

    val initialIdx = sortedTerms.indexOfFirst { it.termNumber == state.activeProfile.currentTermNumber }
        .let { if (it >= 0) it else 0 }
    val pagerState = rememberPagerState(
        initialPage = initialIdx.coerceIn(0, (sortedTerms.size - 1).coerceAtLeast(0)),
        pageCount = { sortedTerms.size.coerceAtLeast(1) }
    )
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf<CourseType?>(null) }
    var filterStatus by remember { mutableStateOf<CourseStatus?>(null) }
    var sortOption by remember { mutableStateOf(CourseSortOption.DEFAULT) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showImportMenu by remember { mutableStateOf(false) }
    var showTermMenu by remember { mutableStateOf(false) }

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
            TerminoAddFab(
                onClick = { showAddCourseDialog = true },
                contentDescription = "افزودن درس",
                modifier = Modifier.testTag("add_course_fab")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val activePage = pagerState.currentPage.coerceIn(0, (sortedTerms.size - 1).coerceAtLeast(0))
            if (sortedTerms.size <= 4) {
                TabRow(selectedTabIndex = activePage) {
                    sortedTerms.forEachIndexed { idx, termInfo ->
                        val termCodeText = DigitFormatter.formatDigits(termInfo.code, usePersian)
                        Tab(
                            selected = activePage == idx,
                            onClick = { scope.launch { pagerState.animateScrollToPage(idx) } },
                            text = {
                                Text(
                                    "${TermCatalog.shortLabel(termInfo, termInfo.termNumber, usePersian)} ($termCodeText)",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }
            } else {
                ScrollableTabRow(selectedTabIndex = activePage, edgePadding = 8.dp) {
                    sortedTerms.forEachIndexed { idx, termInfo ->
                        val termCodeText = DigitFormatter.formatDigits(termInfo.code, usePersian)
                        Tab(
                            selected = activePage == idx,
                            onClick = { scope.launch { pagerState.animateScrollToPage(idx) } },
                            text = {
                                Text(
                                    "${TermCatalog.shortLabel(termInfo, termInfo.termNumber, usePersian)} ($termCodeText)",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }
            }

            if (!state.settings.ocrImportTipSeen) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("curriculum_ocr_tip_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "نکته: با دکمه «ورود» می‌توانید چارت را از اکسل، PDF یا عکس (OCR) بخوانید و قبل از ثبت نهایی ویرایش کنید.",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissOcrTip,
                            modifier = Modifier.size(28.dp).testTag("dismiss_ocr_tip_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "بستن راهنما", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Search, Term Manager, Import & Sort Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("جستجو...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Box {
                        TerminoAddActionButton(
                            label = "ترم",
                            onClick = { showTermMenu = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("curriculum_term_manage_button")
                        )
                        DropdownMenu(expanded = showTermMenu, onDismissRequest = { showTermMenu = false }) {
                            val hasTerm5 = sortedTerms.any { it.termNumber == 5 }
                            val hasTerm6 = sortedTerms.any { it.termNumber == 6 }
                            val canAddTerm5 = TermProgressPolicy.canAddExtendedTerm(5, state.courses)
                            val canAddTerm6 = TermProgressPolicy.canAddExtendedTerm(6, state.courses)
                            if (!hasTerm5) {
                                DropdownMenuItem(
                                    text = { Text("افزودن ترم ۵ (سنوات اضافه ۱)") },
                                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                    enabled = canAddTerm5,
                                    onClick = {
                                        showTermMenu = false
                                        onAddExtendedTerm(5)
                                    }
                                )
                            }
                            if (!hasTerm6) {
                                DropdownMenuItem(
                                    text = { Text("افزودن ترم ۶ (سنوات اضافه ۲)") },
                                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                    enabled = canAddTerm6,
                                    onClick = {
                                        showTermMenu = false
                                        onAddExtendedTerm(6)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("افزودن ترم تابستان") },
                                leadingIcon = { Icon(Icons.Rounded.WbSunny, contentDescription = null) },
                                onClick = {
                                    showTermMenu = false
                                    val currentTerm = sortedTerms.getOrNull(activePage)?.termNumber
                                    onAddSummerTerm(currentTerm)
                                }
                            )
                            val activeTerm = sortedTerms.getOrNull(activePage)
                            if (activeTerm != null && activeTerm.termNumber > 4 && activeTerm.id > 0L) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "حذف ${TermCatalog.shortLabel(activeTerm, activeTerm.termNumber, usePersian)}",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    },
                                    onClick = {
                                        showTermMenu = false
                                        onDeleteExtendedTerm(activeTerm)
                                    }
                                )
                            }
                        }
                    }
                    Box {
                        OutlinedButton(
                            onClick = { showImportMenu = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("curriculum_smart_import_button")
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("ورود", style = MaterialTheme.typography.labelMedium)
                        }
                        DropdownMenu(expanded = showImportMenu, onDismissRequest = { showImportMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("ورود از فایل اکسل (XLSX)") },
                                leadingIcon = { Icon(Icons.Rounded.TableChart, contentDescription = null) },
                                onClick = {
                                    showImportMenu = false
                                    onDismissOcrTip()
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
                                    onDismissOcrTip()
                                    pdfPicker.launch(arrayOf("application/pdf"))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("ورود از تصویر / عکس (OCR)") },
                                leadingIcon = { Icon(Icons.Rounded.ImageSearch, contentDescription = null) },
                                onClick = {
                                    showImportMenu = false
                                    onDismissOcrTip()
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
                val activeTermInfo = sortedTerms.getOrNull(page)
                val termNum = activeTermInfo?.termNumber ?: (page + 1)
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
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (activeTermInfo != null && activeTermInfo.termType != TermType.REGULAR) {
                                    Text(
                                        text = "${activeTermInfo.termType.badgeFa} • ${DigitFormatter.formatDigits(activeTermInfo.title, usePersian)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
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
                                availableTerms = sortedTerms,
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
        val currentTermNum = sortedTerms.getOrNull(pagerState.currentPage)?.termNumber ?: 1
        CourseEditorDialog(
            initialCourse = null,
            profileId = state.activeProfile.id,
            defaultTerm = currentTermNum,
            usePersianDigits = usePersian,
            availableTerms = sortedTerms,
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
            availableTerms = sortedTerms,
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
    availableTerms: List<TermInfo>,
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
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
                            availableTerms.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text("انتقال به ${TermCatalog.shortLabel(t, t.termNumber, usePersian)}") },
                                    onClick = { showMoveMenu = false; onMoveTerm(t.termNumber) }
                                )
                            }
                            if (availableTerms.none { it.termNumber == 5 }) {
                                DropdownMenuItem(
                                    text = { Text("انتقال به ترم ۵ (سنوات)") },
                                    onClick = { showMoveMenu = false; onMoveTerm(5) }
                                )
                            }
                            if (availableTerms.none { it.termNumber == 6 }) {
                                DropdownMenuItem(
                                    text = { Text("انتقال به ترم ۶ (سنوات)") },
                                    onClick = { showMoveMenu = false; onMoveTerm(6) }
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
