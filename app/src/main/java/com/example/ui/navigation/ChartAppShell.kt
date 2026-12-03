package com.example.ui.navigation

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.ProfileSwitcherSheet
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.CurriculumScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExcelErrorDialog
import com.example.ui.screens.ExcelImportPreviewDialog
import com.example.ui.screens.ExamsScreen
import com.example.ui.screens.GpaSimulatorScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.RemainingCoursesScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SectionGuideCatalog
import com.example.ui.screens.SectionGuideDialog
import com.example.ui.screens.SectionGuidesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartCourseSelectionScreen
import com.example.ui.screens.SplashOverlay
import com.example.ui.screens.StudyTimerScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.screens.TranscriptScreen
import com.example.ui.theme.ChartTahsiliTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.UiEvent
import kotlinx.serialization.Serializable

@Serializable data object DashboardRoute
@Serializable data object CurriculumRoute
@Serializable data object ScheduleRoute
@Serializable data object ExamsRoute
@Serializable data object ToolsHubRoute
@Serializable data object RemainingRoute
@Serializable data object TranscriptRoute
@Serializable data object SimulatorRoute
@Serializable data object StudyTimerRoute
@Serializable data object SettingsRoute
@Serializable data object GuidesRoute
@Serializable data object AboutRoute
@Serializable data object SmartCourseSelectionRoute

