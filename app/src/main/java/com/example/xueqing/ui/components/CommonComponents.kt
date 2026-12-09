package com.example.xueqing.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xueqing.data.SubmissionEntity
import com.example.xueqing.data.WeeklyReportEntity
import com.example.xueqing.data.imageFileNames
import com.example.xueqing.data.status
import com.example.xueqing.model.AnalysisStatus
import com.example.xueqing.model.Week
import com.example.xueqing.ui.theme.LocalXueQingColors
import com.example.xueqing.ui.theme.XueQingTokens
import java.util.Locale

/**
 * 图标同款「暗夜星卷」深空渐变卡片（自带右上角星云柔光光晕）
 */
@Composable
fun StarryHeroCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    borderColor: Color = Color(0x38818CF8),
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(10.dp, shape, ambientColor = Color(0x400F172A), spotColor = Color(0x400F172A))
            .clip(shape)
            .background(XueQingTokens.StarryHeroBrush)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x596366F1), Color.Transparent),
                        center = Offset(size.width * 0.8f, size.height * 0.2f),
                        radius = size.maxDimension * 0.6f
                    ),
                    radius = size.maxDimension * 0.6f,
                    center = Offset(size.width * 0.8f, size.height * 0.2f)
                )
            }
            .border(1.dp, borderColor, shape)
            .padding(contentPadding),
        content = content
    )
}

/**
 * 主题自适应标准卡片（带细腻描边）
 */
@Composable
fun XueQingCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalXueQingColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = ext.cardBackground,
        border = BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

/**
 * 星云蓝紫主操作渐变按钮
 */
@Composable
fun PrimaryGradientButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 16.dp,
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = if (enabled) {
        XueQingTokens.PrimaryActionBrush
    } else {
        Brush.linearGradient(listOf(Color(0xFF64748B).copy(alpha = 0.35f), Color(0xFF64748B).copy(alpha = 0.35f)))
    }
    Row(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * AI 专属紫红渐变魔法按钮/横幅（带星芒金高亮）
 */
@Composable
fun AiGradientButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Center,
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val brush = if (enabled) {
        XueQingTokens.AiMagicBrush
    } else {
        Brush.linearGradient(listOf(Color(0xFF64748B).copy(alpha = 0.35f), Color(0xFF64748B).copy(alpha = 0.35f)))
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(brush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = horizontalArrangement,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * 图标同款右上角三阶上升彩柱微标装饰
 */
@Composable
fun SpectrumMiniBars(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.height(20.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Box(
            modifier = Modifier
                .width(5.dp)
                .height(10.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(XueQingTokens.BarSkyStart, XueQingTokens.BarSkyEnd)))
        )
        Box(
            modifier = Modifier
                .width(5.dp)
                .height(14.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(XueQingTokens.BarIndigoStart, XueQingTokens.BarIndigoEnd)))
        )
        Box(
            modifier = Modifier
                .width(5.dp)
                .height(20.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(XueQingTokens.BarCoralStart, XueQingTokens.BarCoralEnd)))
        )
    }
}

/**
 * 三阶色彩姓氏圆角头像
 */
@Composable
fun StudentAvatar(
    name: String,
    seed: Long,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp
) {
    val ch = name.trim().firstOrNull()?.toString() ?: "生"
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(XueQingTokens.avatarBrush(seed)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = ch,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 14.sp
        )
    }
}

/**
 * 批改状态胶囊徽标
 */
