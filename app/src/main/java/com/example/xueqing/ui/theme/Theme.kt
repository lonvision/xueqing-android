package com.example.xueqing.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.xueqing.model.AppConfig

/**
 * 提取自「暗夜星卷」图标的品牌色板与渐变定义
 */
object XueQingTokens {
    // 暗夜星卷深空底色
    val StarryDeep = Color(0xFF0B1120)
    val StarrySlate = Color(0xFF0F172A)
    val StarryNavy = Color(0xFF1E293B)
    val StarryIndigo = Color(0xFF1E1B4B)

    // 星云蓝紫主色
    val NebulaIndigo = Color(0xFF4F46E5)
    val NebulaIndigoLight = Color(0xFF818CF8)
    val NebulaViolet = Color(0xFF7C3AED)

    // 三阶数据光谱色（对应图标右侧三根上升阶梯柱）
    val BarSkyStart = Color(0xFF38BDF8)
    val BarSkyEnd = Color(0xFF0284C7)
    val BarIndigoStart = Color(0xFF818CF8)
    val BarIndigoEnd = Color(0xFF4F46E5)
    val BarCoralStart = Color(0xFFFB7185)
    val BarCoralEnd = Color(0xFFE11D48)

    // 辅助语义色
    val StarlightGold = Color(0xFFFBBF24)
    val StarlightAmber = Color(0xFFF59E0B)
    val CrimsonRed = Color(0xFFEF4444)
    val EmeraldGreen = Color(0xFF10B981)

    // 核心渐变笔刷
    val StarryHeroBrush = Brush.linearGradient(
        colors = listOf(StarryNavy, StarrySlate, StarryIndigo)
    )
    val PrimaryActionBrush = Brush.linearGradient(
        colors = listOf(Color(0xFF6366F1), NebulaIndigo, Color(0xFF2563EB))
    )
    val AiMagicBrush = Brush.linearGradient(
        colors = listOf(NebulaIndigo, NebulaViolet, BarCoralEnd)
    )
    val ProgressSpectrumBrush = Brush.horizontalGradient(
        colors = listOf(BarSkyStart, BarIndigoStart, BarCoralStart)
    )

    val AvatarGradients = listOf(
        Brush.verticalGradient(listOf(BarIndigoStart, BarIndigoEnd)),
        Brush.verticalGradient(listOf(BarSkyStart, BarSkyEnd)),
        Brush.verticalGradient(listOf(BarCoralStart, BarCoralEnd))
    )

    fun avatarBrush(seed: Long): Brush {
        val idx = ((seed % AvatarGradients.size) + AvatarGradients.size).toInt() % AvatarGradients.size
        return AvatarGradients[idx]
    }
}

@Immutable
data class XueQingExtendedColors(
    val isDark: Boolean,
    val pageBackground: Color,
    val cardBackground: Color,
    val cardAltBackground: Color,
    val subtleBorder: Color,
    val chipBackground: Color,
    val chipContent: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

val LocalXueQingColors = staticCompositionLocalOf {
    XueQingExtendedColors(
        isDark = false,
        pageBackground = Color(0xFFF4F6FB),
        cardBackground = Color.White,
        cardAltBackground = Color(0xFFF8FAFC),
        subtleBorder = Color(0xFFE2E8F0),
        chipBackground = Color(0xFFEEF2FF),
        chipContent = XueQingTokens.NebulaIndigo,
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF64748B)
    )
}

// 方向一：星云浅境（日间护眼底 + 暗夜星卷重点卡）
private val LightColors = lightColorScheme(
    primary = XueQingTokens.NebulaIndigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEEF2FF),
    onPrimaryContainer = Color(0xFF312E81),
    secondary = Color(0xFF475569),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1F5F9),
    onSecondaryContainer = Color(0xFF1E293B),
    background = Color(0xFFF4F6FB),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF64748B),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFE11D48)
)

// 方向二：暗夜星卷（全域深空沉浸主题）
private val DarkColors = darkColorScheme(
    primary = XueQingTokens.NebulaIndigoLight,
    onPrimary = Color(0xFF0F172A),
    primaryContainer = Color(0xFF252B48),
    onPrimaryContainer = Color(0xFFC7D2FE),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFE2E8F0),
    background = XueQingTokens.StarryDeep,
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF162033),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF1E293B),
    error = Color(0xFFFB7185)
)

@Composable
fun XueQingTheme(
    content: @Composable () -> Unit
) {
    val themeMode by AppConfig.themeModeFlow.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> systemDark
    }

    val extended = if (useDark) {
        XueQingExtendedColors(
            isDark = true,
            pageBackground = XueQingTokens.StarryDeep,
            cardBackground = Color(0xFF162033),
            cardAltBackground = Color(0xFF1E293B),
            subtleBorder = Color(0x2994A3B8),
            chipBackground = Color(0x386366F1),
            chipContent = Color(0xFFA5B4FC),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFF94A3B8)
        )
    } else {
        XueQingExtendedColors(
            isDark = false,
            pageBackground = Color(0xFFF4F6FB),
            cardBackground = Color.White,
            cardAltBackground = Color(0xFFF8FAFC),
            subtleBorder = Color(0xFFE2E8F0),
            chipBackground = Color(0xFFEEF2FF),
            chipContent = XueQingTokens.NebulaIndigo,
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF64748B)
        )
    }

    CompositionLocalProvider(LocalXueQingColors provides extended) {
        MaterialTheme(
            colorScheme = if (useDark) DarkColors else LightColors,
            content = content
        )
    }
}
