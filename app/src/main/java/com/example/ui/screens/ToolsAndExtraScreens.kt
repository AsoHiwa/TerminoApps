package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.GoalStatus
import com.example.domain.model.TermCatalog
import com.example.domain.model.TermInfo
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GpaLevelBadge
import com.example.ui.components.StatusBadge
import com.example.ui.theme.StatusFailedColor
import com.example.ui.theme.StatusPassedColor
import com.example.ui.theme.gpaTierColor
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.delay
import java.time.LocalDate

@Composable
fun ToolsHubScreen(
    onOpenRemaining: () -> Unit,
    onOpenTranscript: () -> Unit,
    onOpenSimulator: () -> Unit,
    onOpenStudyTimer: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit = {},
    onOpenSmartCourseSelection: () -> Unit = {}
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("ابزارها و بخش‌های تکمیلی", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item {
            ToolHubTile(
                title = "انتخاب واحد هوشمند",
                subtitle = "پیشنهاد بهترین ترکیب بدون تداخل کلاس و امتحان، کمترین روز حضور و ثبت خودکار در چارت",
                icon = Icons.Rounded.AutoAwesome,
                isFeatured = true,
                modifier = Modifier.testTag("tool_smart_course_selection"),
                onClick = onOpenSmartCourseSelection
            )
        }
        item {
            ToolHubTile(
                title = "دروس باقیمانده",
                subtitle = "جدول دروس اخذنشده، مشروط و در حال اخذ با فیلتر کامل",
                icon = Icons.Rounded.PendingActions,
                onClick = onOpenRemaining
            )
        }
        item {
            ToolHubTile(
                title = "کارنامه رسمی و خروجی PDF",
                subtitle = "مشاهده کارنامه دانشگاهی، جزئیات ترم‌ها و اشتراک‌گذاری PDF فارسی",
                icon = Icons.Rounded.Assessment,
                onClick = onOpenTranscript
            )
        }
        item {
            ToolHubTile(
                title = "شبیه‌ساز معدل و ماشین‌حساب هدف",
                subtitle = "ورود نمرات فرضی بدون تغییر دیتابیس و جدول شبیه‌سازی ۱۲ تا ۲۰",
                icon = Icons.Rounded.AutoGraph,
                onClick = onOpenSimulator
            )
        }
        item {
            ToolHubTile(
                title = "تایمر مطالعه و آمار ساعت مطالعه",
                subtitle = "ثبت زمان مطالعه برای هر درس و مشاهده نمودار ۷ روز اخیر",
                icon = Icons.Rounded.Timer,
                onClick = onOpenStudyTimer
            )
        }
        item {
            ToolHubTile(
                title = "مدیریت پروفایل‌های دانشجویی",
                subtitle = "ایجاد و جابه‌جایی سریع بین پروفایل‌های دانشجویی مستقل",
                icon = Icons.Rounded.Person,
                onClick = onOpenProfiles
            )
        }
        item {
            ToolHubTile(
                title = "تنظیمات، فونت، اکسل و پشتیبان‌گیری",
                subtitle = "تم، انتخاب فونت فارسی، سقف واحد، قفل برنامه، JSON و XLSX",
                icon = Icons.Rounded.Settings,
                onClick = onOpenSettings
            )
        }
        item {
            ToolHubTile(
                title = "درباره ترمینو و سازنده",
                subtitle = "معرفی سازنده (Aso Hiwa) و لینک ارتباطی",
                icon = Icons.Rounded.Info,
                onClick = onOpenAbout
            )
        }
    }
}

