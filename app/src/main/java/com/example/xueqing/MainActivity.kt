package com.example.xueqing

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.xueqing.data.AppDao
import com.example.xueqing.ui.capture.BatchCaptureScreen
import com.example.xueqing.ui.capture.CaptureHomeScreen
import com.example.xueqing.ui.components.FlatIcons
import com.example.xueqing.ui.reports.ReportDetailScreen
import com.example.xueqing.ui.reports.ReportsHomeScreen
import com.example.xueqing.ui.settings.ProviderListScreen
import com.example.xueqing.ui.settings.SettingsScreen
import com.example.xueqing.ui.students.StudentsHomeScreen
import com.example.xueqing.ui.settings.OcrTestScreen
import com.example.xueqing.ui.students.StudentDetailScreen
import com.example.xueqing.ui.students.StudentListScreen
import com.example.xueqing.ui.submissions.SubmissionDetailScreen
import com.example.xueqing.ui.theme.LocalXueQingColors
import com.example.xueqing.ui.theme.XueQingTheme

private data class RootTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val rootTabs = listOf(
    RootTab("capture", "今日", FlatIcons.Camera),
    RootTab("students", "学生", FlatIcons.Students),
    RootTab("reports", "学情", FlatIcons.Reports),
    RootTab("settings", "设置", FlatIcons.Settings)
)

/**
 * 学情助手主 Activity：今日 / 学生 / 学情 / 设置 四个 Tab 与子页面导航栈（与 iOS 版一致）。
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val dao = (application as XueQingApplication).database.dao()
        setContent {
            XueQingTheme {
                XueQingRootApp(dao = dao)
            }
        }
    }
}

@Composable
private fun XueQingRootApp(dao: AppDao) {
    val ext = LocalXueQingColors.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = rootTabs.any { it.route == currentRoute }

    Scaffold(
        containerColor = ext.pageBackground,
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(color = ext.subtleBorder, thickness = 1.dp)
                    NavigationBar(
                        containerColor = ext.cardBackground,
                        tonalElevation = 0.dp
                    ) {
                        rootTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(21.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ext.chipContent,
                                    selectedTextColor = ext.chipContent,
                                    indicatorColor = ext.chipBackground,
                                    unselectedIconColor = ext.textSecondary,
                                    unselectedTextColor = ext.textSecondary
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { rootPadding ->
        NavHost(
            navController = navController,
            startDestination = "capture",
            modifier = if (showBottomBar) {
                Modifier.padding(bottom = rootPadding.calculateBottomPadding())
            } else {
                Modifier
            }
        ) {
            composable("capture") {
                CaptureHomeScreen(
                    dao = dao,
                    onStartBatchCapture = { classId, subject, title, start ->
                        val encSub = Uri.encode(subject)
                        val encTitle = Uri.encode(title)
                        navController.navigate("batch_capture/$classId?subject=$encSub&title=$encTitle&start=$start")
                    },
                    onOpenSubmission = { subId ->
                        navController.navigate("submission_detail/$subId")
                    }
                )
            }

            composable(
                route = "batch_capture/{classId}?subject={subject}&title={title}&start={start}",
                arguments = listOf(
                    navArgument("classId") { type = NavType.LongType },
                    navArgument("subject") { type = NavType.StringType; defaultValue = "数学" },
                    navArgument("title") { type = NavType.StringType; defaultValue = "日常作业" },
                    navArgument("start") { type = NavType.IntType; defaultValue = 0 }
                )
            ) { entry ->
                val classId = entry.arguments?.getLong("classId") ?: 0L
                val subject = entry.arguments?.getString("subject").orEmpty()
                val title = entry.arguments?.getString("title").orEmpty()
                BatchCaptureScreen(
                    dao = dao,
                    classGroupId = classId,
                    subject = subject,
                    title = title,
                    startIndex = entry.arguments?.getInt("start") ?: 0,
                    onClose = { navController.popBackStack() }
                )
            }

            composable("students") {
                StudentsHomeScreen(
                    dao = dao,
                    onOpenStudent = { studentId -> navController.navigate("student_detail/$studentId") },
                    onManageRoster = { classId -> navController.navigate("class_students/$classId") }
                )
            }

            composable(
                route = "class_students/{classId}",
                arguments = listOf(navArgument("classId") { type = NavType.LongType })
            ) { entry ->
                val classId = entry.arguments?.getLong("classId") ?: 0L
                StudentListScreen(
                    dao = dao,
                    classGroupId = classId,
                    onBack = { navController.popBackStack() },
                    onOpenStudent = { studentId ->
                        navController.navigate("student_detail/$studentId")
                    }
                )
            }

            composable(
                route = "student_detail/{studentId}",
                arguments = listOf(navArgument("studentId") { type = NavType.LongType })
            ) { entry ->
                val studentId = entry.arguments?.getLong("studentId") ?: 0L
                StudentDetailScreen(
                    dao = dao,
                    studentId = studentId,
                    onBack = { navController.popBackStack() },
                    onOpenSubmission = { subId ->
                        navController.navigate("submission_detail/$subId")
                    },
                    onOpenReport = { reportId ->
                        navController.navigate("report_detail/$reportId")
                    }
                )
            }

            composable(
                route = "submission_detail/{submissionId}",
                arguments = listOf(navArgument("submissionId") { type = NavType.LongType })
            ) { entry ->
                val submissionId = entry.arguments?.getLong("submissionId") ?: 0L
                SubmissionDetailScreen(
                    dao = dao,
                    submissionId = submissionId,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("reports") {
                ReportsHomeScreen(
                    dao = dao,
                    onOpenReport = { reportId ->
                        navController.navigate("report_detail/$reportId")
                    }
                )
            }

            composable(
                route = "report_detail/{reportId}",
                arguments = listOf(navArgument("reportId") { type = NavType.LongType })
            ) { entry ->
                val reportId = entry.arguments?.getLong("reportId") ?: 0L
                ReportDetailScreen(
                    dao = dao,
                    reportId = reportId,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("settings") {
                SettingsScreen(
                    onOpenProviders = { navController.navigate("providers") },
                    onOpenOcrTest = { navController.navigate("ocr_test") }
                )
            }

            composable("ocr_test") {
                OcrTestScreen(onBack = { navController.popBackStack() })
            }

            composable("providers") {
                ProviderListScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
