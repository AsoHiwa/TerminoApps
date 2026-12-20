package com.example.domain.model

object TermProgressPolicy {
    fun isComplete(statuses: List<CourseStatus>): Boolean =
        statuses.isNotEmpty() &&
            statuses.all { it == CourseStatus.PASSED || it == CourseStatus.FAILED }

    fun canAddExtendedTerm(
        termNumber: Int,
        statusesByTerm: Map<Int, List<CourseStatus>>
    ): Boolean {
        val requiredTerms = when (termNumber) {
            5 -> 1..4
            6 -> 1..5
            else -> return false
        }
        return requiredTerms.all { term -> isComplete(statusesByTerm[term].orEmpty()) }
    }

    fun canAddExtendedTerm(
        termNumber: Int,
        courses: List<Course>
    ): Boolean = canAddExtendedTerm(
        termNumber,
        courses.groupBy { it.actualTerm }.mapValues { (_, termCourses) -> termCourses.map { it.status } }
    )
}
