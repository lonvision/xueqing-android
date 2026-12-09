package com.example.xueqing.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.roundToInt

/**
 * 作业批改状态
 */
enum class AnalysisStatus(val rawValue: String, val label: String) {
    /** 只拍照存储，还没有批改 */
    UNANALYZED("unanalyzed", "未批改"),
    /** 已加入 AI 批改队列 */
    PENDING("pending", "排队中"),
    ANALYZING("analyzing", "AI 批改中"),
    /** 已有批改结果（AI 批改或手动录入） */
    DONE("done", "已批改"),
    FAILED("failed", "批改失败");

    companion object {
        fun fromRaw(raw: String?): AnalysisStatus =
            entries.firstOrNull { it.rawValue == raw } ?: PENDING
    }
}

/**
 * 矩形区域，坐标范围 0–1000（左上角 0,0，右下角 1000,1000）
 */
data class MarkBox(
    val x1: Int,
    val y1: Int,
    val x2: Int,
    val y2: Int
) {
    /** 修正顺序和范围；太小或越界的框视为无效 */
    fun normalized(): MarkBox? {
        val xs = listOf(x1, x2).sorted()
        val ys = listOf(y1, y2).sorted()
        if (xs[0] < 0 || ys[0] < 0 || xs[1] > 1000 || ys[1] > 1000) return null
        if (xs[1] - xs[0] < 5 || ys[1] - ys[0] < 5) return null
        return MarkBox(x1 = xs[0], y1 = ys[0], x2 = xs[1], y2 = ys[1])
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("x1", x1)
        put("y1", y1)
        put("x2", x2)
        put("y2", y2)
    }

    companion object {
        /** 兼容模型返回小数或 0–1 比例坐标 */
        fun fromJson(obj: JSONObject?): MarkBox? {
            if (obj == null) return null
            val keys = listOf("x1", "y1", "x2", "y2")
            val values = keys.map { key ->
                val v = obj.optDouble(key, Double.NaN)
                if (v.isNaN()) return null
                v
            }
            val scale = if (values.all { it in 0.0..1.0 }) 1000.0 else 1.0
            return MarkBox(
                x1 = (values[0] * scale).roundToInt(),
                y1 = (values[1] * scale).roundToInt(),
                x2 = (values[2] * scale).roundToInt(),
                y2 = (values[3] * scale).roundToInt()
            ).normalized()
        }
    }
}

/**
 * 单道错题信息与照片圈注坐标
 */
data class Mistake(
    val id: String = UUID.randomUUID().toString(),
    val no: String,
    val type: String,
    val point: String,
    val note: String,
    /** 错题在第几页照片（从 1 开始）；没有定位时为 null */
    val page: Int? = null,
    /** 错题在照片上的位置（0–1000 归一化坐标）；没有定位时为 null */
    val box: MarkBox? = null
) {
    val hasMark: Boolean
        get() = page != null && box != null

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("no", no)
        put("type", type)
        put("point", point)
        put("note", note)
        if (page != null) put("page", page)
        if (box != null) put("box", box.toJson())
    }

    companion object {
        /** 宽松解码：位置信息格式不对时只丢掉圈注，不影响整份批改结果 */
        fun fromJson(obj: JSONObject): Mistake {
            val rawNo = obj.opt("no")
            val no = when (rawNo) {
                is String -> rawNo
                is Number -> rawNo.toString()
                else -> ""
            }
            val page = if (obj.has("page") && !obj.isNull("page")) {
                obj.optInt("page", -1).takeIf { it > 0 }
            } else {
                null
            }
            val box = try {
                MarkBox.fromJson(obj.optJSONObject("box"))
            } catch (_: Exception) {
                null
            }
            return Mistake(
                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                no = no,
                type = obj.optString("type", ""),
                point = obj.optString("point", ""),
                note = obj.optString("note", ""),
                page = page,
                box = box
            )
        }

        fun listFromJson(json: String?): List<Mistake> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(fromJson(it)) }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun listToJson(list: List<Mistake>): String {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }
    }
}
