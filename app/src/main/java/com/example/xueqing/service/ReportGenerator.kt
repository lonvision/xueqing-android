package com.example.xueqing.service

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.xueqing.data.AppDao
import com.example.xueqing.data.StudentEntity
import com.example.xueqing.data.SubmissionEntity
import com.example.xueqing.data.WeeklyReportEntity
import com.example.xueqing.data.mistakes
import com.example.xueqing.data.status
import com.example.xueqing.model.AIRole
import com.example.xueqing.model.AnalysisStatus
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.SummaryPeriod
import com.example.xueqing.model.Week
import com.example.xueqing.data.period
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max

/**
 * 一周作业聚合统计数据
 */
data class WeeklyStats(
    val submissionCount: Int = 0,
    val total: Int = 0,
    val correct: Int = 0,
    val errorTypeCounts: List<Pair<String, Int>> = emptyList(),
    val pointCounts: List<Pair<String, Int>> = emptyList()
) {
    val accuracy: Double?
        get() = if (total > 0) correct.toDouble() / total.toDouble() else null

    val accuracyText: String
        get() = accuracy?.let { String.format(Locale.CHINA, "%.0f%%", it * 100.0) } ?: "-"

    val detailText: String
        get() {
            val lines = mutableListOf<String>()
            if (errorTypeCounts.isNotEmpty()) {
                lines.add("错误类型：" + errorTypeCounts.joinToString("、") { "${it.first} ${it.second} 次" })
            }
            if (pointCounts.isNotEmpty()) {
                lines.add("薄弱知识点：" + pointCounts.take(5).joinToString("、") { "${it.first} ${it.second} 次" })
            }
            return lines.joinToString("\n")
        }
}

class ReportEmptyException : Exception("这段时间还没有已批改的作业。请先 AI 批改或手动录入结果，或者换一个时间段。")

/**
 * 学情总结统计与 AI 生成器（时间段可自定义）
 */
object ReportGenerator {

    fun filterSubmissions(submissions: List<SubmissionEntity>, period: SummaryPeriod): List<SubmissionEntity> {
        return submissions
            .filter { it.status == AnalysisStatus.DONE && period.contains(it.date) }
            .sortedBy { it.date }
    }

    fun filterSubmissions(submissions: List<SubmissionEntity>, weekStart: Long): List<SubmissionEntity> =
        filterSubmissions(submissions, SummaryPeriod.week(weekStart))

    fun stats(subs: List<SubmissionEntity>): WeeklyStats {
        var total = 0
        var correct = 0
        val types = mutableMapOf<String, Int>()
        val points = mutableMapOf<String, Int>()

        for (sub in subs) {
            total += sub.totalCount
            correct += sub.correctCount
            for (m in sub.mistakes) {
                if (m.type.isNotBlank()) {
                    types[m.type] = (types[m.type] ?: 0) + 1
                }
                val pt = m.point.trim()
                if (pt.isNotEmpty()) {
                    points[pt] = (points[pt] ?: 0) + 1
                }
            }
        }

        return WeeklyStats(
            submissionCount = subs.size,
            total = total,
            correct = correct,
            errorTypeCounts = types.entries.sortedByDescending { it.value }.map { it.key to it.value },
            pointCounts = points.entries.sortedByDescending { it.value }.map { it.key to it.value }
        )
    }

    /**
     * 生成（或覆盖）某个学生某个时间段的学情总结。
     * 隐私保证：不把学生真实姓名发给 AI，标题在本机拼接姓名。
     */
    suspend fun generate(
        student: StudentEntity,
        period: SummaryPeriod,
        dao: AppDao
    ): WeeklyReportEntity {
        val allStudentSubs = dao.getSubmissionsByStudent(student.id)
        val subs = filterSubmissions(allStudentSubs, period)
        if (subs.isEmpty()) throw ReportEmptyException()

        val periodStats = stats(subs)
        val previous = period.previous
        val beforeStats = stats(filterSubmissions(allStudentSubs, previous))

        val audience = AppConfig.audience
        val callName = if (audience == "家长") "孩子" else "该生"
        val limit = if (period.dayCount > 14) 600 else 400
        val system = """
你是一名${AppConfig.grade}老师，需要根据学生在一段时间内的作业批改记录撰写学情总结，读者是$audience。
要求：
- 只依据提供的数据，不要编造没有出现的题目或表现；
- 称呼学生为“$callName”，不要出现真实姓名；
- 使用以下小标题，纯文本输出，不要使用 Markdown 符号：
  【总体情况】【做得好的地方】【需要加强】【典型错题】【接下来的建议】
- 时间段较长时，注意描述前后变化趋势；
- 语气真诚、具体、有建设性，全文 $limit 字以内。
        """.trimIndent()

        val lines = mutableListOf<String>()
        lines.add("统计时间：${period.label}，共 ${period.dayCount} 天。")
        lines.add(
            "这段时间共 ${periodStats.submissionCount} 次作业，合计 ${periodStats.total} 题，" +
                "正确 ${periodStats.correct} 题，正确率 ${periodStats.accuracyText}。"
        )
        if (beforeStats.submissionCount > 0) {
            lines.add("之前同样长度的时间段（${previous.label}）正确率 ${beforeStats.accuracyText}（${beforeStats.submissionCount} 次作业）。")
        }
        if (periodStats.detailText.isNotEmpty()) {
            lines.add(periodStats.detailText)
        }
        lines.add("\n逐次记录：")
        for (sub in subs) {
            val sb = StringBuilder("- ${Week.dayLabel(sub.date)} ${sub.subject}《${sub.title}》：${sub.correctCount}/${sub.totalCount}")
            val ms = sub.mistakes
            if (ms.isNotEmpty()) {
                sb.append("；错题：")
                sb.append(ms.joinToString("；") { "第${it.no}题（${it.type}，${it.point}：${it.note}）" })
            }
            if (sub.summary.isNotBlank()) {
                sb.append("；评语：${sub.summary}")
            }
            lines.add(sb.toString())
        }

        val client = AIClient.make(AIRole.REPORT)
        val content = client.complete(
            system = system,
            text = lines.joinToString("\n")
        ).trim()

        // 同一时间段只保留一份
        for (old in dao.getReportsByStudent(student.id)) {
            if (old.period == period) dao.deleteReport(old)
        }

        val report = WeeklyReportEntity(
            studentId = student.id,
            weekStart = period.start,
            periodEnd = period.end,
            submissionCount = periodStats.submissionCount,
            accuracy = periodStats.accuracy ?: 0.0,
            statsText = periodStats.detailText,
            content = content
        )
        val newId = dao.insertReport(report)
        return report.copy(id = newId)
    }
}

