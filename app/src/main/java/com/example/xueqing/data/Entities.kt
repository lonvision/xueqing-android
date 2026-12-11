package com.example.xueqing.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.xueqing.model.AnalysisStatus
import com.example.xueqing.model.Mistake
import org.json.JSONArray

/**
 * 班级表
 */
@Entity(tableName = "class_groups")
data class ClassGroupEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 学生表（所属班级删除时级联删除）
 */
@Entity(
    tableName = "students",
    foreignKeys = [
        ForeignKey(
            entity = ClassGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["classGroupId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["classGroupId"])]
)
data class StudentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val classGroupId: Long,
    val name: String,
    val note: String = "",
    val sortIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 一次作业提交表（可包含多页照片，所属学生删除时级联删除）
 */
@Entity(
    tableName = "submissions",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["studentId"]), Index(value = ["date"])]
)
data class SubmissionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val studentId: Long,
    val date: Long = System.currentTimeMillis(),
    val subject: String,
    val title: String,
    val imageFileNamesJson: String = "[]",
    val statusRaw: String = AnalysisStatus.UNANALYZED.rawValue,
    val errorMessage: String? = null,
    val totalCount: Int = 0,
    val correctCount: Int = 0,
    val mistakesJson: String = "[]",
    val summary: String = "",
    val reviewed: Boolean = false
)

/**
 * 学情总结表（所属学生删除时级联删除）。
 * 表名沿用 weekly_reports；weekStart 是时间段第一天 0 点，periodEnd 是最后一天的第二天 0 点
 * （旧版本的周报 periodEnd 为空，按一周算）。
 */
@Entity(
    tableName = "weekly_reports",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["studentId"]), Index(value = ["weekStart"])]
)
data class WeeklyReportEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val studentId: Long,
    val weekStart: Long,
    val periodEnd: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val submissionCount: Int = 0,
    val accuracy: Double = 0.0,
    val statsText: String = "",
    val content: String = ""
)

// MARK: - 实体便捷扩展属性与转换工具

val WeeklyReportEntity.period: com.example.xueqing.model.SummaryPeriod
    get() = com.example.xueqing.model.SummaryPeriod.fromRange(weekStart, periodEnd)

val SubmissionEntity.status: AnalysisStatus
    get() = AnalysisStatus.fromRaw(statusRaw)

val SubmissionEntity.needsGrading: Boolean
    get() = status == AnalysisStatus.UNANALYZED || status == AnalysisStatus.FAILED

val SubmissionEntity.isGrading: Boolean
    get() = status == AnalysisStatus.PENDING || status == AnalysisStatus.ANALYZING

val SubmissionEntity.accuracy: Double?
    get() = if (totalCount > 0) correctCount.toDouble() / totalCount.toDouble() else null

val SubmissionEntity.imageFileNames: List<String>
    get() = decodeStringList(imageFileNamesJson)

val SubmissionEntity.mistakes: List<Mistake>
    get() = Mistake.listFromJson(mistakesJson)

fun encodeStringList(list: List<String>): String {
    val arr = JSONArray()
    list.forEach { arr.put(it) }
    return arr.toString()
}

fun decodeStringList(json: String?): List<String> {
    if (json.isNullOrBlank()) return emptyList()
    return try {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i)
                if (s.isNotEmpty()) add(s)
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

/** 按 sortIndex 与姓名稳定排序学生列表 */
fun List<StudentEntity>.sortedForClass(): List<StudentEntity> =
    sortedWith(compareBy<StudentEntity> { it.sortIndex }.thenBy { it.name })
