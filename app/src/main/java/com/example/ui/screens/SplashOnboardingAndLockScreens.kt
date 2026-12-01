package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.calendar.DigitFormatter
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalTerminoExtendedPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashOverlay(onFinished: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        visible = true
        delay(950)
        onFinished()
    }

    val isDark = LocalIsDarkTheme.current
    val extendedPalette = LocalTerminoExtendedPalette.current
    val bgColors = if (isDark) {
        extendedPalette.splashGradientColors
    } else {
        listOf(Color(0xFFF3F7F8), Color(0xFFE3F0F3), Color(0xFFD0EDF2))
    }
    val subtitleColor = if (isDark) Color(0xFFD5DAE2) else Color(0xFF103942)
    val captionColor = if (isDark) Color(0xFFA7B0BE) else Color(0xFF475860)
    val logoSurfaceColor = MaterialTheme.colorScheme.surface

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colors = bgColors)),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + scaleIn(initialScale = 0.85f)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                    color = logoSurfaceColor,
                    modifier = Modifier.size(116.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_termino_logo),
                        contentDescription = "لوگوی ترمینو",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                            .clip(RoundedCornerShape(22.dp)),
                        contentScale = ContentScale.Fit
                    )
                }
                Text(
                    text = "ترمینو",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "TERMINO",
                    style = MaterialTheme.typography.labelLarge,
                    color = subtitleColor,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "مدیریت هوشمند چارت تحصیلی، معدل و امتحانات",
                    style = MaterialTheme.typography.bodyMedium,
                    color = captionColor,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private data class OnboardingStepData(
    val icon: ImageVector,
    val badge: String,
    val title: String,
    val summary: String,
    val highlights: List<String>
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(onComplete: () -> Unit) {
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val steps = remember {
        listOf(
            OnboardingStepData(
                icon = Icons.Rounded.School,
                badge = "چارت و پروفایل‌ها",
                title = "مدیریت پروفایل‌ها و چارت کامل دانشگاهی",
                summary = "ساخت پروفایل‌های مجزا، ویرایش چارت درسی ۷۱ واحدی و پشتیبانی از ترم‌های عادی ۱ تا ۴، ترم‌های سنواتی ۵ و ۶ و ترم تابستان.",
                highlights = listOf(
                    "تفکیک دروس عمومی، پایه، تخصصی و کارآموزی",
                    "افزودن ترم تابستان با حذف ایمن و بدون تخریب چارت اصلی"
                )
            ),
            OnboardingStepData(
                icon = Icons.Rounded.TableChart,
                badge = "ورود و خروج اکسل",
                title = "ورود و خروجی سریع فایل اکسل (XLSX)",
                summary = "چارت درسی و نمرات خود را مستقیماً از فایل اکسل وارد کنید یا نسخه مرتب XLSX برای ذخیره و ویرایش خروجی بگیرید.",
                highlights = listOf(
                    "تشخیص خودکار ستون‌های کد درس، نام، واحد، ترم و نمره",
                    "پشتیبانی از اعداد فارسی و انگلیسی"
                )
            ),
            OnboardingStepData(
                icon = Icons.Rounded.DocumentScanner,
                badge = "OCR و PDF",
                title = "استخراج هوشمند چارت از PDF و عکس",
                summary = "فایل PDF یا تصویر گزارش انتخاب واحد را انتخاب کنید تا متن و ساختار جدولی دروس به صورت خودکار و آفلاین استخراج شود.",
                highlights = listOf(
                    "تحلیل مختصات دو‌بعدی سطرها و ستون‌های جدول",
                    "پشتیبانی از حروف چسبان و فرم‌های نمایشی فارسی"
                )
            ),
            OnboardingStepData(
                icon = Icons.Rounded.AutoAwesome,
                badge = "انتخاب واحد هوشمند",
                title = "چیدمان بهینه دروس بدون تداخل",
                summary = "دروس ارائه‌شده ترم را وارد کنید تا ترمینو بهترین برنامه‌های کلاسی را بدون تداخل ساعت کلاس یا تاریخ امتحان پیشنهاد دهد.",
                highlights = listOf(
                    "فیلتر براساس کمترین روز حضور، شروع دیرتر یا تعطیلی میان‌هفته",
                    "اعمال مستقیم برنامه برگزیده روی ترم جاری"
                )
            ),
            OnboardingStepData(
                icon = Icons.Rounded.Calculate,
                badge = "معدل و شبیه‌ساز",
                title = "محاسبه دقیق معدل، دروس تکراری و شبیه‌ساز",
                summary = "نمره‌ها را ثبت کنید، سیاست احتساب دروس تکراری را تعیین نمایید و نمره موردنیاز برای رسیدن به معدل هدف را محاسبه کنید.",
                highlights = listOf(
                    "پشتیبانی از اهداف ۱۲، ۱۵، ۱۷ و معدل هدف شخصی",
                    "خروجی کارنامه رسمی PDF دوسطحی و چندستونی"
                )
            ),
            OnboardingStepData(
                icon = Icons.Rounded.CalendarMonth,
                badge = "برنامه و آلارم کلاس",
                title = "برنامه هفتگی، امتحانات و هشدار قبل از کلاس",
                summary = "برنامه کلاسی با تفکیک هفته‌های زوج و فرد، شمارش معکوس امتحانات، خروجی تصویر HD و تنظیم زمان آلارم پیش از شروع کلاس.",
                highlights = listOf(
                    "تنظیم زمان هشدار از ۵ تا ۲۴۰ دقیقه قبل از کلاس (پیش‌فرض ۳۰ دقیقه)",
                    "تقویم شمسی دقیق با هشدار امتحانات فشرده"
                )
            ),
            OnboardingStepData(
                icon = Icons.Rounded.Backup,
                badge = "پشتیبان‌گیری امن",
                title = "ذخیره و بازیابی کامل JSON در حافظه گوشی",
                summary = "با یک لمس از تمام پروفایل‌ها، دروس، برنامه‌ها و تنظیمات خود فایل پشتیبان JSON در مسیر دلخواه گوشی ذخیره و بازیابی کنید.",
                highlights = listOf(
                    "بدون نیاز به اینترنت یا حساب کاربری آنلاین",
                    "قفل برنامه رمزدار (PBKDF2) و پشتیبانی از اثر انگشت"
                )
            ),
            OnboardingStepData(
                icon = Icons.Rounded.Widgets,
                badge = "ویجت‌های شیشه‌ای",
                title = "سه ویجت حرفه‌ای برای صفحه اصلی گوشی",
                summary = "ویجت شمارش معکوس امتحانات، کلاس بعدی و پیشرفت تحصیلی را با سبک شیشه‌ای، حالت تاریک/روشن و تنظیم شفافیت روی صفحه بگذارید.",
                highlights = listOf(
                    "قابل تنظیم اندازه و تطبیق خودکار چیدمان",
                    "به‌روزرسانی فوری هنگام تغییر برنامه یا امتحان"
                )
            )
        )
    }

    val pagerState = rememberPagerState(pageCount = { steps.size })
    val currentPage = pagerState.currentPage
    val isLastPage = currentPage == steps.lastIndex

    val extendedPalette = LocalTerminoExtendedPalette.current
    val bgGradient = if (isDark) {
        extendedPalette.splashGradientColors
    } else {
        listOf(Color(0xFFF3F8FA), Color(0xFFE7F2F5), Color(0xFFFAF6EB))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(bgGradient))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Bar: Brand + Step Indicator + Always-Visible Skip Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_termino_logo),
                    contentDescription = "لوگوی ترمینو",
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Column {
                    Text(
                        text = "آشنایی با ترمینو",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "مرحله ${DigitFormatter.formatNumber(currentPage + 1, true)} از ${DigitFormatter.formatNumber(steps.size, true)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            TextButton(
                onClick = onComplete,
                modifier = Modifier.testTag("onboarding_skip_button")
            ) {
                Text(
                    text = "رد کردن راهنما",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Main 8-Step HorizontalPager
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .widthIn(max = 560.dp)
                .testTag("onboarding_pager")
        ) { pageIndex ->
            val step = steps[pageIndex]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (pageIndex == 0) {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box {
                            Image(
                                painter = painterResource(id = R.drawable.img_academic_hero),
                                contentDescription = "تصویر خوشامدگویی ترمینو",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(148.dp),
                                contentScale = ContentScale.Crop
                            )
                            Surface(
                                color = Color(0xCC0B0D10),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = step.badge,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.16f else 0.12f),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        shape = CircleShape,
                        modifier = Modifier.size(96.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = step.icon,
                                contentDescription = step.title,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(46.dp)
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = step.badge,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = step.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = step.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            step.highlights.forEach { bullet ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = bullet,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Animated Step Indicator Dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            repeat(steps.size) { index ->
                val isSelected = index == currentPage
                val dotWidth by animateDpAsState(
                    targetValue = if (isSelected) 22.dp else 8.dp,
                    label = "onboarding_dot_w"
                )
                Box(
                    modifier = Modifier
                        .height(8.dp)
                        .width(dotWidth)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                        .clickable {
                            scope.launch { pagerState.animateScrollToPage(index) }
                        }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Bottom Navigation Row (Previous / Next / Start)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (currentPage > 0) {
                OutlinedButton(
                    onClick = { scope.launch { pagerState.animateScrollToPage(currentPage - 1) } },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("onboarding_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("قبلی", fontWeight = FontWeight.SemiBold)
                }
            }

            if (isLastPage) {
                Button(
                    onClick = onComplete,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("onboarding_start_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        "شروع استفاده از ترمینو",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Button(
                    onClick = { scope.launch { pagerState.animateScrollToPage(currentPage + 1) } },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("onboarding_next_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("مرحله بعد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AppLockScreen(
    expectedPin: String? = null,
    pinLength: Int = expectedPin?.length?.coerceIn(4, 8) ?: 4,
    biometricEnabled: Boolean,
    usePersianDigits: Boolean = true,
    onRequestBiometric: () -> Unit,
    onVerifyPin: (suspend (String) -> Boolean)? = null,
    onUnlocked: () -> Unit
) {
    val effectiveLength = pinLength.coerceIn(4, 8)
    var pinInput by remember(effectiveLength, expectedPin) { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current

    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled) {
            onRequestBiometric()
        }
    }

    fun onDigitPressed(digit: Int) {
        if (isVerifying || pinInput.length >= effectiveLength) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val next = pinInput + digit.toString()
        pinInput = next
        isError = false
        if (next.length == effectiveLength) {
            if (onVerifyPin != null) {
                isVerifying = true
                scope.launch {
                    val ok = runCatching { onVerifyPin(next) }.getOrDefault(false)
                    isVerifying = false
                    if (ok) {
                        onUnlocked()
                    } else {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        isError = true
                        pinInput = ""
                    }
                }
            } else {
                val matched = expectedPin != null && next == expectedPin
                if (matched) {
                    onUnlocked()
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    isError = true
                }
            }
        }
    }

    fun onBackspace() {
        if (isVerifying || pinInput.isEmpty()) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        pinInput = pinInput.dropLast(1)
        isError = false
    }

    fun onClear() {
        if (isVerifying) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        pinInput = ""
        isError = false
    }

    val extendedPalette = LocalTerminoExtendedPalette.current
    val backdropGradient = if (isDark) {
        extendedPalette.splashGradientColors
    } else {
        listOf(Color(0xFFEFF6F8), Color(0xFFE0EEF3), Color(0xFFD2E8EE))
    }
    val glassSurfaceColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.88f else 0.94f)
    val glassBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.35f else 0.25f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(backdropGradient))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = glassSurfaceColor),
            border = BorderStroke(1.dp, glassBorderColor),
            shape = RoundedCornerShape(30.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 390.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.65f else 0.9f),
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isVerifying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = "قفل برنامه ترمینو",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "ورود به ترمینو",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "رمز ${DigitFormatter.formatNumber(effectiveLength, usePersianDigits)} رقمی را وارد کنید",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                // Minimal iOS-inspired dot indicators (never reveal PIN digits)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .testTag("pin_boxes_row"),
                        horizontalArrangement = Arrangement.spacedBy(
                            if (effectiveLength > 6) 10.dp else 14.dp,
                            Alignment.CenterHorizontally
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(effectiveLength) { index ->
                            val isFilled = index < pinInput.length
                            val dotSize by animateDpAsState(
                                targetValue = if (isFilled) 15.dp else 13.dp,
                                label = "pin_dot_size"
                            )
                            val dotColor by animateColorAsState(
                                targetValue = when {
                                    isError -> MaterialTheme.colorScheme.error
                                    isFilled -> MaterialTheme.colorScheme.primary
                                    else -> Color.Transparent
                                },
                                label = "pin_dot_color"
                            )
                            val ringColor by animateColorAsState(
                                targetValue = when {
                                    isError -> MaterialTheme.colorScheme.error
                                    isFilled -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                                },
                                label = "pin_dot_ring"
                            )
                            Box(
                                modifier = Modifier
                                    .size(dotSize)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .border(1.8.dp, ringColor, CircleShape)
                                    .testTag("pin_box_$index")
                            )
                        }
                    }
                }

                if (isError) {
                    Text(
                        text = "رمز عبور نادرست است. دوباره تلاش کنید.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("pin_error_text")
                    )
                }

                // iOS-inspired Frosted Glass Circular Keypad (LTR digit matrix)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val rows = listOf(
                            listOf(1, 2, 3) to listOf("", "ABC", "DEF"),
                            listOf(4, 5, 6) to listOf("GHI", "JKL", "MNO"),
                            listOf(7, 8, 9) to listOf("PQRS", "TUV", "WXYZ")
                        )
                        rows.forEach { (rowDigits, subLabels) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
                            ) {
                                rowDigits.forEachIndexed { idx, digit ->
                                    PinKeypadDigitButton(
                                        digit = digit,
                                        subLabel = subLabels[idx],
                                        usePersianDigits = usePersianDigits,
                                        isDark = isDark,
                                        onClick = { onDigitPressed(digit) }
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PinKeypadActionButton(
                                icon = Icons.Rounded.ClearAll,
                                contentDescription = "پاک کردن همه",
                                testTag = "pin_clear",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                isDark = isDark,
                                onClick = { onClear() }
                            )
                            PinKeypadDigitButton(
                                digit = 0,
                                subLabel = "",
                                usePersianDigits = usePersianDigits,
                                isDark = isDark,
                                onClick = { onDigitPressed(0) }
                            )
                            PinKeypadActionButton(
                                icon = Icons.AutoMirrored.Rounded.Backspace,
                                contentDescription = "حذف آخرین رقم",
                                testTag = "pin_backspace",
                                tint = MaterialTheme.colorScheme.error,
                                isDark = isDark,
                                onClick = { onBackspace() }
                            )
                        }
                    }
                }

                if (biometricEnabled) {
                    OutlinedButton(
                        onClick = onRequestBiometric,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("ورود با اثر انگشت / بیومتریک")
                    }
                }
            }
        }
    }
}

@Composable
private fun PinKeypadDigitButton(
    digit: Int,
    subLabel: String,
    usePersianDigits: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val extendedPalette = LocalTerminoExtendedPalette.current
    val bg = if (isDark) extendedPalette.keypadSurface.copy(alpha = 0.85f) else Color(0xCCEEF4F6)
    val border = if (isDark) extendedPalette.keypadBorder else MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
    Surface(
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier
            .size(66.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("pin_key_$digit")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = DigitFormatter.formatNumber(digit, usePersianDigits),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subLabel.isNotEmpty()) {
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PinKeypadActionButton(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    tint: Color,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val extendedPalette = LocalTerminoExtendedPalette.current
    val bg = if (isDark) extendedPalette.keypadSurface.copy(alpha = 0.6f) else Color(0x99E5EFF2)
    val border = if (isDark) extendedPalette.keypadBorder.copy(alpha = 0.8f) else MaterialTheme.colorScheme.outlineVariant
    Surface(
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier
            .size(66.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
