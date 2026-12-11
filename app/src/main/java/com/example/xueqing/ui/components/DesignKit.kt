package com.example.xueqing.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xueqing.data.ClassGroupEntity
import com.example.xueqing.data.SubmissionEntity
import com.example.xueqing.data.accuracy
import com.example.xueqing.data.status
import com.example.xueqing.model.AnalysisStatus
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.SummaryPeriod
import com.example.xueqing.model.Week
import com.example.xueqing.service.ImageStore
import com.example.xueqing.service.ReportGenerator
import com.example.xueqing.ui.theme.LocalXueQingColors
import com.example.xueqing.ui.theme.XueQingTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

// MARK: - 图标色（方案 B：深空底色 + 白纸作业 + 红圈错题 + 三色上升柱 + 金色星光）

/**
 * 页面用的语义色，全部取自应用图标（与 iOS 版 Theme 一致）：
 * - 天蓝（第一根柱）：已拍 / 已批改 / 成绩好
 * - 靛紫（第二根柱）：主操作、AI 批改中、成绩中等
 * - 珊瑚红（第三根柱）：错题、需关注、成绩差
 * - 金色星光：AI 相关（待批改、AI 批改、生成总结）
 * 每种颜色有浅色和深色两个版本，保证文字对比度。
 */
object Hue {
    @Composable
    @ReadOnlyComposable
    private fun pick(light: Long, dark: Long): Color =
        Color(if (LocalXueQingColors.current.isDark) dark else light)

    val accent: Color @Composable @ReadOnlyComposable get() = pick(0xFF4F46E5, 0xFF6366F1)
    val accentText: Color @Composable @ReadOnlyComposable get() = LocalXueQingColors.current.chipContent
    val sky: Color @Composable @ReadOnlyComposable get() = pick(0xFF0369A1, 0xFF7DD3FC)
    val indigo: Color @Composable @ReadOnlyComposable get() = pick(0xFF4F46E5, 0xFFC7D2FE)
    val coral: Color @Composable @ReadOnlyComposable get() = pick(0xFFE11D48, 0xFFFDA4AF)
    val gold: Color @Composable @ReadOnlyComposable get() = pick(0xFFB45309, 0xFFFCD34D)
    val neutral: Color @Composable @ReadOnlyComposable get() = LocalXueQingColors.current.textSecondary

    val skyBrush = Brush.verticalGradient(listOf(XueQingTokens.BarSkyStart, XueQingTokens.BarSkyEnd))
    val indigoBrush = Brush.verticalGradient(listOf(XueQingTokens.BarIndigoStart, XueQingTokens.BarIndigoEnd))
    val coralBrush = Brush.verticalGradient(listOf(XueQingTokens.BarCoralStart, XueQingTokens.BarCoralEnd))
    val skyBrushH = Brush.horizontalGradient(listOf(XueQingTokens.BarSkyStart, XueQingTokens.BarSkyEnd))
    val indigoBrushH = Brush.horizontalGradient(listOf(XueQingTokens.BarIndigoStart, XueQingTokens.BarIndigoEnd))
    val coralBrushH = Brush.horizontalGradient(listOf(XueQingTokens.BarCoralStart, XueQingTokens.BarCoralEnd))
    val spectrum = XueQingTokens.ProgressSpectrumBrush
    val action = XueQingTokens.PrimaryActionBrush

    /** 正确率对应的柱子颜色：≥85% 天蓝，65–85% 靛紫，<65% 珊瑚红 */
    fun brushForAccuracy(v: Double, horizontal: Boolean = false): Brush = when {
        v >= 0.85 -> if (horizontal) skyBrushH else skyBrush
        v >= 0.65 -> if (horizontal) indigoBrushH else indigoBrush
        else -> if (horizontal) coralBrushH else coralBrush
    }

    @Composable
    @ReadOnlyComposable
    fun colorForAccuracy(v: Double): Color = when {
        v >= 0.85 -> sky
        v >= 0.65 -> indigo
        else -> coral
    }

    /** 错误类型的色块：按设置里的顺序取色，不在列表里的用灰色 */
    @Composable
    @ReadOnlyComposable
    fun colorForErrorType(type: String): Color {
        val palette = listOf(coral, indigo, sky, gold, pick(0xFF7C3AED, 0xFFDDD6FE), pick(0xFFBE185D, 0xFFF9A8D4))
        val i = AppConfig.errorTypes.indexOf(type)
        return if (i < 0) neutral else palette[i % palette.size]
    }

