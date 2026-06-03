package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.CourseEntity
import com.example.data.local.entity.LogEntity
import com.example.data.local.entity.SettingEntity
import com.example.data.local.entity.StudentCourseCrossRef
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.UserEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun getUserByUsername(username: String): UserEntity?

    @Query("SELECT * FROM users")
    fun getAllUsersFlow(): Flow<List<UserEntity>>

    @Query("SELECT COUNT(*) FROM users")
    suspend fun getUsersCount(): Int
}

@Dao
interface CourseDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourse(course: CourseEntity): Long

    @Update
    suspend fun updateCourse(course: CourseEntity)

    @Delete
    suspend fun deleteCourse(course: CourseEntity)

    @Query("SELECT * FROM courses ORDER BY id DESC")
    fun getAllCoursesFlow(): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses WHERE id = :id LIMIT 1")
    suspend fun getCourseById(id: Int): CourseEntity?
}

@Dao
interface StudentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudent(student: StudentEntity)

    @Update
    suspend fun updateStudent(student: StudentEntity)

    @Delete
    suspend fun deleteStudent(student: StudentEntity)

    @Query("SELECT * FROM students ORDER BY membershipId DESC")
    fun getAllStudentsFlow(): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE membershipId = :membershipId LIMIT 1")
    suspend fun getStudentById(membershipId: String): StudentEntity?

    @Query("SELECT membershipId FROM students ORDER BY membershipId DESC LIMIT 1")
    suspend fun getLastMembershipId(): String?

    // Student Course Mapping
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudentCourse(crossRef: StudentCourseCrossRef)

    @Query("DELETE FROM student_courses WHERE membershipId = :membershipId")
    suspend fun deleteCoursesForStudent(membershipId: String)

    @Query("SELECT * FROM student_courses WHERE membershipId = :membershipId")
    suspend fun getCourseMappingsForStudent(membershipId: String): List<StudentCourseCrossRef>

    @Query("""
        SELECT c.* FROM courses c 
        INNER JOIN student_courses sc ON c.id = sc.courseId 
        WHERE sc.membershipId = :membershipId
    """)
    fun getCoursesForStudentFlow(membershipId: String): Flow<List<CourseEntity>>

    @Query("""
        SELECT c.* FROM courses c 
        INNER JOIN student_courses sc ON c.id = sc.courseId 
        WHERE sc.membershipId = :membershipId
    """)
    suspend fun getCoursesForStudent(membershipId: String): List<CourseEntity>

    @Query("""
        SELECT s.* FROM students s 
        INNER JOIN student_courses sc ON s.membershipId = sc.membershipId 
        WHERE sc.courseId = :courseId
    """)
    fun getStudentsForCourseFlow(courseId: Int): Flow<List<StudentEntity>>
}

@Dao
interface AttendanceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(attendance: AttendanceEntity)

    @Delete
    suspend fun deleteAttendance(attendance: AttendanceEntity)

    @Query("SELECT * FROM attendance ORDER BY id DESC")
    fun getAllAttendanceFlow(): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE membershipId = :membershipId ORDER BY id DESC")
    fun getAttendanceForStudentFlow(membershipId: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE courseId = :courseId ORDER BY id DESC")
    fun getAttendanceForCourseFlow(courseId: Int): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE attendanceDate = :date ORDER BY id DESC")
    fun getAttendanceOnDayFlow(date: String): Flow<List<AttendanceEntity>>

    @Query("""
        SELECT COUNT(*) FROM attendance 
        WHERE membershipId = :membershipId AND courseId = :courseId AND attendanceDate = :date
    """)
    suspend fun checkDuplicateAttendance(membershipId: String, courseId: Int, date: String): Int
}

@Dao
interface SettingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSetting(setting: SettingEntity)

    @Query("SELECT value FROM settings WHERE key = :key LIMIT 1")
    suspend fun getSettingValue(key: String): String?

    @Query("SELECT * FROM settings")
    fun getAllSettingsFlow(): Flow<List<SettingEntity>>
}

@Dao
interface LogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: LogEntity)

    @Query("SELECT * FROM logs ORDER BY id DESC")
    fun getAllLogsFlow(): Flow<List<LogEntity>>
}
