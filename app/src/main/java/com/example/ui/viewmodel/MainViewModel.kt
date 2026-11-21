package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.alarm.AlarmScheduler
import com.example.data.export.BackupExportManager
import com.example.data.repository.AcademicRepository
import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.excel.ExcelParseResult
import com.example.domain.excel.ImportSourceType
import com.example.domain.excel.ParsedExcelCourseRow
import com.example.domain.model.AppFont
import com.example.domain.model.AppSettings
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.CourseAttempt
import com.example.domain.model.CourseStatus
import com.example.domain.model.DashboardSummary
import com.example.domain.model.ExamCountdownItem
import com.example.domain.model.ExamInfo
import com.example.domain.model.ReminderSettings
import com.example.domain.model.ScheduleConflict
import com.example.domain.model.SimulationRow
import com.example.domain.model.StudentProfile
import com.example.domain.model.StudySession
import com.example.domain.model.TermInfo
import com.example.domain.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

sealed interface UiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent
    data class ShareFile(val uri: Uri, val mimeType: String, val chooserTitle: String) : UiEvent
}

data class ExcelImportUiState(
    val rows: List<ParsedExcelCourseRow>,
    val skippedHeaderOrEmptyCount: Int,
    val rejectedInvalidCount: Int,
    val detectedColumnsSummary: String,
    val sourceType: ImportSourceType = ImportSourceType.EXCEL,
    val updateExistingDuplicates: Boolean = false
)

