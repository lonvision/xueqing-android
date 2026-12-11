package com.example.xueqing.ui.students

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xueqing.data.AppDao
import com.example.xueqing.data.ClassGroupEntity
import com.example.xueqing.data.StudentEntity
import com.example.xueqing.data.imageFileNames
import com.example.xueqing.data.sortedForClass
import com.example.xueqing.service.ImageStore
import com.example.xueqing.ui.components.EmptyStateView
import com.example.xueqing.ui.components.FlatIcons
import com.example.xueqing.ui.components.StudentAvatar
import com.example.xueqing.ui.components.XueQingCard
import com.example.xueqing.ui.theme.LocalXueQingColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 名单管理：添加、批量导入、调整连拍顺序、删除学生（从「学生」页右上角菜单进入）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentListScreen(
    dao: AppDao,
    classGroupId: Long,
    onBack: () -> Unit,
    onOpenStudent: (studentId: Long) -> Unit
) {
    val ext = LocalXueQingColors.current
    val scope = rememberCoroutineScope()
    val group by dao.observeClassById(classGroupId).collectAsState(initial = null)
    val rawStudents by dao.observeStudentsByClass(classGroupId).collectAsState(initial = emptyList())
    val students = remember(rawStudents) { rawStudents.sortedForClass() }
    val allSubmissions by dao.observeAllSubmissions().collectAsState(initial = emptyList())

    val submissionCounts = remember(allSubmissions) {
        allSubmissions.groupingBy { it.studentId }.eachCount()
    }

    var editingOrder by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showingAdd by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var showingImport by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var deletingStudent by remember { mutableStateOf<StudentEntity?>(null) }

    fun addStudents(names: List<String>) {
        val existing = students.map { it.name }.toSet()
        var nextIndex = (students.maxOfOrNull { it.sortIndex } ?: -1) + 1
        val toInsert = mutableListOf<StudentEntity>()
        val seen = mutableSetOf<String>()
        for (raw in names) {
            val clean = raw.trim()
            if (clean.isNotEmpty() && !existing.contains(clean) && seen.add(clean)) {
                toInsert.add(
                    StudentEntity(
                        classGroupId = classGroupId,
                        name = clean,
                        sortIndex = nextIndex
                    )
                )
                nextIndex += 1
            }
        }
        if (toInsert.isNotEmpty()) {
            scope.launch { dao.insertStudents(toInsert) }
        }
    }

    fun moveStudent(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in students.indices || toIndex !in students.indices) return
        val mutable = students.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        val reindexed = mutable.mapIndexed { idx, s -> s.copy(sortIndex = idx) }
        scope.launch { dao.updateStudents(reindexed) }
    }

    Scaffold(
        containerColor = ext.pageBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.pageBackground),
                title = { Text("${group?.name ?: "班级"} · 名单", fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (students.isNotEmpty()) {
                        TextButton(onClick = { editingOrder = !editingOrder }) {
                            Text(if (editingOrder) "完成" else "排序", fontWeight = FontWeight.Bold)
                        }
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.Add, contentDescription = "添加学生")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("添加学生") },
                                leadingIcon = { Icon(Icons.Default.PersonAdd, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    newName = ""
                                    showingAdd = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("批量导入名单") },
                                leadingIcon = { Icon(Icons.Default.ContentPaste, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    importText = ""
                                    showingImport = true
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (students.isEmpty()) {
            EmptyStateView(
                icon = FlatIcons.Students,
                title = "还没有学生",
                description = "点右上角 + 添加，或批量粘贴名单",
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp)
            ) {
                item {
                    XueQingCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        students.forEachIndexed { index, student ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !editingOrder) { onOpenStudent(student.id) }
                                    .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StudentAvatar(name = student.name, seed = student.id, size = 36.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = student.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = ext.textPrimary
                                    )
                                    Text(
                                        text = "作业 ${submissionCounts[student.id] ?: 0} 次",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textSecondary
                                    )
                                }
                                if (editingOrder) {
                                    IconButton(
                                        onClick = { moveStudent(index, index - 1) },
                                        enabled = index > 0
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "上移")
                                    }
                                    IconButton(
                                        onClick = { moveStudent(index, index + 1) },
                                        enabled = index < students.lastIndex
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "下移")
                                    }
                                    IconButton(onClick = { deletingStudent = student }) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "删除",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                            if (index < students.lastIndex) {
                                HorizontalDivider(
                                    color = ext.subtleBorder,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showingAdd) {
        AlertDialog(
            onDismissRequest = { showingAdd = false },
            title = { Text("添加学生", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("姓名") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        addStudents(listOf(newName))
                        showingAdd = false
                    }
                ) {
                    Text("添加", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showingAdd = false }) { Text("取消") }
            }
        )
    }

    if (showingImport) {
        AlertDialog(
            onDismissRequest = { showingImport = false },
            title = { Text("批量导入名单", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "每行一个名字，也可以用逗号、顿号或空格分隔。",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it },
                        placeholder = { Text("张三\n李四\n王五") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val names = importText.split(Regex("[\\n,，、 \\t]+"))
                        addStudents(names)
                        showingImport = false
                    }
                ) {
                    Text("导入", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showingImport = false }) { Text("取消") }
            }
        )
    }

    deletingStudent?.let { student ->
        AlertDialog(
            onDismissRequest = { deletingStudent = null },
            title = { Text("删除「${student.name}」？", fontWeight = FontWeight.Bold) },
            text = { Text("该生的所有作业照片与学情总结将一并删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = student
                        deletingStudent = null
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                val subs = dao.getSubmissionsByStudent(target.id)
                                subs.forEach { ImageStore.delete(it.imageFileNames) }
                                dao.deleteStudent(target)
                            }
                        }
                    }
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingStudent = null }) { Text("取消") }
            }
        )
    }
}
