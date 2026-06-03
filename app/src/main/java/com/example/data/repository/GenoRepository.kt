package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.os.Environment
import com.example.data.local.AppDatabase
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.CourseEntity
import com.example.data.local.entity.LogEntity
import com.example.data.local.entity.SettingEntity
import com.example.data.local.entity.StudentCourseCrossRef
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.UserEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GenoRepository(private val context: Context) {

    private val db = AppDatabase.getDatabase(context)
    private val userDao = db.userDao()
    private val courseDao = db.courseDao()
    private val studentDao = db.studentDao()
    private val attendanceDao = db.attendanceDao()
    private val settingDao = db.settingDao()
    private val logDao = db.logDao()

    private val gsonMoshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    private val prefs: SharedPreferences = context.getSharedPreferences("GenoPrefs", Context.MODE_PRIVATE)
    private val _currentUser = MutableStateFlow<UserEntity?>(null)
    val currentUser: StateFlow<UserEntity?> = _currentUser.asStateFlow()

    init {
        // Load persist session on start
        val savedUsername = prefs.getString("logged_in_username", null)
        if (savedUsername != null) {
            // Run on a background scope or simple block, we can fetch on demand or launch safely
            kotlin.concurrent.thread {
                val dbInstance = AppDatabase.getDatabase(context)
                val user = android.os.AsyncTask.execute {
                    // background fetch
                    val usr = dbInstance.userDao()
                    // we'll run blocking here briefly on startup thread, which is fine for local db
                    val u = kotlinx.coroutines.runBlocking { usr.getUserByUsername(savedUsername) }
                    _currentUser.value = u
                }
            }
        }
    }

    suspend fun seedDatabaseIfEmpty() {
        withContext(Dispatchers.IO) {
            if (userDao.getUsersCount() == 0) {
                // Seed Administrator
                userDao.insertUser(
                    UserEntity(
                        username = "admin",
                        passwordHash = "123456", // Simple plain-text or hash as plain for local
                        role = "ADMINISTRATOR",
                        fullName = "المدير العام (أدمن)"
                    )
                )
                // Seed Employee
                userDao.insertUser(
                    UserEntity(
                        username = "employee",
                        passwordHash = "123456",
                        role = "EMPLOYEE",
                        fullName = "الموظف المسؤول"
                    )
                )
                logEvent("قاعدة البيانات", "تم تفعيل الحسابات الافتراضية بنجاح", "النظام")
            }
            
            // Seed Default Setting
            if (settingDao.getSettingValue("center_name") == null) {
                settingDao.insertSetting(SettingEntity("center_name", "مركز جينو للتدريب"))
                settingDao.insertSetting(SettingEntity("center_phone", "201007746197"))
                settingDao.insertSetting(SettingEntity("center_logo", ""))
                settingDao.insertSetting(SettingEntity("theme_mode", "light")) // "light", "dark"
            }
        }
    }

    // Role-based auth
    suspend fun login(username: String, passwordHash: String): Boolean {
        return withContext(Dispatchers.IO) {
            val user = userDao.getUserByUsername(username)
            if (user != null && user.passwordHash == passwordHash) {
                _currentUser.value = user
                prefs.edit().putString("logged_in_username", username).apply()
                logEvent("تسجيل دخول", "تم تسجيل الدخول بنجاح للمستخدم ${user.fullName}", username)
                true
            } else {
                false
            }
        }
    }

    fun logout() {
        val current = _currentUser.value
        _currentUser.value = null
        prefs.edit().remove("logged_in_username").apply()
        if (current != null) {
            kotlin.concurrent.thread {
                kotlinx.coroutines.runBlocking {
                    logEvent("تسجيل خروج", "تم تسجيل الخروج بنجاح للمستخدم ${current.fullName}", current.username)
                }
            }
        }
    }

    // Logging
    suspend fun logEvent(action: String, details: String, user: String) {
        logDao.insertLog(LogEntity(action = action, details = details, user = user))
    }

    fun getAllLogs(): Flow<List<LogEntity>> = logDao.getAllLogsFlow()

    // Course Management
    fun getAllCourses(): Flow<List<CourseEntity>> = courseDao.getAllCoursesFlow()
    suspend fun getCourseById(id: Int) = courseDao.getCourseById(id)
    suspend fun insertCourse(course: CourseEntity) {
        courseDao.insertCourse(course)
        logEvent("إدارة الدورات", "تم إضافة دورة جديدة: ${course.name}", _currentUser.value?.username ?: "مجهول")
    }
    suspend fun updateCourse(course: CourseEntity) {
        courseDao.updateCourse(course)
        logEvent("إدارة الدورات", "تم تعديل الدورة: ${course.name}", _currentUser.value?.username ?: "مجهول")
    }
    suspend fun deleteCourse(course: CourseEntity) {
        courseDao.deleteCourse(course)
        logEvent("إدارة الدورات", "تم حذف الدورة: ${course.name}", _currentUser.value?.username ?: "مجهول")
    }

    // Student Management
    fun getAllStudents(): Flow<List<StudentEntity>> = studentDao.getAllStudentsFlow()
    suspend fun getStudentById(id: String) = studentDao.getStudentById(id)
    suspend fun generateNextMembershipId(): String {
        return withContext(Dispatchers.IO) {
            val lastId = studentDao.getLastMembershipId()
            if (lastId == null) {
                "GENO-1001"
            } else {
                try {
                    val num = lastId.substringAfter("GENO-").toInt()
                    "GENO-${num + 1}"
                } catch (e: Exception) {
                    "GENO-1001"
                }
            }
        }
    }

    suspend fun insertStudent(student: StudentEntity, enrolledCourseIds: List<Int>) {
        withContext(Dispatchers.IO) {
            studentDao.insertStudent(student)
            for (cid in enrolledCourseIds) {
                studentDao.insertStudentCourse(StudentCourseCrossRef(student.membershipId, cid))
            }
            logEvent("إدارة الطلاب", "تم تسجيل طالب جديد: ${student.fullName} برقم ${student.membershipId}", _currentUser.value?.username ?: "مجهول")
        }
    }

    suspend fun updateStudent(student: StudentEntity, enrolledCourseIds: List<Int>) {
        withContext(Dispatchers.IO) {
            studentDao.updateStudent(student)
            studentDao.deleteCoursesForStudent(student.membershipId)
            for (cid in enrolledCourseIds) {
                studentDao.insertStudentCourse(StudentCourseCrossRef(student.membershipId, cid))
            }
            logEvent("إدارة الطلاب", "تم تعديل بيانات الطالب: ${student.fullName}", _currentUser.value?.username ?: "مجهول")
        }
    }

    suspend fun deleteStudent(student: StudentEntity) {
        withContext(Dispatchers.IO) {
            studentDao.deleteStudent(student)
            studentDao.deleteCoursesForStudent(student.membershipId)
            logEvent("إدارة الطلاب", "تم حذف الطالب: ${student.fullName}", _currentUser.value?.username ?: "مجهول")
        }
    }

    fun getCoursesForStudentFlow(membershipId: String): Flow<List<CourseEntity>> = studentDao.getCoursesForStudentFlow(membershipId)
    suspend fun getCoursesForStudent(membershipId: String): List<CourseEntity> = studentDao.getCoursesForStudent(membershipId)
    fun getStudentsForCourseFlow(courseId: Int): Flow<List<StudentEntity>> = studentDao.getStudentsForCourseFlow(courseId)

    // Attendance
    fun getAllAttendance(): Flow<List<AttendanceEntity>> = attendanceDao.getAllAttendanceFlow()
    fun getAttendanceForStudent(membershipId: String) = attendanceDao.getAttendanceForStudentFlow(membershipId)
    fun getAttendanceForCourse(courseId: Int) = attendanceDao.getAttendanceForCourseFlow(courseId)
    
    // Check-in logic
    suspend fun checkInStudent(membershipId: String, courseId: Int, recordedBy: String): Pair<Boolean, String> {
        return withContext(Dispatchers.IO) {
            val student = studentDao.getStudentById(membershipId) ?: return@withContext Pair(false, "الطالب غير مسجل في النظام")
            val course = courseDao.getCourseById(courseId) ?: return@withContext Pair(false, "الدورة التدريبية غير موجودة")

            // Check if student is actual member of this course
            val mappings = studentDao.getCourseMappingsForStudent(membershipId)
            val isEnrolled = mappings.any { it.courseId == courseId }
            if (!isEnrolled) {
                return@withContext Pair(false, "الطالب غير مسجل في هذه الدورة التدريبية")
            }

            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val alreadyAttended = attendanceDao.checkDuplicateAttendance(membershipId, courseId, today) > 0
            if (alreadyAttended) {
                return@withContext Pair(false, "لقد تم تسجيل حضور هذا الطالب في هذه الدورة اليوم بالفعل")
            }

            val nowTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            val attendanceRecord = AttendanceEntity(
                membershipId = membershipId,
                courseId = courseId,
                studentName = student.fullName,
                phoneNumber = student.phoneNumber,
                courseName = course.name,
                attendanceDate = today,
                attendanceTime = nowTime,
                recordedBy = recordedBy
            )
            attendanceDao.insertAttendance(attendanceRecord)
            logEvent("حضور وانصراف", "تم تسجيل حضور الطالب ${student.fullName} في دورة ${course.name}", recordedBy)
            Pair(true, "تم تسجيل الحضور بنجاح! الاسم: ${student.fullName}")
        }
    }

    suspend fun deleteAttendance(attendance: AttendanceEntity) {
        attendanceDao.deleteAttendance(attendance)
        logEvent("حضور وانصراف", "تم حذف سجل حضور الطالب ${attendance.studentName}", _currentUser.value?.username ?: "مجهول")
    }

    // Settings
    suspend fun getSetting(key: String): String? = settingDao.getSettingValue(key)
    suspend fun saveSetting(key: String, value: String) {
        settingDao.insertSetting(SettingEntity(key, value))
    }
    fun getSettingsFlow(): Flow<List<SettingEntity>> = settingDao.getAllSettingsFlow()

    // Backup & Restore
    suspend fun exportBackupJson(): String? {
        return withContext(Dispatchers.IO) {
            try {
                val coursesList = courseDao.getAllCoursesFlow().first()
                val studentsList = studentDao.getAllStudentsFlow().first()
                val attendanceList = attendanceDao.getAllAttendanceFlow().first()
                val settingsList = settingDao.getAllSettingsFlow().first()
                val logsList = logDao.getAllLogsFlow().first()

                val backupMap = mapOf(
                    "export_time" to System.currentTimeMillis(),
                    "app" to "GenoAttendance",
                    "courses" to coursesList,
                    "students" to studentsList,
                    "attendance" to attendanceList,
                    "settings" to settingsList,
                    "logs" to logsList
                )

                val adapter = gsonMoshi.adapter<Map<String, Any>>(
                    Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
                )
                adapter.toJson(backupMap)
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    suspend fun restoreBackupJson(jsonString: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val adapter = gsonMoshi.adapter<Map<String, Any>>(
                    Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
                )
                val backupMap = adapter.fromJson(jsonString) ?: return@withContext false

                if (!backupMap.containsKey("app") || backupMap["app"] != "GenoAttendance") {
                    return@withContext false
                }

                // Restore Courses
                if (backupMap.containsKey("courses")) {
                    val coursesRaw = backupMap["courses"] as? List<*>
                    coursesRaw?.forEach {
                        try {
                            val cAdapter = gsonMoshi.adapter(CourseEntity::class.java)
                            val courseJson = gsonMoshi.adapter<Any>(Any::class.java).toJson(it)
                            val course = cAdapter.fromJson(courseJson)
                            if (course != null) courseDao.insertCourse(course)
                        } catch (e: Exception) { e.printStackTrace() }
                    }
                }

                // Restore Students
                if (backupMap.containsKey("students")) {
                    val studentsRaw = backupMap["students"] as? List<*>
                    studentsRaw?.forEach {
                        try {
                            val sAdapter = gsonMoshi.adapter(StudentEntity::class.java)
                            val sJson = gsonMoshi.adapter<Any>(Any::class.java).toJson(it)
                            val student = sAdapter.fromJson(sJson)
                            if (student != null) studentDao.insertStudent(student)
                        } catch (e: Exception) { e.printStackTrace() }
                    }
                }

                // Restore Attendance
                if (backupMap.containsKey("attendance")) {
                    val listRaw = backupMap["attendance"] as? List<*>
                    listRaw?.forEach {
                        try {
                            val adapterEntity = gsonMoshi.adapter(AttendanceEntity::class.java)
                            val sJson = gsonMoshi.adapter<Any>(Any::class.java).toJson(it)
                            val ent = adapterEntity.fromJson(sJson)
                            if (ent != null) attendanceDao.insertAttendance(ent)
                        } catch (e: Exception) { e.printStackTrace() }
                    }
                }

                // Restore Settings
                if (backupMap.containsKey("settings")) {
                    val listRaw = backupMap["settings"] as? List<*>
                    listRaw?.forEach {
                        try {
                            val adapterEntity = gsonMoshi.adapter(SettingEntity::class.java)
                            val sJson = gsonMoshi.adapter<Any>(Any::class.java).toJson(it)
                            val ent = adapterEntity.fromJson(sJson)
                            if (ent != null) settingDao.insertSetting(ent)
                        } catch (e: Exception) { e.printStackTrace() }
                    }
                }

                logEvent("قاعدة البيانات", "تم استيراد نسخة احتياطية واستعادة البيانات بنجاح", _currentUser.value?.username ?: "النظام")
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }
}
