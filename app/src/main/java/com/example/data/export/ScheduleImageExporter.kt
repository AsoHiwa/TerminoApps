package com.example.data.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.calendar.JalaliDate
import com.example.domain.model.AppFont
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.ExamCountdownItem
import com.example.domain.model.StudentProfile
import com.example.domain.model.WeekParity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

data class SavedImageResult(
    val uri: Uri,
    val displayName: String,
    val savedToMediaStore: Boolean
)

/**
 * Generates compact, high-readability RTL Persian PNG cards (1080px wide) for
 * the student's Weekly Class Schedule and Exam Schedule, keeping the Time/Date
 * column immediately adjacent (Right-to-Left) to each course's details.
 */
@Singleton
class ScheduleImageExporter @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val imageWidth = 1080
    private val outerMargin = 36f
    private val contentWidth = imageWidth - outerMargin * 2f // 1008f

    fun renderWeeklySchedulePng(
        profile: StudentProfile,
        schedules: List<ClassSchedule>,
        coursesById: Map<Long, Course>,
        usePersianDigits: Boolean,
        selectedFont: AppFont
    ): ByteArray {
        val typeface = resolveTypeface(selectedFont)
        val grouped = schedules
            .sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes }))
            .groupBy { it.dayOfWeek }
            .toSortedMap()

        val daysToRender = (0..5).filter { grouped.containsKey(it) } +
            if (grouped.containsKey(6)) listOf(6) else emptyList()

        val titlePaint = makePaint(typeface, 38f, Color.WHITE, bold = true)
        val subTitlePaint = makePaint(typeface, 21f, Color.parseColor("#E6D5A8"))
        val dayHeaderPaint = makePaint(typeface, 26f, Color.parseColor("#D4AF37"), bold = true)
        val dayCountPaint = makePaint(typeface, 20f, Color.parseColor("#CBD5E1"), bold = true)
        val courseTitlePaint = makePaint(typeface, 25f, Color.parseColor("#F8FAFC"), bold = true)
        val metaPaint = makePaint(typeface, 20f, Color.parseColor("#94A3B8"))
        val badgePaint = makePaint(typeface, 20f, Color.parseColor("#111827"), bold = true)
        val parityTextPaint = makePaint(typeface, 18f, Color.parseColor("#93C5FD"), bold = true)
        val emptyPaint = makePaint(typeface, 24f, Color.parseColor("#CBD5E1"))
        val footerPaint = makePaint(typeface, 19f, Color.parseColor("#64748B"))

        // Compact RTL column coordinates (Right = Time/Parity, Divider, Left = Course Info anchored right next to divider)
        val cardLeft = outerMargin
        val cardRight = imageWidth - outerMargin
        val timeColRight = cardRight - 20f          // 1024
        val timeColLeft = timeColRight - 210f       // 814 (210px wide pill)
        val dividerX = timeColLeft - 18f            // 796
        val infoColRight = dividerX - 18f           // 778 (RTL text starts here, just 36px from time pill!)
        val infoColLeft = cardLeft + 22f            // 58
        val infoColWidth = infoColRight - infoColLeft // 720

        // Pass 1: Measure exact height per day card & row
        val headerTop = 32f
        val headerHeight = 148f
        val topAfterHeader = headerTop + headerHeight + 24f
        val dayHeaderHeight = 52f
        val rowPadV = 16f

        data class MeasuredScheduleRow(
            val sched: ClassSchedule,
            val courseName: String,
            val details: String,
            val nameHeight: Float,
            val detailsHeight: Float,
            val rowHeight: Float
        )

        val measuredDays = daysToRender.map { dayIdx ->
            val rows = grouped[dayIdx].orEmpty().map { sched ->
                val cName = coursesById[sched.courseId]?.name ?: "درس"
                val details = buildScheduleDetails(sched)
                val nameH = measureRtlHeight(cName, courseTitlePaint, infoColWidth.toInt())
                val detailsH = if (details.isNotEmpty()) {
                    measureRtlHeight(details, metaPaint, infoColWidth.toInt())
                } else 0f
                val leftTextH = nameH + (if (detailsH > 0f) 6f + detailsH else 0f)
                val rightColMinH = if (sched.weekParity != WeekParity.ALL) 78f else 42f
                val rowH = max(leftTextH, rightColMinH) + rowPadV * 2f
                MeasuredScheduleRow(sched, cName, details, nameH, detailsH, rowH)
            }
            dayIdx to rows
        }

        var bodyHeight = 0f
        if (measuredDays.isEmpty()) {
            bodyHeight = 140f
        } else {
            for ((_, rows) in measuredDays) {
                bodyHeight += dayHeaderHeight + rows.sumOf { it.rowHeight.toDouble() }.toFloat() + 18f
            }
        }
        val footerHeight = 68f
        val totalHeight = (topAfterHeader + bodyHeight + footerHeight).toInt().coerceAtLeast(480)

        val bitmap = Bitmap.createBitmap(imageWidth, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawPosterBackground(canvas, totalHeight)

        drawHeroBanner(
            canvas = canvas,
            rect = RectF(outerMargin, headerTop, imageWidth - outerMargin, headerTop + headerHeight),
            title = "برنامه هفتگی کلاس‌ها",
            subtitle = "${profile.fullName} • ${profile.major} • ترم ${DigitFormatter.formatNumber(profile.currentTermNumber, usePersianDigits)}",
            titlePaint = titlePaint,
            subtitlePaint = subTitlePaint
        )

        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#161A22") }
        val cardHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1D2434") }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A3244")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val rowSepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#262E3F")
            strokeWidth = 1.5f
        }
        val colDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#323D54")
            strokeWidth = 2f
        }
        val timePillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D4AF37") }
        val parityPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E3A5F") }

        var y = topAfterHeader
        if (measuredDays.isEmpty()) {
            val rect = RectF(cardLeft, y, cardRight, y + 116f)
            canvas.drawRoundRect(rect, 20f, 20f, cardFillPaint)
            canvas.drawRoundRect(rect, 20f, 20f, cardBorderPaint)
            drawRtlText(
                canvas,
                "هنوز کلاس هفتگی در ترمینو ثبت نشده است.",
                emptyPaint,
                cardLeft + 24f,
                contentWidth - 48f,
                y + 40f,
                Layout.Alignment.ALIGN_CENTER
            )
        } else {
            for ((dayIdx, rows) in measuredDays) {
                val cardHeight = dayHeaderHeight + rows.sumOf { it.rowHeight.toDouble() }.toFloat()
                val cardRect = RectF(cardLeft, y, cardRight, y + cardHeight)

                canvas.drawRoundRect(cardRect, 20f, 20f, cardFillPaint)

                // Top header band with rounded top corners
                val headerRect = RectF(cardLeft, y, cardRight, y + dayHeaderHeight)
                val headerPath = Path().apply {
                    addRoundRect(
                        headerRect,
                        floatArrayOf(20f, 20f, 20f, 20f, 0f, 0f, 0f, 0f),
                        Path.Direction.CW
                    )
                }
                canvas.drawPath(headerPath, cardHeaderPaint)

                drawRtlText(
                    canvas,
                    JalaliCalendar.dayName(dayIdx),
                    dayHeaderPaint,
                    infoColLeft,
                    contentWidth - 44f,
                    y + 10f
                )
                drawRtlText(
                    canvas,
                    "${DigitFormatter.formatNumber(rows.size, usePersianDigits)} کلاس",
                    dayCountPaint,
                    infoColLeft,
                    180f,
                    y + 13f,
                    Layout.Alignment.ALIGN_OPPOSITE
                )

                var rowY = y + dayHeaderHeight
                rows.forEachIndexed { idx, item ->
                    if (idx > 0) {
                        canvas.drawLine(cardLeft + 18f, rowY, cardRight - 18f, rowY, rowSepPaint)
                    } else {
                        canvas.drawLine(cardLeft, rowY, cardRight, rowY, rowSepPaint)
                    }

                    val rowBottom = rowY + item.rowHeight
                    val sched = item.sched

                    // Vertical subtle divider between Time column (Right) and Course Info (Left)
                    canvas.drawLine(dividerX, rowY + 14f, dividerX, rowBottom - 14f, colDividerPaint)

                    // Time pill (Right column)
                    val timeTop = rowY + rowPadV
                    val pillRect = RectF(timeColLeft, timeTop, timeColRight, timeTop + 40f)
                    canvas.drawRoundRect(pillRect, 12f, 12f, timePillPaint)
                    val timeLabel = "${DigitFormatter.formatTime(sched.startMinutes, usePersianDigits)} تا ${DigitFormatter.formatTime(sched.endMinutes, usePersianDigits)}"
                    drawRtlText(
                        canvas,
                        timeLabel,
                        badgePaint,
                        pillRect.left + 6f,
                        pillRect.width() - 12f,
                        pillRect.top + 7f,
                        Layout.Alignment.ALIGN_CENTER
                    )

                    if (sched.weekParity != WeekParity.ALL) {
                        val parityRect = RectF(timeColLeft, timeTop + 46f, timeColRight, timeTop + 76f)
                        canvas.drawRoundRect(parityRect, 9f, 9f, parityPillPaint)
                        drawRtlText(
                            canvas,
                            sched.weekParity.titleFa,
                            parityTextPaint,
                            parityRect.left + 6f,
                            parityRect.width() - 12f,
                            parityRect.top + 4f,
                            Layout.Alignment.ALIGN_CENTER
                        )
                    }

                    // Course title & details immediately to the left of the divider (RTL right-aligned to infoColRight)
                    drawRtlText(
                        canvas,
                        item.courseName,
                        courseTitlePaint,
                        infoColLeft,
                        infoColWidth,
                        rowY + rowPadV + 2f
                    )
                    if (item.details.isNotEmpty()) {
                        drawRtlText(
                            canvas,
                            item.details,
                            metaPaint,
                            infoColLeft,
                            infoColWidth,
                            rowY + rowPadV + 2f + item.nameHeight + 6f
                        )
                    }

                    rowY = rowBottom
                }

                canvas.drawRoundRect(cardRect, 20f, 20f, cardBorderPaint)
                y += cardHeight + 18f
            }
        }

        val todayJalali = JalaliCalendar.formatJalali(JalaliCalendar.toJalali(LocalDate.now()), usePersianDigits)
        drawRtlText(
            canvas,
            "تولیدشده با اپلیکیشن ترمینو (Termino) • تاریخ: $todayJalali",
            footerPaint,
            outerMargin,
            contentWidth,
            totalHeight - 46f,
            Layout.Alignment.ALIGN_CENTER
        )

        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
        bitmap.recycle()
        return baos.toByteArray()
    }

    fun renderExamSchedulePng(
        profile: StudentProfile,
        datedExams: List<ExamCountdownItem>,
        undatedExams: List<ExamCountdownItem>,
        usePersianDigits: Boolean,
        selectedFont: AppFont
    ): ByteArray {
        val typeface = resolveTypeface(selectedFont)
        val titlePaint = makePaint(typeface, 38f, Color.WHITE, bold = true)
        val subTitlePaint = makePaint(typeface, 21f, Color.parseColor("#E6D5A8"))
        val sectionHeaderPaint = makePaint(typeface, 25f, Color.parseColor("#D4AF37"), bold = true)
        val sectionCountPaint = makePaint(typeface, 20f, Color.parseColor("#CBD5E1"), bold = true)
        val courseTitlePaint = makePaint(typeface, 25f, Color.parseColor("#F8FAFC"), bold = true)
        val dateColPaint = makePaint(typeface, 20f, Color.parseColor("#E2E8F0"), bold = true)
        val metaPaint = makePaint(typeface, 20f, Color.parseColor("#94A3B8"))
        val badgePaint = makePaint(typeface, 19f, Color.parseColor("#111827"), bold = true)
        val emptyPaint = makePaint(typeface, 24f, Color.parseColor("#CBD5E1"))
        val footerPaint = makePaint(typeface, 19f, Color.parseColor("#64748B"))

        val allSections = mutableListOf<Pair<String, List<ExamCountdownItem>>>()
        if (datedExams.isNotEmpty()) allSections += "امتحانات زمان‌بندی‌شده" to datedExams
        if (undatedExams.isNotEmpty()) allSections += "امتحانات بدون تاریخ اعلام‌شده" to undatedExams

        // Compact RTL column layout (Right = Countdown + Date/Time, Divider, Left = Course Title + Hall/Seat anchored right next to divider)
        val cardLeft = outerMargin
        val cardRight = imageWidth - outerMargin
        val dateColRight = cardRight - 20f           // 1024
        val dateColLeft = dateColRight - 230f        // 794 (230px tight right column)
        val dateColWidth = dateColRight - dateColLeft
        val dividerX = dateColLeft - 18f             // 776
        val infoColRight = dividerX - 18f            // 758 (RTL text starts right next to divider!)
        val infoColLeft = cardLeft + 22f             // 58
        val infoColWidth = infoColRight - infoColLeft // 700

        val headerTop = 32f
        val headerHeight = 148f
        val topAfterHeader = headerTop + headerHeight + 24f
        val sectionHeaderHeight = 52f
        val rowPadV = 16f

        data class MeasuredExamRow(
            val item: ExamCountdownItem,
            val dateLine: String,
            val venueLine: String,
            val titleHeight: Float,
            val venueHeight: Float,
            val dateLineHeight: Float,
            val rowHeight: Float
        )

        val measuredSections = allSections.map { (secTitle, items) ->
            val rows = items.map { item ->
                val dateLine = buildExamDateAndTimeLine(item, usePersianDigits)
                val venueLine = buildExamVenueLine(item, usePersianDigits)
                val titleH = measureRtlHeight(item.course.name, courseTitlePaint, infoColWidth.toInt())
                val venueH = if (venueLine.isNotEmpty()) {
                    measureRtlHeight(venueLine, metaPaint, infoColWidth.toInt())
                } else 0f
                val dateH = measureRtlHeight(dateLine, dateColPaint, dateColWidth.toInt())

                val leftTextH = titleH + (if (venueH > 0f) 6f + venueH else 0f)
                val rightColH = 38f + 8f + dateH
                val rowH = max(leftTextH, rightColH) + rowPadV * 2f
                MeasuredExamRow(item, dateLine, venueLine, titleH, venueH, dateH, rowH)
            }
            secTitle to rows
        }

        var bodyHeight = 0f
        if (measuredSections.isEmpty()) {
            bodyHeight = 140f
        } else {
            for ((_, rows) in measuredSections) {
                bodyHeight += sectionHeaderHeight + rows.sumOf { it.rowHeight.toDouble() }.toFloat() + 18f
            }
        }
        val footerHeight = 68f
        val totalHeight = (topAfterHeader + bodyHeight + footerHeight).toInt().coerceAtLeast(480)

        val bitmap = Bitmap.createBitmap(imageWidth, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawPosterBackground(canvas, totalHeight)

        drawHeroBanner(
            canvas = canvas,
            rect = RectF(outerMargin, headerTop, imageWidth - outerMargin, headerTop + headerHeight),
            title = "برنامه امتحانات پایان ترم",
            subtitle = "${profile.fullName} • ${profile.major} • ${DigitFormatter.formatNumber(datedExams.size + undatedExams.size, usePersianDigits)} امتحان",
            titlePaint = titlePaint,
            subtitlePaint = subTitlePaint
        )

        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#161A22") }
        val cardHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1D2434") }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A3244")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val rowSepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#262E3F")
            strokeWidth = 1.5f
        }
        val colDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#323D54")
            strokeWidth = 2f
        }
        val pillGoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D4AF37") }
        val pillGreenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#22C55E") }
        val pillGrayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#94A3B8") }

        var y = topAfterHeader
        if (measuredSections.isEmpty()) {
            val rect = RectF(cardLeft, y, cardRight, y + 116f)
            canvas.drawRoundRect(rect, 20f, 20f, cardFillPaint)
            canvas.drawRoundRect(rect, 20f, 20f, cardBorderPaint)
            drawRtlText(
                canvas,
                "هنوز امتحانی در ترمینو ثبت نشده است.",
                emptyPaint,
                cardLeft + 24f,
                contentWidth - 48f,
                y + 40f,
                Layout.Alignment.ALIGN_CENTER
            )
        } else {
            for ((secTitle, rows) in measuredSections) {
                val cardHeight = sectionHeaderHeight + rows.sumOf { it.rowHeight.toDouble() }.toFloat()
                val cardRect = RectF(cardLeft, y, cardRight, y + cardHeight)

                canvas.drawRoundRect(cardRect, 20f, 20f, cardFillPaint)

                val headerRect = RectF(cardLeft, y, cardRight, y + sectionHeaderHeight)
                val headerPath = Path().apply {
                    addRoundRect(
                        headerRect,
                        floatArrayOf(20f, 20f, 20f, 20f, 0f, 0f, 0f, 0f),
                        Path.Direction.CW
                    )
                }
                canvas.drawPath(headerPath, cardHeaderPaint)

                drawRtlText(
                    canvas,
                    secTitle,
                    sectionHeaderPaint,
                    infoColLeft,
                    contentWidth - 44f,
                    y + 11f
                )
                drawRtlText(
                    canvas,
                    "${DigitFormatter.formatNumber(rows.size, usePersianDigits)} مورد",
                    sectionCountPaint,
                    infoColLeft,
                    160f,
                    y + 13f,
                    Layout.Alignment.ALIGN_OPPOSITE
                )

                var rowY = y + sectionHeaderHeight
                rows.forEachIndexed { idx, measured ->
                    if (idx > 0) {
                        canvas.drawLine(cardLeft + 18f, rowY, cardRight - 18f, rowY, rowSepPaint)
                    } else {
                        canvas.drawLine(cardLeft, rowY, cardRight, rowY, rowSepPaint)
                    }

                    val rowBottom = rowY + measured.rowHeight
                    val item = measured.item

                    canvas.drawLine(dividerX, rowY + 14f, dividerX, rowBottom - 14f, colDividerPaint)

                    // Right column: Countdown pill + Date & Time right below it
                    val badgeLabel = when {
                        !item.exam.hasDate -> "بدون تاریخ"
                        item.daysRemaining == null -> "ثبت‌شده"
                        item.daysRemaining < 0 -> "برگزار شد"
                        item.daysRemaining == 0L -> "امروز"
                        item.daysRemaining == 1L -> "فردا"
                        else -> "${DigitFormatter.formatNumber(item.daysRemaining.toInt(), usePersianDigits)} روز مانده"
                    }
                    val chosenPill = when {
                        !item.exam.hasDate || item.isPast -> pillGrayPaint
                        (item.daysRemaining ?: 99L) <= 3L -> pillGoldPaint
                        else -> pillGreenPaint
                    }
                    val pillTop = rowY + rowPadV
                    val pillRect = RectF(dateColLeft + 24f, pillTop, dateColRight, pillTop + 38f)
                    canvas.drawRoundRect(pillRect, 11f, 11f, chosenPill)
                    drawRtlText(
                        canvas,
                        badgeLabel,
                        badgePaint,
                        pillRect.left + 6f,
                        pillRect.width() - 12f,
                        pillRect.top + 6f,
                        Layout.Alignment.ALIGN_CENTER
                    )

                    drawRtlText(
                        canvas,
                        measured.dateLine,
                        dateColPaint,
                        dateColLeft,
                        dateColWidth,
                        pillTop + 46f
                    )

                    // Left-of-divider column: Course title & Venue/Seat anchored right next to divider
                    drawRtlText(
                        canvas,
                        item.course.name,
                        courseTitlePaint,
                        infoColLeft,
                        infoColWidth,
                        rowY + rowPadV + 2f
                    )
                    if (measured.venueLine.isNotEmpty()) {
                        drawRtlText(
                            canvas,
                            measured.venueLine,
                            metaPaint,
                            infoColLeft,
                            infoColWidth,
                            rowY + rowPadV + 2f + measured.titleHeight + 6f
                        )
                    }

                    rowY = rowBottom
                }

                canvas.drawRoundRect(cardRect, 20f, 20f, cardBorderPaint)
                y += cardHeight + 18f
            }
        }

        val todayJalali = JalaliCalendar.formatJalali(JalaliCalendar.toJalali(LocalDate.now()), usePersianDigits)
        drawRtlText(
            canvas,
            "تولیدشده با اپلیکیشن ترمینو (Termino) • تاریخ: $todayJalali",
            footerPaint,
            outerMargin,
            contentWidth,
            totalHeight - 46f,
            Layout.Alignment.ALIGN_CENTER
        )

        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
        bitmap.recycle()
        return baos.toByteArray()
    }

    fun createShareUri(fileName: String, pngBytes: ByteArray): Uri {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        FileOutputStream(file).use { it.write(pngBytes) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun savePngToGallery(fileName: String, pngBytes: ByteArray): SavedImageResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Termino")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { it.write(pngBytes) }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return SavedImageResult(uri = uri, displayName = fileName, savedToMediaStore = true)
            }
        }
        val shareUri = createShareUri(fileName, pngBytes)
        return SavedImageResult(uri = shareUri, displayName = fileName, savedToMediaStore = false)
    }

    private fun buildScheduleDetails(sched: ClassSchedule): String {
        val parts = mutableListOf<String>()
        if (sched.location.isNotBlank()) parts += "مکان: ${sched.location}"
        if (sched.instructor.isNotBlank()) parts += "استاد: ${sched.instructor}"
        return parts.joinToString("  •  ")
    }

    private fun buildExamDateAndTimeLine(item: ExamCountdownItem, usePersianDigits: Boolean): String {
        val exam = item.exam
        if (!exam.hasDate) {
            return exam.timeMinutes?.let { "ساعت ${DigitFormatter.formatTime(it, usePersianDigits)}" }
                ?: "تاریخ نامشخص"
        }
        val jDate = JalaliDate(exam.jalaliYear!!, exam.jalaliMonth!!, exam.jalaliDay!!)
        val dateStr = JalaliCalendar.formatJalaliWithMonthName(jDate, usePersianDigits)
        val timeStr = exam.timeMinutes?.let { " • ${DigitFormatter.formatTime(it, usePersianDigits)}" }.orEmpty()
        return "$dateStr$timeStr"
    }

    private fun buildExamVenueLine(item: ExamCountdownItem, usePersianDigits: Boolean): String {
        val exam = item.exam
        val parts = mutableListOf<String>()
        if (exam.hasDate) {
            val jDate = JalaliDate(exam.jalaliYear!!, exam.jalaliMonth!!, exam.jalaliDay!!)
            val dayName = JalaliCalendar.dayName(
                JalaliCalendar.toIranianDayIndex(JalaliCalendar.toGregorian(jDate).dayOfWeek)
            )
            parts += dayName
        }
        if (exam.location.isNotBlank()) parts += "مکان: ${exam.location}"
        if (exam.seatNumber.isNotBlank()) parts += "صندلی: ${DigitFormatter.formatDigits(exam.seatNumber, usePersianDigits)}"
        return parts.joinToString("  •  ")
    }

    private fun resolveTypeface(selectedFont: AppFont): Typeface {
        val fontRes = when (selectedFont) {
            AppFont.VAZIRMATN -> R.font.vazirmatn_regular
            AppFont.IBM_PLEX -> R.font.ibm_plex_sans_arabic_regular
            AppFont.SAHEL -> R.font.sahel_regular
            AppFont.SHABNAM -> R.font.shabnam_regular
        }
        return runCatching { ResourcesCompat.getFont(context, fontRes) }.getOrNull() ?: Typeface.DEFAULT
    }

    private fun makePaint(typeface: Typeface, size: Float, color: Int, bold: Boolean = false): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = if (bold) Typeface.create(typeface, Typeface.BOLD) else typeface
            textSize = size
            this.color = color
        }
    }

    private fun drawPosterBackground(canvas: Canvas, height: Int) {
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                Color.parseColor("#0B0D12"),
                Color.parseColor("#111622"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, imageWidth.toFloat(), height.toFloat(), bgPaint)
    }

    private fun drawHeroBanner(
        canvas: Canvas,
        rect: RectF,
        title: String,
        subtitle: String,
        titlePaint: TextPaint,
        subtitlePaint: TextPaint
    ) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                Color.parseColor("#0A256E"),
                Color.parseColor("#08173F"),
                Shader.TileMode.CLAMP
            )
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4AF37")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(rect, 24f, 24f, fillPaint)
        canvas.drawRoundRect(rect, 24f, 24f, strokePaint)

        drawRtlText(canvas, title, titlePaint, rect.left + 24f, rect.width() - 48f, rect.top + 26f, Layout.Alignment.ALIGN_CENTER)
        drawRtlText(canvas, subtitle, subtitlePaint, rect.left + 24f, rect.width() - 48f, rect.top + 86f, Layout.Alignment.ALIGN_CENTER)
    }

    private fun measureRtlHeight(text: String, paint: TextPaint, width: Int): Float {
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.coerceAtLeast(20))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .build()
        return layout.height.toFloat()
    }

    private fun drawRtlText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        xLeft: Float,
        width: Float,
        yTop: Float,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): Float {
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(20))
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .build()
        canvas.save()
        canvas.translate(xLeft, yTop)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }
}
