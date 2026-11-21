package com.example.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.room.Room
import com.example.MainActivity
import com.example.data.local.database.AcademicDatabase
import com.example.data.local.entity.toDomain
import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.calendar.JalaliDate
import com.example.domain.model.RepeatCoursePolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

private data class WidgetUiData(
    val gpaText: String,
    val nextExamText: String,
    val nextClassText: String
)

class AcademicChartWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = withContext(Dispatchers.IO) { loadWidgetData(context) }
        provideContent {
            GlanceTheme {
                WidgetContent(data)
            }
        }
    }

    private suspend fun loadWidgetData(context: Context): WidgetUiData {
        val db = Room.databaseBuilder(
            context.applicationContext,
            AcademicDatabase::class.java,
            "chart_tahsili.db"
        ).build()

        return try {
            val dao = db.academicDao()
            val profiles = dao.getAllProfiles()
            if (profiles.isEmpty()) {
                return WidgetUiData("—", "امتحانی ثبت نشده", "کلاسی ثبت نشده")
            }
            val profile = profiles.first().toDomain()
            val courses = dao.getCourses(profile.id).map { it.toDomain() }
            val attempts = dao.getAttempts(profile.id).map { it.toDomain() }
            val exams = dao.getExams(profile.id).map { it.toDomain() }
            val schedules = dao.getSchedules(profile.id).map { it.toDomain() }

            val gpa = AcademicCalculator.calculateCumulativeGpa(
                courses = courses,
                attempts = attempts,
                repeatPolicy = profile.repeatCoursePolicy
            )
            val gpaText = DigitFormatter.formatGpa(gpa, true)

            val courseMap = courses.associateBy { it.id }
            val today = LocalDate.now()
            val (datedExams, _) = AcademicCalculator.buildExamCountdownList(exams, courseMap, today.toEpochDay())
            val nextExam = datedExams.firstOrNull { !it.isPast }
            val nextExamText = if (nextExam != null) {
                val j = JalaliDate(nextExam.exam.jalaliYear!!, nextExam.exam.jalaliMonth!!, nextExam.exam.jalaliDay!!)
                "${nextExam.course.name} (${JalaliCalendar.formatJalali(j, true)})"
            } else {
                "امتحان پیش‌رو ثبت نشده"
            }

            val todayIr = JalaliCalendar.toIranianDayIndex(today.dayOfWeek)
            val nowMins = LocalTime.now().let { it.hour * 60 + it.minute }
            val nextClass = schedules
                .filter { it.dayOfWeek == todayIr && it.endMinutes > nowMins }
                .minByOrNull { it.startMinutes }
                ?: schedules.sortedWith(compareBy({ (it.dayOfWeek - todayIr + 7) % 7 }, { it.startMinutes })).firstOrNull()

            val nextClassText = if (nextClass != null) {
                val cName = courseMap[nextClass.courseId]?.name ?: ""
                "${JalaliCalendar.dayName(nextClass.dayOfWeek)} ${DigitFormatter.formatTime(nextClass.startMinutes, true)} - $cName"
            } else {
                "برنامه کلاسی ثبت نشده"
            }

            WidgetUiData(gpaText, nextExamText, nextClassText)
        } finally {
            db.close()
        }
    }
}

@Composable
private fun WidgetContent(data: WidgetUiData) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.surface)
            .padding(12.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ترمینو • Termino",
                style = TextStyle(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = GlanceTheme.colors.primary
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "معدل کل: ${data.gpaText}",
                style = TextStyle(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = GlanceTheme.colors.onSurface
                )
            )
        }
        Spacer(modifier = GlanceModifier.height(6.dp))
        Text(
            text = "کلاس بعدی: ${data.nextClassText}",
            style = TextStyle(fontSize = 12.sp, color = GlanceTheme.colors.onSurfaceVariant),
            maxLines = 1
        )
        Spacer(modifier = GlanceModifier.height(4.dp))
        Text(
            text = "امتحان بعدی: ${data.nextExamText}",
            style = TextStyle(fontSize = 12.sp, color = GlanceTheme.colors.onSurfaceVariant),
            maxLines = 1
        )
    }
}

class AcademicChartWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AcademicChartWidget()
}