@Composable
fun StatusBadge(status: AnalysisStatus, modifier: Modifier = Modifier) {
    val color = when (status) {
        AnalysisStatus.UNANALYZED -> XueQingTokens.StarlightAmber
        AnalysisStatus.PENDING -> Color(0xFF94A3B8)
        AnalysisStatus.ANALYZING -> Color(0xFF3B82F6)
        AnalysisStatus.DONE -> XueQingTokens.EmeraldGreen
        AnalysisStatus.FAILED -> XueQingTokens.BarCoralEnd
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (status == AnalysisStatus.ANALYZING) {
            CircularProgressIndicator(
                modifier = Modifier.size(11.dp),
                strokeWidth = 1.8.dp,
                color = color
            )
        }
        Text(
            text = status.label,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * 作业提交列表项（带三阶色彩姓氏头像、页数与核对标记）
 */
@Composable
fun SubmissionRowItem(
    submission: SubmissionEntity,
    studentName: String? = null,
    showStudent: Boolean = false,
    onClick: () -> Unit
) {
    val ext = LocalXueQingColors.current
    val pageCount = submission.imageFileNames.size

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showStudent) {
            StudentAvatar(
                name = studentName ?: "生",
                seed = submission.studentId
            )
            Spacer(modifier = Modifier.width(11.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (showStudent) (studentName ?: "未知学生") else "${submission.subject} · ${submission.title}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = ext.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            val subText = if (showStudent) {
                "${submission.subject} · ${submission.title} · ${pageCount}页"
            } else {
                "${Week.shortLabel(submission.date)} · ${pageCount}页"
            }
            Text(
                text = subText,
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary
            )
        }

        Spacer(modifier = Modifier.width(10.dp))
        if (submission.status == AnalysisStatus.DONE) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${submission.correctCount}/${submission.totalCount}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    fontWeight = FontWeight.ExtraBold,
                    color = ext.textPrimary
                )
                if (submission.reviewed) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "✓ 已核对",
                        style = MaterialTheme.typography.labelSmall,
                        color = XueQingTokens.EmeraldGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            StatusBadge(status = submission.status)
        }
    }
}

/**
 * 统计指标卡片
 */
@Composable
fun StatTile(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    darkTranslucent: Boolean = false,
    highlightValueColor: Color? = null
) {
    val ext = LocalXueQingColors.current
    val bgColor = if (darkTranslucent) Color.White.copy(alpha = 0.10f) else ext.cardAltBackground
    val labelColor = if (darkTranslucent) Color(0xFFCBD5E1) else ext.textSecondary
    val valColor = highlightValueColor ?: if (darkTranslucent) Color.White else ext.textPrimary

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .padding(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = labelColor
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace),
            fontWeight = FontWeight.Black,
            color = valColor
        )
    }
}

/**
 * 周报正文展示组件（顶部融合暗夜星卷统计头部）
 */
@Composable
fun ReportContentCard(
    report: WeeklyReportEntity,
    studentName: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalXueQingColors.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StarryHeroCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${studentName.ifBlank { "学生" }} · 学情周报",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = Week.label(report.weekStart),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFC7D2FE)
                    )
                }
                SpectrumMiniBars()
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    title = "作业次数",
                    value = "${report.submissionCount}",
                    darkTranslucent = true,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    title = "平均正确率",
                    value = String.format(Locale.CHINA, "%.0f%%", report.accuracy * 100.0),
                    darkTranslucent = true,
                    highlightValueColor = XueQingTokens.StarlightGold,
                    modifier = Modifier.weight(1f)
                )
            }

            if (report.statsText.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = report.statsText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFE2E8F0),
                    lineHeight = 19.sp
                )
            }
        }

        XueQingCard {
            Text(
                text = report.content,
                style = MaterialTheme.typography.bodyLarge,
                color = ext.textPrimary,
                lineHeight = 26.sp
            )
        }
    }
}

/**
 * 空状态占位提示（极简扁平线性图标）
 */
@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalXueQingColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(ext.chipBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                    tint = ext.chipContent
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ext.textPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * 统一错误提示弹窗
 */
@Composable
fun ErrorAlertDialog(
    errorText: String?,
    onDismiss: () -> Unit,
    title: String = "出错了"
) {
    if (errorText != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title, fontWeight = FontWeight.Bold) },
            text = { Text(errorText) },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text("好")
                }
            }
        )
    }
}

/**
 * 通用下拉选择框
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> DropdownSelector(
    label: String,
    options: List<T>,
    selected: T?,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (options.isNotEmpty()) expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selected?.let(optionLabel) ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { item ->
                DropdownMenuItem(
                    text = { Text(optionLabel(item)) },
                    onClick = {
                        onSelect(item)
                        expanded = false
                    }
                )
            }
        }
    }
}
