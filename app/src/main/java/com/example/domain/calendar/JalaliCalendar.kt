package com.example.domain.calendar

import java.time.DayOfWeek
import java.time.LocalDate

data class JalaliDate(
    val year: Int,
    val month: Int,
    val day: Int
) : Comparable<JalaliDate> {
    override fun compareTo(other: JalaliDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }
}

object DigitFormatter {
    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun formatDigits(input: String, usePersian: Boolean): String {
        if (!usePersian) return normalizeToEnglishDigits(input)
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '0'..'9' -> sb.append(persianDigits[ch - '0'])
                '.' -> sb.append('٫')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun normalizeToEnglishDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                '٫', ',' -> sb.append('.')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatNumber(value: Int, usePersian: Boolean): String =
        formatDigits(value.toString(), usePersian)

    fun formatGpa(value: Double?, usePersian: Boolean, decimals: Int = 2): String {
        if (value == null) return "—"
        val raw = String.format(java.util.Locale.US, "%.${decimals}f", value)
        return formatDigits(raw, usePersian)
    }

    fun formatTime(totalMinutes: Int, usePersian: Boolean): String {
        val h = (totalMinutes / 60).coerceIn(0, 23)
        val m = (totalMinutes % 60).coerceIn(0, 59)
        val raw = String.format(java.util.Locale.US, "%02d:%02d", h, m)
        return formatDigits(raw, usePersian)
    }
}

/**
 * Exact astronomical / algorithmic Jalali (Solar Hijri) <-> Gregorian calendar converter.
 * Verified across Iranian leap years (33-year & Borkowski breaks).
 */
object JalaliCalendar {

    val weekDayNames = listOf(
        "شنبه",
        "یکشنبه",
        "دوشنبه",
        "سه‌شنبه",
        "چهارشنبه",
        "پنج‌شنبه",
        "جمعه"
    )

    val monthNames = listOf(
        "فروردین",
        "اردیبهشت",
        "خرداد",
        "تیر",
        "مرداد",
        "شهریور",
        "مهر",
        "آبان",
        "آذر",
        "دی",
        "بهمن",
        "اسفند"
    )

    private val breaks = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181,
        1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
    )

    private data class JalaliCalInfo(
        val leap: Int,
        val gy: Int,
        val march: Int
    )