    fun brushForErrorType(type: String): Brush {
        val i = AppConfig.errorTypes.indexOf(type).let { if (it < 0) 2 else it }
        return when (i % 3) {
            0 -> coralBrushH
            1 -> indigoBrushH
            else -> skyBrushH
        }
    }
}

/** 金色星光（图标上的四角星），表示 AI */
@Composable
fun AIStar(size: Dp = 16.dp, modifier: Modifier = Modifier) {
    Icon(
        imageVector = Icons.Filled.AutoAwesome,
        contentDescription = null,
        tint = XueQingTokens.StarlightGold,
        modifier = modifier.size(size)
    )
}

/** 主操作按钮：靛紫渐变 + 白字 */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 50.dp,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null
) {
    val shape = RoundedCornerShape(14.dp)
    val brush = if (enabled) Hue.action else Brush.linearGradient(listOf(Color(0x5964748B), Color(0x5964748B)))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .shadow(if (enabled) 8.dp else 0.dp, shape, spotColor = XueQingTokens.NebulaIndigo)
            .clip(shape)
            .background(brush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
    }
}

/** 错题题号：图标同款红色椭圆圈 */
@Composable
fun MistakeNumber(text: String) {
    Box(
        modifier = Modifier
            .size(width = 36.dp, height = 26.dp)
            .border(2.5.dp, XueQingTokens.CrimsonRed, androidx.compose.foundation.shape.GenericShape { size, _ ->
                addOval(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
            }),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Hue.coral,
            fontWeight = FontWeight.Black,
            fontSize = if (text.length > 3) 10.sp else 13.sp,
            maxLines = 1
        )
    }
}

/** 一根带数字和标签的竖向光谱柱（今日主卡片用） */
@Composable
fun TrioBar(value: Int, label: String, brush: Brush, ratio: Double) {
    Column(
        modifier = Modifier.width(56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            "$value",
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 20.sp,
            fontFamily = FontFamily.Monospace
        )
        Box(
            modifier = Modifier
                .width(24.dp)
                .height((24 + 70 * ratio.coerceIn(0.0, 1.0)).dp)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(brush)
        )
        Text(label, color = Color(0xFFCBD5E1), style = MaterialTheme.typography.labelMedium)
    }
}

