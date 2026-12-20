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
import com.example.domain.model.TermCatalog
import com.example.domain.model.TermInfo
import com.example.domain.model.TermType
import com.example.domain.model.ThemeMode
import com.example.domain.planner.ConflictCheckMode
import com.example.domain.planner.ParsedSmartOfferingRow
import com.example.domain.planner.SmartCourseOffering
import com.example.domain.planner.SmartCoursePlanner
import com.example.domain.planner.SmartExamSpec
import com.example.domain.planner.SmartOfferingParseResult
import com.example.domain.planner.SmartPlanRequest
import com.example.domain.planner.SmartPlanResult
import com.example.domain.planner.SmartSchedulePlan
import com.example.domain.planner.SmartSessionSpec
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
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

data class SmartOfferingPreviewUiState(
    val rows: List<ParsedSmartOfferingRow>,
    val summary: String,
    val sourceType: ImportSourceType
)

data class SmartPlannerUiState(
    val offerings: List<SmartCourseOffering> = emptyList(),
    val minCredits: Int = 12,
    val maxCredits: Int = 20,
    val conflictMode: ConflictCheckMode = ConflictCheckMode.CLASS_AND_EXAM,
    val enforcePrerequisites: Boolean = true,
    val targetTermNumber: Int = 1,
    val planResult: SmartPlanResult? = null,
    val selectedPlanRank: Int? = null,
    val compareRanks: List<Int> = emptyList(),
    val pendingSavePlan: SmartSchedulePlan? = null,
    val pendingDbConflicts: List<String> = emptyList(),
    val pendingReplaceActiveTerm: Boolean = false,
    val isParsingFile: Boolean = false,
    val importPreview: SmartOfferingPreviewUiState? = null,
    val importError: String? = null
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
    private val _smartPlannerState = MutableStateFlow(SmartPlannerUiState())

    val isAppUnlocked: StateFlow<Boolean> = unlockedFlow
    val excelPreviewState: StateFlow<ExcelImportUiState?> = _excelPreviewState.asStateFlow()
    val excelErrorMessage: StateFlow<String?> = _excelErrorMessage.asStateFlow()
    val isDocumentImporting: StateFlow<Boolean> = _isDocumentImporting.asStateFlow()
    val smartPlannerState: StateFlow<SmartPlannerUiState> = _smartPlannerState.asStateFlow()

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
            todayEpochDay = todayEpochDay,
            terms = bundle.terms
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
            try {
                repository.saveCourse(course)
                _events.emit(UiEvent.ShowMessage("درس «${course.name}» ذخیره شد"))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _events.emit(UiEvent.ShowMessage(error.message ?: "ذخیره درس ناموفق بود", isError = true))
            }
        }
    }

    fun recordGrade(courseId: Long, grade: Double?, newTermNumber: Int? = null, asRetake: Boolean = false) {
        viewModelScope.launch {
            if (!AcademicCalculator.isValidGrade(grade)) {
                _events.emit(UiEvent.ShowMessage("نمره باید عددی بین ۰ تا ۲۰ باشد", isError = true))
                return@launch
            }
            try {
                repository.recordGrade(courseId, grade, newTermNumber, asRetake)
                _events.emit(
                    UiEvent.ShowMessage(
                        if (grade == null) "نمره درس پاک شد" else "نمره با موفقیت ثبت شد"
                    )
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _events.emit(UiEvent.ShowMessage(error.message ?: "ثبت نمره ناموفق بود", isError = true))
            }
        }
    }

    fun updateCourseStatus(courseId: Long, status: CourseStatus) {
        viewModelScope.launch {
            try {
                repository.updateCourseStatus(courseId, status)
                _events.emit(UiEvent.ShowMessage("وضعیت درس به «${status.titleFa}» تغییر یافت"))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _events.emit(UiEvent.ShowMessage(error.message ?: "تغییر وضعیت درس ناموفق بود", isError = true))
            }
        }
    }

    fun moveCourseToTerm(courseId: Long, termNumber: Int) {
        viewModelScope.launch {
            try {
                repository.moveCourseToTerm(courseId, termNumber)
                val termInfo = uiState.value.terms.firstOrNull { it.termNumber == termNumber }
                val label = TermCatalog.shortLabel(termInfo, termNumber, uiState.value.settings.usePersianDigits)
                _events.emit(UiEvent.ShowMessage("درس به $label منتقل شد"))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _events.emit(UiEvent.ShowMessage(error.message ?: "انتقال درس ناموفق بود", isError = true))
            }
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

    fun deleteCurrentProfileCurriculum() {
        val state = uiState.value
        val pid = state.activeProfile.id
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.deleteCurrentProfileCurriculum(pid)
            }
            hypotheticalGradesFlow.value = emptyMap()
            _events.emit(UiEvent.ShowMessage("چارت درسی پروفایل «${state.activeProfile.fullName}» به‌طور کامل حذف شد"))
        }
    }

    fun addExtendedTerm(termNumber: Int) {
        if (termNumber !in listOf(5, 6)) return
        val state = uiState.value
        val pid = state.activeProfile.id
        val (code, title) = when (termNumber) {
            5 -> "071" to "۰۷۱ – سنوات اضافه ۱ (کمیسیون)"
            else -> "072" to "۰۷۲ – سنوات اضافه ۲ (کمیسیون)"
        }
        viewModelScope.launch {
            try {
                repository.addTerm(
                    TermInfo(
                        profileId = pid,
                        termNumber = termNumber,
                        code = code,
                        title = title,
                        termType = TermType.EXTENDED
                    )
                )
                _events.emit(UiEvent.ShowMessage("ترم $termNumber (سنوات اضافه) افزوده شد"))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _events.emit(UiEvent.ShowMessage(error.message ?: "افزودن ترم ناموفق بود", isError = true))
            }
        }
    }

    fun addSummerTerm(afterTermNumber: Int? = null) {
        val state = uiState.value
        val pid = state.activeProfile.id
        val (nextNum, code, title) = TermCatalog.nextSummerCodeAndTitle(state.terms, afterTermNumber)
        viewModelScope.launch {
            repository.addTerm(
                TermInfo(
                    profileId = pid,
                    termNumber = nextNum,
                    code = code,
                    title = title,
                    termType = TermType.SUMMER
                )
            )
            _events.emit(UiEvent.ShowMessage("ترم تابستان ($title) افزوده شد"))
        }
    }

    fun deleteExtendedTerm(term: TermInfo) {
        if (term.termNumber <= 4) {
            emitMessage("ترم‌های پایه ۱ تا ۴ قابل حذف نیستند", isError = true)
            return
        }
        val hasCourses = uiState.value.courses.any { it.actualTerm == term.termNumber }
        if (hasCourses) {
            emitMessage("برای حذف این ترم ابتدا دروس داخل آن را حذف یا به ترم دیگر منتقل کنید", isError = true)
            return
        }
        viewModelScope.launch {
            repository.deleteTerm(term)
            _events.emit(UiEvent.ShowMessage("${TermCatalog.shortLabel(term, term.termNumber, true)} حذف شد"))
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

    fun replayOnboarding() {
        viewModelScope.launch { repository.setOnboardingCompleted(false) }
    }

    fun markSectionGuideSeen(id: String) {
        viewModelScope.launch { repository.markSectionGuideSeen(id) }
    }

    fun markOcrImportTipSeen() {
        viewModelScope.launch { repository.setOcrImportTipSeen(true) }
    }

    suspend fun verifyAppLockPin(candidatePin: String): Boolean =
        withContext(Dispatchers.IO) { repository.verifyAppLockPin(candidatePin) }

    fun setAppLockPin(pin: String?) {
        viewModelScope.launch {
            repository.setAppLockPin(pin)
            _events.emit(
                UiEvent.ShowMessage(
                    if (pin.isNullOrBlank()) "قفل برنامه غیرفعال شد" else "رمز عبور برنامه با رمزنگاری امن ذخیره شد"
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
                _events.emit(UiEvent.ShareFile(uri, "application/json", "اشتراک‌گذاری فایل پشتیبان JSON"))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage("خطا در ایجاد فایل پشتیبان: ${err.localizedMessage ?: "خطای ناشناخته"}", isError = true))
            }
        }
    }

    fun saveJsonBackupToUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                backupExportManager.saveJsonBackupToUri(uri)
            }
            result.onSuccess { info ->
                _events.emit(
                    UiEvent.ShowMessage(
                        "فایل پشتیبان با نام «${info.fileName}» در ${info.displayLocation} ذخیره شد"
                    )
                )
            }.onFailure { err ->
                _events.emit(
                    UiEvent.ShowMessage(
                        "ذخیره فایل پشتیبان ناموفق بود: ${err.localizedMessage ?: "دسترسی یا فضای ذخیره‌سازی بررسی شود"}",
                        isError = true
                    )
                )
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

    // ==================== Smart Course Selection («انتخاب واحد هوشمند») ====================

    fun syncSmartPlannerDefaultsFromProfile() {
        val state = uiState.value
        val curTerm = state.activeProfile.currentTermNumber.coerceAtLeast(1)
        val maxCred = state.activeProfile.maxCreditsLimit.coerceIn(12, 24)
        _smartPlannerState.value = _smartPlannerState.value.copy(
            targetTermNumber = curTerm,
            maxCredits = maxCred
        )
    }

    fun loadRemainingCurriculumCoursesIntoPlanner() {
        val state = uiState.value
        val existingByCourseIdSched = state.schedules.groupBy { it.courseId }
        val existingByCourseIdExam = state.exams.groupBy { it.courseId }
        val countFailed = state.activeProfile.countFailedInRemaining

        val candidates = state.courses.filter { c ->
            when (c.status) {
                CourseStatus.PASSED -> false
                CourseStatus.FAILED -> countFailed
                CourseStatus.NOT_TAKEN, CourseStatus.IN_PROGRESS -> true
            }
        }

        val currentIds = _smartPlannerState.value.offerings.mapNotNull { it.matchedCourseId }.toSet()
        val added = candidates
            .filter { it.id !in currentIds }
            .map { course ->
                val scheds = existingByCourseIdSched[course.id].orEmpty().map { s ->
                    SmartSessionSpec(
                        dayOfWeek = s.dayOfWeek,
                        startMinutes = s.startMinutes,
                        endMinutes = s.endMinutes,
                        weekParity = s.weekParity,
                        location = s.location,
                        instructor = s.instructor.ifBlank { course.professor }
                    )
                }
                val ex = existingByCourseIdExam[course.id].orEmpty().firstOrNull()?.let { e ->
                    SmartExamSpec(
                        jalaliYear = e.jalaliYear,
                        jalaliMonth = e.jalaliMonth,
                        jalaliDay = e.jalaliDay,
                        gregorianEpochDay = e.gregorianEpochDay,
                        timeMinutes = e.timeMinutes,
                        location = e.location,
                        seatNumber = e.seatNumber
                    )
                }
                SmartCourseOffering(
                    id = "course_${course.id}_${System.nanoTime()}",
                    matchedCourseId = course.id,
                    courseCode = course.courseCode,
                    courseName = course.name,
                    credits = course.credits,
                    type = course.type,
                    recommendedTerm = course.recommendedTerm,
                    prerequisites = SmartCoursePlanner.effectivePrerequisites(course),
                    sessions = scheds,
                    exam = ex,
                    instructor = course.professor,
                    sourceType = null
                )
            }

        if (added.isEmpty()) {
            emitMessage("همه دروس باقیمانده قبلاً به فهرست انتخاب واحد اضافه شده‌اند")
            return
        }

        _smartPlannerState.value = _smartPlannerState.value.copy(
            offerings = _smartPlannerState.value.offerings + added,
            planResult = null
        )
        emitMessage("${added.size} درس باقیمانده از چارت پروفایل فعلی بارگذاری شد")
    }

    fun upsertSmartOffering(offering: SmartCourseOffering) {
        val current = _smartPlannerState.value.offerings
        val idx = current.indexOfFirst { it.id == offering.id }
        val updated = if (idx >= 0) {
            current.toMutableList().apply { set(idx, offering) }
        } else {
            current + offering
        }
        _smartPlannerState.value = _smartPlannerState.value.copy(
            offerings = updated,
            planResult = null
        )
    }

    fun removeSmartOffering(offeringId: String) {
        _smartPlannerState.value = _smartPlannerState.value.copy(
            offerings = _smartPlannerState.value.offerings.filterNot { it.id == offeringId },
            planResult = null
        )
    }

    fun toggleSmartOfferingRequired(offeringId: String) {
        _smartPlannerState.value = _smartPlannerState.value.copy(
            offerings = _smartPlannerState.value.offerings.map {
                if (it.id == offeringId) it.copy(isRequiredInPlan = !it.isRequiredInPlan) else it
            },
            planResult = null
        )
    }

    fun clearSmartOfferings() {
        _smartPlannerState.value = _smartPlannerState.value.copy(
            offerings = emptyList(),
            planResult = null,
            selectedPlanRank = null,
            compareRanks = emptyList()
        )
    }

    fun setSmartMinCredits(value: Int) {
        val minV = value.coerceIn(1, 24)
        val cur = _smartPlannerState.value
        _smartPlannerState.value = cur.copy(
            minCredits = minV,
            maxCredits = cur.maxCredits.coerceAtLeast(minV),
            planResult = null
        )
    }

    fun setSmartMaxCredits(value: Int) {
        val maxV = value.coerceIn(1, 24)
        val cur = _smartPlannerState.value
        _smartPlannerState.value = cur.copy(
            maxCredits = maxV,
            minCredits = cur.minCredits.coerceAtMost(maxV),
            planResult = null
        )
    }

    fun setSmartConflictMode(mode: ConflictCheckMode) {
        _smartPlannerState.value = _smartPlannerState.value.copy(conflictMode = mode, planResult = null)
    }

    fun setSmartEnforcePrerequisites(enabled: Boolean) {
        _smartPlannerState.value = _smartPlannerState.value.copy(enforcePrerequisites = enabled, planResult = null)
    }

    fun setSmartTargetTerm(termNumber: Int) {
        _smartPlannerState.value = _smartPlannerState.value.copy(targetTermNumber = termNumber.coerceAtLeast(1))
    }

    fun importSmartOfferingsExcel(bytes: ByteArray) {
        viewModelScope.launch {
            _smartPlannerState.value = _smartPlannerState.value.copy(isParsingFile = true, importError = null)
            val result = withContext(Dispatchers.IO) { backupExportManager.parseSmartOfferingsExcel(bytes) }
            handleSmartImportResult(result, ImportSourceType.EXCEL)
        }
    }

    fun importSmartOfferingsPdf(pdfBytes: ByteArray) {
        viewModelScope.launch {
            _smartPlannerState.value = _smartPlannerState.value.copy(isParsingFile = true, importError = null)
            val result = withContext(Dispatchers.IO) { backupExportManager.parseSmartOfferingsPdf(pdfBytes) }
            handleSmartImportResult(result, ImportSourceType.PDF)
        }
    }

    fun importSmartOfferingsImage(imageUri: Uri) {
        viewModelScope.launch {
            _smartPlannerState.value = _smartPlannerState.value.copy(isParsingFile = true, importError = null)
            val result = withContext(Dispatchers.IO) { backupExportManager.parseSmartOfferingsImage(imageUri) }
            handleSmartImportResult(result, ImportSourceType.IMAGE)
        }
    }

    private fun handleSmartImportResult(res: SmartOfferingParseResult, sourceType: ImportSourceType) {
        when (res) {
            is SmartOfferingParseResult.Success -> {
                _smartPlannerState.value = _smartPlannerState.value.copy(
                    isParsingFile = false,
                    importPreview = SmartOfferingPreviewUiState(
                        rows = res.rows,
                        summary = res.summary,
                        sourceType = sourceType
                    )
                )
            }
            is SmartOfferingParseResult.Failure -> {
                _smartPlannerState.value = _smartPlannerState.value.copy(
                    isParsingFile = false,
                    importError = res.errorMessage
                )
            }
        }
    }

    fun toggleSmartPreviewRow(index: Int) {
        val prev = _smartPlannerState.value.importPreview ?: return
        val updated = prev.rows.mapIndexed { i, r -> if (i == index) r.copy(isSelected = !r.isSelected) else r }
        _smartPlannerState.value = _smartPlannerState.value.copy(importPreview = prev.copy(rows = updated))
    }

    fun updateSmartPreviewRow(index: Int, updatedRow: ParsedSmartOfferingRow) {
        val prev = _smartPlannerState.value.importPreview ?: return
        val updated = prev.rows.mapIndexed { i, r -> if (i == index) updatedRow else r }
        _smartPlannerState.value = _smartPlannerState.value.copy(importPreview = prev.copy(rows = updated))
    }

    fun removeSmartPreviewRow(index: Int) {
        val prev = _smartPlannerState.value.importPreview ?: return
        val updated = prev.rows.filterIndexed { i, _ -> i != index }
        _smartPlannerState.value = _smartPlannerState.value.copy(
            importPreview = if (updated.isEmpty()) null else prev.copy(rows = updated)
        )
    }

    fun confirmSmartPreviewImport() {
        val prev = _smartPlannerState.value.importPreview ?: return
        val existingCourses = uiState.value.courses
        val newOfferings = prev.rows
            .filter { it.isSelected && it.isValidCandidate }
            .map { it.toSmartCourseOffering(existingCourses, prev.sourceType) }

        if (newOfferings.isEmpty()) {
            emitMessage("هیچ ارائه معتبری برای افزودن انتخاب نشده بود", isError = true)
            return
        }
        _smartPlannerState.value = _smartPlannerState.value.copy(
            offerings = _smartPlannerState.value.offerings + newOfferings,
            importPreview = null,
            planResult = null
        )
        emitMessage("${newOfferings.size} ارائه درسی به فهرست انتخاب واحد اضافه شد")
    }

    fun dismissSmartPreview() {
        _smartPlannerState.value = _smartPlannerState.value.copy(importPreview = null)
    }

    fun dismissSmartImportError() {
        _smartPlannerState.value = _smartPlannerState.value.copy(importError = null)
    }

    fun generateSmartPlans() {
        val state = uiState.value
        val planner = _smartPlannerState.value
        val result = SmartCoursePlanner.generatePlans(
            SmartPlanRequest(
                candidates = planner.offerings,
                minCredits = planner.minCredits,
                maxCredits = planner.maxCredits,
                mode = planner.conflictMode,
                passedCourses = state.courses,
                enforcePrerequisites = planner.enforcePrerequisites
            )
        )
        val firstRank = (result as? SmartPlanResult.Success)?.plans?.firstOrNull()?.rank
        _smartPlannerState.value = planner.copy(
            planResult = result,
            selectedPlanRank = firstRank,
            compareRanks = emptyList()
        )
    }

    fun selectSmartPlan(rank: Int) {
        _smartPlannerState.value = _smartPlannerState.value.copy(selectedPlanRank = rank)
    }

    fun toggleComparePlanRank(rank: Int) {
        val current = _smartPlannerState.value.compareRanks
        val next = when {
            rank in current -> current.filterNot { it == rank }
            current.size >= 2 -> listOf(current.last(), rank)
            else -> current + rank
        }
        _smartPlannerState.value = _smartPlannerState.value.copy(compareRanks = next)
    }

    fun requestSaveSmartPlan(plan: SmartSchedulePlan, replaceActiveTerm: Boolean) {
        val state = uiState.value
        val targetTerm = _smartPlannerState.value.targetTermNumber
        val conflicts = SmartCoursePlanner.checkConflictsWithExistingDb(
            plan = plan,
            existingCourses = state.courses,
            existingSchedules = state.schedules,
            existingExams = state.exams,
            replaceActiveTermSchedules = replaceActiveTerm,
            activeTermNumber = targetTerm
        )
        _smartPlannerState.value = _smartPlannerState.value.copy(
            pendingSavePlan = plan,
            pendingDbConflicts = conflicts,
            pendingReplaceActiveTerm = replaceActiveTerm
        )
    }

    fun updatePendingReplaceMode(replaceActiveTerm: Boolean) {
        val plan = _smartPlannerState.value.pendingSavePlan ?: return
        val state = uiState.value
        val targetTerm = _smartPlannerState.value.targetTermNumber
        val conflicts = SmartCoursePlanner.checkConflictsWithExistingDb(
            plan = plan,
            existingCourses = state.courses,
            existingSchedules = state.schedules,
            existingExams = state.exams,
            replaceActiveTermSchedules = replaceActiveTerm,
            activeTermNumber = targetTerm
        )
        _smartPlannerState.value = _smartPlannerState.value.copy(
            pendingReplaceActiveTerm = replaceActiveTerm,
            pendingDbConflicts = conflicts
        )
    }

    fun confirmApplySmartPlan() {
        val planner = _smartPlannerState.value
        val plan = planner.pendingSavePlan ?: return
        val profileId = uiState.value.activeProfile.id
        viewModelScope.launch {
            try {
                val count = repository.applySmartCoursePlan(
                    profileId = profileId,
                    offerings = plan.offerings,
                    targetTermNumber = planner.targetTermNumber,
                    replaceActiveTermInProgress = planner.pendingReplaceActiveTerm
                )
                _smartPlannerState.value = _smartPlannerState.value.copy(
                    pendingSavePlan = null,
                    pendingDbConflicts = emptyList()
                )
                _events.emit(
                    UiEvent.ShowMessage(
                        "انتخاب واحد هوشمند با موفقیت ثبت شد ($count درس در ترم ${planner.targetTermNumber})"
                    )
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _events.emit(UiEvent.ShowMessage(error.message ?: "ثبت انتخاب واحد ناموفق بود", isError = true))
            }
        }
    }

    fun dismissPendingSavePlan() {
        _smartPlannerState.value = _smartPlannerState.value.copy(
            pendingSavePlan = null,
            pendingDbConflicts = emptyList()
        )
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
