package com.example

import com.example.data.export.XlsxCodec
import com.example.domain.excel.ExcelImportParser
import com.example.domain.excel.ExcelParseResult
import com.example.domain.model.AppFont
import com.example.domain.model.AppSettings
import com.example.domain.model.Course
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExcelImportParserTest {

    @Test
    fun `parser maps reordered Persian and English columns accurately and ignores title or summary rows`() {
        val sheetRows = listOf(
            listOf("لیست دروس ترم پاییز", "", "", "", ""),
            emptyList(),
            listOf("نمره", "نوع درس", "نام درس", "تعداد واحد", "کد درس", "ترم"),
            listOf("18.5", "تخصصی", "هوش مصنوعی", "3", "773099", "2"),
            listOf("", "پایه", "ریاضی مهندسی", "۳", "773098", "۱"),
            listOf("19", "عمومی", "جمع کل", "6", "", "")
        )

        val result = ExcelImportParser.parseRows(sheetRows, emptyList())
        assertTrue(result is ExcelParseResult.Success)
        val success = result as ExcelParseResult.Success

        assertEquals(2, success.rows.size)
        assertEquals("هوش مصنوعی", success.rows[0].name)
        assertEquals(CourseType.SPECIALIZED, success.rows[0].type)
        assertEquals(3, success.rows[0].credits)
        assertEquals(2, success.rows[0].termNumber)
        assertEquals(18.5, success.rows[0].grade!!, 0.001)
        assertEquals(CourseStatus.PASSED, success.rows[0].status)

        assertEquals("ریاضی مهندسی", success.rows[1].name)
        assertEquals(CourseType.BASIC, success.rows[1].type)
        assertEquals(3, success.rows[1].credits)
        assertEquals(1, success.rows[1].termNumber)
        assertEquals(CourseStatus.NOT_TAKEN, success.rows[1].status)
    }

    @Test
    fun `parser never imports course type or status keywords as course names`() {
        val sheetRows = listOf(
            listOf("کد درس", "عنوان درس", "نوع", "واحد"),
            listOf("101", "تخصصی", "تخصصی", "3"),
            listOf("102", "پایه", "پایه", "2"),
            listOf("103", "عمومی", "عمومی", "2"),
            listOf("104", "گذرانده", "عمومی", "2"),
            listOf("105", "مباحث ویژه در مهندسی نرم‌افزار", "تخصصی", "3")
        )

        val result = ExcelImportParser.parseRows(sheetRows, emptyList())
        assertTrue(result is ExcelParseResult.Success)
        val success = result as ExcelParseResult.Success

        assertEquals(1, success.rows.size)
        assertEquals("مباحث ویژه در مهندسی نرم‌افزار", success.rows[0].name)
        assertEquals(4, success.rejectedInvalidCount)
    }

    @Test
    fun `parser flags duplicate rows inside file and against existing chart without auto selecting them`() {
        val existing = listOf(
            Course(
                id = 10L,
                profileId = 1L,
                courseCode = "773001",
                name = "ساختمان داده‌ها",
                type = CourseType.SPECIALIZED,
                credits = 3,
                recommendedTerm = 1,
                actualTerm = 1,
                status = CourseStatus.IN_PROGRESS
            )
        )
        val sheetRows = listOf(
            listOf("کد درس", "نام درس", "نوع درس", "واحد"),
            listOf("773001", "ساختمان داده‌ها", "تخصصی", "3"),
            listOf("773055", "شبکه‌های عصبی", "اختیاری", "3"),
            listOf("773055", "شبکه‌های عصبی", "اختیاری", "3")
        )

        val result = ExcelImportParser.parseRows(sheetRows, existing)
        assertTrue(result is ExcelParseResult.Success)
        val success = result as ExcelParseResult.Success

        assertEquals(3, success.rows.size)
        assertTrue(success.rows[0].isDuplicateInChart)
        assertFalse(success.rows[0].isSelected)

        assertFalse(success.rows[1].isDuplicateInFile)
        assertFalse(success.rows[1].isDuplicateInChart)
        assertTrue(success.rows[1].isSelected)

        assertTrue(success.rows[2].isDuplicateInFile)
        assertFalse(success.rows[2].isSelected)
    }

    @Test
    fun `parser returns Failure when Excel headers are missing or file has only invalid rows`() {
        val unrecognized = listOf(
            listOf("ستون نامربوط", "مقدار"),
            listOf("آیتم ۱", "۱۲")
        )
        val fail1 = ExcelImportParser.parseRows(unrecognized, emptyList())
        assertTrue(fail1 is ExcelParseResult.Failure)

        val onlyTypes = listOf(
            listOf("نام درس", "واحد"),
            listOf("تخصصی", "3"),
            listOf("عمومی", "2")
        )
        val fail2 = ExcelImportParser.parseRows(onlyTypes, emptyList())
        assertTrue(fail2 is ExcelParseResult.Failure)
    }

    @Test
    fun `xlsx round-trip through XlsxCodec and ExcelImportParser succeeds`() {
        val rawRows = listOf(
            listOf("Course Name", "Credits", "Type", "Term"),
            listOf("برنامه‌نویسی موبایل", "3", "تخصصی", "3"),
            listOf("امنیت اطلاعات", "3", "specialized", "4")
        )
        val bytes = XlsxCodec.encodeSheet("Courses", rawRows)
        val decoded = XlsxCodec.decodeFirstSheet(bytes)
        val parsed = ExcelImportParser.parseRows(decoded, emptyList())
        assertTrue(parsed is ExcelParseResult.Success)
        val rows = (parsed as ExcelParseResult.Success).rows
        assertEquals(2, rows.size)
        assertEquals("برنامه‌نویسی موبایل", rows[0].name)
        assertEquals("امنیت اطلاعات", rows[1].name)
        assertEquals(4, rows[1].termNumber)
    }

    @Test
    fun `default app settings enforce dark mode and legal bundled Persian font`() {
        val defaults = AppSettings()
        assertEquals(ThemeMode.DARK, defaults.themeMode)
        assertEquals(AppFont.VAZIRMATN, defaults.selectedFont)
        assertEquals(5, AppFont.entries.size)
        assertEquals(
            listOf("VAZIRMATN", "IRAN_SANS", "AVINY", "KOODK", "MANELI"),
            AppFont.entries.map { it.name }
        )
        assertEquals(AppFont.IRAN_SANS, AppFont.fromStoredName("iranans"))
        assertEquals(AppFont.IRAN_SANS, AppFont.fromStoredName("IRAN_SANS"))
        assertEquals(AppFont.AVINY, AppFont.fromStoredName("Aviny"))
        assertEquals(AppFont.KOODK, AppFont.fromStoredName("BKoodkBd"))
        assertEquals(AppFont.MANELI, AppFont.fromStoredName("maneli"))
        assertEquals(AppFont.VAZIRMATN, AppFont.fromStoredName("SAHEL"))
        assertEquals(AppFont.VAZIRMATN, AppFont.fromStoredName("SHABNAM"))
        assertEquals(AppFont.VAZIRMATN, AppFont.fromStoredName("IBM_PLEX"))
        assertEquals(AppFont.VAZIRMATN, AppFont.fromStoredName("BALOO"))
        assertEquals(AppFont.VAZIRMATN, AppFont.fromStoredName("LALEZAR"))
    }
}
