package com.example.domain.model

enum class CourseType(val titleFa: String) {
    GENERAL("عمومی"),
    BASIC("پایه"),
    SPECIALIZED("تخصصی"),
    ELECTIVE("اختیاری")
}

enum class CourseStatus(val titleFa: String) {
    NOT_TAKEN("اخذنشده"),
    IN_PROGRESS("انتخابی / در حال اخذ"),
    PASSED("گذرانده"),
    FAILED("مشروط")
}

enum class RepeatCoursePolicy(val titleFa: String) {
    LATEST_ONLY("فقط آخرین نمره اخذشده"),
    ALL_ATTEMPTS("محاسبه تمام دفعات اخذ")
}

enum class WeekParity(val titleFa: String) {
    ALL("هر هفته"),
    EVEN("هفته زوج"),
    ODD("هفته فرد")
}

enum class ThemeMode(val titleFa: String) {
    SYSTEM("خودکار (مطابق سیستم)"),
    LIGHT("روشن"),
    DARK("تاریک"),
    OCEAN("اقیانوسی"),
    CREAMY("کرمی");

    companion object {
        fun fromStoredName(raw: String?): ThemeMode {
            val normalized = raw?.trim()?.uppercase() ?: return DARK
            return when (normalized) {
                "CREAMY", "CREAM", "EMERALD" -> CREAMY
                else -> runCatching { valueOf(normalized) }.getOrDefault(DARK)
            }
        }
    }
}

enum class AppFont(val titleFa: String, val subtitleFa: String) {
    VAZIRMATN("وزیر (پیش‌فرض)", "فونت استاندارد، مدرن و خوانای فارسی"),
    IRAN_SANS("ایران‌سنس", "فونت رسمی، منظم و بسیار خوانا برای متن و اعداد"),
    AVINY("آوینی", "فونت خوش‌فرم و چشم‌نواز برای تیترها و کارت‌ها"),
    KOODK("کودک", "فونت پرقدرت، گرد و متمایز با خوانایی بالا"),
    MANELI("مانلی", "فونت مدرن، فانتزی و دلنشین فارسی");

    companion object {
        fun fromStoredName(raw: String?): AppFont {
            val normalized = raw?.trim()?.uppercase() ?: return VAZIRMATN
            return when (normalized) {
                "VAZIR", "VAZIRMATN" -> VAZIRMATN
                "IRANSANS", "IRAN_SANS", "IRANANS" -> IRAN_SANS
                "AVINY" -> AVINY
                "KOODK", "KOODAK", "BKOODKBD" -> KOODK
                "MANELI" -> MANELI
                "SAHEL", "SHABNAM", "IBM_PLEX", "BALOO", "LALEZAR" -> VAZIRMATN
                else -> runCatching { valueOf(normalized) }.getOrDefault(VAZIRMATN)
            }
        }
    }
}

enum class GpaLevel(val code: String, val titleFa: String) {
    A("A", "عالی"),
    B("B", "خوب"),
    C("C", "ضعیف"),
    D("D", "خطرناک"),
    NONE("—", "نامشخص")
}

enum class GoalStatus(val titleFa: String) {
    REACHED("به هدف رسیده‌ای"),
    POSSIBLE("رسیدن به هدف ممکن است"),
    IMPOSSIBLE("رسیدن به هدف غیرممکن است")
}

enum class TermType(val titleFa: String, val badgeFa: String) {
    REGULAR("عادی", "عادی"),
    EXTENDED("سنوات اضافه / کمیسیون", "سنوات اضافه"),
    SUMMER("ترم تابستان", "تابستان")
}