data class MainUiState(
    val isLoading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val profiles: List<StudentProfile> = emptyList(),
    val activeProfile: StudentProfile = StudentProfile(),
    val terms: List<TermInfo> = emptyList(),
    val courses: List<Course> = emptyList(),
    val attempts: List<CourseAttempt> = emptyList(),
    val schedules: List<ClassSchedule> = emptyList(),
    val exams: List<ExamInfo> = emptyList(),
    val studySessions: List<StudySession> = emptyList(),
    val dashboardSummary: DashboardSummary? = null,
    val scheduleConflicts: List<ScheduleConflict> = emptyList(),
    val datedExams: List<ExamCountdownItem> = emptyList(),
    val undatedExams: List<ExamCountdownItem> = emptyList(),
    val simulationTable: List<SimulationRow> = emptyList(),
    val hypotheticalGrades: Map<Long, Double> = emptyMap(),
    val canScheduleExactAlarms: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: AcademicRepository,
    private val backupExportManager: BackupExportManager,
    private val alarmScheduler: AlarmScheduler
) : ViewModel() {

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val hypotheticalGradesFlow = MutableStateFlow<Map<Long, Double>>(emptyMap())
    private val unlockedFlow = MutableStateFlow(false)
    private val _excelPreviewState = MutableStateFlow<ExcelImportUiState?>(null)
    private val _excelErrorMessage = MutableStateFlow<String?>(null)
    private val _isDocumentImporting = MutableStateFlow(false)

    val isAppUnlocked: StateFlow<Boolean> = unlockedFlow
    val excelPreviewState: StateFlow<ExcelImportUiState?> = _excelPreviewState.asStateFlow()
    val excelErrorMessage: StateFlow<String?> = _excelErrorMessage.asStateFlow()
    val isDocumentImporting: StateFlow<Boolean> = _isDocumentImporting.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    private val activeProfileDataFlow = repository.settingsFlow.flatMapLatest { settings ->
        val pid = settings.activeProfileId
        combine(
            repository.observeProfile(pid),
            repository.observeTerms(pid),
            repository.observeCourses(pid),
            repository.observeAttempts(pid),
            repository.observeSchedules(pid),
            repository.observeExams(pid),
            repository.observeStudySessions(pid)
        ) { arr ->
            @Suppress("UNCHECKED_CAST")
            ProfileBundle(
                profile = arr[0] as StudentProfile?,
                terms = arr[1] as List<TermInfo>,
                courses = arr[2] as List<Course>,
                attempts = arr[3] as List<CourseAttempt>,
                schedules = arr[4] as List<ClassSchedule>,
                exams = arr[5] as List<ExamInfo>,
                studySessions = arr[6] as List<StudySession>
            )
        }
    }

    val uiState: StateFlow<MainUiState> = combine(
        repository.settingsFlow,
        repository.allProfilesFlow,
        activeProfileDataFlow,
        hypotheticalGradesFlow
    ) { settings, profiles, bundle, hypothetical ->
        val profile = bundle.profile ?: profiles.firstOrNull() ?: StudentProfile()
        val todayEpochDay = LocalDate.now().toEpochDay()
        val coursesById = bundle.courses.associateBy { it.id }
        val courseNamesById = bundle.courses.associate { it.id to it.name }

        val summary = AcademicCalculator.buildDashboardSummary(
            profile = profile,
            courses = bundle.courses,
            attempts = bundle.attempts,
            exams = bundle.exams,
            todayEpochDay = todayEpochDay
        )

        val conflicts = AcademicCalculator.detectScheduleConflicts(bundle.schedules, courseNamesById)
        val (datedExams, undatedExams) = AcademicCalculator.buildExamCountdownList(
            exams = bundle.exams,
            coursesById = coursesById,
            todayEpochDay = todayEpochDay
        )
        val simTable = AcademicCalculator.buildSimulationTable(
            courses = bundle.courses,
            personalTargetGpa = profile.personalTargetGpa,
            totalCurriculumCredits = summary.totalCurriculumCredits
        )

        MainUiState(
            isLoading = bundle.profile == null && profiles.isEmpty(),
            settings = settings,
            profiles = profiles,
            activeProfile = profile,
            terms = bundle.terms,
            courses = bundle.courses,
            attempts = bundle.attempts,
            schedules = bundle.schedules,
            exams = bundle.exams,
            studySessions = bundle.studySessions,
            dashboardSummary = summary,
            scheduleConflicts = conflicts,
            datedExams = datedExams,
            undatedExams = undatedExams,
            simulationTable = simTable,
            hypotheticalGrades = hypothetical,
            canScheduleExactAlarms = alarmScheduler.canScheduleExactAlarms()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    fun unlockApp() {
        unlockedFlow.value = true
    }

    fun emitMessage(msg: String, isError: Boolean = false) {
        viewModelScope.launch { _events.emit(UiEvent.ShowMessage(msg, isError)) }
    }

    // ==================== Course & Grade Actions ====================

    fun saveCourse(course: Course) {
        viewModelScope.launch {
            repository.saveCourse(course)
            _events.emit(UiEvent.ShowMessage("درس «${course.name}» ذخیره شد"))
        }
    }

    fun recordGrade(courseId: Long, grade: Double?, newTermNumber: Int? = null, asRetake: Boolean = false) {
        viewModelScope.launch {
            if (!AcademicCalculator.isValidGrade(grade)) {
                _events.emit(UiEvent.ShowMessage("نمره باید عددی بین ۰ تا ۲۰ باشد", isError = true))
                return@launch
            }
            repository.recordGrade(courseId, grade, newTermNumber, asRetake)
            _events.emit(
                UiEvent.ShowMessage(
                    if (grade == null) "نمره درس پاک شد" else "نمره با موفقیت ثبت شد"
                )
            )
        }
    }

    fun updateCourseStatus(courseId: Long, status: CourseStatus) {
        viewModelScope.launch {
            repository.updateCourseStatus(courseId, status)
            _events.emit(UiEvent.ShowMessage("وضعیت درس به «${status.titleFa}» تغییر یافت"))
        }
    }

    fun moveCourseToTerm(courseId: Long, termNumber: Int) {
        viewModelScope.launch {
            repository.moveCourseToTerm(courseId, termNumber)
            _events.emit(UiEvent.ShowMessage("درس به ترم $termNumber منتقل شد"))
        }
    }

    fun deleteCourse(course: Course) {
        viewModelScope.launch {
            repository.deleteCourse(course)
            _events.emit(UiEvent.ShowMessage("درس «${course.name}» حذف شد"))
        }
    }

    // ==================== Schedule & Exam Actions ====================

    fun saveSchedule(schedule: ClassSchedule) {
        viewModelScope.launch {
            repository.saveSchedule(schedule)
            _events.emit(UiEvent.ShowMessage("برنامه کلاسی ذخیره شد"))
        }
    }

    fun deleteSchedule(schedule: ClassSchedule) {
        viewModelScope.launch {
            repository.deleteSchedule(schedule)
            _events.emit(UiEvent.ShowMessage("جلسه کلاسی حذف شد"))
        }
    }

    fun saveExam(exam: ExamInfo) {
        viewModelScope.launch {
            repository.saveExam(exam)
            _events.emit(UiEvent.ShowMessage("اطلاعات امتحان ذخیره شد"))
        }
    }

    fun deleteExam(exam: ExamInfo) {
        viewModelScope.launch {
            repository.deleteExam(exam)
            _events.emit(UiEvent.ShowMessage("امتحان حذف شد"))
        }
    }

    // ==================== Study Timer ====================

    fun addStudySession(courseId: Long?, durationMinutes: Int, notes: String) {
        if (durationMinutes <= 0) return
        viewModelScope.launch {
            val pid = uiState.value.activeProfile.id
            repository.addStudySession(
                StudySession(
                    profileId = pid,
                    courseId = courseId,
                    durationMinutes = durationMinutes,
                    gregorianEpochDay = LocalDate.now().toEpochDay(),
                    notes = notes
                )
            )
            _events.emit(UiEvent.ShowMessage("زمان مطالعه ($durationMinutes دقیقه) ثبت شد"))
        }
    }

    // ==================== GPA Simulator (In-Memory Only) ====================

    fun setHypotheticalGrade(courseId: Long, grade: Double?) {
        val current = hypotheticalGradesFlow.value.toMutableMap()
        if (grade == null) {
            current.remove(courseId)
        } else if (AcademicCalculator.isValidGrade(grade)) {
            current[courseId] = grade
        }
        hypotheticalGradesFlow.value = current
    }

    fun clearHypotheticalGrades() {
        hypotheticalGradesFlow.value = emptyMap()
        emitMessage("تمامی نمرات فرضی پاک شدند")
    }

    // ==================== Profile Actions ====================

    fun updateProfile(profile: StudentProfile) {
        viewModelScope.launch {
            repository.updateProfile(profile)
            _events.emit(UiEvent.ShowMessage("مشخصات پروفایل ذخیره شد"))
        }
    }

    fun createProfile(profile: StudentProfile, seedCurriculum: Boolean) {
        viewModelScope.launch {
            repository.createNewProfile(profile, seedCurriculum)
            hypotheticalGradesFlow.value = emptyMap()
            _events.emit(UiEvent.ShowMessage("پروفایل جدید ایجاد و فعال شد"))
        }
    }

    fun switchProfile(profileId: Long) {
        viewModelScope.launch {
            repository.switchProfile(profileId)
            hypotheticalGradesFlow.value = emptyMap()
            _events.emit(UiEvent.ShowMessage("پروفایل دانشجویی تغییر یافت"))
        }
    }

    fun deleteProfile(profile: StudentProfile) {
        viewModelScope.launch {
            if (uiState.value.profiles.size <= 1) {
                _events.emit(UiEvent.ShowMessage("حداقل یک پروفایل باید باقی بماند", isError = true))
                return@launch
            }
            repository.deleteProfile(profile)
            hypotheticalGradesFlow.value = emptyMap()
            _events.emit(UiEvent.ShowMessage("پروفایل حذف شد"))
        }
    }

    // ==================== Settings Actions ====================

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setSelectedFont(font: AppFont) {
        viewModelScope.launch { repository.setSelectedFont(font) }
    }

    fun setUsePersianDigits(usePersian: Boolean) {
        viewModelScope.launch { repository.setUsePersianDigits(usePersian) }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch { repository.setFontScale(scale) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { repository.setOnboardingCompleted(true) }
    }

    fun setAppLockPin(pin: String?) {
        viewModelScope.launch {
            repository.setAppLockPin(pin)
            _events.emit(
                UiEvent.ShowMessage(
                    if (pin.isNullOrBlank()) "قفل برنامه غیرفعال شد" else "رمز عبور برنامه ذخیره شد"
                )
            )
        }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setBiometricLockEnabled(enabled) }
    }

    fun updateReminderSettings(settings: ReminderSettings) {
        viewModelScope.launch {
            repository.updateReminderSettings(settings)
            _events.emit(UiEvent.ShowMessage("تنظیمات یادآور و آلارم به‌روزرسانی شد"))
        }
    }

    // ==================== PDF / Backup / Excel ====================

    fun exportTranscriptPdf() {
        viewModelScope.launch {
            val state = uiState.value
            val uri = runCatching {
                backupExportManager.generateTranscriptPdfUri(
                    profile = state.activeProfile,
                    terms = state.terms,
                    courses = state.courses,
                    cumulativeGpa = state.dashboardSummary?.cumulativeGpa,
                    usePersianDigits = state.settings.usePersianDigits,
                    selectedFont = state.settings.selectedFont
                )
            }
            uri.onSuccess {
                _events.emit(UiEvent.ShareFile(it, "application/pdf", "اشتراک‌گذاری یا ذخیره کارنامه PDF"))
            }.onFailure {
                _events.emit(UiEvent.ShowMessage("خطا در تولید فایل PDF: ${it.localizedMessage}", isError = true))
            }
        }
    }

    fun exportJsonBackup() {
        viewModelScope.launch {
            runCatching {
                val jsonText = backupExportManager.exportJsonBackup()
                val dateTag = JalaliCalendar.formatJalali(JalaliCalendar.toJalali(LocalDate.now()), false).replace("/", "-")
                backupExportManager.writeTempExportUri("termino_backup_$dateTag.json", jsonText.toByteArray(Charsets.UTF_8))
            }.onSuccess { uri ->
                _events.emit(UiEvent.ShareFile(uri, "application/json", "ذخیره فایل پشتیبان JSON"))
            }.onFailure {
                _events.emit(UiEvent.ShowMessage("خطا در ایجاد فایل پشتیبان", isError = true))
            }
        }
    }

    fun restoreJsonBackup(rawJson: String) {
        viewModelScope.launch {
            val result = backupExportManager.restoreJsonBackup(rawJson)
            result.onSuccess { count ->
                hypotheticalGradesFlow.value = emptyMap()
                _events.emit(UiEvent.ShowMessage("بازیابی با موفقیت انجام شد ($count پروفایل)"))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage("فایل پشتیبان معتبر نیست: ${err.message}", isError = true))
            }
        }
    }

    fun exportExcelXlsx() {
        viewModelScope.launch {
            runCatching {
                val bytes = backupExportManager.buildXlsxBytes(uiState.value.courses)
                backupExportManager.writeTempExportUri("termino_courses.xlsx", bytes)
            }.onSuccess { uri ->
                _events.emit(
                    UiEvent.ShareFile(
                        uri,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "خروجی اکسل دروس"
                    )
                )
            }.onFailure {
                _events.emit(UiEvent.ShowMessage("خطا در تولید فایل اکسل", isError = true))
            }
        }
    }

    fun previewExcelXlsx(bytes: ByteArray) {
        viewModelScope.launch {
            _isDocumentImporting.value = true
            val res = withContext(Dispatchers.IO) {
                backupExportManager.parseExcelPreview(uiState.value.activeProfile.id, bytes)
            }
            _isDocumentImporting.value = false
            handleImportParseResult(res, ImportSourceType.EXCEL)
        }
    }

    fun previewPdfBytes(pdfBytes: ByteArray) {
        viewModelScope.launch {
            _isDocumentImporting.value = true
            val res = withContext(Dispatchers.IO) {
                backupExportManager.parsePdfPreview(uiState.value.activeProfile.id, pdfBytes)
            }
            _isDocumentImporting.value = false
            handleImportParseResult(res, ImportSourceType.PDF)
        }
    }

    fun previewImageUri(imageUri: Uri) {
        viewModelScope.launch {
            _isDocumentImporting.value = true
            val res = withContext(Dispatchers.IO) {
                backupExportManager.parseImagePreview(uiState.value.activeProfile.id, imageUri)
            }
            _isDocumentImporting.value = false
            handleImportParseResult(res, ImportSourceType.IMAGE)
        }
    }

    private fun handleImportParseResult(res: ExcelParseResult, sourceType: ImportSourceType) {
        when (res) {
            is ExcelParseResult.Success -> {
                _excelPreviewState.value = ExcelImportUiState(
                    rows = res.rows,
                    skippedHeaderOrEmptyCount = res.skippedHeaderOrEmptyCount,
                    rejectedInvalidCount = res.rejectedInvalidCount,
                    detectedColumnsSummary = res.detectedColumnsSummary,
                    sourceType = sourceType,
                    updateExistingDuplicates = false
                )
            }
            is ExcelParseResult.Failure -> {
                _excelErrorMessage.value = res.errorMessage
            }
        }
    }

    fun addBlankPreviewRow(newRow: ParsedExcelCourseRow) {
        val current = _excelPreviewState.value ?: return
        _excelPreviewState.value = current.copy(rows = current.rows + newRow)
    }

    fun shareWeeklyScheduleImage() {
        viewModelScope.launch {
            val state = uiState.value
            val coursesById = state.courses.associateBy { it.id }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    backupExportManager.exportWeeklyScheduleImageShareUri(
                        profile = state.activeProfile,
                        schedules = state.schedules,
                        coursesById = coursesById,
                        usePersianDigits = state.settings.usePersianDigits,
                        selectedFont = state.settings.selectedFont
                    )
                }
            }
            result.onSuccess { uri ->
                _events.emit(UiEvent.ShareFile(uri, "image/png", "اشتراک‌گذاری تصویر برنامه هفتگی"))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage("خطا در تولید تصویر برنامه هفتگی: ${err.localizedMessage}", isError = true))
            }
        }
    }

    fun saveWeeklyScheduleImageToGallery() {
        viewModelScope.launch {
            val state = uiState.value
            val coursesById = state.courses.associateBy { it.id }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    backupExportManager.saveWeeklyScheduleImageToGallery(
                        profile = state.activeProfile,
                        schedules = state.schedules,
                        coursesById = coursesById,
                        usePersianDigits = state.settings.usePersianDigits,
                        selectedFont = state.settings.selectedFont
                    )
                }
            }
            result.onSuccess { saved ->
                if (saved.savedToMediaStore) {
                    _events.emit(UiEvent.ShowMessage("تصویر برنامه هفتگی در گالری (Pictures/Termino) ذخیره شد"))
                } else {
                    _events.emit(UiEvent.ShareFile(saved.uri, "image/png", "ذخیره تصویر برنامه هفتگی"))
                }
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage("خطا در ذخیره تصویر برنامه هفتگی: ${err.localizedMessage}", isError = true))
            }
        }
    }

    fun shareExamsImage() {
        viewModelScope.launch {
            val state = uiState.value
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    backupExportManager.exportExamScheduleImageShareUri(
                        profile = state.activeProfile,
                        datedExams = state.datedExams,
                        undatedExams = state.undatedExams,
                        usePersianDigits = state.settings.usePersianDigits,
                        selectedFont = state.settings.selectedFont
                    )
                }
            }
            result.onSuccess { uri ->
                _events.emit(UiEvent.ShareFile(uri, "image/png", "اشتراک‌گذاری تصویر برنامه امتحانات"))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage("خطا در تولید تصویر امتحانات: ${err.localizedMessage}", isError = true))
            }
        }
    }

    fun saveExamsImageToGallery() {
        viewModelScope.launch {
            val state = uiState.value
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    backupExportManager.saveExamScheduleImageToGallery(
                        profile = state.activeProfile,
                        datedExams = state.datedExams,
                        undatedExams = state.undatedExams,
                        usePersianDigits = state.settings.usePersianDigits,
                        selectedFont = state.settings.selectedFont
                    )
                }
            }
            result.onSuccess { saved ->
                if (saved.savedToMediaStore) {
                    _events.emit(UiEvent.ShowMessage("تصویر برنامه امتحانات در گالری (Pictures/Termino) ذخیره شد"))
                } else {
                    _events.emit(UiEvent.ShareFile(saved.uri, "image/png", "ذخیره تصویر برنامه امتحانات"))
                }
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage("خطا در ذخیره تصویر امتحانات: ${err.localizedMessage}", isError = true))
            }
        }
    }

    fun toggleExcelRowSelected(index: Int) {
        val current = _excelPreviewState.value ?: return
        val updatedRows = current.rows.mapIndexed { idx, row ->
            if (idx == index) row.copy(isSelected = !row.isSelected) else row
        }
        _excelPreviewState.value = current.copy(rows = updatedRows)
    }

    fun updateExcelRow(index: Int, updatedRow: ParsedExcelCourseRow) {
        val current = _excelPreviewState.value ?: return
        val updatedRows = current.rows.mapIndexed { idx, row ->
            if (idx == index) updatedRow else row
        }
        _excelPreviewState.value = current.copy(rows = updatedRows)
    }

    fun removeExcelRow(index: Int) {
        val current = _excelPreviewState.value ?: return
        val updatedRows = current.rows.filterIndexed { idx, _ -> idx != index }
        if (updatedRows.isEmpty()) {
            _excelPreviewState.value = null
        } else {
            _excelPreviewState.value = current.copy(rows = updatedRows)
        }
    }

    fun setExcelUpdateDuplicates(enabled: Boolean) {
        val current = _excelPreviewState.value ?: return
        val updatedRows = current.rows.map { row ->
            if (row.isDuplicateInChart && !row.isDuplicateInFile && row.isValidForImport) {
                row.copy(isSelected = enabled)
            } else {
                row
            }
        }
        _excelPreviewState.value = current.copy(
            rows = updatedRows,
            updateExistingDuplicates = enabled
        )
    }

    fun confirmExcelImport() {
        val preview = _excelPreviewState.value ?: return
        viewModelScope.launch {
            val result = backupExportManager.commitParsedExcelCourses(
                profileId = uiState.value.activeProfile.id,
                rows = preview.rows,
                updateExistingDuplicates = preview.updateExistingDuplicates
            )
            result.onSuccess { (inserted, updated) ->
                _excelPreviewState.value = null
                val total = inserted + updated
                if (total == 0) {
                    _events.emit(UiEvent.ShowMessage("هیچ درس جدیدی برای ثبت انتخاب نشده بود", isError = true))
                } else {
                    val details = buildString {
                        if (inserted > 0) append("$inserted درس اضافه شد")
                        if (inserted > 0 && updated > 0) append(" و ")
                        if (updated > 0) append("$updated درس به‌روزرسانی شد")
                    }
                    _events.emit(UiEvent.ShowMessage("ورود ${preview.sourceType.badgeFa} با موفقیت انجام شد: $details"))
                }
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage("خطا در ذخیره دروس استخراج‌شده: ${err.message}", isError = true))
            }
        }
    }

    fun dismissExcelPreview() {
        _excelPreviewState.value = null
    }

    fun dismissExcelError() {
        _excelErrorMessage.value = null
    }

    private data class ProfileBundle(
        val profile: StudentProfile?,
        val terms: List<TermInfo>,
        val courses: List<Course>,
        val attempts: List<CourseAttempt>,
        val schedules: List<ClassSchedule>,
        val exams: List<ExamInfo>,
        val studySessions: List<StudySession>
    )
}
