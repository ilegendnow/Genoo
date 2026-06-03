package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.CourseEntity
import com.example.data.local.entity.LogEntity
import com.example.data.local.entity.SettingEntity
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.UserEntity
import com.example.data.repository.GenoRepository
import com.example.util.QrHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = GenoRepository(application)
    
    val currentUser: StateFlow<UserEntity?> = repository.currentUser

    // Master data lists
    val courses: StateFlow<List<CourseEntity>> = repository.getAllCourses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val students: StateFlow<List<StudentEntity>> = repository.getAllStudents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attendanceRecords: StateFlow<List<AttendanceEntity>> = repository.getAllAttendance()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logs: StateFlow<List<LogEntity>> = repository.getAllLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Settings
    private val _themeMode = MutableStateFlow("light")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _centerName = MutableStateFlow("مركز جينو للتدريب")
    val centerName: StateFlow<String> = _centerName.asStateFlow()

    private val _centerPhone = MutableStateFlow("201007746197")
    val centerPhone: StateFlow<String> = _centerPhone.asStateFlow()

    // Scanning Result State
    private val _scanResultEvent = MutableSharedFlow<Pair<Boolean, String>>()
    val scanResultEvent: SharedFlow<Pair<Boolean, String>> = _scanResultEvent.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.seedDatabaseIfEmpty()
            loadSettings()
        }
    }

    private suspend fun loadSettings() {
        val name = repository.getSetting("center_name") ?: "مركز جينو للتدريب"
        val phone = repository.getSetting("center_phone") ?: "201007746197"
        val theme = repository.getSetting("theme_mode") ?: "light"

        _centerName.value = name
        _centerPhone.value = phone
        _themeMode.value = theme
    }

    // Role-based logins
    fun login(username: String, pword: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val success = repository.login(username, pword)
            if (success) {
                onSuccess()
            } else {
                onError("خطأ في اسم المستخدم أو كلمة المرور")
            }
        }
    }

    fun logout() {
        repository.logout()
    }

    // Settings modify
    fun updateSettings(name: String, phone: String, theme: String) {
        viewModelScope.launch {
            repository.saveSetting("center_name", name)
            repository.saveSetting("center_phone", phone)
            repository.saveSetting("theme_mode", theme)
            _centerName.value = name
            _centerPhone.value = phone
            _themeMode.value = theme
            toast("تم حفظ الإعدادات بنجاح")
        }
    }

    // Courses Actions
    fun addCourse(name: String, instructor: String, sessions: Int, fees: Double, desc: String, startDate: String, endDate: String) {
        viewModelScope.launch {
            val entity = CourseEntity(
                name = name,
                instructor = instructor,
                sessions = sessions,
                fees = fees,
                description = desc,
                startDate = startDate,
                endDate = endDate,
                status = "ACTIVE"
            )
            repository.insertCourse(entity)
            toast("تم إضافة الدورة التدريبية بنجاح")
        }
    }

    fun editCourse(course: CourseEntity, name: String, instructor: String, sessions: Int, fees: Double, desc: String, status: String, startDate: String, endDate: String) {
        viewModelScope.launch {
            val updated = course.copy(
                name = name,
                instructor = instructor,
                sessions = sessions,
                fees = fees,
                description = desc,
                status = status,
                startDate = startDate,
                endDate = endDate
            )
            repository.updateCourse(updated)
            toast("تم تعديل الدورة التدريبية بنجاح")
        }
    }

    fun deleteCourse(course: CourseEntity) {
        viewModelScope.launch {
            repository.deleteCourse(course)
            toast("تم حذف الدورة التدريبية بنجاح")
        }
    }

    // Students Actions
    fun addStudent(fullName: String, phoneNumber: String, notes: String?, enrolledCourses: List<Int>, onSaved: (String) -> Unit) {
        viewModelScope.launch {
            if (fullName.isBlank() || phoneNumber.isBlank()) {
                toast("رجاءً يرجى ملء الحقول الإجبارية")
                return@launch
            }
            val mId = repository.generateNextMembershipId()
            val student = StudentEntity(
                membershipId = mId,
                fullName = fullName,
                phoneNumber = phoneNumber,
                profilePhotoPath = null,
                notes = notes,
                registrationDate = System.currentTimeMillis()
            )
            repository.insertStudent(student, enrolledCourses)
            
            // Build the QR membership card in cache and trigger callback
            withContext(Dispatchers.IO) {
                try {
                    val coursesText = courses.value
                        .filter { enrolledCourses.contains(it.id) }
                        .joinToString(", ") { it.name }
                    val cardBmp = QrHelper.createMembershipCardImage(getApplication(), student, coursesText)
                    val cardUri = QrHelper.saveCardToCache(getApplication(), cardBmp, student.membershipId)
                    // callback on UI Thread
                    withContext(Dispatchers.Main) {
                        toast("تم تسجيل الطالب $fullName بنجاح بكود $mId")
                        onSaved(student.membershipId)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    withContext(Dispatchers.Main) {
                        onSaved(student.membershipId)
                    }
                }
            }
        }
    }

    fun editStudent(student: StudentEntity, fullName: String, phoneNumber: String, notes: String?, enrolledCourses: List<Int>, status: String) {
        viewModelScope.launch {
            val updated = student.copy(
                fullName = fullName,
                phoneNumber = phoneNumber,
                notes = notes,
                status = status
            )
            repository.updateStudent(updated, enrolledCourses)
            toast("تم تعديل بيانات الطالب بنجاح")
        }
    }

    fun deleteStudent(student: StudentEntity) {
        viewModelScope.launch {
            repository.deleteStudent(student)
            toast("تم حذف الطالب بنجاح")
        }
    }

    suspend fun getCoursesForStudent(membershipId: String): List<CourseEntity> {
        return repository.getCoursesForStudent(membershipId)
    }

    fun getStudentsForCourseFlow(courseId: Int): kotlinx.coroutines.flow.Flow<List<StudentEntity>> {
        return repository.getStudentsForCourseFlow(courseId)
    }

    // Attendance Actions
    fun submitScanResult(scannedStudentId: String, targetCourseId: Int) {
        viewModelScope.launch {
            val recorder = currentUser.value?.fullName ?: "مسؤول"
            val (success, message) = repository.checkInStudent(scannedStudentId, targetCourseId, recorder)
            
            if (success) {
                // Play feedback success tone
                playAlertSound(true)
            } else {
                playAlertSound(false)
            }
            _scanResultEvent.emit(Pair(success, message))
        }
    }

    fun deleteAttendanceRecord(record: AttendanceEntity) {
        viewModelScope.launch {
            repository.deleteAttendance(record)
            toast("تم إزالة سجل الحضور")
        }
    }

    // Play offline sound signals
    private fun playAlertSound(isSuccess: Boolean) {
        try {
            val tone = if (isSuccess) ToneGenerator.TONE_PROP_BEEP else ToneGenerator.TONE_CDMA_PIP
            val generator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100)
            generator.startTone(tone, if (isSuccess) 250 else 500)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // Share & Save Qr
    fun shareStudentCard(student: StudentEntity) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val enrolled = repository.getCoursesForStudent(student.membershipId)
            val coursesText = enrolled.joinToString(", ") { it.name }
            val cardBmp = QrHelper.createMembershipCardImage(context, student, coursesText)
            val cardUri = QrHelper.saveCardToCache(context, cardBmp, student.membershipId)
            if (cardUri != null) {
                QrHelper.shareMembershipCard(context, student, coursesText, cardUri)
            } else {
                toast("خطأ في تشكيل بطاقة العضوية")
            }
        }
    }

    // Local Backup trigger
    fun exportBackup(onCompleted: (String?) -> Unit) {
        viewModelScope.launch {
            val json = repository.exportBackupJson()
            onCompleted(json)
        }
    }

    fun restoreBackup(jsonString: String, onFinished: (Boolean) -> Unit) {
        viewModelScope.launch {
            val res = repository.restoreBackupJson(jsonString)
            if (res) {
                loadSettings()
            }
            onFinished(res)
        }
    }

    // helper toast
    private fun toast(msg: String) {
        Toast.makeText(getApplication(), msg, Toast.LENGTH_LONG).show()
    }
}