/** 胶囊标签 */
@Composable
fun TagChip(text: String, color: Color, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
        Text(text, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** 可点的选择胶囊（班级、科目、时间段） */
@Composable
fun SelectChip(text: String, selected: Boolean, onClick: () -> Unit, onDark: Boolean = false) {
    val ext = LocalXueQingColors.current
    val bg = when {
        selected -> Hue.accent
        onDark -> Color.White.copy(alpha = 0.10f)
        else -> ext.chipBackground
    }
    val fg = when {
        selected -> Color.White
        onDark -> Color(0xFFCBD5E1)
        else -> ext.chipContent
    }
    Text(
        text = text,
        color = fg,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    )
}

/** 白色圆角卡片（与 iOS 的 .card() 一致） */
@Composable
fun PlainCard(
    modifier: Modifier = Modifier,
    padding: Dp = 14.dp,
    radius: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalXueQingColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(radius),
        color = ext.cardBackground,
        border = BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Column(Modifier.padding(padding), content = content)
    }
}

/** 数字小卡片（顶部可带三色色条） */
@Composable
fun MetricTile(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
    footnote: String? = null,
    footnoteColor: Color = Color.Unspecified,
    stripe: Brush? = null
) {
    val ext = LocalXueQingColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = ext.cardBackground,
        border = BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Column {
            if (stripe != null) {
                Box(Modifier.fillMaxWidth().height(3.dp).background(stripe))
            }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = ext.textSecondary)
                Text(
                    value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = if (tint == Color.Unspecified) ext.textPrimary else tint,
                    maxLines = 1
                )
                if (footnote != null) {
                    Text(
                        footnote,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (footnoteColor == Color.Unspecified) ext.textSecondary else footnoteColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** 卡片里的小标题行 */
@Composable
fun CardHeader(title: String, trailing: String? = null, trailingColor: Color = Color.Unspecified) {
    val ext = LocalXueQingColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ext.textPrimary)
        Spacer(Modifier.weight(1f))
        if (trailing != null) {
            Text(
                trailing,
                style = MaterialTheme.typography.bodySmall,
                color = if (trailingColor == Color.Unspecified) ext.textSecondary else trailingColor
            )
        }
    }
}

/** 最近几次正确率的小柱状图（值 0–1），按高低分三色 */
@Composable
fun MiniBars(values: List<Double>) {
    Row(
        modifier = Modifier.height(24.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        values.forEach { v ->
            Box(
                Modifier
                    .width(5.dp)
                    .height(max(4.0, 24 * v).dp)
                    .clip(CircleShape)
                    .background(Hue.brushForAccuracy(v))
            )
        }
    }
}

/** 横向条形 */
@Composable
fun BarRow(label: String, count: Int, maxCount: Int, fill: Brush = Hue.indigoBrushH) {
    val ext = LocalXueQingColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = ext.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(80.dp)
        )
        Box(
            Modifier
                .weight(1f)
                .height(10.dp)
                .clip(CircleShape)
                .background(ext.textPrimary.copy(alpha = 0.08f))
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(min(1f, count.toFloat() / max(maxCount, 1)))
                    .clip(CircleShape)
                    .background(fill)
            )
        }
        Text(
            "$count",
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            color = ext.textPrimary,
            modifier = Modifier.width(32.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.End
        )
    }
}

/** 作业照片缩略图（后台按尺寸解码，避免整张大图进内存） */
@Composable
fun SubmissionThumbnail(fileName: String?, width: Dp = 40.dp, height: Dp = 48.dp, modifier: Modifier = Modifier) {
    val ext = LocalXueQingColors.current
    val bitmap by produceState<Bitmap?>(initialValue = null, fileName) {
        value = if (fileName == null) null else withContext(Dispatchers.IO) { decodeThumbnail(fileName, 240) }
    }
    Box(
        modifier = modifier
            .size(width, height)
            .clip(RoundedCornerShape(8.dp))
            .background(ext.cardAltBackground),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(width, height))
        } else {
            Icon(Icons.Outlined.Description, contentDescription = null, tint = ext.textSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

/** 按长边 target 像素解码缩略图 */
fun decodeThumbnail(fileName: String, target: Int): Bitmap? = try {
    val file = ImageStore.fileFor(fileName)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) sample *= 2
    BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
} catch (_: Exception) {
    null
}

// MARK: - 班级选择（三个页面共用同一个当前班级）

fun resolveClass(classes: List<ClassGroupEntity>, selectedId: Long): ClassGroupEntity? =
    classes.firstOrNull { it.id == selectedId } ?: classes.firstOrNull()

/** 顶部的班级切换菜单 */
@Composable
fun ClassMenu(classes: List<ClassGroupEntity>, selectedId: Long, onSelect: (Long) -> Unit, onDark: Boolean = false) {
    var expanded by remember { mutableStateOf(false) }
    val current = resolveClass(classes, selectedId)
    val color = if (onDark) Color(0xFFCBD5E1) else Hue.accentText
    Box {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(enabled = classes.isNotEmpty()) { expanded = true }
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(current?.name ?: "选择班级", color = color, style = MaterialTheme.typography.bodyMedium)
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            classes.forEach { group ->
                DropdownMenuItem(
                    text = { Text(group.name) },
                    trailingIcon = if (group.id == current?.id) {
                        { Icon(Icons.Filled.Check, contentDescription = null) }
                    } else null,
                    onClick = {
                        onSelect(group.id)
                        expanded = false
                    }
                )
            }
        }
    }
}

// MARK: - 学生的统计小工具（参数是这个学生的全部作业）

/** 已批改且有题数的作业，按时间先后 */
fun gradedSubmissions(subs: List<SubmissionEntity>): List<SubmissionEntity> =
    subs.filter { it.status == AnalysisStatus.DONE && it.totalCount > 0 }.sortedBy { it.date }

/** 最近 n 次正确率 */
fun recentAccuracies(subs: List<SubmissionEntity>, n: Int = 5): List<Double> =
    gradedSubmissions(subs).takeLast(n).mapNotNull { it.accuracy }

fun todaySubmissions(subs: List<SubmissionEntity>): List<SubmissionEntity> = subs.filter { Week.isToday(it.date) }

/** 需要关注：最近 3 次正确率连续下降，或本周正确率低于 60% */
fun needsAttention(subs: List<SubmissionEntity>): Boolean {
    val recent = recentAccuracies(subs, 3)
    if (recent.size == 3 && recent[0] > recent[1] && recent[1] > recent[2]) return true
    val week = ReportGenerator.stats(ReportGenerator.filterSubmissions(subs, SummaryPeriod.week(System.currentTimeMillis())))
    val acc = week.accuracy
    return acc != null && acc < 0.6
}

fun percentText(value: Double?): String = value?.let { String.format(Locale.CHINA, "%.0f%%", it * 100) } ?: "-"

/** 例如「12月10日 周三」 */
fun dayWithWeekday(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("M月d日 EEE", Locale.CHINA))

fun timeLabel(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA))
