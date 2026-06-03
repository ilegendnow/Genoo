package com.example.ui

sealed class Screen {
    object Login : Screen()
    object Dashboard : Screen()
    object CourseManagement : Screen()
    object StudentManagement : Screen()
    data class StudentProfile(val studentId: String) : Screen()
    object Scanner : Screen()
    object AttendanceHistory : Screen()
    object Reports : Screen()
    object Settings : Screen()
    object About : Screen()
}
