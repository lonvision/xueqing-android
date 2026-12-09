package com.example.xueqing.service

import com.example.xueqing.data.AppDao
import com.example.xueqing.data.SubmissionEntity
import com.example.xueqing.data.imageFileNames
import com.example.xueqing.data.needsGrading
import com.example.xueqing.model.AIRole
import com.example.xueqing.model.AnalysisStatus
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.Mistake
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * AI 作业批改解析结果
 */
data class AnalysisResult(
    val total: Int,
    val correct: Int,
    val mistakes: List<Mistake>,
    val summary: String
)

/**
 * 把作业照片交给 AI，得到结构化批改结果。
 * 隐私保证：不会把学生姓名发送给 AI。
 */
object HomeworkAnalyzer {
    suspend fun analyze(
        images: List<ByteArray>,
        subject: String,
        title: String,
        client: AIClient
    ): AnalysisResult {
        if (images.isEmpty()) throw AIException.badResponse("没有找到照片文件")
        val errorTypes = AppConfig.errorTypes
        val grade = AppConfig.grade

        val system = """
你是一名经验丰富的${grade}${subject}老师，正在批改学生的作业照片。
请逐题判断学生答案是否正确：
- 如果照片上已有老师的批改痕迹（对勾、叉、分数），以批改痕迹为准；
- 否则由你自己判断；看不清的题按正确处理，并在 note 里注明“看不清”。
输出要求：
- total：本次作业的题目总数（小题算一题）；correct：正确题数。
- mistakes：每道错题一项。no 用照片上的题号；type 只能从给定的错误类型中选；
  point 写对应的知识点（10 字以内）；note 用一句话说明错在哪里。
- 每道错题还要标出位置，用于在照片上圈出来：
  page 是错题所在照片的页码（从 1 开始，对应「第 N 页」）；
  box 是框住这道题（题干和学生作答）的矩形，使用 0–1000 的归一化坐标：
  照片左上角为 (0,0)，右下角为 (1000,1000)，x 向右、y 向下；
  x1,y1 为矩形左上角，x2,y2 为矩形右下角。框尽量贴合，宁可稍大也不要漏掉作答内容。
- summary：一句话评语（40 字以内），客观、具体，面向老师。
        """.trimIndent()

        val effectiveTitle = title.ifBlank { "日常作业" }
        val prompt = """
科目：$subject
作业：$effectiveTitle
共 ${images.size} 页照片，请批改。
        """.trimIndent()

        val text = client.complete(
            system = system,
            text = prompt,
            images = images,
            schema = buildSchema(errorTypes)
        )

        val json = AIClient.extractJsonObject(text)
        val total = json.optInt("total", 0).coerceAtLeast(0)
        val correct = json.optInt("correct", 0).coerceIn(0, total)
        val summary = json.optString("summary", "").trim()
        val rawMistakes = json.optJSONArray("mistakes") ?: JSONArray()
        val pageCount = images.size

        val mistakes = buildList {
            for (i in 0 until rawMistakes.length()) {
                val obj = rawMistakes.optJSONObject(i) ?: continue
                var m = Mistake.fromJson(obj)
                if (m.page != null && m.page !in 1..pageCount) {
                    m = m.copy(page = null)
                }
                if (m.page == null && pageCount == 1 && m.box != null) {
                    m = m.copy(page = 1)
                }
                add(m)
            }
        }

        return AnalysisResult(
            total = total,
            correct = correct,
            mistakes = mistakes,
            summary = summary
        )
    }

