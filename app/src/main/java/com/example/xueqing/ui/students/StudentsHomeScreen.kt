package com.example.xueqing.ui.students

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.xueqing.data.AppDao
import com.example.xueqing.data.ClassGroupEntity
import com.example.xueqing.data.StudentEntity
import com.example.xueqing.data.SubmissionEntity
import com.example.xueqing.data.imageFileNames
import com.example.xueqing.data.isGrading
import com.example.xueqing.data.needsGrading
import com.example.xueqing.data.sortedForClass
import com.example.xueqing.data.status
import com.example.xueqing.model.AnalysisStatus
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.SummaryPeriod
import com.example.xueqing.service.ImageStore
import com.example.xueqing.service.ReportGenerator
import com.example.xueqing.ui.components.EmptyStateView
import com.example.xueqing.ui.components.FlatIcons
import com.example.xueqing.ui.components.Hue
import com.example.xueqing.ui.components.MetricTile
import com.example.xueqing.ui.components.MiniBars
import com.example.xueqing.ui.components.PlainCard
import com.example.xueqing.ui.components.SelectChip
import com.example.xueqing.ui.components.SpectrumMiniBars
import com.example.xueqing.ui.components.StudentAvatar
import com.example.xueqing.ui.components.TagChip
import com.example.xueqing.ui.components.needsAttention
import com.example.xueqing.ui.components.recentAccuracies
import com.example.xueqing.ui.components.resolveClass
import com.example.xueqing.ui.components.todaySubmissions
import com.example.xueqing.ui.theme.LocalXueQingColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 名单增删（学生页和名单管理页共用） */
object Roster {
    /** 按名字批量添加：去掉空白和重名，排在名单最后 */
    suspend fun add(dao: AppDao, classGroupId: Long, existing: List<StudentEntity>, names: List<String>) {
        val have = existing.map { it.name }.toMutableSet()
        var next = (existing.maxOfOrNull { it.sortIndex } ?: -1) + 1
        val list = names.map { it.trim() }.filter { it.isNotEmpty() && have.add(it) }
            .map { StudentEntity(classGroupId = classGroupId, name = it, sortIndex = next++) }
        if (list.isNotEmpty()) withContext(Dispatchers.IO) { dao.insertStudents(list) }
    }

    /** 粘贴的名单：支持换行、逗号、顿号、空格分隔 */
    fun parse(text: String): List<String> = text.split(Regex("[\\n,，、;；\\s]+")).map { it.trim() }.filter { it.isNotEmpty() }
}

/**
 * 「学生」页（与 iOS 版一致）：班级切换 + 班级概况 + 学生列表（本周正确率、最近 5 次趋势、今日状态）
 */