    private fun jalCal(jy: Int): JalaliCalInfo {
        val bl = breaks.size
        val gy = jy + 621
        var leapJ = -14
        var jp = breaks[0]
        var jm: Int
        var jump = 0

        require(jy >= jp && jy < breaks[bl - 1]) { "Invalid Jalali year: $jy" }

        for (i in 1 until bl) {
            jm = breaks[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ += (jump / 33) * 8 + (jump % 33) / 4
            jp = jm
        }
        var n = jy - jp
        leapJ += (n / 33) * 8 + ((n % 33) + 3) / 4
        if (jump % 33 == 4 && jump - n == 4) {
            leapJ += 1
        }
        val leapG = gy / 4 - ((gy / 100 + 1) * 3) / 4 - 150
        val march = 20 + leapJ - leapG

        if (jump - n < 6) {
            n = n - jump + ((jump + 4) / 33) * 33
        }
        var leap = (((n + 1) % 33) - 1) % 4
        if (leap == -1) leap = 4
        return JalaliCalInfo(leap = leap, gy = gy, march = march)
    }

    fun isJalaliLeapYear(jy: Int): Boolean = jalCal(jy).leap == 0

    fun daysInJalaliMonth(jy: Int, jm: Int): Int {
        return when {
            jm in 1..6 -> 31
            jm in 7..11 -> 30
            jm == 12 -> if (isJalaliLeapYear(jy)) 30 else 29
            else -> throw IllegalArgumentException("Invalid Jalali month: $jm")
        }
    }

    fun jalaliToJulianDay(jy: Int, jm: Int, jd: Int): Int {
        require(jm in 1..12) { "Invalid Jalali month: $jm" }
        val maxDay = daysInJalaliMonth(jy, jm)
        require(jd in 1..maxDay) { "Invalid Jalali day: $jd for $jy/$jm" }
        val r = jalCal(jy)
        return gregorianToJulianDay(r.gy, 3, r.march) + (jm - 1) * 31 - (jm / 7) * (jm - 7) + jd - 1
    }

    fun julianDayToJalali(jdn: Int): JalaliDate {
        val gy = julianDayToGregorian(jdn).year
        var jy = gy - 621
        val r = jalCal(jy)
        val jdn1f = gregorianToJulianDay(gy, 3, r.march)
        var k = jdn - jdn1f
        val jd: Int
        val jm: Int
        if (k >= 0) {
            if (k <= 185) {
                jm = 1 + k / 31
                jd = (k % 31) + 1
                return JalaliDate(jy, jm, jd)
            } else {
                k -= 186
            }
        } else {
            jy -= 1
            k += 179
            if (r.leap == 1) k += 1
        }
        jm = 7 + k / 30
        jd = (k % 30) + 1
        return JalaliDate(jy, jm, jd)
    }

    private fun gregorianToJulianDay(gy: Int, gm: Int, gd: Int): Int {
        var d = ((gy + ((gm - 8) / 6) + 100100) * 1461) / 4 +
            (153 * ((gm + 9) % 12) + 2) / 5 +
            gd - 34840408
        d = d - (((gy + 100100 + ((gm - 8) / 6)) / 100) * 3) / 4 + 752
        return d
    }

    private fun julianDayToGregorian(jdn: Int): LocalDate {
        var j = 4 * jdn + 139361631
        j += (((4 * jdn + 183187720) / 146097) * 3) / 4 * 4 - 3908
        val i = ((j % 1461) / 4) * 5 + 308
        val gd = (i % 153) / 5 + 1
        val gm = ((i / 153) % 12) + 1
        val gy = j / 1461 - 100100 + (8 - gm) / 6
        return LocalDate.of(gy, gm, gd)
    }

    fun toGregorian(jy: Int, jm: Int, jd: Int): LocalDate {
        val jdn = jalaliToJulianDay(jy, jm, jd)
        return julianDayToGregorian(jdn)
    }

    fun toGregorian(date: JalaliDate): LocalDate = toGregorian(date.year, date.month, date.day)

    fun toJalali(localDate: LocalDate): JalaliDate {
        val jdn = gregorianToJulianDay(localDate.year, localDate.monthValue, localDate.dayOfMonth)
        return julianDayToJalali(jdn)
    }

    fun formatJalali(date: JalaliDate, usePersianDigits: Boolean): String {
        val raw = String.format(
            java.util.Locale.US,
            "%04d/%02d/%02d",
            date.year,
            date.month,
            date.day
        )
        return DigitFormatter.formatDigits(raw, usePersianDigits)
    }

    fun formatJalaliWithMonthName(date: JalaliDate, usePersianDigits: Boolean): String {
        val dayStr = DigitFormatter.formatNumber(date.day, usePersianDigits)
        val yearStr = DigitFormatter.formatNumber(date.year, usePersianDigits)
        val monthName = monthNames.getOrElse(date.month - 1) { "" }
        return "$dayStr $monthName $yearStr"
    }

    /**
     * Maps java.time.DayOfWeek to Iranian week index: 0 = شنبه .. 6 = جمعه
     */
    fun toIranianDayIndex(dayOfWeek: DayOfWeek): Int = when (dayOfWeek) {
        DayOfWeek.SATURDAY -> 0
        DayOfWeek.SUNDAY -> 1
        DayOfWeek.MONDAY -> 2
        DayOfWeek.TUESDAY -> 3
        DayOfWeek.WEDNESDAY -> 4
        DayOfWeek.THURSDAY -> 5
        DayOfWeek.FRIDAY -> 6
    }

    fun dayName(iranianDayIndex: Int): String =
        weekDayNames.getOrElse(iranianDayIndex) { "" }
}