/**
 * 将学情总结渲染为高清 PDF（单页自适应长图式排版，与 iOS 版一致），方便直接分享给微信/家长。
 */
object ReportPdfExporter {

    suspend fun makePdfFile(
        context: Context,
        report: WeeklyReportEntity,
        studentName: String
    ): File = withContext(Dispatchers.IO) {
        val pageWidth = 595
        val padding = 36f
        val contentWidth = (pageWidth - padding * 2).toInt()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 24, 31)
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(110, 118, 129)
            textSize = 14f
        }
        val tileLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(110, 118, 129)
            textSize = 12f
        }
        val tileValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 24, 31)
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val statsPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(87, 96, 106)
            textSize = 13.5f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(31, 35, 40)
            textSize = 15f
        }

        val titleLayout = buildStaticLayout("$studentName · 学情总结", titlePaint, contentWidth)
        val weekLayout = buildStaticLayout(report.period.label + "（共 ${report.period.dayCount} 天）", subTitlePaint, contentWidth)
        val statsLayout = if (report.statsText.isNotBlank()) {
            buildStaticLayout(report.statsText, statsPaint, contentWidth, lineSpacingExtra = 4f)
        } else {
            null
        }
        val bodyLayout = buildStaticLayout(report.content, bodyPaint, contentWidth, lineSpacingExtra = 7f)

        val tileHeight = 68f
        var totalHeight = padding +
            titleLayout.height + 6f +
            weekLayout.height + 18f +
            tileHeight + 16f
        if (statsLayout != null) {
            totalHeight += statsLayout.height + 16f
        }
        totalHeight += 1f + 18f + bodyLayout.height + padding
        val finalPageHeight = max(totalHeight.toInt(), 420)

        val pdf = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, finalPageHeight, 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas: Canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            var y = padding
            y = drawLayout(canvas, titleLayout, padding, y) + 6f
            y = drawLayout(canvas, weekLayout, padding, y) + 18f

            // 两个统计卡片：作业次数 & 正确率
            val tileGap = 12f
            val tileWidth = (contentWidth - tileGap) / 2f
            val tileBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(243, 244, 246)
                style = Paint.Style.FILL
            }
            val leftRect = RectF(padding, y, padding + tileWidth, y + tileHeight)
            val rightRect = RectF(padding + tileWidth + tileGap, y, padding + contentWidth, y + tileHeight)
            canvas.drawRoundRect(leftRect, 10f, 10f, tileBgPaint)
            canvas.drawRoundRect(rightRect, 10f, 10f, tileBgPaint)

            canvas.drawText("作业次数", leftRect.left + 14f, leftRect.top + 24f, tileLabelPaint)
            canvas.drawText("${report.submissionCount}", leftRect.left + 14f, leftRect.top + 52f, tileValuePaint)

            val accStr = String.format(Locale.CHINA, "%.0f%%", report.accuracy * 100.0)
            canvas.drawText("正确率", rightRect.left + 14f, rightRect.top + 24f, tileLabelPaint)
            canvas.drawText(accStr, rightRect.left + 14f, rightRect.top + 52f, tileValuePaint)

            y += tileHeight + 16f

            if (statsLayout != null) {
                y = drawLayout(canvas, statsLayout, padding, y) + 16f
            }

            // 分割线
            val dividerPaint = Paint().apply {
                color = Color.rgb(229, 231, 235)
                strokeWidth = 1f
            }
            canvas.drawLine(padding, y, padding + contentWidth, y, dividerPaint)
            y += 18f

            drawLayout(canvas, bodyLayout, padding, y)
            pdf.finishPage(page)

            val safeName = studentName.ifBlank { "学生" }.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val fileName = "$safeName-${report.period.fileLabel}-学情总结.pdf"
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { pdf.writeTo(it) }
            outFile
        } finally {
            pdf.close()
        }
    }

    suspend fun shareReportPdf(
        context: Context,
        report: WeeklyReportEntity,
        studentName: String
    ) {
        val file = makePdfFile(context, report, studentName)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val title = "${studentName.ifBlank { "学生" }} · 学情总结"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        lineSpacingExtra: Float = 2f
    ): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(lineSpacingExtra, 1f)
            .setIncludePad(false)
            .build()
    }

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float): Float {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }
}
