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
    EMERALD("زمردی")
}

enum class AppFont(val titleFa: String, val subtitleFa: String) {
    VAZIRMATN("وزیرمتن (پیش‌فرض)", "فونت استاندارد، مدرن و خوانای فارسی"),
    IBM_PLEX("آی‌بی‌ام پلکس فارسی", "سبک هندسی و منظم برای خوانایی بالا"),
    BALOO("بالو فارسی", "فونت نرم، گرد و دوستانه با خوانایی بالا"),
    LALEZAR("لاله‌زار", "فونت متمایز، پرقدرت و نمایشی فارسی")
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

