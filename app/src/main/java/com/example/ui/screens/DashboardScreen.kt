package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.calculator.UpcomingClassWidgetItem
import com.example.domain.calculator.WidgetScheduleCalculator
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.calendar.JalaliDate
import com.example.domain.model.GoalStatus
import com.example.domain.model.ThemeMode
import com.example.ui.components.CreditDistributionBar
import com.example.ui.components.GpaLevelBadge
import com.example.ui.components.TermGpaTrendChart
import com.example.ui.theme.LocalAppThemeMode
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalTerminoExtendedPalette
import com.example.ui.theme.StatusPassedColor
import com.example.ui.theme.gpaTierColor
import com.example.ui.viewmodel.MainUiState
import com.example.widget.WidgetVisualRenderer

@Composable
fun DashboardScreen(
    state: MainUiState,
    onOpenProfiles: () -> Unit,
    onNavigateToTranscript: () -> Unit,
    onNavigateToSimulator: () -> Unit,
    onNavigateToRemaining: () -> Unit,
    onNavigateToExams: () -> Unit,
    onNavigateToSchedule: () -> Unit = {},
    onNavigateToStudyTimer: () -> Unit,
    onNavigateToSmartCourseSelection: () -> Unit = {}
) {
    val isDark = LocalIsDarkTheme.current
    val resolvedThemeMode = LocalAppThemeMode.current
    val extendedPalette = LocalTerminoExtendedPalette.current
    val summary = state.dashboardSummary ?: return
    val usePersian = state.settings.usePersianDigits
    val profile = state.activeProfile

    val coursesById = remember(state.courses) { state.courses.associateBy { it.id } }
    val upcomingClass = remember(state.schedules, coursesById, usePersian) {
        WidgetScheduleCalculator.findNearestUpcomingClass(
            schedules = state.schedules,
            coursesById = coursesById,
            usePersianDigits = usePersian
        )
    }

    val heroGradient = extendedPalette.heroGradientColors
    val heroGlowColor = extendedPalette.heroAmbientGlow.copy(alpha = if (isDark) 0.24f else 0.20f)
    val heroSubtitleColor = extendedPalette.heroSubtitleColor
    val heroGpaColor = if (isDark) MaterialTheme.colorScheme.primary else Color.White
    val heroPillBg = if (isDark) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color(0x29FFFFFF)
    val heroPillBorder = if (isDark) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else Color(0x66FFFFFF)
    val heroPillFg = if (isDark) MaterialTheme.colorScheme.primary else Color.White

    val gpaTarget = ((summary.cumulativeGpa ?: 0.0) / 20.0).toFloat().coerceIn(0f, 1f)
    val gpaProgress = remember { Animatable(0f) }
    LaunchedEffect(gpaTarget) {
        gpaProgress.animateTo(gpaTarget, animationSpec = tween(durationMillis = 800))
    }
    val curriculumTarget = (summary.progressPercent / 100.0).toFloat().coerceIn(0f, 1f)
    val curriculumProgress = remember { Animatable(0f) }
    LaunchedEffect(curriculumTarget) {
        curriculumProgress.animateTo(curriculumTarget, animationSpec = tween(durationMillis = 750))
    }
    val animatedGpaFraction = gpaProgress.value
    val animatedCurriculumFraction = curriculumProgress.value

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Modern Termino Hero Academic Command Card
        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(
                    width = 1.2.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.55f else 0.4f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(heroGradient))
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(heroGlowColor, Color.Transparent),
                                    center = Offset(size.width * 0.15f, size.height * 0.25f),
                                    radius = size.maxDimension * 0.55f
                                ),
                                radius = size.maxDimension * 0.55f,
                                center = Offset(size.width * 0.15f, size.height * 0.25f)
                            )
                        }
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Top Profile Identity + Switcher Pill
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = heroPillBg,
                                    border = BorderStroke(1.dp, heroPillBorder),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.School,
                                            contentDescription = null,
                                            tint = heroPillFg,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = profile.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color(0xFFF8FAFC),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${profile.university} • ${profile.major}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = heroSubtitleColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                onClick = onOpenProfiles,
                                color = heroPillBg,
                                border = BorderStroke(1.dp, heroPillBorder),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("switch_profile_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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

                        // Center GPA Showcase + Animated Radial Arc
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "معدل کل دوره",
                                    style = MaterialTheme.typography.labelLarge,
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
                                        color = extendedPalette.heroCardOverlay,
                                        border = BorderStroke(1.dp, heroPillBorder),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Box(modifier = Modifier.padding(2.dp)) {
                                            GpaLevelBadge(summary.cumulativeLevel)
                                        }
                                    }
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(72.dp)
                            ) {
                                val trackColor = if (isDark) Color(0x2EFFFFFF) else Color(0x33FFFFFF)
                                val arcColor = if (isDark) MaterialTheme.colorScheme.primary else Color.White
                                val secondaryArcColor = MaterialTheme.colorScheme.secondary
                                val tertiaryArcColor = MaterialTheme.colorScheme.tertiary
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeW = 7.dp.toPx()
                                    val pad = strokeW / 2f
                                    val arcSize = Size(size.width - strokeW, size.height - strokeW)
                                    drawArc(
                                        color = trackColor,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        topLeft = Offset(pad, pad),
                                        size = arcSize,
                                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                    )
                                    drawArc(
                                        brush = Brush.sweepGradient(
                                            listOf(
                                                arcColor,
                                                secondaryArcColor,
                                                tertiaryArcColor,
                                                arcColor
                                            )
                                        ),
                                        startAngle = -90f,
                                        sweepAngle = 360f * animatedGpaFraction,
                                        useCenter = false,
                                        topLeft = Offset(pad, pad),
                                        size = arcSize,
                                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${DigitFormatter.formatNumber((animatedGpaFraction * 100).toInt(), usePersian)}٪",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "از ۲۰",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = heroSubtitleColor
                                    )
                                }
                            }
                        }

                        // Frosted Bottom Strip: Term GPA / Passed Credits / Term Limit
                        Surface(
                            color = extendedPalette.heroCardOverlay.copy(alpha = if (isDark) 0.72f else 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.28f else 0.35f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HeroStatStripCell(
                                    label = "معدل ترم ${DigitFormatter.formatNumber(profile.currentTermNumber, usePersian)}",
                                    value = DigitFormatter.formatGpa(summary.currentTermStats.gpa, usePersian),
                                    highlight = summary.currentTermStats.isProbation,
                                    modifier = Modifier.weight(1f)
                                )
                                HeroStripDivider()
                                HeroStatStripCell(
                                    label = "واحد گذرانده",
                                    value = "${DigitFormatter.formatNumber(summary.passedCredits, usePersian)} / ${DigitFormatter.formatNumber(summary.totalCurriculumCredits, usePersian)}",
                                    modifier = Modifier.weight(1f)
                                )
                                HeroStripDivider()
                                HeroStatStripCell(
                                    label = "واحد انتخابی ترم",
                                    value = "${DigitFormatter.formatNumber(summary.currentTermSelectedCredits, usePersian)} / ${DigitFormatter.formatNumber(summary.maxAllowedCredits, usePersian)}",
                                    highlight = summary.isOverCreditLimit,
                                    modifier = Modifier.weight(1f)
                                )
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
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(18.dp),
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
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Bold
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

        // 3. Upcoming / Ongoing Class Card (Harmonized with Blue-Cyan-Navy Class Widget)
        if (upcomingClass != null) {
            item {
                UpcomingClassDashboardCard(
                    item = upcomingClass,
                    isDark = isDark,
                    onClick = onNavigateToSchedule
                )
            }
        }

        // 4. Next Exam Spotlight Card (Harmonized with Orange-Coral-Purple Exam Widget)
        item {
            val next = summary.nextExam
            val daysRemaining = next?.daysRemaining
            val isUrgent = daysRemaining != null && daysRemaining <= 1L
            val isSoon = daysRemaining != null && daysRemaining in 2L..3L
            val spotlightAccent = when {
                next == null -> MaterialTheme.colorScheme.outlineVariant
                isUrgent -> Color(0xFFF43F5E)
                isSoon -> Color(0xFFFB923C)
                else -> if (isDark) Color(0xFFC084FC) else MaterialTheme.colorScheme.primary
            }
            val spotlightGradient = when {
                next == null -> listOf(
                    MaterialTheme.colorScheme.surface,
                    MaterialTheme.colorScheme.surface
                )
                isUrgent -> listOf(
                    Color(0xFFF43F5E).copy(alpha = if (isDark) 0.22f else 0.11f),
                    Color(0xFF9333EA).copy(alpha = if (isDark) 0.14f else 0.06f),
                    MaterialTheme.colorScheme.surface
                )
                else -> listOf(
                    Color(0xFFEA580C).copy(alpha = if (isDark) 0.16f else 0.08f),
                    Color(0xFF7C3AED).copy(alpha = if (isDark) 0.15f else 0.07f),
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
                    .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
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
                            else -> "برنامه بعدی"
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
                                                    imageVector = if (isUrgent) Icons.Rounded.NotificationsActive else Icons.AutoMirrored.Rounded.EventNote,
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

                                val examRingTarget = daysRemaining?.let {
                                    WidgetVisualRenderer.calculateThirtyDayRingFraction(it)
                                } ?: 0.2f
                                val examRingProgress = remember { Animatable(0f) }
                                LaunchedEffect(examRingTarget) {
                                    examRingProgress.animateTo(
                                        examRingTarget,
                                        animationSpec = tween(durationMillis = 700)
                                    )
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.size(88.dp)
                                ) {
                                    val ringTrack = spotlightAccent.copy(alpha = 0.22f)
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val strokeW = 6.dp.toPx()
                                        val pad = strokeW / 2f
                                        val arcSz = Size(size.width - strokeW, size.height - strokeW)
                                        drawArc(
                                            color = ringTrack,
                                            startAngle = 0f,
                                            sweepAngle = 360f,
                                            useCenter = false,
                                            topLeft = Offset(pad, pad),
                                            size = arcSz,
                                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                        )
                                        drawArc(
                                            brush = Brush.sweepGradient(
                                                listOf(Color(0xFFFB923C), Color(0xFFF43F5E), Color(0xFFC084FC), Color(0xFFFB923C))
                                            ),
                                            startAngle = -90f,
                                            sweepAngle = 360f * examRingProgress.value,
                                            useCenter = false,
                                            topLeft = Offset(pad, pad),
                                            size = arcSz,
                                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                        )
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(8.dp)
                                    ) {
                                        Text(
                                            text = countdownMain,
                                            style = if (daysRemaining != null && daysRemaining <= 1L) {
                                                MaterialTheme.typography.titleMedium
                                            } else {
                                                MaterialTheme.typography.headlineSmall
                                            },
                                            fontWeight = FontWeight.Bold,
                                            color = if (isUrgent) Color(0xFFF43F5E) else spotlightAccent
                                        )
                                        if (countdownSub.isNotEmpty()) {
                                            Text(
                                                text = countdownSub,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                            "امتحان بعدی با تاریخ مشخص وجود ندارد"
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

        // 5. Ergonomic Quick Actions Dock
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    title = "کارنامه PDF",
                    icon = Icons.Rounded.Assessment,
                    onClick = onNavigateToTranscript,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    title = "شبیه‌ساز",
                    icon = Icons.Rounded.AutoGraph,
                    onClick = onNavigateToSimulator,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    title = "باقیمانده‌ها",
                    icon = Icons.Rounded.PendingActions,
                    onClick = onNavigateToRemaining,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    title = "تایمر مطالعه",
                    icon = Icons.Rounded.Timer,
                    onClick = onNavigateToStudyTimer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 5b. 3D Glassmorphic Smart Course Selection Shortcut Banner
        item {
            val smartBannerGradient = when (resolvedThemeMode) {
                ThemeMode.OCEAN -> listOf(Color(0xFF0D223D), Color(0xFF102A4A), Color(0xFF0E3454))
                ThemeMode.CREAMY -> listOf(Color(0xFFF6EBDD), Color(0xFFEDD9C3), Color(0xFFF6E2E5))
                ThemeMode.DARK -> listOf(
                    Color(0xFF1A2438).copy(alpha = 0.95f),
                    Color(0xFF1E1F2A).copy(alpha = 0.92f),
                    Color(0xFF2B220F).copy(alpha = 0.90f)
                )
                else -> listOf(
                    Color(0xFFE6F4F7),
                    Color(0xFFD6EEF3),
                    Color(0xFFF6EFE0)
                )
            }
            val bevelHighlightBrush = Brush.linearGradient(
                colors = if (isDark) {
                    listOf(
                        Color(0x80FFFFFF),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        Color(0x22FFFFFF)
                    )
                } else {
                    listOf(
                        Color(0xCCFFFFFF),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                    )
                }
            )
            Card(
                onClick = onNavigateToSmartCourseSelection,
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(width = 1.25.dp, brush = bevelHighlightBrush),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = if (isDark) 4.dp else 3.dp,
                    pressedElevation = 1.dp
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_smart_course_selection")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(smartBannerGradient))
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        extendedPalette.heroAmbientGlow.copy(alpha = if (isDark) 0.22f else 0.16f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.88f, size.height * 0.25f),
                                    radius = size.maxDimension * 0.45f
                                ),
                                radius = size.maxDimension * 0.45f,
                                center = Offset(size.width * 0.88f, size.height * 0.25f)
                            )
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 15.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.20f else 0.14f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.55f else 0.35f)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "انتخاب واحد هوشمند",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "انتخاب واحد هوشمند",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "چیدمان بدون تداخل کلاس و امتحان با کمترین روز حضور",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            shape = CircleShape,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Animated Curriculum Progress & Credit Distribution Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(22.dp),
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
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("پیشرفت کل دوره", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${DigitFormatter.formatNumber(summary.passedCredits, usePersian)} از ${DigitFormatter.formatNumber(summary.totalCurriculumCredits, usePersian)} واحد گذرانده شده",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "باقیمانده: ${DigitFormatter.formatNumber(summary.remainingCredits, usePersian)} واحد",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(78.dp)) {
                            val ringTrack = MaterialTheme.colorScheme.surfaceVariant
                            val ringColor = MaterialTheme.colorScheme.primary
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val sw = 7.dp.toPx()
                                val pad = sw / 2f
                                val arcSz = Size(size.width - sw, size.height - sw)
                                drawArc(
                                    color = ringTrack,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(pad, pad),
                                    size = arcSz,
                                    style = Stroke(width = sw, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = ringColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * animatedCurriculumFraction,
                                    useCenter = false,
                                    topLeft = Offset(pad, pad),
                                    size = arcSz,
                                    style = Stroke(width = sw, cap = StrokeCap.Round)
                                )
                            }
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

        // 7. Current Term Snapshot + Best/Lowest Grades
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "وضعیت ترم جاری (ترم ${DigitFormatter.formatNumber(profile.currentTermNumber, usePersian)})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = (if (summary.isOverCreditLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary).copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (summary.canExpandTo24Credits) "مجاز تا ۲۴ واحد" else "سقف ${DigitFormatter.formatNumber(summary.maxAllowedCredits, usePersian)} واحد",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (summary.isOverCreditLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniStatTile(
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            label = "تعداد دروس",
                            value = DigitFormatter.formatNumber(summary.currentTermCourseCount, usePersian),
                            modifier = Modifier.weight(1f)
                        )
                        MiniStatTile(
                            icon = Icons.AutoMirrored.Rounded.FactCheck,
                            label = "واحد انتخابی",
                            value = "${DigitFormatter.formatNumber(summary.currentTermSelectedCredits, usePersian)} / ${DigitFormatter.formatNumber(summary.maxAllowedCredits, usePersian)}",
                            modifier = Modifier.weight(1f)
                        )
                        MiniStatTile(
                            icon = Icons.Rounded.HourglassBottom,
                            label = "بدون نمره",
                            value = DigitFormatter.formatNumber(summary.ungradedCoursesCount, usePersian),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (summary.highestGrade != null || summary.lowestGrade != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            summary.highestGrade?.let { (cName, g) ->
                                Surface(
                                    color = StatusPassedColor.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, StatusPassedColor.copy(alpha = 0.35f)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = StatusPassedColor, modifier = Modifier.size(14.dp))
                                            Text("بهترین نمره", style = MaterialTheme.typography.labelSmall, color = StatusPassedColor, fontWeight = FontWeight.Bold)
                                        }
                                        Text(cName, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                val lowColor = gpaTierColor(g)
                                Surface(
                                    color = lowColor.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, lowColor.copy(alpha = 0.35f)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("کمترین نمره", style = MaterialTheme.typography.labelSmall, color = lowColor, fontWeight = FontWeight.Bold)
                                        Text(cName, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            DigitFormatter.formatGpa(g, usePersian),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = lowColor,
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

        // 8. Upgraded Term GPA Trend Chart
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(22.dp),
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text("نمودار روند معدل ترم‌ها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "مقیاس ۱۰ تا ۲۰",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TermGpaTrendChart(summary.allTermStats, usePersian)
                }
            }
        }

        // 9. Animated Course Category Summary
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    Text("خلاصه وضعیت بر اساس نوع درس", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    summary.categoryProgress.forEach { cat ->
                        val targetRatio = if (cat.totalCredits > 0) {
                            (cat.passedCredits.toFloat() / cat.totalCredits.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val animatedRatio by animateFloatAsState(
                            targetValue = targetRatio,
                            animationSpec = tween(durationMillis = 650),
                            label = "cat_progress_${cat.type.name}"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(cat.type.titleFa, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${DigitFormatter.formatNumber(cat.passedCredits, usePersian)} از ${DigitFormatter.formatNumber(cat.totalCredits, usePersian)} واحد",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { animatedRatio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = StatusPassedColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 10. GPA Goal Calculator Summary
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(22.dp),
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.TrackChanges,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text("ماشین‌حساب هدف معدل", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "جزئیات و شبیه‌ساز",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    summary.goalResults.forEach { goal ->
                        val statusColor = when (goal.status) {
                            GoalStatus.REACHED -> StatusPassedColor
                            GoalStatus.POSSIBLE -> MaterialTheme.colorScheme.primary
                            GoalStatus.IMPOSSIBLE -> MaterialTheme.colorScheme.error
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(goal.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        goal.status.titleFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Surface(
                                    color = statusColor.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = goal.requiredAverageGrade?.let {
                                            "لازم: ${DigitFormatter.formatGpa(it, usePersian)}"
                                        } ?: "—",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatStripCell(
    label: String,
    value: String,
    highlight: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFB7C4D4),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (highlight) Color(0xFFFF8F8F) else Color(0xFFF8FAFC),
            maxLines = 1
        )
    }
}

@Composable
private fun HeroStripDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(28.dp)
            .background(Color(0x30FFFFFF))
    )
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.13f),
                shape = CircleShape,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UpcomingClassDashboardCard(
    item: UpcomingClassWidgetItem,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val accent = if (item.isOngoing) {
        StatusPassedColor
    } else if (isDark) {
        Color(0xFF38BDF8)
    } else {
        Color(0xFF0E7490)
    }
    val gradient = if (item.isOngoing) {
        listOf(
            StatusPassedColor.copy(alpha = if (isDark) 0.18f else 0.10f),
            Color(0xFF0E7490).copy(alpha = if (isDark) 0.12f else 0.05f),
            MaterialTheme.colorScheme.surface
        )
    } else {
        listOf(
            Color(0xFF0891B2).copy(alpha = if (isDark) 0.18f else 0.09f),
            Color(0xFF1E40AF).copy(alpha = if (isDark) 0.13f else 0.05f),
            MaterialTheme.colorScheme.surface
        )
    }
    val dayChip = when {
        item.isOngoing -> "در حال برگزاری"
        item.isToday -> "امروز • ${item.dayName}"
        item.isTomorrow -> "فردا • ${item.dayName}"
        else -> item.dayName
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(
            width = if (item.isOngoing) 1.4.dp else 1.dp,
            color = accent.copy(alpha = if (item.isOngoing) 0.72f else 0.45f)
        ),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("upcoming_class_card")
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(gradient))
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = accent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.School,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "کلاس بعدی",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Surface(
                            color = if (item.isOngoing) StatusPassedColor else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = dayChip,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (item.isOngoing) FontWeight.Bold else FontWeight.Medium,
                                color = if (item.isOngoing) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Surface(
                        color = accent,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (item.isOngoing) "تا ${item.endTimeText}" else "شروع ${item.startTimeText}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (item.isOngoing || !isDark) Color.White else Color(0xFF061B2E),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                AnimatedContent(targetState = item, label = "upcoming_class_content") { currentItem ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = currentItem.courseName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ExamMetaInline(
                                    icon = Icons.Rounded.Schedule,
                                    text = currentItem.timeRangeText
                                )
                                if (currentItem.location.isNotBlank()) {
                                    ExamMetaInline(
                                        icon = Icons.Rounded.LocationOn,
                                        text = currentItem.location
                                    )
                                }
                                if (currentItem.instructor.isNotBlank()) {
                                    ExamMetaInline(
                                        icon = Icons.Rounded.Person,
                                        text = currentItem.instructor
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = StatusPassedColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = currentItem.remainingText,
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusPassedColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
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