@Composable
fun StudentsHomeScreen(
    dao: AppDao,
    onOpenStudent: (Long) -> Unit,
    onManageRoster: (Long) -> Unit
) {
    val ext = LocalXueQingColors.current
    val scope = rememberCoroutineScope()
    val classes by dao.observeAllClasses().collectAsState(initial = emptyList())
    val allStudents by dao.observeAllStudents().collectAsState(initial = emptyList())
    val allSubmissions by dao.observeAllSubmissions().collectAsState(initial = emptyList())
    val selectedClassId by AppConfig.selectedClassFlow.collectAsState()

    var search by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var showingNewClass by remember { mutableStateOf(false) }
    var showingAddStudent by remember { mutableStateOf(false) }
    var showingImport by remember { mutableStateOf(false) }
    var confirmingDeleteClass by remember { mutableStateOf(false) }

    val selectedClass = resolveClass(classes, selectedClassId)
    val classStudents = remember(allStudents, selectedClass) {
        allStudents.filter { it.classGroupId == selectedClass?.id }.sortedForClass()
    }
    val subsByStudent = remember(allSubmissions) { allSubmissions.groupBy { it.studentId } }
    val counts = remember(allStudents) { allStudents.groupingBy { it.classGroupId }.eachCount() }
    val key = search.trim()
    val filtered = if (key.isEmpty()) classStudents else classStudents.filter { it.name.contains(key) }
    val week = SummaryPeriod.week(System.currentTimeMillis())

    Column(Modifier.fillMaxSize().background(ext.pageBackground).statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("学生", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = ext.textPrimary)
            Spacer(Modifier.width(10.dp))
            SpectrumMiniBars()
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { searching = !searching; if (!searching) search = "" }) {
                Icon(Icons.Filled.Search, contentDescription = "搜索姓名", tint = Hue.accentText)
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.AddCircle, contentDescription = "添加与管理", tint = Hue.accentText, modifier = Modifier.size(28.dp))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (selectedClass != null) {
                        DropdownMenuItem(text = { Text("添加学生") }, leadingIcon = { Icon(Icons.Filled.PersonAdd, null) },
                            onClick = { menuOpen = false; showingAddStudent = true })
                        DropdownMenuItem(text = { Text("批量导入名单") }, leadingIcon = { Icon(Icons.Filled.ContentPaste, null) },
                            onClick = { menuOpen = false; showingImport = true })
                        DropdownMenuItem(text = { Text("调整顺序 / 删除学生") }, leadingIcon = { Icon(Icons.Filled.SwapVert, null) },
                            onClick = { menuOpen = false; onManageRoster(selectedClass.id) })
                        HorizontalDivider()
                    }
                    DropdownMenuItem(text = { Text("新建班级") }, leadingIcon = { Icon(Icons.Filled.LibraryAdd, null) },
                        onClick = { menuOpen = false; showingNewClass = true })
                    if (selectedClass != null) {
                        DropdownMenuItem(
                            text = { Text("删除当前班级", color = Hue.coral) },
                            leadingIcon = { Icon(Icons.Filled.DeleteOutline, null, tint = Hue.coral) },
                            onClick = { menuOpen = false; confirmingDeleteClass = true }
                        )
                    }
                }
            }
        }

        if (searching) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("搜索姓名") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        when {
            classes.isEmpty() -> EmptyAction("还没有班级", "新建班级后，可以批量粘贴学生名单", "新建班级") { showingNewClass = true }
            else -> LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 班级胶囊
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        classes.forEach { group ->
                            SelectChip("${group.name} · ${counts[group.id] ?: 0}", group.id == selectedClass?.id, onClick = { AppConfig.selectedClassId = group.id })
                        }
                        Text(
                            "+ 班级",
                            color = ext.textSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showingNewClass = true }
                                .drawBehind {
                                    drawRoundRect(
                                        color = ext.textSecondary.copy(alpha = 0.5f),
                                        cornerRadius = CornerRadius(size.height / 2, size.height / 2),
                                        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f)))
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                if (selectedClass != null && classStudents.isEmpty()) {
                    item {
                        EmptyAction("班级里还没有学生", "可以一次粘贴整个班的名单", "批量导入名单") { showingImport = true }
                    }
                } else if (selectedClass != null) {
                    // 概况
                    item {
                        val weekSubs = classStudents.flatMap { ReportGenerator.filterSubmissions(subsByStudent[it.id].orEmpty(), week) }
                        val stats = ReportGenerator.stats(weekSubs)
                        val missing = classStudents.count { todaySubmissions(subsByStudent[it.id].orEmpty()).isEmpty() }
                        val attention = classStudents.count { needsAttention(subsByStudent[it.id].orEmpty()) }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricTile("本周平均", stats.accuracyText, Modifier.weight(1f), stripe = Hue.skyBrushH)
                            MetricTile("今日未交", "$missing", Modifier.weight(1f), stripe = Hue.indigoBrushH)
                            MetricTile(
                                "需关注", "$attention", Modifier.weight(1f),
                                tint = if (attention > 0) Hue.coral else Color.Unspecified,
                                stripe = Hue.coralBrushH
                            )
                        }
                    }
                    // 学生列表
                    item {
                        PlainCard(padding = 0.dp) {
                            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(
                                    if (key.isEmpty()) "按名单顺序" else "搜索结果 ${filtered.size} 人",
                                    color = ext.textSecondary, style = MaterialTheme.typography.labelMedium
                                )
                                Spacer(Modifier.weight(1f))
                                Text("近 5 次 · 本周正确率", color = ext.textSecondary, style = MaterialTheme.typography.labelMedium)
                            }
                            filtered.forEach { student ->
                                HorizontalDivider(color = ext.subtleBorder, modifier = Modifier.padding(start = 62.dp))
                                StudentRow(student, subsByStudent[student.id].orEmpty(), week) { onOpenStudent(student.id) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showingNewClass) {
        NameDialog("新建班级", "班级名称，如 四年级(2)班", "创建", onDismiss = { showingNewClass = false }) { name ->
            showingNewClass = false
            if (name.isNotEmpty() && classes.none { it.name == name }) {
                scope.launch {
                    val id = withContext(Dispatchers.IO) { dao.insertClass(ClassGroupEntity(name = name)) }
                    AppConfig.selectedClassId = id
                }
            }
        }
    }
    if (showingAddStudent) {
        NameDialog("添加学生", "姓名", "添加", onDismiss = { showingAddStudent = false }) { name ->
            showingAddStudent = false
            val group = selectedClass ?: return@NameDialog
            scope.launch { Roster.add(dao, group.id, classStudents, listOf(name)) }
        }
    }
    if (showingImport) {
        RosterImportDialog(onDismiss = { showingImport = false }) { names ->
            showingImport = false
            val group = selectedClass ?: return@RosterImportDialog
            scope.launch { Roster.add(dao, group.id, classStudents, names) }
        }
    }
    if (confirmingDeleteClass && selectedClass != null) {
        val target = selectedClass
        AlertDialog(
            onDismissRequest = { confirmingDeleteClass = false },
            title = { Text("删除「${target.name}」？", fontWeight = FontWeight.Bold) },
            text = { Text("会同时删除班里所有学生、作业记录和学情总结，不能恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDeleteClass = false
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            dao.getSubmissionsByClass(target.id).forEach { ImageStore.delete(it.imageFileNames) }
                            dao.deleteClass(target)
                        }
                        AppConfig.selectedClassId = classes.firstOrNull { it.id != target.id }?.id ?: 0L
                    }
                }) { Text("删除班级", color = Hue.coral) }
            },
            dismissButton = { TextButton(onClick = { confirmingDeleteClass = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun StudentRow(student: StudentEntity, subs: List<SubmissionEntity>, week: SummaryPeriod, onClick: () -> Unit) {
    val ext = LocalXueQingColors.current
    val attention = needsAttention(subs)
    val weekStats = ReportGenerator.stats(ReportGenerator.filterSubmissions(subs, week))
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudentAvatar(name = student.name, seed = student.id, size = 36.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(student.name, fontWeight = FontWeight.Bold, color = ext.textPrimary)
            TodayChip(subs, attention)
        }
        MiniBars(recentAccuracies(subs))
        Text(
            weekStats.accuracyText,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            color = if (attention) Hue.coral else ext.textPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.width(48.dp)
        )
    }
}

@Composable
private fun TodayChip(subs: List<SubmissionEntity>, attention: Boolean) {
    val today = todaySubmissions(subs)
    val ungraded = today.count { it.needsGrading }
    when {
        attention && (today.isEmpty() || today.all { it.status == AnalysisStatus.DONE }) -> TagChip("正确率连续下滑", Hue.coral)
        today.isEmpty() -> TagChip("今日未交", Hue.neutral)
        ungraded > 0 -> TagChip("$ungraded 份未批改", Hue.gold)
        today.any { it.isGrading } -> TagChip("AI 批改中", Hue.indigo)
        else -> TagChip("今日已批改", Hue.sky)
    }
}

@Composable
private fun EmptyAction(title: String, description: String, action: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().height(360.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        EmptyStateView(icon = FlatIcons.Students, title = title, description = description, modifier = Modifier.weight(1f))
        Text(
            action,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Hue.accent)
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 10.dp)
        )
    }
}

@Composable
fun NameDialog(title: String, label: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(label) }, singleLine = true,
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
        },
        confirmButton = { TextButton(onClick = { onConfirm(text.trim()) }) { Text(confirm, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun RosterImportDialog(onDismiss: () -> Unit, onImport: (List<String>) -> Unit) {
    val ext = LocalXueQingColors.current
    var text by remember { mutableStateOf("") }
    val names = Roster.parse(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("批量导入名单", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("每行一个名字，也可以用逗号、顿号或空格分隔。", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("张三\n李四\n王五") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(220.dp)
                )
                Text("识别到 ${names.size} 人", style = MaterialTheme.typography.labelMedium, color = ext.textSecondary)
            }
        },
        confirmButton = { TextButton(onClick = { onImport(names) }, enabled = names.isNotEmpty()) { Text("导入", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
