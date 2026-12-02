package com.example.data.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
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
 * Generates high-resolution (1080px wide), modern Termino-branded RTL Persian PNG posters
 * for both the Weekly Class Schedule and Final Exam Schedule, keeping the Time/Countdown
 * column compactly aligned right next to each course's details.
 */
@Singleton
class ScheduleImageExporter @Inject constructor(
    @param:ApplicationContext private val context: Context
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

        val totalSessions = schedules.size
        val totalMinutes = schedules.sumOf { (it.endMinutes - it.startMinutes).coerceAtLeast(0) }
        val totalHoursLabel = formatDurationSummary(totalMinutes, usePersianDigits)

        val titlePaint = makePaint(typeface, 35f, Color.WHITE, bold = true)
        val subTitlePaint = makePaint(typeface, 20f, Color.parseColor("#CBD5E1"))
        val statBadgePaint = makePaint(typeface, 19f, Color.parseColor("#F5B700"), bold = true)
        val dayHeaderPaint = makePaint(typeface, 26f, Color.parseColor("#F5B700"), bold = true)
        val dayCountPaint = makePaint(typeface, 19f, Color.parseColor("#E2E8F0"), bold = true)
        val courseTitlePaint = makePaint(typeface, 25f, Color.parseColor("#F8FAFC"), bold = true)
        val creditChipPaint = makePaint(typeface, 17f, Color.parseColor("#93C5FD"), bold = true)
        val metaPaint = makePaint(typeface, 20f, Color.parseColor("#A3B1C6"))
        val badgeDarkPaint = makePaint(typeface, 20f, Color.parseColor("#11141C"), bold = true)
        val durationSubPaint = makePaint(typeface, 17f, Color.parseColor("#8D9BB0"))
        val parityTextPaint = makePaint(typeface, 18f, Color.parseColor("#93C5FD"), bold = true)
        val emptyPaint = makePaint(typeface, 24f, Color.parseColor("#CBD5E1"))
        val footerPaint = makePaint(typeface, 18f, Color.parseColor("#7D8CA3"))

        // Compact RTL coordinates: Right = Time Pill + Parity, Divider, Left = Course Info right beside divider
        val cardLeft = outerMargin
        val cardRight = imageWidth - outerMargin
        val timeColRight = cardRight - 20f            // 1024
        val timeColLeft = timeColRight - 216f         // 808 (216px right badge column)
        val dividerX = timeColLeft - 16f              // 792
        val infoColRight = dividerX - 16f             // 776 (only 32px gap from time pill!)
        val infoColLeft = cardLeft + 22f              // 58
        val creditChipW = 94f
        val infoTitleWidth = infoColRight - infoColLeft - creditChipW - 12f
        val infoFullWidth = infoColRight - infoColLeft

        val headerTop = 32f
        val headerHeight = 166f
        val topAfterHeader = headerTop + headerHeight + 24f
        val dayHeaderHeight = 56f
        val rowPadV = 18f

        data class MeasuredScheduleRow(
            val sched: ClassSchedule,
            val courseName: String,
            val creditLabel: String?,
            val details: String,
            val durationLabel: String,
            val nameHeight: Float,
            val detailsHeight: Float,
            val rowHeight: Float
        )

        val measuredDays = daysToRender.map { dayIdx ->
            val rows = grouped[dayIdx].orEmpty().map { sched ->
                val course = coursesById[sched.courseId]
                val cName = course?.name ?: "درس"
                val creditLabel = course?.credits?.let {
                    "${DigitFormatter.formatNumber(it, usePersianDigits)} واحد"
                }
                val details = buildScheduleDetails(sched)
                val durMins = (sched.endMinutes - sched.startMinutes).coerceAtLeast(0)
                val durationLabel = formatRowDuration(durMins, usePersianDigits)
                val availNameW = if (creditLabel != null) infoTitleWidth else infoFullWidth
                val nameH = measureRtlHeight(cName, courseTitlePaint, availNameW.toInt())
                val detailsH = if (details.isNotEmpty()) {
                    measureRtlHeight(details, metaPaint, infoFullWidth.toInt())
                } else 0f
                val leftTextH = nameH + (if (detailsH > 0f) 7f + detailsH else 0f)
                val rightColMinH = if (sched.weekParity != WeekParity.ALL) 84f else 72f
                val rowH = max(leftTextH, rightColMinH) + rowPadV * 2f
                MeasuredScheduleRow(sched, cName, creditLabel, details, durationLabel, nameH, detailsH, rowH)
            }
            dayIdx to rows
        }

        var bodyHeight = 0f
        if (measuredDays.isEmpty()) {
            bodyHeight = 150f
        } else {
            for ((_, rows) in measuredDays) {
                bodyHeight += dayHeaderHeight + rows.sumOf { it.rowHeight.toDouble() }.toFloat() + 20f
            }
        }
        val footerHeight = 76f
        val totalHeight = (topAfterHeader + bodyHeight + footerHeight).toInt().coerceAtLeast(500)

        val bitmap = Bitmap.createBitmap(imageWidth, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawPosterBackground(canvas, totalHeight)

        val primarySummaryBadge = if (totalSessions > 0) {
            "${DigitFormatter.formatNumber(totalSessions, usePersianDigits)} کلاس  •  $totalHoursLabel"
        } else {
            "بدون کلاس"
        }
        val secondaryBadge = "ترم ${DigitFormatter.formatNumber(profile.currentTermNumber, usePersianDigits)}"

        drawModernHeroBanner(
            canvas = canvas,
            rect = RectF(outerMargin, headerTop, imageWidth - outerMargin, headerTop + headerHeight),
            title = "برنامه هفتگی کلاس‌ها",
            subtitle = buildStudentSubtitle(profile),
            statBadgePrimary = primarySummaryBadge,
            statBadgeSecondary = secondaryBadge,
            typeface = typeface,
            titlePaint = titlePaint,
            subtitlePaint = subTitlePaint,
            badgePaint = statBadgePaint
        )

        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#131823") }
        val cardHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cardLeft, 0f, cardRight, 0f,
                Color.parseColor("#182032"),
                Color.parseColor("#1D2537"),
                Shader.TileMode.CLAMP
            )
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A354B")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val goldAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5B700") }
        val dayCountPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#232E45") }
        val creditChipBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#192944") }
        val rowSepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#232C3E")
            strokeWidth = 1.5f
        }
        val colDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334059")
            strokeWidth = 2f
        }
        val parityPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#193152") }

        var y = topAfterHeader
        if (measuredDays.isEmpty()) {
            val rect = RectF(cardLeft, y, cardRight, y + 124f)
            canvas.drawRoundRect(rect, 24f, 24f, cardFillPaint)
            canvas.drawRoundRect(rect, 24f, 24f, cardBorderPaint)
            drawRtlText(
                canvas,
                "هنوز کلاس هفتگی در ترمینو ثبت نشده است.",
                emptyPaint,
                cardLeft + 24f,
                contentWidth - 48f,
                y + 42f,
                Layout.Alignment.ALIGN_CENTER
            )
        } else {
            for ((dayIdx, rows) in measuredDays) {
                val cardHeight = dayHeaderHeight + rows.sumOf { it.rowHeight.toDouble() }.toFloat()
                val cardRect = RectF(cardLeft, y, cardRight, y + cardHeight)

                canvas.drawRoundRect(cardRect, 24f, 24f, cardFillPaint)

                // Top header band with rounded top corners
                val headerRect = RectF(cardLeft, y, cardRight, y + dayHeaderHeight)
                val headerPath = Path().apply {
                    addRoundRect(
                        headerRect,
                        floatArrayOf(24f, 24f, 24f, 24f, 0f, 0f, 0f, 0f),
                        Path.Direction.CW
                    )
                }
                canvas.drawPath(headerPath, cardHeaderPaint)

                // Right-side gold indicator bar in day header
                val barRect = RectF(cardRight - 14f, y + 13f, cardRight - 8f, y + dayHeaderHeight - 13f)
                canvas.drawRoundRect(barRect, 3f, 3f, goldAccentPaint)

                drawRtlText(
                    canvas,
                    JalaliCalendar.dayName(dayIdx),
                    dayHeaderPaint,
                    infoColLeft,
                    cardRight - 28f - infoColLeft,
                    y + 11f
                )

                // Left count badge pill
                val countPillRect = RectF(cardLeft + 18f, y + 12f, cardLeft + 132f, y + dayHeaderHeight - 12f)
                canvas.drawRoundRect(countPillRect, 12f, 12f, dayCountPillPaint)
                drawRtlText(
                    canvas,
                    "${DigitFormatter.formatNumber(rows.size, usePersianDigits)} کلاس",
                    dayCountPaint,
                    countPillRect.left + 6f,
                    countPillRect.width() - 12f,
                    countPillRect.top + 4f,
                    Layout.Alignment.ALIGN_CENTER
                )

                var rowY = y + dayHeaderHeight
                rows.forEachIndexed { idx, item ->
                    if (idx > 0) {
                        canvas.drawLine(cardLeft + 20f, rowY, cardRight - 20f, rowY, rowSepPaint)
                    } else {
                        canvas.drawLine(cardLeft, rowY, cardRight, rowY, rowSepPaint)
                    }

                    val rowBottom = rowY + item.rowHeight
                    val sched = item.sched

                    canvas.drawLine(dividerX, rowY + 14f, dividerX, rowBottom - 14f, colDividerPaint)

                    // Right column: Gold gradient Time pill + parity or duration sub-label
                    val timeTop = rowY + rowPadV
                    val pillRect = RectF(timeColLeft, timeTop, timeColRight, timeTop + 42f)
                    val timePillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            pillRect.left, pillRect.top, pillRect.right, pillRect.bottom,
                            Color.parseColor("#FFD24C"),
                            Color.parseColor("#E5A200"),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRoundRect(pillRect, 13f, 13f, timePillPaint)
                    val timeLabel = "${DigitFormatter.formatTime(sched.startMinutes, usePersianDigits)} تا ${DigitFormatter.formatTime(sched.endMinutes, usePersianDigits)}"
                    drawRtlText(
                        canvas,
                        timeLabel,
                        badgeDarkPaint,
                        pillRect.left + 6f,
                        pillRect.width() - 12f,
                        pillRect.top + 8f,
                        Layout.Alignment.ALIGN_CENTER
                    )

                    if (sched.weekParity != WeekParity.ALL) {
                        val parityRect = RectF(timeColLeft + 12f, timeTop + 48f, timeColRight - 12f, timeTop + 76f)
                        canvas.drawRoundRect(parityRect, 9f, 9f, parityPillPaint)
                        drawRtlText(
                            canvas,
                            sched.weekParity.titleFa,
                            parityTextPaint,
                            parityRect.left + 4f,
                            parityRect.width() - 8f,
                            parityRect.top + 3f,
                            Layout.Alignment.ALIGN_CENTER
                        )
                    } else if (item.durationLabel.isNotEmpty()) {
                        drawRtlText(
                            canvas,
                            item.durationLabel,
                            durationSubPaint,
                            timeColLeft,
                            timeColRight - timeColLeft,
                            timeTop + 48f,
                            Layout.Alignment.ALIGN_CENTER
                        )
                    }

                    // Left-of-divider RTL course info
                    val nameDrawLeft = if (item.creditLabel != null) infoColLeft + creditChipW + 12f else infoColLeft
                    val nameDrawWidth = if (item.creditLabel != null) infoTitleWidth else infoFullWidth

                    drawRtlText(
                        canvas,
                        item.courseName,
                        courseTitlePaint,
                        nameDrawLeft,
                        nameDrawWidth,
                        rowY + rowPadV + 2f
                    )

                    item.creditLabel?.let { cLabel ->
                        val chipRect = RectF(infoColLeft, rowY + rowPadV + 3f, infoColLeft + creditChipW, rowY + rowPadV + 33f)
                        canvas.drawRoundRect(chipRect, 9f, 9f, creditChipBgPaint)
                        drawRtlText(
                            canvas,
                            cLabel,
                            creditChipPaint,
                            chipRect.left + 4f,
                            chipRect.width() - 8f,
                            chipRect.top + 4f,
                            Layout.Alignment.ALIGN_CENTER
                        )
                    }

                    if (item.details.isNotEmpty()) {
                        drawRtlText(
                            canvas,
                            item.details,
                            metaPaint,
                            infoColLeft,
                            infoFullWidth,
                            rowY + rowPadV + 2f + item.nameHeight + 7f
                        )
                    }

                    rowY = rowBottom
                }

                canvas.drawRoundRect(cardRect, 24f, 24f, cardBorderPaint)
                y += cardHeight + 20f
            }
        }

        drawPosterFooter(canvas, totalHeight, usePersianDigits, footerPaint)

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
        val titlePaint = makePaint(typeface, 35f, Color.WHITE, bold = true)
        val subTitlePaint = makePaint(typeface, 20f, Color.parseColor("#CBD5E1"))
        val statBadgePaint = makePaint(typeface, 19f, Color.parseColor("#F5B700"), bold = true)
        val sectionHeaderPaint = makePaint(typeface, 25f, Color.parseColor("#F5B700"), bold = true)
        val sectionCountPaint = makePaint(typeface, 19f, Color.parseColor("#E2E8F0"), bold = true)
        val courseTitlePaint = makePaint(typeface, 25f, Color.parseColor("#F8FAFC"), bold = true)
        val creditChipPaint = makePaint(typeface, 17f, Color.parseColor("#93C5FD"), bold = true)
        val dateColPaint = makePaint(typeface, 20f, Color.parseColor("#E2E8F0"), bold = true)
        val metaPaint = makePaint(typeface, 20f, Color.parseColor("#A3B1C6"))
        val badgeDarkPaint = makePaint(typeface, 19f, Color.parseColor("#11141C"), bold = true)
        val badgeLightPaint = makePaint(typeface, 19f, Color.WHITE, bold = true)
        val emptyPaint = makePaint(typeface, 24f, Color.parseColor("#CBD5E1"))
        val footerPaint = makePaint(typeface, 18f, Color.parseColor("#7D8CA3"))

        val allSections = mutableListOf<Pair<String, List<ExamCountdownItem>>>()
        if (datedExams.isNotEmpty()) allSections += "امتحانات زمان‌بندی‌شده" to datedExams
        if (undatedExams.isNotEmpty()) allSections += "امتحانات بدون تاریخ اعلام‌شده" to undatedExams

        val upcomingCount = datedExams.count { !it.isPast }
        val totalExams = datedExams.size + undatedExams.size

        // Compact RTL column coordinates
        val cardLeft = outerMargin
        val cardRight = imageWidth - outerMargin
        val dateColRight = cardRight - 20f             // 1024
        val dateColLeft = dateColRight - 236f          // 788
        val dateColWidth = dateColRight - dateColLeft
        val dividerX = dateColLeft - 16f               // 772
        val infoColRight = dividerX - 16f              // 756 (32px proximity from right column)
        val infoColLeft = cardLeft + 22f               // 58
        val creditChipW = 94f
        val infoTitleWidth = infoColRight - infoColLeft - creditChipW - 12f
        val infoFullWidth = infoColRight - infoColLeft

        val headerTop = 32f
        val headerHeight = 166f
        val topAfterHeader = headerTop + headerHeight + 24f
        val sectionHeaderHeight = 56f
        val rowPadV = 18f

        data class MeasuredExamRow(
            val item: ExamCountdownItem,
            val creditLabel: String,
            val dateLine: String,
            val venueLine: String,
            val titleHeight: Float,
            val venueHeight: Float,
            val dateLineHeight: Float,
            val rowHeight: Float
        )

        val measuredSections = allSections.map { (secTitle, items) ->
            val rows = items.map { item ->
                val creditLabel = "${DigitFormatter.formatNumber(item.course.credits, usePersianDigits)} واحد"
                val dateLine = buildExamDateAndTimeLine(item, usePersianDigits)
                val venueLine = buildExamVenueLine(item, usePersianDigits)
                val titleH = measureRtlHeight(item.course.name, courseTitlePaint, infoTitleWidth.toInt())
                val venueH = if (venueLine.isNotEmpty()) {
                    measureRtlHeight(venueLine, metaPaint, infoFullWidth.toInt())
                } else 0f
                val dateH = measureRtlHeight(dateLine, dateColPaint, dateColWidth.toInt())

                val leftTextH = titleH + (if (venueH > 0f) 7f + venueH else 0f)
                val rightColH = 40f + 8f + dateH
                val rowH = max(leftTextH, rightColH) + rowPadV * 2f
                MeasuredExamRow(item, creditLabel, dateLine, venueLine, titleH, venueH, dateH, rowH)
            }
            secTitle to rows
        }

        var bodyHeight = 0f
        if (measuredSections.isEmpty()) {
            bodyHeight = 150f
        } else {
            for ((_, rows) in measuredSections) {
                bodyHeight += sectionHeaderHeight + rows.sumOf { it.rowHeight.toDouble() }.toFloat() + 20f
            }
        }
        val footerHeight = 76f
        val totalHeight = (topAfterHeader + bodyHeight + footerHeight).toInt().coerceAtLeast(500)

        val bitmap = Bitmap.createBitmap(imageWidth, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawPosterBackground(canvas, totalHeight)

        val primaryStat = if (upcomingCount > 0) {
            "${DigitFormatter.formatNumber(upcomingCount, usePersianDigits)} امتحان بعدی"
        } else {
            "${DigitFormatter.formatNumber(totalExams, usePersianDigits)} امتحان ثبت‌شده"
        }
        val secondaryStat = if (undatedExams.isNotEmpty()) {
            "${DigitFormatter.formatNumber(undatedExams.size, usePersianDigits)} بدون تاریخ"
        } else {
            "ترم ${DigitFormatter.formatNumber(profile.currentTermNumber, usePersianDigits)}"
        }

        drawModernHeroBanner(
            canvas = canvas,
            rect = RectF(outerMargin, headerTop, imageWidth - outerMargin, headerTop + headerHeight),
            title = "برنامه امتحانات پایان ترم",
            subtitle = buildStudentSubtitle(profile),
            statBadgePrimary = primaryStat,
            statBadgeSecondary = secondaryStat,
            typeface = typeface,
            titlePaint = titlePaint,
            subtitlePaint = subTitlePaint,
            badgePaint = statBadgePaint
        )

        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#131823") }
        val cardHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cardLeft, 0f, cardRight, 0f,
                Color.parseColor("#182032"),
                Color.parseColor("#1D2537"),
                Shader.TileMode.CLAMP
            )
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A354B")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val goldAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5B700") }
        val countPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#232E45") }
        val creditChipBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#192944") }
        val rowSepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#232C3E")
            strokeWidth = 1.5f
        }
        val colDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334059")
            strokeWidth = 2f
        }
        val pillRedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E05252") }
        val pillGoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5B700") }
        val pillGreenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#22C55E") }
        val pillGrayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#64748B") }

        var y = topAfterHeader
        if (measuredSections.isEmpty()) {
            val rect = RectF(cardLeft, y, cardRight, y + 124f)
            canvas.drawRoundRect(rect, 24f, 24f, cardFillPaint)
            canvas.drawRoundRect(rect, 24f, 24f, cardBorderPaint)
            drawRtlText(
                canvas,
                "هنوز امتحانی در ترمینو ثبت نشده است.",
                emptyPaint,
                cardLeft + 24f,
                contentWidth - 48f,
                y + 42f,
                Layout.Alignment.ALIGN_CENTER
            )
        } else {
            for ((secTitle, rows) in measuredSections) {
                val cardHeight = sectionHeaderHeight + rows.sumOf { it.rowHeight.toDouble() }.toFloat()
                val cardRect = RectF(cardLeft, y, cardRight, y + cardHeight)

                canvas.drawRoundRect(cardRect, 24f, 24f, cardFillPaint)

                val headerRect = RectF(cardLeft, y, cardRight, y + sectionHeaderHeight)
                val headerPath = Path().apply {
                    addRoundRect(
                        headerRect,
                        floatArrayOf(24f, 24f, 24f, 24f, 0f, 0f, 0f, 0f),
                        Path.Direction.CW
                    )
                }
                canvas.drawPath(headerPath, cardHeaderPaint)

                val barRect = RectF(cardRight - 14f, y + 13f, cardRight - 8f, y + sectionHeaderHeight - 13f)
                canvas.drawRoundRect(barRect, 3f, 3f, goldAccentPaint)

                drawRtlText(
                    canvas,
                    secTitle,
                    sectionHeaderPaint,
                    infoColLeft,
                    cardRight - 28f - infoColLeft,
                    y + 11f
                )

                val countPillRect = RectF(cardLeft + 18f, y + 12f, cardLeft + 132f, y + sectionHeaderHeight - 12f)
                canvas.drawRoundRect(countPillRect, 12f, 12f, countPillPaint)
                drawRtlText(
                    canvas,
                    "${DigitFormatter.formatNumber(rows.size, usePersianDigits)} مورد",
                    sectionCountPaint,
                    countPillRect.left + 6f,
                    countPillRect.width() - 12f,
                    countPillRect.top + 4f,
                    Layout.Alignment.ALIGN_CENTER
                )

                var rowY = y + sectionHeaderHeight
                rows.forEachIndexed { idx, measured ->
                    if (idx > 0) {
                        canvas.drawLine(cardLeft + 20f, rowY, cardRight - 20f, rowY, rowSepPaint)
                    } else {
                        canvas.drawLine(cardLeft, rowY, cardRight, rowY, rowSepPaint)
                    }

                    val rowBottom = rowY + measured.rowHeight
                    val item = measured.item

                    canvas.drawLine(dividerX, rowY + 14f, dividerX, rowBottom - 14f, colDividerPaint)

                    val badgeLabel = when {
                        !item.exam.hasDate -> "بدون تاریخ"
                        item.daysRemaining == null -> "ثبت‌شده"
                        item.daysRemaining < 0 -> "برگزار شد"
                        item.daysRemaining == 0L -> "امروز"
                        item.daysRemaining == 1L -> "فردا"
                        else -> "${DigitFormatter.formatNumber(item.daysRemaining.toInt(), usePersianDigits)} روز مانده"
                    }
                    val (chosenPill, pillTextPaint) = when {
                        !item.exam.hasDate || item.isPast -> pillGrayPaint to badgeLightPaint
                        (item.daysRemaining ?: 99L) <= 1L -> pillRedPaint to badgeLightPaint
                        (item.daysRemaining ?: 99L) <= 3L -> pillGoldPaint to badgeDarkPaint
                        else -> pillGreenPaint to badgeDarkPaint
                    }
                    val pillTop = rowY + rowPadV
                    val pillRect = RectF(dateColLeft + 16f, pillTop, dateColRight, pillTop + 40f)
                    canvas.drawRoundRect(pillRect, 12f, 12f, chosenPill)
                    drawRtlText(
                        canvas,
                        badgeLabel,
                        pillTextPaint,
                        pillRect.left + 6f,
                        pillRect.width() - 12f,
                        pillRect.top + 7f,
                        Layout.Alignment.ALIGN_CENTER
                    )

                    drawRtlText(
                        canvas,
                        measured.dateLine,
                        dateColPaint,
                        dateColLeft,
                        dateColWidth,
                        pillTop + 48f
                    )

                    // Left-of-divider RTL course info
                    drawRtlText(
                        canvas,
                        item.course.name,
                        courseTitlePaint,
                        infoColLeft + creditChipW + 12f,
                        infoTitleWidth,
                        rowY + rowPadV + 2f
                    )

                    val chipRect = RectF(infoColLeft, rowY + rowPadV + 3f, infoColLeft + creditChipW, rowY + rowPadV + 33f)
                    canvas.drawRoundRect(chipRect, 9f, 9f, creditChipBgPaint)
                    drawRtlText(
                        canvas,
                        measured.creditLabel,
                        creditChipPaint,
                        chipRect.left + 4f,
                        chipRect.width() - 8f,
                        chipRect.top + 4f,
                        Layout.Alignment.ALIGN_CENTER
                    )

                    if (measured.venueLine.isNotEmpty()) {
                        drawRtlText(
                            canvas,
                            measured.venueLine,
                            metaPaint,
                            infoColLeft,
                            infoFullWidth,
                            rowY + rowPadV + 2f + measured.titleHeight + 7f
                        )
                    }

                    rowY = rowBottom
                }

                canvas.drawRoundRect(cardRect, 24f, 24f, cardBorderPaint)
                y += cardHeight + 20f
            }
        }

        drawPosterFooter(canvas, totalHeight, usePersianDigits, footerPaint)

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

    private fun buildStudentSubtitle(profile: StudentProfile): String {
        val namePart = profile.fullName.takeIf { it.isNotBlank() && it != "دانشجوی مهمان" }
        return listOfNotNull(namePart, profile.major, profile.university)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    }

    private fun formatDurationSummary(totalMinutes: Int, usePersianDigits: Boolean): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        val txt = when {
            h > 0 && m > 0 -> "$h ساعت و $m دقیقه"
            h > 0 -> "$h ساعت در هفته"
            else -> "$m دقیقه در هفته"
        }
        return DigitFormatter.formatDigits(txt, usePersianDigits)
    }

    private fun formatRowDuration(minutes: Int, usePersianDigits: Boolean): String {
        if (minutes <= 0) return ""
        val h = minutes / 60
        val m = minutes % 60
        val txt = when {
            h > 0 && m > 0 -> "$h س و $m د"
            h > 0 -> "$h ساعت"
            else -> "$m دقیقه"
        }
        return DigitFormatter.formatDigits(txt, usePersianDigits)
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
            AppFont.IRAN_SANS -> R.font.iranans
            AppFont.AVINY -> R.font.aviny
            AppFont.KOODK -> R.font.koodk
            AppFont.MANELI -> R.font.maneli
        }
        return runCatching { ResourcesCompat.getFont(context, fontRes) }.getOrNull()
            ?: runCatching { ResourcesCompat.getFont(context, R.font.vazirmatn_regular) }.getOrNull()
            ?: Typeface.DEFAULT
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
                Color.parseColor("#080B12"),
                Color.parseColor("#0F1522"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, imageWidth.toFloat(), height.toFloat(), bgPaint)

        // Subtle ambient top glow for visual depth
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                imageWidth * 0.78f,
                90f,
                520f,
                Color.parseColor("#22F5B700"),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, imageWidth.toFloat(), 560f, glowPaint)
    }

    private fun drawModernHeroBanner(
        canvas: Canvas,
        rect: RectF,
        title: String,
        subtitle: String,
        statBadgePrimary: String,
        statBadgeSecondary: String,
        typeface: Typeface,
        titlePaint: TextPaint,
        subtitlePaint: TextPaint,
        badgePaint: TextPaint
    ) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                Color.parseColor("#0D182F"),
                Color.parseColor("#1B1910"),
                Shader.TileMode.CLAMP
            )
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B8942E")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(rect, 26f, 26f, fillPaint)

        // Clipped 5px gold top strip inside rounded hero
        canvas.save()
        val clipPath = Path().apply { addRoundRect(rect, 26f, 26f, Path.Direction.CW) }
        canvas.clipPath(clipPath)
        val topBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.top,
                Color.parseColor("#2563EB"),
                Color.parseColor("#F5B700"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + 6f, topBarPaint)
        canvas.restore()

        canvas.drawRoundRect(rect, 26f, 26f, strokePaint)

        // Right-side Termino monogram badge (inside RTL start)
        val emblemSize = 68f
        val emblemRight = rect.right - 22f
        val emblemLeft = emblemRight - emblemSize
        val emblemTop = rect.top + 26f
        val emblemRect = RectF(emblemLeft, emblemTop, emblemRight, emblemTop + emblemSize)
        val emblemBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#13203A") }
        val emblemStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5B700")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(emblemRect, 18f, 18f, emblemBg)
        canvas.drawRoundRect(emblemRect, 18f, 18f, emblemStroke)

        val monogramPaint = makePaint(typeface, 36f, Color.parseColor("#F5B700"), bold = true)
        drawRtlText(
            canvas,
            "T",
            monogramPaint,
            emblemLeft,
            emblemSize,
            emblemTop + 12f,
            Layout.Alignment.ALIGN_CENTER
        )

        // Title & Subtitle positioned cleanly to the left of the emblem
        val textLeft = rect.left + 22f
        val textWidth = emblemLeft - 18f - textLeft
        drawRtlText(canvas, title, titlePaint, textLeft, textWidth, rect.top + 24f)
        drawRtlText(canvas, subtitle, subtitlePaint, textLeft, textWidth, rect.top + 74f)

        // Bottom pill strip inside hero
        val chipBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#24F5B700") }
        val chipStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#66F5B700")
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val pChipW = 248f
        val pChipRect = RectF(emblemRight - pChipW, rect.bottom - 44f, emblemRight, rect.bottom - 14f)
        canvas.drawRoundRect(pChipRect, 11f, 11f, chipBgPaint)
        canvas.drawRoundRect(pChipRect, 11f, 11f, chipStrokePaint)
        drawRtlText(
            canvas,
            statBadgePrimary,
            badgePaint,
            pChipRect.left + 6f,
            pChipRect.width() - 12f,
            pChipRect.top + 3f,
            Layout.Alignment.ALIGN_CENTER
        )

        val sChipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1D2A42") }
        val sChipPaint = makePaint(typeface, 18f, Color.parseColor("#E2E8F0"), bold = true)
        val sChipW = 148f
        val sChipRect = RectF(rect.left + 22f, rect.bottom - 44f, rect.left + 22f + sChipW, rect.bottom - 14f)
        canvas.drawRoundRect(sChipRect, 11f, 11f, sChipBg)
        drawRtlText(
            canvas,
            statBadgeSecondary,
            sChipPaint,
            sChipRect.left + 6f,
            sChipRect.width() - 12f,
            sChipRect.top + 4f,
            Layout.Alignment.ALIGN_CENTER
        )
    }

    private fun drawPosterFooter(
        canvas: Canvas,
        totalHeight: Int,
        usePersianDigits: Boolean,
        footerPaint: TextPaint
    ) {
        val sepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#232C3E")
            strokeWidth = 1.5f
        }
        canvas.drawLine(outerMargin + 20f, totalHeight - 58f, imageWidth - outerMargin - 20f, totalHeight - 58f, sepPaint)
        val todayJalali = JalaliCalendar.formatJalali(JalaliCalendar.toJalali(LocalDate.now()), usePersianDigits)
        drawRtlText(
            canvas,
            "ترمینو (Termino) • دستیار هوشمند دانشجو • تاریخ صدور: $todayJalali",
            footerPaint,
            outerMargin,
            contentWidth,
            totalHeight - 44f,
            Layout.Alignment.ALIGN_CENTER
        )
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