    fun buildSchema(errorTypes: List<String>): JSONObject {
        val enumArray = JSONArray().apply { errorTypes.forEach { put(it) } }
        return JSONObject().apply {
            put("type", "object")
            put("properties", JSONObject().apply {
                put("total", JSONObject().put("type", "integer"))
                put("correct", JSONObject().put("type", "integer"))
                put("mistakes", JSONObject().apply {
                    put("type", "array")
                    put("items", JSONObject().apply {
                        put("type", "object")
                        put("properties", JSONObject().apply {
                            put("no", JSONObject().put("type", "string"))
                            put("type", JSONObject().put("type", "string").put("enum", enumArray))
                            put("point", JSONObject().put("type", "string"))
                            put("note", JSONObject().put("type", "string"))
                            put("page", JSONObject().put("type", "integer"))
                            put("box", JSONObject().apply {
                                put("type", "object")
                                put("properties", JSONObject().apply {
                                    put("x1", JSONObject().put("type", "integer"))
                                    put("y1", JSONObject().put("type", "integer"))
                                    put("x2", JSONObject().put("type", "integer"))
                                    put("y2", JSONObject().put("type", "integer"))
                                })
                                put("required", JSONArray().put("x1").put("y1").put("x2").put("y2"))
                                put("additionalProperties", false)
                            })
                        })
                        put("required", JSONArray().put("no").put("type").put("point").put("note").put("page").put("box"))
                        put("additionalProperties", false)
                    })
                })
                put("summary", JSONObject().put("type", "string"))
            })
            put("required", JSONArray().put("total").put("correct").put("mistakes").put("summary"))
            put("additionalProperties", false)
        }
    }
}

/**
 * 后台 AI 批改并发队列：最多同时运行 2 个请求，避免连拍几十份作业时触发服务商限流。
 */
object AnalysisCoordinator {
    private const val MAX_CONCURRENT = 2
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var dao: AppDao
    private val queue = ArrayDeque<Long>()
    private val queuedIds = mutableSetOf<Long>()
    private var activeCount = 0

    fun init(appDao: AppDao) {
        dao = appDao
    }

    /** App 启动时调用：上次退出时仍在队列中的作业恢复为「未批改」 */
    fun resetInterrupted() {
        if (!::dao.isInitialized) return
        scope.launch {
            val stuck = dao.getInterruptedSubmissions()
            for (sub in stuck) {
                if (!queuedIds.contains(sub.id)) {
                    dao.updateSubmission(
                        sub.copy(statusRaw = AnalysisStatus.UNANALYZED.rawValue)
                    )
                }
            }
        }
    }

    fun enqueue(submissionId: Long) {
        if (!::dao.isInitialized) return
        scope.launch {
            if (queuedIds.contains(submissionId)) return@launch
            val current = dao.getSubmissionById(submissionId) ?: return@launch
            queuedIds.add(submissionId)
            dao.updateSubmission(
                current.copy(
                    statusRaw = AnalysisStatus.PENDING.rawValue,
                    errorMessage = null
                )
            )
            queue.addLast(submissionId)
            pump()
        }
    }

    fun enqueueAll(submissions: List<SubmissionEntity>) {
        submissions.filter { it.needsGrading }.forEach { enqueue(it.id) }
    }

    private fun pump() {
        while (activeCount < MAX_CONCURRENT && queue.isNotEmpty()) {
            val nextId = queue.removeFirst()
            activeCount += 1
            scope.launch {
                try {
                    runSingle(nextId)
                } finally {
                    activeCount -= 1
                    queuedIds.remove(nextId)
                    pump()
                }
            }
        }
    }

    private suspend fun runSingle(submissionId: Long) {
        val submission = dao.getSubmissionById(submissionId) ?: return
        val analyzing = submission.copy(statusRaw = AnalysisStatus.ANALYZING.rawValue)
        dao.updateSubmission(analyzing)

        try {
            val client = AIClient.make(AIRole.ANALYSIS)
            val images = analyzing.imageFileNames.mapNotNull { ImageStore.loadBytes(it) }
            val result = HomeworkAnalyzer.analyze(
                images = images,
                subject = analyzing.subject,
                title = analyzing.title,
                client = client
            )
            // 重新读取最新实体，避免覆盖其他字段，同时更新批改结果
            val latest = dao.getSubmissionById(submissionId) ?: analyzing
            dao.updateSubmission(
                latest.copy(
                    totalCount = result.total,
                    correctCount = result.correct,
                    mistakesJson = Mistake.listToJson(result.mistakes),
                    summary = result.summary,
                    reviewed = false,
                    errorMessage = null,
                    statusRaw = AnalysisStatus.DONE.rawValue
                )
            )
        } catch (e: Exception) {
            val latest = dao.getSubmissionById(submissionId) ?: analyzing
            dao.updateSubmission(
                latest.copy(
                    statusRaw = AnalysisStatus.FAILED.rawValue,
                    errorMessage = e.message ?: "批改失败"
                )
            )
        }
    }
}
