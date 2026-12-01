package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.PlaylistAddCheck
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.calendar.JalaliDate
import com.example.domain.model.CourseStatus
import com.example.domain.model.TermCatalog
import com.example.domain.model.TermInfo
import com.example.domain.model.WeekParity
import com.example.domain.planner.ConflictCheckMode
import com.example.domain.planner.ParsedSmartOfferingRow
import com.example.domain.planner.SmartCourseOffering
import com.example.domain.planner.SmartCoursePlanner
import com.example.domain.planner.SmartPlanResult
import com.example.domain.planner.SmartSchedulePlan
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import com.example.ui.components.TerminoDeleteButton
import com.example.ui.components.TerminoEditButton
import com.example.ui.components.TerminoSwitch
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalTerminoExtendedPalette
import com.example.ui.theme.StatusPassedColor
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.SmartPlannerUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartCourseSelectionScreen(
    uiState: MainUiState,
    plannerState: SmartPlannerUiState,
    onSyncDefaults: () -> Unit,
    onLoadRemainingCourses: () -> Unit,
    onUpsertOffering: (SmartCourseOffering) -> Unit,
    onRemoveOffering: (String) -> Unit,
    onToggleRequired: (String) -> Unit,
    onClearOfferings: () -> Unit,
    onMinCreditsChange: (Int) -> Unit,
    onMaxCreditsChange: (Int) -> Unit,
    onConflictModeChange: (ConflictCheckMode) -> Unit,
    onEnforcePrerequisitesChange: (Boolean) -> Unit,
    onTargetTermChange: (Int) -> Unit,
    onImportExcelBytes: (ByteArray) -> Unit,
    onImportPdfBytes: (ByteArray) -> Unit,
    onImportImageUri: (Uri) -> Unit,
    onTogglePreviewRow: (Int) -> Unit,
    onUpdatePreviewRow: (Int, ParsedSmartOfferingRow) -> Unit,
    onRemovePreviewRow: (Int) -> Unit,
    onConfirmPreviewImport: () -> Unit,
    onDismissPreview: () -> Unit,
    onDismissImportError: () -> Unit,
    onGeneratePlans: () -> Unit,
    onSelectPlan: (Int) -> Unit,
    onToggleCompareRank: (Int) -> Unit,
    onRequestSavePlan: (SmartSchedulePlan, Boolean) -> Unit,
    onUpdatePendingReplaceMode: (Boolean) -> Unit,
    onConfirmApplyPlan: () -> Unit,
    onDismissPendingSavePlan: () -> Unit,
    onShowMessage: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val usePersian = uiState.settings.usePersianDigits
    var showEditorFor by remember { mutableStateOf<SmartCourseOffering?>(null) }
    var showAddNewDialog by remember { mutableStateOf(false) }
    var showCompareDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onSyncDefaults()
    }

    val excelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            if (bytes != null) onImportExcelBytes(bytes)
            else onShowMessage("امکان خواندن فایل اکسل وجود نداشت", true)
        }
    }
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            if (bytes != null) onImportPdfBytes(bytes)
            else onShowMessage("امکان خواندن فایل PDF وجود نداشت", true)
        }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onImportImageUri(uri)
    }

    val remainingCredits = remember(uiState.courses) {
        uiState.courses.filter { it.status != CourseStatus.PASSED }.sumOf { it.credits }
    }

    val extendedPalette = LocalTerminoExtendedPalette.current
    val heroGradient = extendedPalette.heroGradientColors

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("smart_course_selection_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(heroGradient))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = if (isDark) MaterialTheme.colorScheme.primary else Color.White)
                            Text(
                                text = "انتخاب واحد هوشمند ترمینو",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Text(
                            text = "${uiState.activeProfile.fullName} • ${DigitFormatter.formatNumber(remainingCredits, usePersian)} واحد باقیمانده در چارت",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFDDE7EE)
                        )
                        Text(
                            text = "دروس ارائه‌شده را از چارت، اکسل، PDF، تصویر یا صورت دستی وارد کنید تا کمترین روز حضور و کمترین تداخل پیشنهاد شود.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFC5D5DF)
                        )
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("۱. منابع ورود دروس ارائه‌شده", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmartSourceButton(
                            label = "چارت باقیمانده",
                            icon = Icons.AutoMirrored.Rounded.PlaylistAddCheck,
                            onClick = onLoadRemainingCourses,
                            modifier = Modifier.weight(1f).testTag("smart_load_remaining_button")
                        )
                        SmartSourceButton(
                            label = "افزودن دستی",
                            icon = Icons.Rounded.Add,
                            onClick = { showAddNewDialog = true },
                            modifier = Modifier.weight(1f).testTag("smart_add_manual_button")
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmartSourceButton(
                            label = "اکسل XLSX",
                            icon = Icons.Rounded.TableView,
                            onClick = {
                                excelPicker.launch(
                                    arrayOf(
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("smart_import_excel_button")
                        )
                        SmartSourceButton(
                            label = "PDF",
                            icon = Icons.Rounded.PictureAsPdf,
                            onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                            modifier = Modifier.weight(1f).testTag("smart_import_pdf_button")
                        )
                        SmartSourceButton(
                            label = "عکس OCR",
                            icon = Icons.Rounded.ImageSearch,
                            onClick = {
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).testTag("smart_import_image_button")
                        )
                    }
                }
            }
        }

        if (plannerState.offerings.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "دروس آماده برنامه‌ریزی (${DigitFormatter.formatNumber(plannerState.offerings.size, usePersian)})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onClearOfferings) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("پاکسازی")
                    }
                }
            }

            items(plannerState.offerings, key = { it.id }) { offering ->
                CandidateOfferingCard(
                    offering = offering,
                    passedCourses = uiState.courses,
                    usePersianDigits = usePersian,
                    onToggleRequired = { onToggleRequired(offering.id) },
                    onEdit = { showEditorFor = offering },
                    onDelete = { onRemoveOffering(offering.id) }
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("۲. قیود و نوع بررسی تداخل", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CreditStepperBox(
                            label = "حداقل واحد",
                            value = plannerState.minCredits,
                            usePersianDigits = usePersian,
                            minusTag = "smart_min_credits_minus",
                            plusTag = "smart_min_credits_plus",
                            onDecrement = { onMinCreditsChange(plannerState.minCredits - 1) },
                            onIncrement = { onMinCreditsChange(plannerState.minCredits + 1) },
                            modifier = Modifier.weight(1f)
                        )
                        CreditStepperBox(
                            label = "حداکثر واحد",
                            value = plannerState.maxCredits,
                            usePersianDigits = usePersian,
                            minusTag = "smart_max_credits_minus",
                            plusTag = "smart_max_credits_plus",
                            onDecrement = { onMaxCreditsChange(plannerState.maxCredits - 1) },
                            onIncrement = { onMaxCreditsChange(plannerState.maxCredits + 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("حالت بررسی تداخل", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ConflictCheckMode.entries.forEach { mode ->
                            FilterChip(
                                selected = plannerState.conflictMode == mode,
                                onClick = { onConflictModeChange(mode) },
                                label = { Text(mode.titleFa) },
                                modifier = Modifier.testTag("conflict_mode_${mode.name}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onEnforcePrerequisitesChange(!plannerState.enforcePrerequisites) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("اعمال پیش‌نیازهای دروس", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("حذف دروسی که پیش‌نیاز آن‌ها پاس نشده است", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TerminoSwitch(
                            checked = plannerState.enforcePrerequisites,
                            onCheckedChange = onEnforcePrerequisitesChange,
                            modifier = Modifier.testTag("smart_prereq_switch")
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("ترم مقصد ثبت:", style = MaterialTheme.typography.bodyMedium)
                        val termChoices = remember(uiState.terms) {
                            val base = if (uiState.terms.isNotEmpty()) uiState.terms else {
                                (1..4).map { TermInfo(termNumber = it, code = "$it", title = "ترم $it") }
                            }
                            TermCatalog.sortTerms(base)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            termChoices.forEach { term ->
                                FilterChip(
                                    selected = plannerState.targetTermNumber == term.termNumber,
                                    onClick = { onTargetTermChange(term.termNumber) },
                                    label = { Text(TermCatalog.shortLabel(term, term.termNumber, usePersian)) }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onGeneratePlans,
                        enabled = plannerState.offerings.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("smart_generate_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("تولید و پیشنهاد بهترین برنامه")
                    }
                }
            }
        }

        if (plannerState.compareRanks.size == 2) {
            item {
                OutlinedButton(
                    onClick = { showCompareDialog = true },
                    modifier = Modifier.fillMaxWidth().testTag("smart_open_compare_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("مقایسه پیشنهادهای انتخابی (${DigitFormatter.formatNumber(plannerState.compareRanks[0], usePersian)} و ${DigitFormatter.formatNumber(plannerState.compareRanks[1], usePersian)})")
                }
            }
        }

        when (val result = plannerState.planResult) {
            is SmartPlanResult.EmptyOrImpossible -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().testTag("smart_impossible_card")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text("ترکیب بدون تداخل یافت نشد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            result.reasons.forEach { reason ->
                                Text("• $reason", style = MaterialTheme.typography.bodySmall)
                            }
                            result.conflictPairs.forEach { pair ->
                                Text("• $pair", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            is SmartPlanResult.Success -> {
                if (result.warnings.isNotEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                result.warnings.forEach { w ->
                                    Text("• $w", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
                items(result.plans, key = { it.rank }) { plan ->
                    SmartPlanResultCard(
                        plan = plan,
                        isSelected = plannerState.selectedPlanRank == plan.rank,
                        isCompared = plan.rank in plannerState.compareRanks,
                        usePersianDigits = usePersian,
                        onSelect = { onSelectPlan(plan.rank) },
                        onToggleCompare = { onToggleCompareRank(plan.rank) },
                        onRequestSave = { onRequestSavePlan(plan, false) }
                    )
                }
            }
            null -> Unit
        }
    }

    if (showAddNewDialog || showEditorFor != null) {
        SmartOfferingEditorDialog(
            initial = showEditorFor,
            usePersianDigits = usePersian,
            onSave = {
                onUpsertOffering(it)
                showAddNewDialog = false
                showEditorFor = null
            },
            onDismiss = {
                showAddNewDialog = false
                showEditorFor = null
            }
        )
    }

    if (plannerState.isParsingFile) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("در حال تحلیل فایل") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    Text("استخراج ارائه‌های درسی بدون ثبت مستقیم در دیتابیس...")
                }
            },
            confirmButton = {}
        )
    }

    plannerState.importPreview?.let { preview ->
        SmartOfferingPreviewDialog(
            previewState = preview,
            usePersianDigits = usePersian,
            onToggleRow = onTogglePreviewRow,
            onUpdateRow = onUpdatePreviewRow,
            onRemoveRow = onRemovePreviewRow,
            onConfirm = onConfirmPreviewImport,
            onDismiss = onDismissPreview
        )
    }

    plannerState.importError?.let { err ->
        AlertDialog(
            onDismissRequest = onDismissImportError,
            title = { Text("خطا در تحلیل فایل") },
            text = { Text(err) },
            confirmButton = {
                TextButton(onClick = onDismissImportError) { Text("متوجه شدم") }
            }
        )
    }

    if (showCompareDialog && plannerState.compareRanks.size == 2) {
        val plans = (plannerState.planResult as? SmartPlanResult.Success)?.plans.orEmpty()
        val pA = plans.firstOrNull { it.rank == plannerState.compareRanks[0] }
        val pB = plans.firstOrNull { it.rank == plannerState.compareRanks[1] }
        if (pA != null && pB != null) {
            SmartPlanCompareDialog(
                planA = pA,
                planB = pB,
                usePersianDigits = usePersian,
                onSelectPlan = { chosen ->
                    showCompareDialog = false
                    onRequestSavePlan(chosen, false)
                },
                onDismiss = { showCompareDialog = false }
            )
        }
    }

    plannerState.pendingSavePlan?.let { pending ->
        SmartPlanSaveConfirmDialog(
            plan = pending,
            targetTermNumber = plannerState.targetTermNumber,
            replaceActiveTerm = plannerState.pendingReplaceActiveTerm,
            dbConflicts = plannerState.pendingDbConflicts,
            usePersianDigits = usePersian,
            onChangeReplaceMode = onUpdatePendingReplaceMode,
            onConfirm = onConfirmApplyPlan,
            onDismiss = onDismissPendingSavePlan
        )
    }
}

@Composable
private fun SmartSourceButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        modifier = modifier
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CreditStepperBox(
    label: String,
    value: Int,
    usePersianDigits: Boolean,
    minusTag: String,
    plusTag: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${DigitFormatter.formatNumber(value, usePersianDigits)} واحد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Row {
                IconButton(onClick = onDecrement, modifier = Modifier.size(36.dp).testTag(minusTag)) {
                    Text("−", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = onIncrement, modifier = Modifier.size(36.dp).testTag(plusTag)) {
                    Text("+", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CandidateOfferingCard(
    offering: SmartCourseOffering,
    passedCourses: List<com.example.domain.model.Course>,
    usePersianDigits: Boolean,
    onToggleRequired: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val missingPrereqs = remember(offering.prerequisites, passedCourses) {
        SmartCoursePlanner.findMissingPrerequisites(offering.prerequisites, passedCourses)
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (offering.isRequiredInPlan) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "${offering.courseName} (${DigitFormatter.formatNumber(offering.credits, usePersianDigits)} واحد)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val schedTxt = offering.sessions.firstOrNull()?.let { s ->
                    val parity = if (s.weekParity == WeekParity.ALL) "" else " (${s.weekParity.titleFa})"
                    "${JalaliCalendar.dayName(s.dayOfWeek)} ${DigitFormatter.formatTime(s.startMinutes, usePersianDigits)}-${DigitFormatter.formatTime(s.endMinutes, usePersianDigits)}$parity"
                } ?: "ساعت کلاس ثبت نشده"
                val examTxt = offering.exam?.let { ex ->
                    if (ex.jalaliYear != null && ex.jalaliMonth != null && ex.jalaliDay != null) {
                        val d = JalaliCalendar.formatJalali(JalaliDate(ex.jalaliYear, ex.jalaliMonth, ex.jalaliDay), usePersianDigits)
                        val t = ex.timeMinutes?.let { " ${DigitFormatter.formatTime(it, usePersianDigits)}" }.orEmpty()
                        " • امتحان $d$t"
                    } else ""
                }.orEmpty()
                Text(
                    text = schedTxt + examTxt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (missingPrereqs.isNotEmpty()) {
                    Text(
                        text = "پیش‌نیاز گذرانده‌نشده: ${missingPrereqs.joinToString("، ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            IconButton(onClick = onToggleRequired) {
                Icon(
                    imageVector = if (offering.isRequiredInPlan) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = "درس اجباری در برنامه",
                    tint = if (offering.isRequiredInPlan) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TerminoEditButton(onClick = onEdit, contentDescription = "ویرایش ارائه")
            TerminoDeleteButton(onClick = onDelete, contentDescription = "حذف ارائه")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartPlanResultCard(
    plan: SmartSchedulePlan,
    isSelected: Boolean,
    isCompared: Boolean,
    usePersianDigits: Boolean,
    onSelect: () -> Unit,
    onToggleCompare: () -> Unit,
    onRequestSave: () -> Unit
) {
    val isBest = plan.rank == 1
    Card(
        onClick = onSelect,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isBest || isSelected) 1.5.dp else 1.dp,
            color = when {
                isBest -> MaterialTheme.colorScheme.primary
                isSelected -> StatusPassedColor
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_plan_card_${plan.rank}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = if (isBest) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (isBest) "بهترین ترکیب پیشنهادی" else "پیشنهاد ${DigitFormatter.formatNumber(plan.rank, usePersianDigits)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = "${DigitFormatter.formatNumber(plan.totalCredits, usePersianDigits)} واحد • ${DigitFormatter.formatNumber(plan.attendanceDays, usePersianDigits)} روز حضور",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                FilterChip(
                    selected = isCompared,
                    onClick = onToggleCompare,
                    label = { Text("مقایسه") }
                )
            }

            Text(
                text = "جمع زمان خالی بین کلاس‌ها: ${DigitFormatter.formatNumber(plan.totalIdleGapMinutes, usePersianDigits)} دقیقه",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                plan.offerings.forEach { offer ->
                    val s = offer.sessions.firstOrNull()
                    val label = if (s != null) {
                        "${offer.courseName} (${JalaliCalendar.dayName(s.dayOfWeek)} ${DigitFormatter.formatTime(s.startMinutes, usePersianDigits)})"
                    } else offer.courseName
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (plan.warnings.isNotEmpty()) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Text(
                        text = plan.warnings.take(2).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            HorizontalDivider()
            Button(
                onClick = onRequestSave,
                modifier = Modifier.fillMaxWidth().testTag("smart_save_plan_${plan.rank}")
            ) {
                Text("ذخیره این برنامه در چارت و برنامه هفتگی")
            }
        }
    }
}
