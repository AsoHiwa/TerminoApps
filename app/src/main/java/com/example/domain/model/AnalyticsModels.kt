package com.example.domain.model

data class TermStats(
    val termNumber: Int,
    val totalCredits: Int,
    val gradedCredits: Int,
    val passedCredits: Int,
    val failedCredits: Int,
    val inProgressCredits: Int,
    val gpa: Double?,
    val isProbation: Boolean,
    val level: GpaLevel
)

data class GpaGoalResult(
    val title: String,
    val targetGpa: Double,
    val requiredTotalPoints: Double,
    val currentTotalPoints: Double,
    val remainingPointsNeeded: Double,
    val remainingUngradedCredits: Int,
    val requiredAverageGrade: Double?,
    val status: GoalStatus
)

data class SimulationRow(
    val assumedGrade: Int,
    val projectedGpa: Double?,
    val level: GpaLevel,
    val deltaFromPersonalTarget: Double?
)

data class CategoryProgress(
    val type: CourseType,
    val totalCredits: Int,
    val passedCredits: Int,
    val inProgressCredits: Int,
    val failedCredits: Int,
    val notTakenCredits: Int
)

data class ScheduleConflict(
    val first: ClassSchedule,
    val second: ClassSchedule,
    val firstCourseName: String,
    val secondCourseName: String,
    val dayOfWeek: Int
)

data class ExamCountdownItem(
    val exam: ExamInfo,
    val course: Course,
    val daysRemaining: Long?,
    val isPast: Boolean,
    val daysGapFromPrevious: Long?
)

data class DashboardSummary(
    val cumulativeGpa: Double?,
    val cumulativeLevel: GpaLevel,
    val currentTermStats: TermStats,
    val allTermStats: List<TermStats>,
    val passedCredits: Int,
    val failedCredits: Int,
    val inProgressCredits: Int,
    val notTakenCredits: Int,
    val remainingCredits: Int,
    val totalCurriculumCredits: Int,
    val progressPercent: Double,
    val currentTermCourseCount: Int,
    val currentTermSelectedCredits: Int,
    val ungradedCoursesCount: Int,
    val highestGrade: Pair<String, Double>?,
    val lowestGrade: Pair<String, Double>?,
    val maxAllowedCredits: Int,
    val canExpandTo24Credits: Boolean,
    val isOverCreditLimit: Boolean,
    val nextExam: ExamCountdownItem?,
    val undatedExamsCount: Int,
    val categoryProgress: List<CategoryProgress>,
    val goalResults: List<GpaGoalResult>
)
