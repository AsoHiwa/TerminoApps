package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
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
import kotlinx.coroutines.delay

@Composable
fun SplashOverlay(onFinished: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        visible = true
        delay(950)
        onFinished()
    }

    val isDark = LocalIsDarkTheme.current
    val bgColors = if (isDark) {
        listOf(Color(0xFF080A0D), Color(0xFF12161F), Color(0xFF1A160B))
    } else {
        listOf(Color(0xFFF3F7F8), Color(0xFFE3F0F3), Color(0xFFD0EDF2))
    }
    val subtitleColor = if (isDark) Color(0xFFD5DAE2) else Color(0xFF103942)
    val captionColor = if (isDark) Color(0xFFA7B0BE) else Color(0xFF475860)
    val logoSurfaceColor = if (isDark) Color(0xFF141821) else Color(0xFFFFFFFF)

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

@Composable
fun OnboardingScreen(onComplete: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Card(
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
        ) {
            Box {
                Image(
                    painter = painterResource(id = R.drawable.img_academic_hero),
                    contentDescription = "تصویر خوشامدگویی ترمینو",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                    contentScale = ContentScale.Crop
                )
                Surface(
                    color = Color(0xCC0B0D10),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_termino_logo),
                            contentDescription = null,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                        Text(
                            text = "ترمینو • Termino",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Text(
            text = "به ترمینو (Termino) خوش آمدید",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "چارت ۷۱ واحدی مهندسی کامپیوتر (دانشگاه ملی مهارت – دانشکده پسران ارومیه) به صورت کامل و آفلاین آماده استفاده است.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 520.dp)
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            OnboardingFeatureRow(
                icon = Icons.Rounded.School,
                title = "چارت کامل ۴ ترمه",
                desc = "ثبت سریع نمره، مدیریت دروس تکراری و جابه‌جایی بین ترم‌ها"
            )
            OnboardingFeatureRow(
                icon = Icons.Rounded.Calculate,
                title = "ماشین‌حساب هدف و شبیه‌ساز معدل",
                desc = "پیش‌بینی نمره لازم برای معدل‌های ۱۲، ۱۵، ۱۷ و هدف شخصی"
            )
            OnboardingFeatureRow(
                icon = Icons.Rounded.CalendarMonth,
                title = "تقویم شمسی، برنامه هفتگی و امتحانات",
                desc = "تشخیص تداخل کلاسی، هشدار امتحانات فشرده و خروجی PDF کارنامه"
            )
            OnboardingFeatureRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "کاملاً آفلاین و امن",
                desc = "بدون نیاز به اینترنت با قابلیت پشتیبان‌گیری JSON و ورود/خروج اکسل"
            )
        }

        Spacer(Modifier.height(6.dp))
        Button(
            onClick = onComplete,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .height(52.dp)
                .testTag("onboarding_start_button"),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("شروع استفاده از ترمینو", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun OnboardingFeatureRow(
    icon: ImageVector,
    title: String,
    desc: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AppLockScreen(
    expectedPin: String,
    biometricEnabled: Boolean,
    usePersianDigits: Boolean = true,
    onRequestBiometric: () -> Unit,
    onUnlocked: () -> Unit
) {
    val pinLength = expectedPin.length.coerceIn(4, 8)
    var pinInput by remember(expectedPin) { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled) {
            onRequestBiometric()
        }
    }

    fun onDigitPressed(digit: Int) {
        if (pinInput.length >= pinLength) return
        val next = (pinInput + digit.toString())
        pinInput = next
        isError = false
        if (next.length == pinLength) {
            if (next == expectedPin) {
                onUnlocked()
            } else {
                isError = true
            }
        }
    }

    fun onBackspace() {
        if (pinInput.isNotEmpty()) {
            pinInput = pinInput.dropLast(1)
            isError = false
        }
    }

    fun onClear() {
        pinInput = ""
        isError = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = "قفل برنامه ترمینو",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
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
                        text = "رمز ${DigitFormatter.formatNumber(pinLength, usePersianDigits)} رقمی خود را وارد کنید",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                // Individual PIN Digit Boxes (always LTR for left-to-right digit order)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pin_boxes_row"),
                        horizontalArrangement = Arrangement.spacedBy(
                            if (pinLength > 6) 6.dp else 10.dp,
                            Alignment.CenterHorizontally
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(pinLength) { index ->
                            val isFilled = index < pinInput.length
                            val isActive = index == pinInput.length && !isError
                            val borderColor by animateColorAsState(
                                targetValue = when {
                                    isError -> MaterialTheme.colorScheme.error
                                    isFilled || isActive -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outline
                                },
                                label = "pin_box_border"
                            )
                            val boxBg by animateColorAsState(
                                targetValue = when {
                                    isError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                    isFilled -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                label = "pin_box_bg"
                            )
                            val boxSize = if (pinLength > 6) 36.dp else 48.dp

                            Box(
                                modifier = Modifier
                                    .size(width = boxSize, height = boxSize + 6.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(boxBg)
                                    .border(
                                        width = if (isActive || isError || isFilled) 2.dp else 1.dp,
                                        color = borderColor,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .testTag("pin_box_$index"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isFilled) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isError) MaterialTheme.colorScheme.error
                                                else MaterialTheme.colorScheme.primary
                                            )
                                    )
                                } else if (isActive) {
                                    Box(
                                        modifier = Modifier
                                            .width(12.dp)
                                            .height(2.5.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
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

                // Built-in Dark + Gold Numeric Keypad (rendered LTR like standard dialers)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val rows = listOf(
                            listOf(1, 2, 3),
                            listOf(4, 5, 6),
                            listOf(7, 8, 9)
                        )
                        rows.forEach { rowDigits ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                            ) {
                                rowDigits.forEach { digit ->
                                    PinKeypadDigitButton(
                                        digit = digit,
                                        usePersianDigits = usePersianDigits,
                                        onClick = { onDigitPressed(digit) }
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PinKeypadActionButton(
                                icon = Icons.Rounded.ClearAll,
                                contentDescription = "پاک کردن همه",
                                testTag = "pin_clear",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                onClick = { onClear() }
                            )
                            PinKeypadDigitButton(
                                digit = 0,
                                usePersianDigits = usePersianDigits,
                                onClick = { onDigitPressed(0) }
                            )
                            PinKeypadActionButton(
                                icon = Icons.AutoMirrored.Rounded.Backspace,
                                contentDescription = "حذف آخرین رقم",
                                testTag = "pin_backspace",
                                tint = MaterialTheme.colorScheme.error,
                                onClick = { onBackspace() }
                            )
                        }
                    }
                }

                if (biometricEnabled) {
                    OutlinedButton(
                        onClick = onRequestBiometric,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(14.dp),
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
    usePersianDigits: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("pin_key_$digit")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = DigitFormatter.formatNumber(digit, usePersianDigits),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PinKeypadActionButton(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .size(56.dp)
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
