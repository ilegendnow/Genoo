package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val username: String,
    val passwordHash: String,
    val role: String, // "ADMINISTRATOR", "EMPLOYEE"
    val fullName: String
)

@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val instructor: String,
    val startDate: String,
    val endDate: String,
    val sessions: Int,
    val fees: Double,
    val description: String,
    val status: String // "ACTIVE", "COMPLETED", "PAUSED"
)

@Entity(tableName = "students")
data class StudentEntity(
    @PrimaryKey val membershipId: String, // e.g. "GENO-1001"
    val fullName: String,
    val phoneNumber: String,
    val profilePhotoPath: String?,
    val notes: String?,
    val registrationDate: Long = System.currentTimeMillis(),
    val status: String = "ACTIVE"
)

@Entity(tableName = "student_courses", primaryKeys = ["membershipId", "courseId"])
data class StudentCourseCrossRef(
    val membershipId: String,
    val courseId: Int
)

@Entity(tableName = "attendance")
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val membershipId: String,
    val courseId: Int,
    val studentName: String,
    val phoneNumber: String,
    val courseName: String,
    val attendanceDate: String, // e.g. "yyyy-MM-dd"
    val attendanceTime: String, // e.g. "HH:mm"
    val recordedBy: String
)

@Entity(tableName = "settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String
)

@Entity(tableName = "logs")
data class LogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val action: String,
    val details: String,
    val user: String
)