@Composable
private fun ToolHubTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    isFeatured: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (isFeatured) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isFeatured) 1.3.dp else 1.dp,
            color = if (isFeatured) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isFeatured) {
                        Modifier.background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                                )
                            )
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        if (isFeatured) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (isFeatured) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ==================== Page 5: Remaining Courses ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemainingCoursesScreen(state: MainUiState) {
    val usePersian = state.settings.usePersianDigits
    var filterType by remember { mutableStateOf<CourseType?>(null) }
    var filterStatus by remember { mutableStateOf<CourseStatus?>(null) }

    val countFailed = state.activeProfile.countFailedInRemaining
    val remainingList = remember(state.courses, filterType, filterStatus, countFailed) {
        state.courses.filter { c ->
            val isRemaining = when (c.status) {
                CourseStatus.PASSED -> false
                CourseStatus.FAILED -> countFailed
                CourseStatus.NOT_TAKEN, CourseStatus.IN_PROGRESS -> true
            }
            isRemaining &&
                (filterType == null || c.type == filterType) &&
                (filterStatus == null || c.status == filterStatus)
        }
    }
    val totalCredits = remainingList.sumOf { it.credits }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "تعداد دروس باقیمانده: ${DigitFormatter.formatNumber(remainingList.size, usePersian)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "مجموع واحد: ${DigitFormatter.formatNumber(totalCredits, usePersian)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CourseType.entries.forEach { t ->
                    FilterChip(
                        selected = filterType == t,
                        onClick = { filterType = if (filterType == t) null else t },
                        label = { Text(t.titleFa, style = MaterialTheme.typography.labelSmall) }
                    )
                }
                listOf(CourseStatus.NOT_TAKEN, CourseStatus.IN_PROGRESS, CourseStatus.FAILED).forEach { st ->
                    FilterChip(
                        selected = filterStatus == st,
                        onClick = { filterStatus = if (filterStatus == st) null else st },
                        label = { Text(st.titleFa, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        if (remainingList.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.PendingActions,
                    title = "درس باقیمانده‌ای وجود ندارد",
                    subtitle = "تبریک! با فیلترهای فعلی درس باقیمانده‌ای یافت نشد."
                )
            }
        } else {
            items(remainingList, key = { it.id }) { c ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            val termInfo = state.terms.firstOrNull { it.termNumber == c.actualTerm }
                            Text(
                                "${c.type.titleFa} • ${DigitFormatter.formatNumber(c.credits, usePersian)} واحد • ${TermCatalog.shortLabel(termInfo, c.actualTerm, usePersian)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusBadge(c.status)
                    }
                }
            }
        }
    }
}

// ==================== Page 6: Official Transcript & PDF ====================

@Composable
fun TranscriptScreen(
    state: MainUiState,
    onExportPdf: () -> Unit
) {
    val usePersian = state.settings.usePersianDigits
    val profile = state.activeProfile
    val summary = state.dashboardSummary
    val totalPoints = remember(state.courses) {
        state.courses.filter { it.grade != null }.sumOf { (it.grade ?: 0.0) * it.credits }
    }
    val sortedTerms = remember(state.terms, state.courses, usePersian) {
        val existingMap = state.terms.associateBy { it.termNumber }
        val merged = state.terms + state.courses.map { it.actualTerm }.distinct()
            .filter { it !in existingMap }
            .map { num ->
                TermInfo(
                    profileId = state.activeProfile.id,
                    termNumber = num,
                    code = "$num",
                    title = TermCatalog.shortLabel(null, num, usePersian)
                )
            }
        TermCatalog.sortTerms(merged)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = onExportPdf,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("export_pdf_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("خروجی PDF رسمی و اشتراک‌گذاری")
            }
        }

        // Formal University Header Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "${profile.university} – ${profile.faculty}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("کارنامه غیررسمی / رسمی دانشجو", style = MaterialTheme.typography.labelLarge)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("نام دانشجو: ${profile.fullName}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "شماره دانشجویی: ${DigitFormatter.formatDigits(profile.studentNumber.ifEmpty { "—" }, usePersian)} • نیمسال ورود: ${DigitFormatter.formatDigits(profile.entryTerm, usePersian)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "رشته: ${profile.major} (کد ${DigitFormatter.formatDigits(profile.majorCode, usePersian)}) • ${profile.degreeLevel} (${profile.admissionType})",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Per-term Transcript Tables (sorted chronologically including Terms 5, 6, Summer)
        items(sortedTerms, key = { it.termNumber }) { term ->
            val termCourses = state.courses.filter { it.actualTerm == term.termNumber }
            val stats = AcademicCalculator.calculateTermStats(term.termNumber, state.courses)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            TermCatalog.fullTitle(term, term.termNumber, usePersian),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "معدل: ${DigitFormatter.formatGpa(stats.gpa, usePersian)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = gpaTierColor(stats.gpa)
                        )
                    }
                    HorizontalDivider()
                    termCourses.forEach { c ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${DigitFormatter.formatDigits(c.courseCode.ifEmpty { "—" }, usePersian)} • ${DigitFormatter.formatNumber(c.credits, usePersian)} واحد",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    DigitFormatter.formatGpa(c.grade, usePersian),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = gpaTierColor(c.grade)
                                )
                                StatusBadge(c.status)
                            }
                        }
                    }
                    HorizontalDivider()
                    Text(
                        "جمع واحد: ${DigitFormatter.formatNumber(stats.totalCredits, usePersian)} | گذرانده: ${DigitFormatter.formatNumber(stats.passedCredits, usePersian)} | مشروط: ${DigitFormatter.formatNumber(stats.failedCredits, usePersian)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Totals, Legend, Signature
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "معدل کل: ${DigitFormatter.formatGpa(summary?.cumulativeGpa, usePersian)} | امتیاز کل: ${DigitFormatter.formatGpa(totalPoints, usePersian)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "واحد گذرانده: ${DigitFormatter.formatNumber(summary?.passedCredits ?: 0, usePersian)} | مشروط: ${DigitFormatter.formatNumber(summary?.failedCredits ?: 0, usePersian)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        "راهنمای وضعیت‌ها: گذرانده (نمره ۱۰ به بالا) • مشروط (نمره کمتر از ۱۰) • انتخابی • اخذنشده",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(
                        "بخش امضا و تایید: امضای دانشجو .................. | آموزش دانشکده ..................",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ==================== Page 7: GPA Simulator & Goal Calculator ====================

@Composable
fun GpaSimulatorScreen(
    state: MainUiState,
    onSetHypotheticalGrade: (Long, Double?) -> Unit,
    onClearHypotheticalGrades: () -> Unit
) {
    val usePersian = state.settings.usePersianDigits
    val profile = state.activeProfile
    val realCumulative = state.dashboardSummary?.cumulativeGpa
    val realTermGpa = state.dashboardSummary?.currentTermStats?.gpa

    val simulatedCourses = remember(state.courses, state.hypotheticalGrades) {
        state.courses.map { c ->
            val hypo = state.hypotheticalGrades[c.id]
            if (hypo != null) {
                c.copy(
                    grade = hypo,
                    status = AcademicCalculator.deriveStatusFromGrade(hypo, c.status)
                )
            } else c
        }
    }

    val simCumulative = remember(simulatedCourses, state.attempts, profile.repeatCoursePolicy) {
        AcademicCalculator.calculateCumulativeGpa(simulatedCourses, state.attempts, profile.repeatCoursePolicy)
    }
    val simTermGpa = remember(simulatedCourses, profile.currentTermNumber) {
        AcademicCalculator.calculateTermStats(profile.currentTermNumber, simulatedCourses).gpa
    }
    val delta = if (realCumulative != null && simCumulative != null) simCumulative - realCumulative else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Real vs Simulated Comparison Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("شبیه‌ساز معدل", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        TextButton(onClick = onClearHypotheticalGrades) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("پاک‌کردن فرضی‌ها")
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SimComparisonBox("معدل کل واقعی", DigitFormatter.formatGpa(realCumulative, usePersian), Modifier.weight(1f))
                        SimComparisonBox("معدل کل فرضی", DigitFormatter.formatGpa(simCumulative, usePersian), Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SimComparisonBox("معدل ترم واقعی", DigitFormatter.formatGpa(realTermGpa, usePersian), Modifier.weight(1f))
                        SimComparisonBox("معدل ترم فرضی", DigitFormatter.formatGpa(simTermGpa, usePersian), Modifier.weight(1f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "اختلاف معدل کل: ${delta?.let { (if (it >= 0) "+" else "") + DigitFormatter.formatGpa(it, usePersian) } ?: "—"}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        GpaLevelBadge(AcademicCalculator.getGpaLevel(simCumulative))
                    }
                }
            }
        }

        // Goal Calculator Detail Cards
        state.dashboardSummary?.let { summary ->
            item {
                val creditsCount = DigitFormatter.formatNumber(summary.totalCurriculumCredits, usePersian)
                Text("جزئیات ماشین‌حساب هدف معدل (بر اساس $creditsCount واحد)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(summary.goalResults) { goal ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(goal.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                goal.status.titleFa,
                                style = MaterialTheme.typography.labelMedium,
                                color = when (goal.status) {
                                    GoalStatus.REACHED -> StatusPassedColor
                                    GoalStatus.POSSIBLE -> MaterialTheme.colorScheme.primary
                                    GoalStatus.IMPOSSIBLE -> StatusFailedColor
                                }
                            )
                        }
                        Text(
                            "امتیاز موردنیاز: ${DigitFormatter.formatGpa(goal.requiredTotalPoints, usePersian)} | امتیاز فعلی: ${DigitFormatter.formatGpa(goal.currentTotalPoints, usePersian)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "امتیاز باقیمانده: ${DigitFormatter.formatGpa(goal.remainingPointsNeeded, usePersian)} | واحد نمره‌ندار: ${DigitFormatter.formatNumber(goal.remainingUngradedCredits, usePersian)} | میانگین لازم: ${DigitFormatter.formatGpa(goal.requiredAverageGrade, usePersian)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Simulation Table 12..20
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("جدول شبیه‌سازی نمرات ۱۲ تا ۲۰ در واحدهای باقیمانده", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    state.simulationTable.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("میانگین ${DigitFormatter.formatNumber(row.assumedGrade, usePersian)}", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "معدل نهایی: ${DigitFormatter.formatGpa(row.projectedGpa, usePersian)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "فاصله هدف: ${row.deltaFromPersonalTarget?.let { (if (it >= 0) "+" else "") + DigitFormatter.formatGpa(it, usePersian) } ?: "—"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if ((row.deltaFromPersonalTarget ?: -1.0) >= 0) StatusPassedColor else StatusFailedColor
                            )
                        }
                    }
                }
            }
        }

        // Hypothetical Grade Inputs per Course
        item {
            Text("وارد کردن نمره فرضی برای دروس", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(state.courses, key = { it.id }) { course ->
            val currentHypo = state.hypotheticalGrades[course.id]
            var textVal by remember(course.id, currentHypo) {
                mutableStateOf(currentHypo?.let { DigitFormatter.formatGpa(it, false) } ?: "")
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(course.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        val termInfo = state.terms.firstOrNull { it.termNumber == course.actualTerm }
                        Text(
                            "${TermCatalog.shortLabel(termInfo, course.actualTerm, usePersian)} • ${DigitFormatter.formatNumber(course.credits, usePersian)} واحد • واقعی: ${DigitFormatter.formatGpa(course.grade, usePersian)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = textVal,
                        onValueChange = { raw ->
                            textVal = raw
                            val norm = DigitFormatter.normalizeToEnglishDigits(raw.trim())
                            if (norm.isEmpty()) {
                                onSetHypotheticalGrade(course.id, null)
                            } else {
                                norm.toDoubleOrNull()?.takeIf { AcademicCalculator.isValidGrade(it) }?.let {
                                    onSetHypotheticalGrade(course.id, it)
                                }
                            }
                        },
                        label = { Text("فرضی") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.width(96.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SimComparisonBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

// ==================== Extra: Study Timer & 7-Day Chart ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyTimerScreen(
    state: MainUiState,
    onSaveStudySession: (Long?, Int, String) -> Unit
) {
    val usePersian = state.settings.usePersianDigits
    var selectedCourseId by remember { mutableStateOf(state.courses.firstOrNull()?.id) }
    var courseMenuExpanded by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var notes by remember { mutableStateOf("") }

    LaunchedEffect(running) {
        while (running) {
            delay(1000)
            elapsedSeconds++
        }
    }

    val todayEpoch = remember { LocalDate.now().toEpochDay() }
    val last7Days = remember(state.studySessions, todayEpoch) {
        (6 downTo 0).map { offset ->
            val day = todayEpoch - offset
            val mins = state.studySessions.filter { it.gregorianEpochDay == day }.sumOf { it.durationMinutes }
            JalaliCalendar.toJalali(LocalDate.ofEpochDay(day)) to mins
        }
    }
    val totalMinutesAll = state.studySessions.sumOf { it.durationMinutes }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("تایمر مطالعه", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    val hrs = elapsedSeconds / 3600
                    val mins = (elapsedSeconds % 3600) / 60
                    val secs = elapsedSeconds % 60
                    val timerText = DigitFormatter.formatDigits(
                        String.format(java.util.Locale.US, "%02d:%02d:%02d", hrs, mins, secs),
                        usePersian
                    )
                    Text(
                        text = timerText,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    ExposedDropdownMenuBox(
                        expanded = courseMenuExpanded,
                        onExpandedChange = { courseMenuExpanded = it }
                    ) {
                        val cName = state.courses.firstOrNull { it.id == selectedCourseId }?.name ?: "مطالعه عمومی"
                        OutlinedTextField(
                            value = cName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("درس مرتبط") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = courseMenuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = courseMenuExpanded,
                            onDismissRequest = { courseMenuExpanded = false }
                        ) {
                            state.courses.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(c.name) },
                                    onClick = { selectedCourseId = c.id; courseMenuExpanded = false }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("موضوع مطالعه") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { running = !running }) {
                            Icon(if (running) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (running) "توقف" else "شروع")
                        }
                        OutlinedButton(
                            onClick = {
                                val recordedMins = (elapsedSeconds / 60).coerceAtLeast(1)
                                onSaveStudySession(selectedCourseId, recordedMins, notes.trim())
                                running = false
                                elapsedSeconds = 0
                                notes = ""
                            },
                            enabled = elapsedSeconds > 0
                        ) {
                            Text("ثبت جلسه")
                        }
                        OutlinedButton(onClick = { onSaveStudySession(selectedCourseId, 25, notes.trim().ifEmpty { "پومودورو ۲۵ دقیقه" }) }) {
                            Text("+۲۵ دقیقه")
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "نمودار مطالعه ۷ روز اخیر (کل: ${DigitFormatter.formatNumber(totalMinutesAll, usePersian)} دقیقه)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val maxMins = (last7Days.maxOfOrNull { it.second } ?: 60).coerceAtLeast(30)
                    val barColor = MaterialTheme.colorScheme.primary
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    ) {
                        val barW = size.width / (last7Days.size * 2f)
                        last7Days.forEachIndexed { idx, (_, mins) ->
                            val x = idx * (size.width / last7Days.size) + barW / 2f
                            val barH = (mins.toFloat() / maxMins.toFloat()) * (size.height - 12f)
                            drawRect(
                                color = barColor,
                                topLeft = Offset(x, size.height - barH),
                                size = Size(barW, barH.coerceAtLeast(4f))
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        last7Days.forEach { (j, mins) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(DigitFormatter.formatNumber(mins, usePersian), style = MaterialTheme.typography.labelSmall)
                                Text(
                                    "${DigitFormatter.formatNumber(j.month, usePersian)}/${DigitFormatter.formatNumber(j.day, usePersian)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
