package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.CourseEntity
import com.example.data.local.entity.LogEntity
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.UserEntity
import com.example.ui.MainViewModel
import com.example.ui.Screen
import com.example.util.QrAnalyzer
import com.example.util.QrHelper
import com.example.ui.theme.GreenSuccess
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AppNavigationWrapper(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    // Hard force Arabic Right-To-Left layout direction globally 
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        val currentScreen = remember { mutableStateOf<Screen>(Screen.Login) }
        val currentUser by viewModel.currentUser.collectAsState()

        // Sync logged-in state
        LaunchedEffect(currentUser) {
            if (currentUser == null) {
                currentScreen.value = Screen.Login
            } else if (currentScreen.value == Screen.Login) {
                currentScreen.value = Screen.Dashboard
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when (val screen = currentScreen.value) {
                is Screen.Login -> LoginScreen(viewModel) {
                    currentScreen.value = Screen.Dashboard
                }
                else -> {
                    // Authenticated shell layout (Dashboard, lists, etc)
                    Scaffold(
                        topBar = {
                            AppHeaderBar(viewModel, currentScreen)
                        },
                        bottomBar = {
                            AppBottomNavigationBar(currentScreen, currentUser?.role)
                        }
                    ) { padValues ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(padValues)
                        ) {
                            when (screen) {
                                is Screen.Dashboard -> DashboardScreen(viewModel, currentScreen)
                                is Screen.CourseManagement -> CourseManagementScreen(viewModel)
                                is Screen.StudentManagement -> StudentManagementScreen(viewModel, currentScreen)
                                is Screen.StudentProfile -> StudentProfileScreen(screen.studentId, viewModel, currentScreen)
                                is Screen.Scanner -> QRScannerScreen(viewModel)
                                is Screen.AttendanceHistory -> AttendanceHistoryScreen(viewModel)
                                is Screen.Reports -> ReportsScreen(viewModel)
                                is Screen.Settings -> SettingsScreen(viewModel)
                                is Screen.About -> AboutScreen()
                                else -> {}
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== HEADER BAR ====================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppHeaderBar(viewModel: MainViewModel, currentScreen: MutableState<Screen>) {
    val centerName by viewModel.centerName.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()

    val screenTitle = when (currentScreen.value) {
        is Screen.Dashboard -> "لوحة التحكم"
        is Screen.CourseManagement -> "إدارة الدورات"
        is Screen.StudentManagement -> "إدارة الطلاب"
        is Screen.StudentProfile -> "ملف الطالب"
        is Screen.Scanner -> "ماسح الحضور QR"
        is Screen.AttendanceHistory -> "تاريخ الحضور"
        is Screen.Reports -> "التقارير والإحصائيات"
        is Screen.Settings -> "الإعدادات"
        is Screen.About -> "عن التطبيق"
        else -> ""
    }

    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        ),
        title = {
            Column {
                Text(
                    text = centerName,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = screenTitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        actions = {
            if (currentUser != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    IconButton(onClick = { currentScreen.value = Screen.About }) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "عن التطبيق",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        Text(
                            text = if (currentUser?.role == "ADMINISTRATOR") "أدمن" else "موظف",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    IconButton(
                        onClick = { viewModel.logout() },
                        modifier = Modifier.testTag("logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ExitToApp,
                            contentDescription = "تسجيل الخروج",
                            tint = Color.Red
                        )
                    }
                }
            }
        }
    )
}

// ==================== BOTTOM NAVBAR ====================
@Composable
fun AppBottomNavigationBar(currentScreen: MutableState<Screen>, role: String?) {
    val items = mutableListOf<Triple<Screen, ImageVector, String>>()
    items.add(Triple(Screen.Dashboard, Icons.Default.Dashboard, "الرئسية"))
    items.add(Triple(Screen.CourseManagement, Icons.Default.LibraryBooks, "الدورات"))
    items.add(Triple(Screen.StudentManagement, Icons.Default.People, "الطلاب"))
    items.add(Triple(Screen.Scanner, Icons.Default.QrCodeScanner, "ماسح QR"))
    items.add(Triple(Screen.AttendanceHistory, Icons.Default.ListAlt, "الحضور"))

    if (role == "ADMINISTRATOR") {
        items.add(Triple(Screen.Reports, Icons.Default.BarChart, "تقارير"))
        items.add(Triple(Screen.Settings, Icons.Default.Settings, "الإعدادات"))
    }

    NavigationBar(
        tonalElevation = 8.dp,
        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        items.forEach { (screen, icon, label) ->
            val isSelected = currentScreen.value.javaClass == screen.javaClass
            NavigationBarItem(
                selected = isSelected,
                onClick = { currentScreen.value = screen },
                label = { Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold) },
                icon = { Icon(icon, contentDescription = label) }
            )
        }
    }
}

// ==================== FOOTER COMPOSABLE ====================
@Composable
fun ScreenFooter() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Developed by Mohamed Darwish",
            fontSize = 12.sp,
            fontWeight = FontWeight.Light,
            color = Color.Gray,
            textAlign = TextAlign.Center
        )
    }
}

// ==================== LOGIN SCREEN ====================
@Composable
fun LoginScreen(viewModel: MainViewModel, onLoginSuccess: () -> Unit) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val centerName by viewModel.centerName.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Logo Accent
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(45.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = centerName,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "نظام جينو للمتابعة الذكية",
                    fontSize = 14.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Username Input
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("اسم المستخدم") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("username_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Pass input
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("كلمة المرور") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        color = Color.Red,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        viewModel.login(
                            username = username,
                            pword = password,
                            onSuccess = onLoginSuccess,
                            onError = { errorMessage = it }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("login_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("تسجيل الدخول", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(16.dp))
                
                // Helper notes on default offline accounts
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("💡 الحسابات الافتراضية:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text("• المدير:  admin  /  كلمة السر: 123456", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text("• موظف:  employee  /  كلمة السر: 123456", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                ScreenFooter()
            }
        }
    }
}

// ==================== MAIN DASHBOARD ====================
@Composable
fun DashboardScreen(viewModel: MainViewModel, currentScreen: MutableState<Screen>) {
    val studentsList by viewModel.students.collectAsState()
    val coursesList by viewModel.courses.collectAsState()
    val checkinsList by viewModel.attendanceRecords.collectAsState()

    val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val todayCheckins = checkinsList.filter { it.attendanceDate == todayStr }

    // Count statistics
    val totalStudentsCount = studentsList.size
    val totalCoursesCount = coursesList.size
    val todayAttendanceCount = todayCheckins.size
    val activeCoursesCount = coursesList.filter { it.status == "ACTIVE" }.size

    // Abstract today absences: Total registered active students minus today's checkin count
    val activeStudents = studentsList.filter { it.status == "ACTIVE" }.size
    val todayAbsences = if (activeStudents > todayAttendanceCount) activeStudents - todayAttendanceCount else 0

    // Recent checkins
    val recentCheckins = checkinsList.take(4)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "التحليلات والمؤشرات الإحصائية اليومية",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        
        Spacer(modifier = Modifier.height(12.dp))

        // Today's Hero Card (Purple Theme, rounded 28dp, bordered)
        val attendancePercentage = if (activeStudents > 0) (todayAttendanceCount * 100) / activeStudents else 0
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = "نسبة حضور اليوم",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                        Text(
                            text = "$attendancePercentage%",
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            progress = { (attendancePercentage.toFloat() / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.size(28.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            strokeWidth = 3.dp,
                            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Progress Bar
                LinearProgressIndicator(
                    progress = { (attendancePercentage.toFloat() / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$todayAttendanceCount طالب حاضر",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                    Text(
                        text = "$activeStudents طالب مسجل",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Quick Stats Grid (Double Columns with borders)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "إجمالي الطلاب",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Text(
                        text = totalStudentsCount.toString(),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "نشط ومسجل بالكامل",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = GreenSuccess
                    )
                }
            }

            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "الدورات النشطة",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Text(
                        text = activeCoursesCount.toString(),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "الإجمالي: $totalCoursesCount دورات",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // STUNNING CUSTOM COMBINED CHART (7 days trend)
        Text(
            text = "رسم بياني لنشاط الحضور (آخر 7 أيام)",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                CustomWeeklyChart(checkinsList)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Quick shortcuts row
        Text(
            text = "إجراءات سريعة الكفاءة",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { currentScreen.value = Screen.Scanner },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                Text("فتح الكاميرا QR", fontSize = 12.sp)
            }

            Button(
                onClick = { currentScreen.value = Screen.StudentManagement },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                Text("تسجيل طالب", fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Recent activity
        Text(
            text = "آخر تسجيلات الحضور اليوم",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (recentCheckins.isEmpty()) {
            Text(
                text = "لا توجد أي عمليات حضور مسجلة لليوم بعد.",
                fontSize = 13.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            )
        } else {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    recentCheckins.forEachIndexed { idx, record ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(Color(0xFF03873E).copy(alpha = 0.15f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.DoneAll, contentDescription = null, tint = Color(0xFF03873E), modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(record.studentName, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text("دورة: ${record.courseName}", fontSize = 11.sp, color = Color.Gray)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(record.attendanceTime, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text("بواسطة: ${record.recordedBy}", fontSize = 10.sp, color = Color.Gray)
                            }
                        }
                        if (idx < recentCheckins.size - 1) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.background)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        ScreenFooter()
    }
}

@Composable
fun DashboardCard(title: String, value: String, icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(title, fontSize = 11.sp, color = Color.Gray)
                Spacer(modifier = Modifier.height(4.dp))
                Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = color)
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(color.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            }
        }
    }
}

// 100% Native Arabic Styled Weekly Chart 
@Composable
fun CustomWeeklyChart(records: List<AttendanceEntity>) {
    val weekDays = listOf("شنبه", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة")
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cal = java.util.Calendar.getInstance()
    
    // Aggregate counts for last 7 dates
    val counts = IntArray(7)
    val dayLabels = ArrayList<String>()

    for (i in 6 downTo 0) {
        val dateCal = java.util.Calendar.getInstance()
        dateCal.add(java.util.Calendar.DAY_OF_YEAR, -i)
        val dStr = format.format(dateCal.time)
        val count = records.count { it.attendanceDate == dStr }
        counts[6 - i] = count
        
        // Get localized day name
        val dayName = SimpleDateFormat("E", Locale("ar")).format(dateCal.time)
        dayLabels.add(dayName)
    }

    val maxVal = if (counts.maxOrNull() ?: 0 > 0) (counts.maxOrNull() ?: 0).toFloat() else 5f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .padding(top = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        for (i in 0..6) {
            val count = counts[i]
            val label = dayLabels[i]

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = count.toString(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                
                Spacer(modifier = Modifier.height(4.dp))

                // Bar graphical container
                Box(
                    modifier = Modifier
                        .width(20.dp)
                        .height(80.dp)
                        .background(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                            RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
                        ),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    val barHeightFraction = (count.toFloat() / maxVal).coerceIn(0.05f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(barHeightFraction)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.secondary,
                                        MaterialTheme.colorScheme.primary
                                    )
                                ),
                                RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
                            )
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = label,
                    fontSize = 9.sp,
                    color = Color.Gray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ==================== COURSE MANAGEMENT ====================
@SuppressLint("UnrememberedMutableState")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseManagementScreen(viewModel: MainViewModel) {
    val coursesList by viewModel.courses.collectAsState()
    val studentsList by viewModel.students.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var statusFilterBy by remember { mutableStateOf("ALL") } // ALL, ACTIVE, COMPLETED, PAUSED

    var showAddDialog by remember { mutableStateOf(false) }
    var selectedCourseForDetails by remember { mutableStateOf<CourseEntity?>(null) }

    // Dialog form state
    var courseName by remember { mutableStateOf("") }
    var instructorName by remember { mutableStateOf("") }
    var sessionsCount by remember { mutableStateOf("12") }
    var feesAmt by remember { mutableStateOf("1000") }
    var courseDesc by remember { mutableStateOf("") }
    
    val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    var startDate by remember { mutableStateOf(todayDate) }
    var endDate by remember { mutableStateOf(todayDate) }

    // Filter courses
    val filteredCourses = coursesList.filter {
        (statusFilterBy == "ALL" || it.status == statusFilterBy) &&
        (it.name.contains(searchQuery, ignoreCase = true) || it.instructor.contains(searchQuery, ignoreCase = true))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Search & Filters Row
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("البحث عن دورة (الاسم أو المدرب)") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Scrollable tabs filter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    Pair("ALL", "الكل"),
                    Pair("ACTIVE", "النشطة 🟢"),
                    Pair("COMPLETED", "المكتملة 🔵"),
                    Pair("PAUSED", "المتوقفة مؤقتاً 🔴")
                ).forEach { (key, label) ->
                    val sel = statusFilterBy == key
                    FilterChip(
                        selected = sel,
                        onClick = { statusFilterBy = key },
                        label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredCourses.isEmpty()) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.SentimentDissatisfied, contentDescription = null, modifier = Modifier.size(60.dp), tint = Color.LightGray)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("عذراً، لم نجد أي دورات مطابقة للبحث.", color = Color.Gray, fontSize = 13.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredCourses) { course ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedCourseForDetails = course },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = course.name,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Surface(
                                        color = when (course.status) {
                                            "ACTIVE" -> Color(0xFF2ECC71).copy(alpha = 0.15f)
                                            "COMPLETED" -> Color(0xFF1E88E5).copy(alpha = 0.15f)
                                            else -> Color(0xFFE74C3C).copy(alpha = 0.15f)
                                        },
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = when (course.status) {
                                                "ACTIVE" -> "نشط"
                                                "COMPLETED" -> "مكتمل"
                                                else -> "متوقف"
                                            },
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when (course.status) {
                                                "ACTIVE" -> Color(0xFF2ECC71)
                                                "COMPLETED" -> Color(0xFF1E88E5)
                                                else -> Color(0xFFE74C3C)
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Text("المدرب: ${course.instructor}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Text("عدد الحصص: ${course.sessions}", fontSize = 11.sp, color = Color.Gray)
                                    Text("رسوم الدورة: ${course.fees} ج.م", fontSize = 11.sp, color = Color.Gray)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            ScreenFooter()
        }

        // Add course Floating action button
        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 120.dp) // Offset above the bottom navbar properly
                .testTag("add_course_fab"),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color.White
        ) {
            Icon(Icons.Default.Add, contentDescription = "أضف دورة جديدة")
        }

        // ==================== ADD COURSE DIALOG ====================
        if (showAddDialog) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("إضافة دورة تدريبية جديدة", fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = courseName,
                            onValueChange = { courseName = it },
                            label = { Text("اسم الدورة التدريبية *") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = instructorName,
                            onValueChange = { instructorName = it },
                            label = { Text("اسم المحاضر / المدرب *") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = sessionsCount,
                                onValueChange = { sessionsCount = it },
                                label = { Text("عدد الحصص") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = feesAmt,
                                onValueChange = { feesAmt = it },
                                label = { Text("الرسوم (ج.م)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = startDate,
                            onValueChange = { startDate = it },
                            label = { Text("تاريخ البدء (Y-M-D)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = endDate,
                            onValueChange = { endDate = it },
                            label = { Text("تاريخ الانتهاء") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = courseDesc,
                            onValueChange = { courseDesc = it },
                            label = { Text("وصف مختصر") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (courseName.isBlank() || instructorName.isBlank()) return@Button
                            viewModel.addCourse(
                                name = courseName,
                                instructor = instructorName,
                                sessions = sessionsCount.toIntOrNull() ?: 10,
                                fees = feesAmt.toDoubleOrNull() ?: 0.0,
                                desc = courseDesc,
                                startDate = startDate,
                                endDate = endDate
                            )
                            showAddDialog = false
                            // Reset state
                            courseName = ""
                            instructorName = ""
                            courseDesc = ""
                        }
                    ) {
                        Text("إضافة")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) { Text("إلغاء") }
                }
            )
        }

        // ==================== COURSE DETAILS DIALOG ====================
        if (selectedCourseForDetails != null) {
            val course = selectedCourseForDetails!!
            val enrolledStudentsFlow = viewModel.getStudentsForCourseFlow(course.id).collectAsState(initial = emptyList())

            var editingName by remember { mutableStateOf(course.name) }
            var editingInstructor by remember { mutableStateOf(course.instructor) }
            var editingSessions by remember { mutableStateOf(course.sessions.toString()) }
            var editingFees by remember { mutableStateOf(course.fees.toString()) }
            var editingDesc by remember { mutableStateOf(course.description) }
            var editingStatus by remember { mutableStateOf(course.status) }
            var editingStart by remember { mutableStateOf(course.startDate) }
            var editingEnd by remember { mutableStateOf(course.endDate) }

            AlertDialog(
                onDismissRequest = { selectedCourseForDetails = null },
                title = { Text(course.name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("تحديث معلومات الدورة:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Gray)
                        
                        OutlinedTextField(
                            value = editingName,
                            onValueChange = { editingName = it },
                            label = { Text("اسم الدورة") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = editingInstructor,
                            onValueChange = { editingInstructor = it },
                            label = { Text("المحاضر") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = editingSessions,
                                onValueChange = { editingSessions = it },
                                label = { Text("عدد الحصص") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = editingFees,
                                onValueChange = { editingFees = it },
                                label = { Text("الرسوم ج.م") },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = editingStart,
                                onValueChange = { editingStart = it },
                                label = { Text("البدء") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = editingEnd,
                                onValueChange = { editingEnd = it },
                                label = { Text("الانتهاء") },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = editingDesc,
                            onValueChange = { editingDesc = it },
                            label = { Text("الوصف") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Status select spinner simulation
                        Text("الحالة التشغيلية:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("ACTIVE" to "نشط", "COMPLETED" to "منتهي", "PAUSED" to "متوقف").forEach { (v, lbl) ->
                                FilterChip(
                                    selected = editingStatus == v,
                                    onClick = { editingStatus = v },
                                    label = { Text(lbl, fontSize = 10.sp) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        val studentsCount = enrolledStudentsFlow.value.size
                        Text("الطلاب المسجلون حالياً ($studentsCount):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        
                        if (studentsCount == 0) {
                            Text("لا يوجد طلاب مسجلون في هذه الدورة بعد.", fontSize = 11.sp, color = Color.Gray)
                        } else {
                            enrolledStudentsFlow.value.forEach { student ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                ) {
                                    Row(modifier = Modifier.padding(8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(student.fullName, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Text(student.membershipId, fontSize = 11.sp, color = Color.Gray)
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                viewModel.editCourse(
                                    course = course,
                                    name = editingName,
                                    instructor = editingInstructor,
                                    sessions = editingSessions.toIntOrNull() ?: course.sessions,
                                    fees = editingFees.toDoubleOrNull() ?: course.fees,
                                    desc = editingDesc,
                                    status = editingStatus,
                                    startDate = editingStart,
                                    endDate = editingEnd
                                )
                                selectedCourseForDetails = null
                            }
                        ) {
                            Text("تعديل")
                        }

                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Red, contentColor = Color.White),
                            onClick = {
                                viewModel.deleteCourse(course)
                                selectedCourseForDetails = null
                            }
                        ) {
                            Text("حذف")
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { selectedCourseForDetails = null }) { Text("إغلاق") }
                }
            )
        }
    }
}

// ==================== STUDENT MANAGEMENT ====================
@SuppressLint("UnrememberedMutableState")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentManagementScreen(viewModel: MainViewModel, currentScreen: MutableState<Screen>) {
    val studentsList by viewModel.students.collectAsState()
    val coursesList by viewModel.courses.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var courseFilterBy by remember { mutableStateOf<Int?>(null) } // Course Id filter Or null for all

    var showAddDialog by remember { mutableStateOf(false) }

    // Add Student Form States
    var studentName by remember { mutableStateOf("") }
    var studentPhone by remember { mutableStateOf("") }
    var studentNotes by remember { mutableStateOf("") }
    val selectedCourseIds = remember { mutableStateListOf<Int>() }

    // Filter students
    // Unfortunately, SQLite cross ref filtering is done synchronously locally since we pull the lists in memory
    val filteredStudents = studentsList.filter {
        (it.fullName.contains(searchQuery, ignoreCase = true) || it.phoneNumber.contains(searchQuery, ignoreCase = true) || it.membershipId.contains(searchQuery, ignoreCase = true))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Search field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("بحث باسم الطالب أو رقم الهاتف أو المعرّف") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredStudents.isEmpty()) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.MoodBad, contentDescription = null, modifier = Modifier.size(60.dp), tint = Color.LightGray)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("لا يوجد أي طلاب مسجلين بالاسم المدخل.", color = Color.Gray, fontSize = 13.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredStudents) { student ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    // Navigate to Profile
                                    currentScreen.value = Screen.StudentProfile(student.membershipId)
                                },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    // Placeholder profile Circle Avatar
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = student.fullName.take(1).uppercase(),
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(16.dp))

                                    Column {
                                        Text(
                                            text = student.fullName,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "المعرف: ${student.membershipId}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "الهاتف: ${student.phoneNumber}",
                                            fontSize = 11.sp,
                                            color = Color.Gray
                                        )
                                    }
                                }

                                Icon(
                                    imageVector = Icons.Default.ArrowBackIosNew,
                                    contentDescription = "عرض الملف",
                                    tint = Color.LightGray,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            ScreenFooter()
        }

        // Add Student FAB
        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 120.dp)
                .testTag("add_student_fab"),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color.White
        ) {
            Icon(Icons.Default.Add, contentDescription = "أضف طالب جديد")
        }

        // ==================== ADD STUDENT DIALOG ====================
        if (showAddDialog) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("تسجيل طالب جديد", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = studentName,
                            onValueChange = { studentName = it },
                            label = { Text("الاسم الكامل للطالب *") },
                            modifier = Modifier.fillMaxWidth().testTag("student_name_input")
                        )

                        OutlinedTextField(
                            value = studentPhone,
                            onValueChange = { studentPhone = it },
                            label = { Text("رقم الهاتف (واتساب) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth().testTag("student_phone_input")
                        )

                        OutlinedTextField(
                            value = studentNotes,
                            onValueChange = { studentNotes = it },
                            label = { Text("ملاحظات إضافية (اختياري)") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )

                        // Multi-selection Checklist of Courses
                        Text("تحديد الدورات التدريبية المسجلة:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        
                        if (coursesList.isEmpty()) {
                            Text("تنبيه: يجب إضافة دورة تدريبية واحدة على الأقل أولاً.", color = Color.Red, fontSize = 11.sp)
                        } else {
                            coursesList.forEach { course ->
                                val activeInChecklist = selectedCourseIds.contains(course.id)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (activeInChecklist) selectedCourseIds.remove(course.id)
                                            else selectedCourseIds.add(course.id)
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = activeInChecklist,
                                        onCheckedChange = {
                                            if (activeInChecklist) selectedCourseIds.remove(course.id)
                                            else selectedCourseIds.add(course.id)
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(course.name, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (studentName.isBlank() || studentPhone.isBlank()) return@Button
                            viewModel.addStudent(
                                fullName = studentName,
                                phoneNumber = studentPhone,
                                notes = studentNotes,
                                enrolledCourses = selectedCourseIds.toList()
                            ) { mId ->
                                showAddDialog = false
                                // Reset States
                                studentName = ""
                                studentPhone = ""
                                studentNotes = ""
                                selectedCourseIds.clear()
                                // Navigate to profile automatically 
                                currentScreen.value = Screen.StudentProfile(mId)
                            }
                        }
                    ) {
                        Text("حفظ وتسجيل")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) { Text("إلغاء") }
                }
            )
        }
    }
}

// ==================== STUDENT PROFILE ====================
@Composable
fun StudentProfileScreen(studentId: String, viewModel: MainViewModel, currentScreen: MutableState<Screen>) {
    val context = LocalContext.current
    var studentEntity by remember { mutableStateOf<StudentEntity?>(null) }
    var enrolledCourses by remember { mutableStateOf<List<CourseEntity>>(emptyList()) }

    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(studentId) {
        studentEntity = viewModel.students.value.firstOrNull { it.membershipId == studentId }
        enrolledCourses = viewModel.getCoursesForStudent(studentId)
        
        // Generate QR Code bitmap (only studentId string)
        qrBitmap = QrHelper.generateQRCode(studentId, 450, 450)
    }

    if (studentEntity == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val student = studentEntity!!
    val courseNames = enrolledCourses.joinToString(", ") { it.name }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // PROFILE HERO CARD
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Circle Profile Pic Label
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        student.fullName.take(1),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(student.fullName, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Text(
                        text = student.membershipId,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("هاتف: ${student.phoneNumber}", fontSize = 13.sp, color = Color.Gray)
                if (!student.notes.isNullOrBlank()) {
                    Text("ملاحظات: ${student.notes}", fontSize = 12.sp, color = Color.Gray, textAlign = TextAlign.Center)
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // DYNAMICS DIGITAL MEMBERSHIP CARD VIEW
        Text(
            text = "بطاقة العضوية الرقمية مسبقة التشكيل",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.align(Alignment.Start)
        )
        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
                .background(Color(0xFF121B30)) // High contrast royal blue card background
                .padding(16.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("تطبيق جينو الموحد", color = Color(0xFFFFD700), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("الاسم المستهدف: ${student.fullName}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("المعرف: ${student.membershipId}", color = Color.LightGray, fontSize = 11.sp)
                        Text("الهاتف: ${student.phoneNumber}", color = Color.LightGray, fontSize = 11.sp)
                        Text("الدورات: ${if(courseNames.length > 25) courseNames.take(23)+"..." else courseNames}", color = Color.LightGray, fontSize = 10.sp)
                    }

                    // Card QR
                    if (qrBitmap != null) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.size(90.dp).padding(4.dp)
                        ) {
                            Image(
                                bitmap = qrBitmap!!.asImageBitmap(),
                                contentDescription = "QR Code",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Developed by Mohamed Darwish",
                    fontSize = 10.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // PERSIST ACTIONS (Save, WhatsApp direct)
        Button(
            onClick = { viewModel.shareStudentCard(student) },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("share_whatsapp_button"),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)), // WhatsApp Green
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.padding(end = 8.dp))
            Text("مشاركة البطاقة و كود الـ QR عبر الواتساب", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val formattedTemplate = "أهلاً بك يا ${student.fullName}\nرقم العضوية: ${student.membershipId}\nيرجى تقديم الكود لتسجيل الحضور."
                    try {
                        val uri = Uri.parse("https://api.whatsapp.com/send?phone=${student.phoneNumber}&text=${Uri.encode(formattedTemplate)}")
                        val intent = Intent(Intent.ACTION_VIEW, uri)
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        Toast.makeText(context, "الواتساب غير مثبت", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Phone, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("إرسال رسالة نصية", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                colors = ButtonDefaults.buttonColors(containerColor = Color.Red, contentColor = Color.White),
                onClick = {
                    viewModel.deleteStudent(student)
                    currentScreen.value = Screen.StudentManagement
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Delete, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("حذف الطالب", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        ScreenFooter()
    }
}

// ==================== CAMERAX QR SCANNER ====================
@Composable
fun QRScannerScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val coursesList by viewModel.courses.collectAsState()
    var selectedCourseId by remember { mutableStateOf<Int?>(null) }
    
    var lastScannedResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val scope = rememberCoroutineScope()

    // Determine default selected course
    LaunchedEffect(coursesList) {
        if (selectedCourseId == null && coursesList.isNotEmpty()) {
            selectedCourseId = coursesList.first().id
        }
    }

    // Capture Scan Success event via MainViewModel flow
    LaunchedEffect(Unit) {
        viewModel.scanResultEvent.collectLatest { pair ->
            lastScannedResult = pair
        }
    }

    // Request CAMERA build-in runtime permission
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasCameraPermission = granted
        }
    )

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(16.dp)
    ) {
        // Course selector block
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("1. اختر الدورة لتسجيل الحضور بها:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(6.dp))
                if (coursesList.isEmpty()) {
                    Text("🚨 تحذير: لا توجد دورات تدريبية مفعلة. أضف دورة أولاً لتتمكن من تسجيل الحضور.", color = Color.Red, fontSize = 11.sp)
                } else {
                    var expanded by remember { mutableStateOf(false) }
                    val currentSelCourse = coursesList.find { it.id == selectedCourseId }
                    
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expanded = true }
                            .border(1.dp, Color.Gray, RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(currentSelCourse?.name ?: "اضغط للاختيار الدورة", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }

                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            coursesList.forEach { course ->
                                DropdownMenuItem(
                                    text = { Text(course.name) },
                                    onClick = {
                                        selectedCourseId = course.id
                                        expanded = false
                                        lastScannedResult = null
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Scanner viewfinder layout
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.DarkGray),
            contentAlignment = Alignment.Center
        ) {
            if (hasCameraPermission) {
                // Render CameraX preview 
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

                        cameraProviderFuture.addListener({
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }

                            // Image analysis config using ZXing Cpu analyzer 
                            val imageAnalysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also {
                                    it.setAnalyzer(ContextCompat.getMainExecutor(ctx), QrAnalyzer { scannedId ->
                                        // Execute scanner logic on UI Thread
                                        scope.launch {
                                            val currentCourseVal = selectedCourseId
                                            if (currentCourseVal != null) {
                                                viewModel.submitScanResult(scannedId.trim(), currentCourseVal)
                                            }
                                        }
                                    })
                                }

                            try {
                                cameraProvider.unbindAll()
                                cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    imageAnalysis
                                )
                            } catch (exc: Exception) {
                                exc.printStackTrace()
                            }
                        }, ContextCompat.getMainExecutor(ctx))

                        previewView
                    }
                )

                // Laser Scanning Line Overlay
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(2.dp)
                        .background(Color.Red)
                )

                // Instruction tooltip
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text("ضع كود الـ QR الخاص بالطالب داخل الإطار", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(60.dp), tint = Color.LightGray)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("يجب تفعيل صلاحية الكاميرا لمسح كود الطلاب", color = Color.LightGray, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text("السماح بالكاميرا")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // SCAN BOTTOM POPUP RESULTS FEEDBACK
        if (lastScannedResult != null) {
            val (success, message) = lastScannedResult!!
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (success) Color(0xFF2ECC71) else Color(0xFFE74C3C)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = if (success) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = message,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    TextButton(
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                        onClick = { lastScannedResult = null }
                    ) {
                        Text("موافق", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        ScreenFooter()
    }
}

// ==================== ATTENDANCE HISTORY ====================
@Composable
fun AttendanceHistoryScreen(viewModel: MainViewModel) {
    val recordsList by viewModel.attendanceRecords.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    
    val filteredRecords = recordsList.filter {
        it.studentName.contains(searchQuery, ignoreCase = true) ||
        it.courseName.contains(searchQuery, ignoreCase = true) ||
        it.membershipId.contains(searchQuery, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("بحث عن سجل حضور باسم الطالب أو الدورة") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (filteredRecords.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.SearchOff, contentDescription = null, modifier = Modifier.size(60.dp), tint = Color.LightGray)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("لا يوجد سجلات حضور مطابقة للبحث.", color = Color.Gray, fontSize = 13.sp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredRecords) { record ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(record.studentName, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("الدورة: ${record.courseName}", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Text("المعرف: ${record.membershipId}", fontSize = 11.sp, color = Color.Gray)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("التاريخ: ${record.attendanceDate}", fontSize = 11.sp, color = Color.Gray)
                                    Text("الوقت: ${record.attendanceTime}", fontSize = 11.sp, color = Color.Gray)
                                }
                                Text("تم التسجيل بواسطة: ${record.recordedBy}", fontSize = 10.sp, color = Color.Gray)
                            }

                            // Admins can delete record
                            if (currentUser?.role == "ADMINISTRATOR") {
                                IconButton(onClick = { viewModel.deleteAttendanceRecord(record) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف السجل", tint = Color.Red)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        ScreenFooter()
    }
}

// ==================== REPORTS SCREEN ====================
@Composable
fun ReportsScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val recordsList by viewModel.attendanceRecords.collectAsState()
    val studentsList by viewModel.students.collectAsState()
    val coursesList by viewModel.courses.collectAsState()

    var showExportSheet by remember { mutableStateOf(false) }

    // Analytics computing
    val totalCheckins = recordsList.size
    
    // Top course based on attendance size
    val topCourse = recordsList
        .groupBy { it.courseName }
        .maxByOrNull { it.value.size }?.key ?: "لا توجد بيانات حضور بعد"

    // Top students based on attendance checkins count
    val topAttendances = recordsList
        .groupBy { it.studentName }
        .map { Pair(it.key, it.value.size) }
        .sortedByDescending { it.second }
        .take(3)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("التقارير التحليلية المتقدمة", fontSize = 18.sp, fontWeight = FontWeight.Bold)

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("إجمالي عمليات التحضير QR المنفذة", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                Text("$totalCheckins عملية حضور ناجحة", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(8.dp))
                Text("الدورة الأكثر تفاعلاً ونشاطاً: $topCourse", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Top Students analytic
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("أسماء الطلاب الأكثر التزاماً بالحضور 🌟", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(8.dp))
                if (topAttendances.isEmpty()) {
                    Text("لا توجد بيانات كافية لاستخراج إحصاءات بعد.", fontSize = 12.sp, color = Color.Gray)
                } else {
                    topAttendances.forEachIndexed { i, (name, count) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${i + 1}. $name", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("$count محاضرات", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // CSV export section
        Button(
            onClick = {
                // Generate CSV data of attendance
                try {
                    val csvHeader = "ID,Student Name,MembershipId,Phone,Course,Date,Time,Recorded By\n"
                    val builder = StringBuilder()
                    builder.append(csvHeader)
                    recordsList.forEach {
                        builder.append("${it.id},${it.studentName},${it.membershipId},${it.phoneNumber},${it.courseName},${it.attendanceDate},${it.attendanceTime},${it.recordedBy}\n")
                    }

                    // Save file and share sheet
                    val file = File(context.cacheDir, "geno_attendance_report.csv")
                    val out = FileOutputStream(file)
                    out.write(builder.toString().toByteArray())
                    out.close()

                    val uri = FileProvider.getUriForFile(context, "com.aistudio.genoattendance.qpldkf.fileprovider", file)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "تقرير حضور جينو")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "تصدير ومشاركة ملف إكسل CSV"))
                } catch (e: Exception) {
                    Toast.makeText(context, "خطأ في تشكيل ملف التقرير", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
            Text("التحميل والمشاركة كملف إكسل (CSV Report)", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(20.dp))
        ScreenFooter()
    }
}

// ==================== SETTINGS SCREEN ====================
@Composable
fun SettingsScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val currentCenterName by viewModel.centerName.collectAsState()
    val currentPhone by viewModel.centerPhone.collectAsState()
    val themeModeVal by viewModel.themeMode.collectAsState()

    var nameInput by remember { mutableStateOf(currentCenterName) }
    var phoneInput by remember { mutableStateOf(currentPhone) }
    var rawBackupText by remember { mutableStateOf("") }
    
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("تكامليات وإعدادات النظام", fontSize = 18.sp, fontWeight = FontWeight.Bold)

        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("بيانات ومجال مركز التدريب", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("اسم الأكاديمية / المركز") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text("رقم الواتساب الرسمي للمركز") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("المظهر والوضع الداكن:", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row {
                        FilterChip(
                            selected = themeModeVal == "light",
                            onClick = { viewModel.updateSettings(nameInput, phoneInput, "light") },
                            label = { Text("نهاري") }
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        FilterChip(
                            selected = themeModeVal == "dark",
                            onClick = { viewModel.updateSettings(nameInput, phoneInput, "dark") },
                            label = { Text("ليلي") }
                        )
                    }
                }

                Button(
                    onClick = { viewModel.updateSettings(nameInput, phoneInput, themeModeVal) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("حفظ بيانات الإعدادات")
                }
            }
        }

        // BACKUPS SECTION
        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("نظام سحب النسخ الاحتياطية واستعادتها", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                Text("هذا النظام يتيح لك استخراج قاعدة البيانات كاملة ومشاركتها كنسخة احتياطية كودية أمنة لحفظ عملائك وحضورك في حال فقدان الهاتف.", fontSize = 11.sp, color = Color.Gray)

                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    onClick = {
                        viewModel.exportBackup { backupJson ->
                            if (backupJson != null) {
                                // Direct android share intent
                                try {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, backupJson)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "تصدير نسخة احتياطية كودية"))
                                    Toast.makeText(context, "تم توليد النسخة الاحتياطية بنجاح", Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    Toast.makeText(context, "فشل تصدير النسخة الاحتياطية", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text("تصدير ومشاركة النسخة الاحتياطية (JSON)")
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("استيراد كود النسخة الاحتياطية:", fontSize = 12.sp, fontWeight = FontWeight.Bold)

                OutlinedTextField(
                    value = rawBackupText,
                    onValueChange = { rawBackupText = it },
                    label = { Text("ألصق نص كود النسخة الاحتياطية الكامل هنا") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )

                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE74C3C)), // Danger coral
                    onClick = {
                        if (rawBackupText.isBlank()) return@Button
                        viewModel.restoreBackup(rawBackupText) { success ->
                            if (success) {
                                rawBackupText = ""
                                Toast.makeText(context, "تم استعادة كامل البيانات بنجاح تام! 🟢", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(context, "الرمز المدخل غير صالح أو غير متطابق ❌", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text("استيراد واستبدال البيانات المستردة")
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        ScreenFooter()
    }
}

// ==================== ABOUT DEVELOPER ====================
@Composable
fun AboutScreen() {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // App name and branding logo
        Box(
            modifier = Modifier
                .size(70.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.CardMembership, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text("Geno Attendance - جينو للحضور", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("الإصدار الموحد المستقر: v1.0.0", fontSize = 12.sp, color = Color.Gray)

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "هذا البرنامج مخصص للأكاديميات ومراكز التطوير لتسجيل ومتابعة حضور وغياب الطلاب بنظام مسح رمز الـ QR المتطور دون الحاجة للإنترنت كلياً.",
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            color = Color.DarkGray
        )

        Spacer(modifier = Modifier.height(24.dp))

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("المطور البرمجي المسؤول:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Gray)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Mohamed Darwish — محمد درويش", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
                Text("هاتف التواصل: 01007746197", fontSize = 12.sp)

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                    onClick = {
                        val developerPhone = "201007746197"
                        val templateMsg = "Hello Mohamed Darwish, I would like to inquire about Geno Attendance application."
                        try {
                            val uri = Uri.parse("https://api.whatsapp.com/send?phone=$developerPhone&text=${Uri.encode(templateMsg)}")
                            val intent = Intent(Intent.ACTION_VIEW, uri)
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "الواتساب غير مثبت", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Message, contentDescription = null, tint = Color.White, modifier = Modifier.padding(end = 4.dp))
                    Text("تواصل مع المطور الآن عبر واتساب", color = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(30.dp))
        ScreenFooter()
    }
}