private data class TopLevelDestination(
    val route: Any,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private val topLevelDestinations = listOf(
    TopLevelDestination(DashboardRoute, "داشبورد", Icons.Rounded.Dashboard, "nav_dashboard"),
    TopLevelDestination(CurriculumRoute, "چارت درسی", Icons.Rounded.School, "nav_curriculum"),
    TopLevelDestination(ScheduleRoute, "برنامه", Icons.Rounded.CalendarMonth, "nav_schedule"),
    TopLevelDestination(ExamsRoute, "امتحانات", Icons.AutoMirrored.Rounded.EventNote, "nav_exams"),
    TopLevelDestination(ToolsHubRoute, "ابزارها", Icons.Rounded.GridView, "nav_tools")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartAppShell(
    viewModel: MainViewModel,
    deepLinkTarget: String? = null,
    onDeepLinkConsumed: () -> Unit = {},
    onRequestBiometric: (onSuccess: () -> Unit) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isUnlocked by viewModel.isAppUnlocked.collectAsStateWithLifecycle()
    val excelPreviewState by viewModel.excelPreviewState.collectAsStateWithLifecycle()
    val excelErrorMessage by viewModel.excelErrorMessage.collectAsStateWithLifecycle()
    val isDocumentImporting by viewModel.isDocumentImporting.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var splashDone by remember { mutableStateOf(false) }
    var showProfilesSheet by remember { mutableStateOf(false) }
    var selectedGuideId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.ShareFile -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = event.mimeType
                        putExtra(Intent.EXTRA_STREAM, event.uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, event.chooserTitle))
                }
            }
        }
    }

    ChartTahsiliTheme(
        themeMode = state.settings.themeMode,
        selectedFont = state.settings.selectedFont,
        fontScale = state.settings.fontScale
    ) {
        if (!splashDone) {
            SplashOverlay(onFinished = { splashDone = true })
            return@ChartTahsiliTheme
        }

        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@ChartTahsiliTheme
        }

        if (state.settings.hasAppLockPin && !isUnlocked) {
            AppLockScreen(
                pinLength = state.settings.appLockPinLength,
                biometricEnabled = state.settings.biometricLockEnabled,
                usePersianDigits = state.settings.usePersianDigits,
                onRequestBiometric = { onRequestBiometric { viewModel.unlockApp() } },
                onVerifyPin = viewModel::verifyAppLockPin,
                onUnlocked = { viewModel.unlockApp() }
            )
            return@ChartTahsiliTheme
        }

        if (!state.settings.onboardingCompleted) {
            OnboardingScreen(onComplete = { viewModel.completeOnboarding() })
            return@ChartTahsiliTheme
        }

        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination

        val isTopLevel = currentDestination == null || topLevelDestinations.any { dest ->
            currentDestination.hasRoute(dest.route::class)
        }

        val screenTitle = when {
            currentDestination?.hasRoute(DashboardRoute::class) == true -> "ترمینو • داشبورد"
            currentDestination?.hasRoute(CurriculumRoute::class) == true -> "چارت درسی"
            currentDestination?.hasRoute(ScheduleRoute::class) == true -> "برنامه هفتگی"
            currentDestination?.hasRoute(ExamsRoute::class) == true -> "امتحانات"
            currentDestination?.hasRoute(ToolsHubRoute::class) == true -> "ابزارها و امکانات"
            currentDestination?.hasRoute(RemainingRoute::class) == true -> "دروس باقیمانده"
            currentDestination?.hasRoute(TranscriptRoute::class) == true -> "کارنامه تحصیلی"
            currentDestination?.hasRoute(SimulatorRoute::class) == true -> "شبیه‌ساز معدل و هدف"
            currentDestination?.hasRoute(StudyTimerRoute::class) == true -> "تایمر مطالعه"
            currentDestination?.hasRoute(SettingsRoute::class) == true -> "تنظیمات"
            currentDestination?.hasRoute(GuidesRoute::class) == true -> "راهنمای بخش‌های برنامه"
            currentDestination?.hasRoute(AboutRoute::class) == true -> "درباره ترمینو و سازنده"
            currentDestination?.hasRoute(SmartCourseSelectionRoute::class) == true -> "انتخاب واحد هوشمند"
            else -> "ترمینو (Termino)"
        }
        val activeGuideId = when {
            currentDestination?.hasRoute(DashboardRoute::class) == true -> "dashboard"
            currentDestination?.hasRoute(CurriculumRoute::class) == true -> "curriculum"
            currentDestination?.hasRoute(ScheduleRoute::class) == true -> "schedule"
            currentDestination?.hasRoute(ExamsRoute::class) == true -> "exams"
            currentDestination?.hasRoute(ToolsHubRoute::class) == true -> "tools"
            currentDestination?.hasRoute(RemainingRoute::class) == true -> "remaining"
            currentDestination?.hasRoute(TranscriptRoute::class) == true -> "transcript"
            currentDestination?.hasRoute(SimulatorRoute::class) == true -> "simulator"
            currentDestination?.hasRoute(StudyTimerRoute::class) == true -> "study_timer"
            currentDestination?.hasRoute(SettingsRoute::class) == true -> "settings"
            currentDestination?.hasRoute(SmartCourseSelectionRoute::class) == true -> "smart_selection"
            else -> null
        }

        val screenWidthDp = LocalConfiguration.current.screenWidthDp
        val useRail = screenWidthDp >= 600

        fun navigateTopLevel(route: Any) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        LaunchedEffect(deepLinkTarget, splashDone, state.isLoading, state.settings.onboardingCompleted, isUnlocked) {
            if (!deepLinkTarget.isNullOrBlank()) {
                when (deepLinkTarget) {
                    com.example.MainActivity.NAV_TARGET_DASHBOARD -> navigateTopLevel(DashboardRoute)
                    com.example.MainActivity.NAV_TARGET_EXAMS -> navigateTopLevel(ExamsRoute)
                    com.example.MainActivity.NAV_TARGET_SCHEDULE -> navigateTopLevel(ScheduleRoute)
                }
                onDeepLinkConsumed()
            }
        }

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (currentDestination?.hasRoute(DashboardRoute::class) == true) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_termino_logo),
                                    contentDescription = "ترمینو",
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                            Text(screenTitle, fontWeight = FontWeight.Bold)
                        }
                    },
                    navigationIcon = {
                        if (!isTopLevel) {
                            IconButton(onClick = { navController.navigateUp() }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "بازگشت")
                            }
                        }
                    },
                    actions = {
                        if (activeGuideId != null) {
                            IconButton(
                                onClick = {
                                    selectedGuideId = activeGuideId
                                    viewModel.markSectionGuideSeen(activeGuideId)
                                },
                                modifier = Modifier.testTag("open_current_section_guide")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = "راهنمای این بخش")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (!useRail && isTopLevel) {
                    val navContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                    val navItemColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        )
                        NavigationBar(
                            containerColor = navContainerColor,
                            tonalElevation = 2.dp
                        ) {
                            topLevelDestinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = {
                                        Text(
                                            dest.label,
                                            maxLines = 1,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = navItemColors,
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && isTopLevel) {
                    val railColors = NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hasRoute(dest.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = {
                                    Text(
                                        dest.label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = railColors,
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = DashboardRoute,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<DashboardRoute> {
                        DashboardScreen(
                            state = state,
                            onOpenProfiles = { showProfilesSheet = true },
                            onNavigateToTranscript = { navController.navigate(TranscriptRoute) },
                            onNavigateToSimulator = { navController.navigate(SimulatorRoute) },
                            onNavigateToRemaining = { navController.navigate(RemainingRoute) },
                            onNavigateToExams = { navigateTopLevel(ExamsRoute) },
                            onNavigateToSchedule = { navigateTopLevel(ScheduleRoute) },
                            onNavigateToStudyTimer = { navController.navigate(StudyTimerRoute) },
                            onNavigateToSmartCourseSelection = { navController.navigate(SmartCourseSelectionRoute) }
                        )
                    }
                    composable<CurriculumRoute> {
                        CurriculumScreen(
                            state = state,
                            onSaveCourse = viewModel::saveCourse,
                            onDeleteCourse = viewModel::deleteCourse,
                            onRecordGrade = viewModel::recordGrade,
                            onUpdateStatus = viewModel::updateCourseStatus,
                            onMoveTerm = viewModel::moveCourseToTerm,
                            onImportExcelXlsx = viewModel::previewExcelXlsx,
                            onImportPdf = viewModel::previewPdfBytes,
                            onImportImage = viewModel::previewImageUri,
                            onAddExtendedTerm = viewModel::addExtendedTerm,
                            onAddSummerTerm = viewModel::addSummerTerm,
                            onDeleteExtendedTerm = viewModel::deleteExtendedTerm,
                            onDismissOcrTip = viewModel::markOcrImportTipSeen,
                            onShowMessage = viewModel::emitMessage
                        )
                    }
                    composable<ScheduleRoute> {
                        ScheduleScreen(
                            state = state,
                            onSaveSchedule = viewModel::saveSchedule,
                            onDeleteSchedule = viewModel::deleteSchedule,
                            onShareScheduleImage = viewModel::shareWeeklyScheduleImage,
                            onSaveScheduleImageToGallery = viewModel::saveWeeklyScheduleImageToGallery
                        )
                    }
                    composable<ExamsRoute> {
                        ExamsScreen(
                            state = state,
                            onSaveExam = viewModel::saveExam,
                            onDeleteExam = viewModel::deleteExam,
                            onShareExamsImage = viewModel::shareExamsImage,
                            onSaveExamsImageToGallery = viewModel::saveExamsImageToGallery
                        )
                    }
                    composable<ToolsHubRoute> {
                        ToolsHubScreen(
                            onOpenRemaining = { navController.navigate(RemainingRoute) },
                            onOpenTranscript = { navController.navigate(TranscriptRoute) },
                            onOpenSimulator = { navController.navigate(SimulatorRoute) },
                            onOpenStudyTimer = { navController.navigate(StudyTimerRoute) },
                            onOpenProfiles = { showProfilesSheet = true },
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                            onOpenAbout = { navController.navigate(AboutRoute) },
                            onOpenSmartCourseSelection = { navController.navigate(SmartCourseSelectionRoute) }
                        )
                    }
                    composable<RemainingRoute> {
                        RemainingCoursesScreen(state = state)
                    }
                    composable<TranscriptRoute> {
                        TranscriptScreen(
                            state = state,
                            onExportPdf = viewModel::exportTranscriptPdf
                        )
                    }
                    composable<SimulatorRoute> {
                        GpaSimulatorScreen(
                            state = state,
                            onSetHypotheticalGrade = viewModel::setHypotheticalGrade,
                            onClearHypotheticalGrades = viewModel::clearHypotheticalGrades
                        )
                    }
                    composable<StudyTimerRoute> {
                        StudyTimerScreen(
                            state = state,
                            onSaveStudySession = viewModel::addStudySession
                        )
                    }
                    composable<SettingsRoute> {
                        SettingsScreen(
                            state = state,
                            onUpdateProfile = viewModel::updateProfile,
                            onOpenProfiles = { showProfilesSheet = true },
                            onSetThemeMode = viewModel::setThemeMode,
                            onSetSelectedFont = viewModel::setSelectedFont,
                            onSetUsePersianDigits = viewModel::setUsePersianDigits,
                            onSetFontScale = viewModel::setFontScale,
                            onSetAppLockPin = viewModel::setAppLockPin,
                            onSetBiometricEnabled = viewModel::setBiometricLockEnabled,
                            onUpdateReminderSettings = viewModel::updateReminderSettings,
                            onExportJsonBackup = viewModel::exportJsonBackup,
                            onSaveBackupToUri = viewModel::saveJsonBackupToUri,
                            onRestoreJsonBackup = viewModel::restoreJsonBackup,
                            onExportExcelXlsx = viewModel::exportExcelXlsx,
                            onImportExcelXlsx = viewModel::previewExcelXlsx,
                            onImportPdf = viewModel::previewPdfBytes,
                            onImportImage = viewModel::previewImageUri,
                            onDeleteCurrentCurriculum = viewModel::deleteCurrentProfileCurriculum,
                            onAddExtendedTerm = viewModel::addExtendedTerm,
                            onAddSummerTerm = viewModel::addSummerTerm,
                            onReplayOnboarding = viewModel::replayOnboarding,
                            onOpenSectionGuides = { navController.navigate(GuidesRoute) },
                            onOpenAbout = { navController.navigate(AboutRoute) },
                            onShowMessage = viewModel::emitMessage
                        )
                    }
                    composable<GuidesRoute> {
                        SectionGuidesScreen(
                            seenGuideIds = state.settings.sectionGuideSeenIds,
                            onOpenGuide = { guide ->
                                selectedGuideId = guide.id
                                viewModel.markSectionGuideSeen(guide.id)
                            }
                        )
                    }
                    composable<AboutRoute> {
                        AboutScreen(onShowMessage = viewModel::emitMessage)
                    }
                    composable<SmartCourseSelectionRoute> {
                        val plannerState by viewModel.smartPlannerState.collectAsStateWithLifecycle()
                        SmartCourseSelectionScreen(
                            uiState = state,
                            plannerState = plannerState,
                            onSyncDefaults = viewModel::syncSmartPlannerDefaultsFromProfile,
                            onLoadRemainingCourses = viewModel::loadRemainingCurriculumCoursesIntoPlanner,
                            onUpsertOffering = viewModel::upsertSmartOffering,
                            onRemoveOffering = viewModel::removeSmartOffering,
                            onToggleRequired = viewModel::toggleSmartOfferingRequired,
                            onClearOfferings = viewModel::clearSmartOfferings,
                            onMinCreditsChange = viewModel::setSmartMinCredits,
                            onMaxCreditsChange = viewModel::setSmartMaxCredits,
                            onConflictModeChange = viewModel::setSmartConflictMode,
                            onEnforcePrerequisitesChange = viewModel::setSmartEnforcePrerequisites,
                            onTargetTermChange = viewModel::setSmartTargetTerm,
                            onImportExcelBytes = viewModel::importSmartOfferingsExcel,
                            onImportPdfBytes = viewModel::importSmartOfferingsPdf,
                            onImportImageUri = viewModel::importSmartOfferingsImage,
                            onTogglePreviewRow = viewModel::toggleSmartPreviewRow,
                            onUpdatePreviewRow = viewModel::updateSmartPreviewRow,
                            onRemovePreviewRow = viewModel::removeSmartPreviewRow,
                            onConfirmPreviewImport = viewModel::confirmSmartPreviewImport,
                            onDismissPreview = viewModel::dismissSmartPreview,
                            onDismissImportError = viewModel::dismissSmartImportError,
                            onGeneratePlans = viewModel::generateSmartPlans,
                            onSelectPlan = viewModel::selectSmartPlan,
                            onToggleCompareRank = viewModel::toggleComparePlanRank,
                            onRequestSavePlan = viewModel::requestSaveSmartPlan,
                            onUpdatePendingReplaceMode = viewModel::updatePendingReplaceMode,
                            onConfirmApplyPlan = viewModel::confirmApplySmartPlan,
                            onDismissPendingSavePlan = viewModel::dismissPendingSavePlan,
                            onShowMessage = viewModel::emitMessage
                        )
                    }
                }
            }
        }

        selectedGuideId?.let { guideId ->
            SectionGuideCatalog.find(guideId)?.let { guide ->
                SectionGuideDialog(guide = guide, onDismiss = { selectedGuideId = null })
            }
        }

        if (showProfilesSheet) {
            ProfileSwitcherSheet(
                profiles = state.profiles,
                activeProfileId = state.activeProfile.id,
                onSelect = viewModel::switchProfile,
                onEditActive = viewModel::updateProfile,
                onCreateNew = viewModel::createProfile,
                onDelete = viewModel::deleteProfile,
                onDismiss = { showProfilesSheet = false }
            )
        }

        if (isDocumentImporting) {
            AlertDialog(
                onDismissRequest = {},
                title = { Text("در حال پردازش و استخراج جدول") },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "لطفاً چند لحظه صبر کنید...",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "داده‌ها پیش از ثبت نهایی در پیش‌نمایش نمایش داده می‌شوند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = {}
            )
        }

        excelPreviewState?.let { preview ->
            ExcelImportPreviewDialog(
                previewState = preview,
                usePersianDigits = state.settings.usePersianDigits,
                onToggleSelected = viewModel::toggleExcelRowSelected,
                onUpdateRow = viewModel::updateExcelRow,
                onAddRow = viewModel::addBlankPreviewRow,
                onRemoveRow = viewModel::removeExcelRow,
                onToggleUpdateDuplicates = viewModel::setExcelUpdateDuplicates,
                onConfirmImport = viewModel::confirmExcelImport,
                onDismiss = viewModel::dismissExcelPreview
            )
        }

        excelErrorMessage?.let { errMsg ->
            ExcelErrorDialog(
                message = errMsg,
                onDismiss = viewModel::dismissExcelError
            )
        }
    }
}
