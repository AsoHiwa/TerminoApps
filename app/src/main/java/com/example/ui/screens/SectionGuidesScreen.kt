package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class SectionGuide(
    val id: String,
    val title: String,
    val summary: String,
    val instructions: List<String>
)

object SectionGuideCatalog {
    val all = listOf(
        SectionGuide(
            id = "dashboard",
            title = "داشبورد",
            summary = "نمای کلی وضعیت تحصیلی و دسترسی سریع به بخش‌های پرکاربرد.",
            instructions = listOf("پروفایل و ترم فعال را از بالای صفحه انتخاب کنید.", "کارت‌های خلاصه برای رفتن به جزئیات معدل، امتحان و برنامه قابل لمس هستند.")
        ),
        SectionGuide(
            id = "curriculum",
            title = "چارت درسی",
            summary = "مدیریت درس‌ها، واحدها، ترم‌ها و نمره‌های ثبت‌شده.",
            instructions = listOf("درس را به ترم مناسب اضافه یا منتقل کنید.", "نمره را ثبت کنید تا معدل و پیشرفت تحصیلی به‌روز شود.", "برای هر تغییر، وضعیت درس و تعداد واحد معتبر را بررسی کنید.")
        ),
        SectionGuide(
            id = "schedule",
            title = "برنامه کلاسی",
            summary = "ثبت و مرور کلاس‌های هفتگی و زمان‌بندی آن‌ها.",
            instructions = listOf("روز، ساعت شروع و پایان را برای هر کلاس مشخص کنید.", "مکان و استاد اختیاری‌اند و در نمایش برنامه و ویجت استفاده می‌شوند.", "تداخل‌های زمانی را پیش از ذخیره بررسی کنید.")
        ),
        SectionGuide(
            id = "exams",
            title = "امتحانات",
            summary = "ثبت امتحان‌ها و مشاهده نزدیک‌ترین موعدها.",
            instructions = listOf("درس، تاریخ و ساعت امتحان را وارد کنید.", "مکان و شماره صندلی اختیاری‌اند و می‌توانند در ویجت نمایش داده شوند.", "امتحان‌های گذشته در شمارش معکوسِ آینده نمایش داده نمی‌شوند.")
        ),
        SectionGuide(
            id = "tools",
            title = "ابزارها",
            summary = "ورودی بخش‌های تکمیلی و ابزارهای آموزشی ترمینو.",
            instructions = listOf("ابزار موردنیاز را از فهرست انتخاب کنید.", "تنظیمات و داده‌های هر ابزار در همان بخش نگهداری می‌شوند.", "برای راهنمای هر ابزار، از دکمه راهنما در نوار بالای همان صفحه استفاده کنید.")
        ),
        SectionGuide(
            id = "remaining",
            title = "دروس باقیمانده",
            summary = "پیگیری درس‌های باقی‌مانده بر اساس چارت و وضعیت درس‌ها.",
            instructions = listOf("وضعیت درس‌ها را در چارت درسی به‌روز نگه دارید.", "واحدهای باقی‌مانده از درس‌های معتبر و تکمیل‌نشده محاسبه می‌شوند.")
        ),
        SectionGuide(
            id = "transcript",
            title = "کارنامه تحصیلی",
            summary = "مرور سابقه آموزشی و تهیه خروجی از اطلاعات.",
            instructions = listOf("اطلاعات کارنامه از پروفایل و نمره‌های ثبت‌شده ساخته می‌شود.", "پیش از خروجی PDF، ترم و نمره‌های ثبت‌شده را بازبینی کنید.")
        ),
        SectionGuide(
            id = "simulator",
            title = "شبیه‌ساز معدل",
            summary = "بررسی اثر نمره‌های فرضی بر معدل هدف.",
            instructions = listOf("برای درس‌ها نمره فرضی تعیین کنید.", "نتیجه شبیه‌سازی، نمره واقعی را تغییر نمی‌دهد.", "برای پاک‌کردن حالت فرضی از گزینه بازنشانی استفاده کنید.")
        ),
        SectionGuide(
            id = "study_timer",
            title = "تایمر مطالعه",
            summary = "ثبت جلسه‌های مطالعه برای مرور زمان صرف‌شده.",
            instructions = listOf("درس و مدت مطالعه را برای هر جلسه ثبت کنید.", "جلسه‌های ذخیره‌شده در سابقه مطالعه قابل مرورند.")
        ),
        SectionGuide(
            id = "smart_selection",
            title = "انتخاب واحد هوشمند",
            summary = "ساخت برنامه پیشنهادی از درس‌ها و محدودیت‌های شما.",
            instructions = listOf("درس‌ها و گروه‌های ارائه را وارد یا همگام کنید.", "حداقل و حداکثر واحد و محدودیت‌های زمانی را تنظیم کنید.", "برنامه پیشنهادی را پیش از ثبت نهایی با برنامه رسمی تطبیق دهید.")
        ),
        SectionGuide(
            id = "settings",
            title = "تنظیمات",
            summary = "شخصی‌سازی ظاهر، اعلان‌ها، امنیت و پشتیبان‌گیری.",
            instructions = listOf("تم، فونت و اندازه نوشته را مطابق نیاز انتخاب کنید.", "برای انتقال اطلاعات از پشتیبان‌گیری و بازیابی استفاده کنید.", "راهنمای کلی و آموزش بخش‌ها از همین قسمت دوباره در دسترس‌اند.")
        )
    )

    fun find(id: String): SectionGuide? = all.firstOrNull { it.id == id }
}

@Composable
fun SectionGuidesScreen(
    seenGuideIds: Set<String>,
    onOpenGuide: (SectionGuide) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                "راهنمای هر بخش را هر زمان لازم داشتید باز کنید. راهنماها فقط با انتخاب شما نمایش داده می‌شوند.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(SectionGuideCatalog.all, key = { it.id }) { guide ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("section_guide_${guide.id}")
                    .clickable { onOpenGuide(guide) },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(guide.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(guide.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (guide.id in seenGuideIds) "مشاهده‌شده • برای مرور دوباره لمس کنید" else "مشاهده‌نشده • برای شروع لمس کنید",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun SectionGuideDialog(
    guide: SectionGuide,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(guide.title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .testTag("section_guide_dialog_${guide.id}"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(guide.summary, style = MaterialTheme.typography.bodyMedium)
                guide.instructions.forEach { instruction ->
                    Text("• $instruction", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}
