package com.example.xueqing.service

import android.content.Context
import android.net.Uri
import com.example.xueqing.service.ocr.TextRecognizer
import kotlin.math.max
import kotlin.math.min

/**
 * 识别作业照片的科目：用设置里选的本机文字识别引擎（手机自带 / PaddleOCR，不联网、不花 API 费用）读出文字，
 * 再按关键词和字符特征打分（与 iOS 版规则一致）。
 *
 * - 纸上直接写了科目名（如「数学练习」「English」）最可靠；
 * - 英语：拉丁字母占多数；
 * - 数学：数字、运算符多，或出现「计算、应用题、分数、面积」等词；
 * - 语文：「拼音、组词、古诗、阅读」等词，汉字多、数字少。
 * 把握不大时返回 null，由老师自己选。
 */
object SubjectDetector {
    data class Result(val subject: String, val confidence: Double)

    private val namedSubjects = listOf(
        "数学" to listOf("数学"),
        "语文" to listOf("语文"),
        "英语" to listOf("英语", "english"),
        "科学" to listOf("科学"),
        "物理" to listOf("物理"),
        "化学" to listOf("化学"),
        "生物" to listOf("生物"),
        "历史" to listOf("历史"),
        "地理" to listOf("地理"),
        "道德与法治" to listOf("道德与法治", "道德与法制")
    )

    private val mathWords = listOf(
        "计算", "口算", "竖式", "脱式", "列式", "解方程", "方程", "应用题", "分数", "小数",
        "面积", "周长", "体积", "厘米", "千克", "平方", "约分", "通分", "因数", "倍数",
        "乘法", "除法", "加法", "减法", "得数", "算一算", "估算", "角度"
    )
    private val chineseWords = listOf(
        "拼音", "生字", "组词", "造句", "词语", "近义词", "反义词", "古诗", "课文", "阅读",
        "默写", "作文", "句子", "偏旁", "部首", "笔画", "成语", "标点", "修辞", "照样子",
        "看拼音写词语", "形近字", "多音字", "日记"
    )
    private val englishWords = listOf("unit", "lesson", "read", "write", "listen", "choose", "the", "and", "what", "words")
    private const val OPERATORS = "+-−×÷=＝/<>≈%"

    /** 识别一组照片的科目（最多看前 2 张） */
    suspend fun detect(context: Context, uris: List<Uri>): Result? {
        val texts = uris.take(2).mapNotNull { uri ->
            TextRecognizer.loadBitmap(context, uri)?.let { TextRecognizer.text(context, it) }
        }
        return classify(texts.joinToString("\n"))
    }

    /** 根据识别出的文字判断科目 */
    fun classify(text: String): Result? {
        val lower = text.lowercase()
        if (lower.length < 6) return null

        // 1. 纸上写了科目名
        namedSubjects.firstOrNull { (_, words) -> words.any { lower.contains(it) } }?.let {
            return Result(it.first, 0.95)
        }

        // 2. 字符特征 + 关键词打分
        var cjk = 0
        var latin = 0
        var digits = 0
        var ops = 0
        for (ch in lower) {
            when {
                ch in '一'..'鿿' -> cjk++
                ch in 'a'..'z' -> latin++
                ch in '0'..'9' -> digits++
                OPERATORS.indexOf(ch) >= 0 -> ops++
            }
        }
        val letters = max(cjk + latin, 1)

        val scores = mutableMapOf("数学" to 0.0, "语文" to 0.0, "英语" to 0.0)
        val latinRatio = latin.toDouble() / letters
        scores["英语"] = scores.getValue("英语") + when {
            latinRatio > 0.6 -> 6.0
            latinRatio > 0.35 -> 3.0
            else -> 0.0
        } + englishWords.count { lower.contains(it) } * 0.5

        val numeric = (digits + ops * 2).toDouble() / (letters + digits + ops)
        scores["数学"] = scores.getValue("数学") + when {
            numeric > 0.35 -> 5.0
            numeric > 0.18 -> 3.0
            else -> 0.0
        } + mathWords.count { lower.contains(it) } * 2.0

        scores["语文"] = scores.getValue("语文") + chineseWords.count { lower.contains(it) } * 2.0 +
            if (cjk > 40 && numeric < 0.08 && latinRatio < 0.15) 3.0 else 0.0

        val ranked = scores.entries.sortedByDescending { it.value }
        val top = ranked.first()
        if (top.value < 3) return null
        val second = ranked.getOrNull(1)?.value ?: 0.0
        if (top.value - second < 2) return null
        return Result(top.key, min(0.9, 0.5 + (top.value - second) / 20))
    }
}
