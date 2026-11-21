package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.calendar.JalaliDate
import com.example.domain.model.GoalStatus
import com.example.ui.components.CreditDistributionBar
import com.example.ui.components.GpaLevelBadge
import com.example.ui.components.TermGpaTrendChart
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.StatusPassedColor
import com.example.ui.theme.gpaTierColor
import com.example.ui.viewmodel.MainUiState

@Composable
fun DashboardScreen(
    state: MainUiState,
    onOpenProfiles: () -> Unit,
    onNavigateToTranscript: () -> Unit,
    onNavigateToSimulator: () -> Unit,
    onNavigateToRemaining: () -> Unit,
    onNavigateToExams: () -> Unit,
    onNavigateToStudyTimer: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val summary = state.dashboardSummary ?: return
    val usePersian = state.settings.usePersianDigits
    val profile = state.activeProfile

    val heroGradient = if (isDark) {
        listOf(Color(0xFF161A22), Color(0xFF1F1D14), Color(0xFF2B2108))
    } else {
        listOf(Color(0xFF073642), Color(0xFF0E5A6A), Color(0xFF167386))
    }
    val heroSubtitleColor = if (isDark) Color(0xFFB7C0CE) else Color(0xFFD2ECF1)
    val heroGpaColor = if (isDark) MaterialTheme.colorScheme.primary else Color(0xFFFFFFFF)
    val heroPillBg = if (isDark) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color(0x29FFFFFF)
    val heroPillBorder = if (isDark) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else Color(0x66FFFFFF)
    val heroPillFg = if (isDark) MaterialTheme.colorScheme.primary else Color(0xFFFFFFFF)
    val heroBadgeContainer = if (isDark) Color(0xFF0E1116) else Color(0xFF062C35)
    val heroBadgeBorder = if (isDark) Color(0xFF2F3643) else Color(0xFF266F7D)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Profile Header & Hero GPA Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(heroGradient))
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.fullName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFF5F7FA),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${profile.university} • ${profile.major}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = heroSubtitleColor
                                )
                            }
                            Surface(
                                onClick = onOpenProfiles,
                                color = heroPillBg,
                                border = BorderStroke(1.dp, heroPillBorder),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("switch_profile_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Person,
                                        contentDescription = "تغییر پروفایل",
                                        tint = heroPillFg,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "پروفایل",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = heroPillFg,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "معدل کل دوره",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = heroSubtitleColor
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = DigitFormatter.formatGpa(summary.cumulativeGpa, usePersian),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = heroGpaColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        color = heroBadgeContainer,
                                        border = BorderStroke(1.dp, heroBadgeBorder),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Box(modifier = Modifier.padding(2.dp)) {
                                            GpaLevelBadge(summary.cumulativeLevel)
                                        }
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "معدل ترم ${DigitFormatter.formatNumber(profile.currentTermNumber, usePersian)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = heroSubtitleColor
                                )
                                Text(
                                    text = DigitFormatter.formatGpa(summary.currentTermStats.gpa, usePersian),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color(0xFFF5F7FA),
                                    fontWeight = FontWeight.Bold
                                )
                                if (summary.currentTermStats.isProbation) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.error,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "وضعیت ترم: مشروط",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onError,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Credit Limit & Probation Alerts
        if (summary.isOverCreditLimit || summary.currentTermStats.isProbation) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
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
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            if (summary.isOverCreditLimit) {
                                Text(
                                    text = "تجاوز از سقف مجاز واحد: ${DigitFormatter.formatNumber(summary.currentTermSelectedCredits, usePersian)} از ${DigitFormatter.formatNumber(summary.maxAllowedCredits, usePersian)} واحد",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            if (summary.currentTermStats.isProbation) {
                                Text(
                                    text = "هشدار مشروطی ترمی (معدل زیر ۱۲)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Progress Ring & 4 Credit KPIs
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("پیشرفت کل دوره", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${DigitFormatter.formatNumber(summary.passedCredits, usePersian)} از ${DigitFormatter.formatNumber(summary.totalCurriculumCredits, usePersian)} واحد گذرانده شده",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "واحد باقیمانده: ${DigitFormatter.formatNumber(summary.remainingCredits, usePersian)} واحد",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(74.dp)) {
                            CircularProgressIndicator(
                                progress = { (summary.progressPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                                strokeWidth = 7.dp,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier.fillMaxSize()
                            )
                            Text(
                                text = "${DigitFormatter.formatGpa(summary.progressPercent, usePersian, 1)}٪",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    CreditDistributionBar(
                        passed = summary.passedCredits,
                        inProgress = summary.inProgressCredits,
                        failed = summary.failedCredits,
                        notTaken = summary.notTakenCredits,
                        usePersianDigits = usePersian
                    )
                }
            }
        }

        // 4. Current Term Snapshot + Best/Lowest Grades
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "وضعیت ترم جاری (ترم ${DigitFormatter.formatNumber(profile.currentTermNumber, usePersian)})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniStatTile(
                            label = "تعداد دروس",
                            value = DigitFormatter.formatNumber(summary.currentTermCourseCount, usePersian),
                            modifier = Modifier.weight(1f)
                        )
                        MiniStatTile(
                            label = "واحد انتخابی",
                            value = "${DigitFormatter.formatNumber(summary.currentTermSelectedCredits, usePersian)} / ${DigitFormatter.formatNumber(summary.maxAllowedCredits, usePersian)}",
                            modifier = Modifier.weight(1f)
                        )
                        MiniStatTile(
                            label = "بدون نمره",
                            value = DigitFormatter.formatNumber(summary.ungradedCoursesCount, usePersian),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val creditAllowanceText = if (summary.canExpandTo24Credits) {
                        "مجاز تا ۲۴ واحد (معدل ترم قبل بالای ۱۷)"
                    } else {
                        "سقف مجاز واحد: ${DigitFormatter.formatNumber(summary.maxAllowedCredits, usePersian)} واحد"
                    }
                    Text(
                        text = creditAllowanceText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (summary.isOverCreditLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                    )

                    if (summary.highestGrade != null || summary.lowestGrade != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            summary.highestGrade?.let { (cName, g) ->
                                Surface(
                                    color = StatusPassedColor.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("بهترین نمره", style = MaterialTheme.typography.labelSmall, color = StatusPassedColor)
                                        Text(cName, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                        Text(
                                            DigitFormatter.formatGpa(g, usePersian),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = StatusPassedColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            summary.lowestGrade?.let { (cName, g) ->
                                Surface(
                                    color = gpaTierColor(g).copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("کمترین نمره", style = MaterialTheme.typography.labelSmall, color = gpaTierColor(g))
                                        Text(cName, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                        Text(
                                            DigitFormatter.formatGpa(g, usePersian),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = gpaTierColor(g),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Next Exam Spotlight Card (Urgency-Aware & Compact)
        item {
            val next = summary.nextExam
            val daysRemaining = next?.daysRemaining
            val isUrgent = daysRemaining != null && daysRemaining <= 1L
            val isSoon = daysRemaining != null && daysRemaining in 2L..3L
            val spotlightAccent = when {
                next == null -> MaterialTheme.colorScheme.outlineVariant
                isUrgent -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            }
            val spotlightGradient = when {
                next == null -> listOf(
                    MaterialTheme.colorScheme.surface,
                    MaterialTheme.colorScheme.surface
                )
                isUrgent -> listOf(
                    MaterialTheme.colorScheme.error.copy(alpha = if (isDark) 0.16f else 0.10f),
                    MaterialTheme.colorScheme.surface
                )
                else -> listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.14f else 0.08f),
                    MaterialTheme.colorScheme.surface
                )
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(
                    width = if (isUrgent || isSoon) 1.3.dp else 1.dp,
                    color = if (next == null) MaterialTheme.colorScheme.outlineVariant else spotlightAccent.copy(alpha = if (isUrgent) 0.65f else 0.45f)
                ),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("next_exam_card")
                    .clickable { onNavigateToExams() }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(spotlightGradient))
                        .padding(16.dp)
                ) {
                    if (next != null) {
                        val jDate = JalaliDate(next.exam.jalaliYear!!, next.exam.jalaliMonth!!, next.exam.jalaliDay!!)
                        val dateText = JalaliCalendar.formatJalaliWithMonthName(jDate, usePersian)
                        val timeText = next.exam.timeMinutes?.let { DigitFormatter.formatTime(it, usePersian) } ?: "تعیین‌نشده"
                        val seatText = next.exam.seatNumber.ifEmpty { "—" }

                        val urgencyLabel = when {
                            daysRemaining == 0L -> "فوری • امروز"
                            daysRemaining == 1L -> "فوری • فردا"
                            daysRemaining != null && daysRemaining <= 3L -> "نزدیک"
                            else -> "برنامه پیش‌رو"
                        }
                        val countdownMain = when (daysRemaining) {
                            null -> "—"
                            0L -> "امروز"
                            1L -> "فردا"
                            else -> DigitFormatter.formatNumber(daysRemaining.toInt(), usePersian)
                        }
                        val countdownSub = when (daysRemaining) {
                            null -> ""
                            0L, 1L -> timeText
                            else -> "روز مانده"
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            color = spotlightAccent.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isUrgent) Icons.Rounded.NotificationsActive else Icons.Rounded.EventNote,
                                                    contentDescription = null,
                                                    tint = spotlightAccent,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = urgencyLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = spotlightAccent,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Text(
                                            text = "امتحان بعدی",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Text(
                                        text = next.course.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ExamMetaInline(
                                            icon = Icons.Rounded.CalendarToday,
                                            text = dateText
                                        )
                                        ExamMetaInline(
                                            icon = Icons.Rounded.Schedule,
                                            text = timeText
                                        )
                                        if (seatText != "—") {
                                            ExamMetaInline(
                                                icon = Icons.Rounded.EventSeat,
                                                text = "صندلی $seatText"
                                            )
                                        }
                                    }
                                }

                                // Countdown Spotlight Tile
                                Surface(
                                    color = if (isUrgent) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    ),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.size(width = 76.dp, height = 74.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = countdownMain,
                                            style = if (daysRemaining != null && daysRemaining <= 1L) {
                                                MaterialTheme.typography.titleMedium
                                            } else {
                                                MaterialTheme.typography.headlineSmall
                                            },
                                            fontWeight = FontWeight.Bold,
                                            color = if (isUrgent) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.primary
                                        )
                                        if (countdownSub.isNotEmpty()) {
                                            Text(
                                                text = countdownSub,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isUrgent) {
                                                    MaterialTheme.colorScheme.onError.copy(alpha = 0.9f)
                                                } else {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                },
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (summary.undatedExamsCount > 0) {
                                        "${DigitFormatter.formatNumber(summary.undatedExamsCount, usePersian)} امتحان بدون تاریخ ثبت‌شده"
                                    } else {
                                        "برنامه امتحانات به‌روز است"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "همه امتحانات",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = spotlightAccent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = spotlightAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text("امتحان بعدی", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (summary.undatedExamsCount > 0) {
                                            "${DigitFormatter.formatNumber(summary.undatedExamsCount, usePersian)} امتحان بدون تاریخ ثبت شده است"
                                        } else {
                                            "امتحان پیش‌رویی با تاریخ مشخص وجود ندارد"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "مشاهده امتحانات",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // 6. Term GPA Trend Chart
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("نمودار روند معدل ترم‌ها", style = MaterialTheme.typography.titleMedium)
                    TermGpaTrendChart(summary.allTermStats, usePersian)
                }
            }
        }

        // 7. Course Category Summary (عمومی، پایه، تخصصی، اختیاری)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("خلاصه وضعیت بر اساس نوع درس", style = MaterialTheme.typography.titleMedium)
                    summary.categoryProgress.forEach { cat ->
                        val ratio = if (cat.totalCredits > 0) {
                            cat.passedCredits.toFloat() / cat.totalCredits.toFloat()
                        } else 0f
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(cat.type.titleFa, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${DigitFormatter.formatNumber(cat.passedCredits, usePersian)} از ${DigitFormatter.formatNumber(cat.totalCredits, usePersian)} واحد",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratio.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = StatusPassedColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 8. GPA Goal Calculator Summary
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToSimulator() }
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
                        Text("ماشین‌حساب هدف معدل", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "جزئیات و شبیه‌ساز ←",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    summary.goalResults.forEach { goal ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(goal.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    goal.status.titleFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when (goal.status) {
                                        GoalStatus.REACHED -> StatusPassedColor
                                        GoalStatus.POSSIBLE -> MaterialTheme.colorScheme.primary
                                        GoalStatus.IMPOSSIBLE -> MaterialTheme.colorScheme.error
                                    }
                                )
                            }
                            Text(
                                text = goal.requiredAverageGrade?.let {
                                    "میانگین لازم: ${DigitFormatter.formatGpa(it, usePersian)}"
                                } ?: "—",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // 9. Quick Shortcuts to Secondary Pages
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickShortcutCard("کارنامه PDF", Icons.Rounded.Assessment, onNavigateToTranscript, Modifier.weight(1f))
                QuickShortcutCard("شبیه‌ساز معدل", Icons.Rounded.AutoGraph, onNavigateToSimulator, Modifier.weight(1f))
                QuickShortcutCard("باقیمانده‌ها", Icons.Rounded.PendingActions, onNavigateToRemaining, Modifier.weight(1f))
                QuickShortcutCard("تایمر مطالعه", Icons.Rounded.Timer, onNavigateToStudyTimer, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MiniStatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ExamMetaInline(icon: ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun QuickShortcutCard(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Text(title, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}
