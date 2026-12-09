package com.example.xueqing.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 学情助手极简扁平化单色线性矢量图标集（统一 1.9dp 圆角描边，零拟物装饰）。
 */
object FlatIcons {

    /** 极简扁平相机（底部导航「拍作业」与连拍主按钮） */
    val Camera: ImageVector by lazy {
        lineIcon("FlatCamera") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(14.5f, 4f)
                horizontalLineTo(9.5f)
                lineTo(7f, 7f)
                horizontalLineTo(4f)
                quadTo(2f, 7f, 2f, 9f)
                verticalLineTo(18f)
                quadTo(2f, 20f, 4f, 20f)
                horizontalLineTo(20f)
                quadTo(22f, 20f, 22f, 18f)
                verticalLineTo(9f)
                quadTo(22f, 7f, 20f, 7f)
                horizontalLineTo(17f)
                lineTo(14.5f, 4f)
                close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f
            ) {
                moveTo(15.2f, 13f)
                arcTo(3.2f, 3.2f, 0f, true, true, 8.8f, 13f)
                arcTo(3.2f, 3.2f, 0f, true, true, 15.2f, 13f)
                close()
            }
        }
    }

    /** 极简扁平学生双人轮廓（底部导航「学生」） */
    val Students: ImageVector by lazy {
        lineIcon("FlatStudents") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(16f, 20f)
                verticalLineTo(18.5f)
                quadTo(16f, 15f, 12.5f, 15f)
                horizontalLineTo(5.5f)
                quadTo(2f, 15f, 2f, 18.5f)
                verticalLineTo(20f)

                moveTo(12.5f, 7.5f)
                arcTo(3.5f, 3.5f, 0f, true, true, 5.5f, 7.5f)
                arcTo(3.5f, 3.5f, 0f, true, true, 12.5f, 7.5f)

                moveTo(22f, 20f)
                verticalLineTo(18.5f)
                quadTo(22f, 15.6f, 19f, 15.1f)

                moveTo(16f, 4.2f)
                arcTo(3.5f, 3.5f, 0f, false, true, 16f, 10.8f)
            }
        }
    }

    /** 极简扁平三阶上升柱（底部导航「报告」，呼应 App 图标） */
    val Reports: ImageVector by lazy {
        lineIcon("FlatReports") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(5f, 20f)
                verticalLineTo(13f)
                moveTo(12f, 20f)
                verticalLineTo(9f)
                moveTo(19f, 20f)
                verticalLineTo(4f)
            }
        }
    }

    /** 极简扁平设置滑块/几何齿轮（底部导航「设置」） */
    val Settings: ImageVector by lazy {
        lineIcon("FlatSettings") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // 三道极简水平调节轨与圆点滑块（极具现代扁平设计感且比繁琐齿牙更清爽）
                moveTo(4f, 6f)
                horizontalLineTo(10f)
                moveTo(14f, 6f)
                horizontalLineTo(20f)
                moveTo(14f, 6f)
                arcTo(2f, 2f, 0f, true, true, 10f, 6f)
                arcTo(2f, 2f, 0f, true, true, 14f, 6f)

                moveTo(4f, 12f)
                horizontalLineTo(14f)
                moveTo(18f, 12f)
                horizontalLineTo(20f)
                moveTo(18f, 12f)
                arcTo(2f, 2f, 0f, true, true, 14f, 12f)
                arcTo(2f, 2f, 0f, true, true, 18f, 12f)

                moveTo(4f, 18f)
                horizontalLineTo(7f)
                moveTo(11f, 18f)
                horizontalLineTo(20f)
                moveTo(11f, 18f)
                arcTo(2f, 2f, 0f, true, true, 7f, 18f)
                arcTo(2f, 2f, 0f, true, true, 11f, 18f)
            }
        }
    }

    /** 极简扁平四角取景扫描框（扫描作业按钮） */
    val Scanner: ImageVector by lazy {
        lineIcon("FlatScanner") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 8f)
                verticalLineTo(6f)
                quadTo(4f, 4f, 6f, 4f)
                horizontalLineTo(8f)

                moveTo(16f, 4f)
                horizontalLineTo(18f)
                quadTo(20f, 4f, 20f, 6f)
                verticalLineTo(8f)

                moveTo(20f, 16f)
                verticalLineTo(18f)
                quadTo(20f, 20f, 18f, 20f)
                horizontalLineTo(16f)

                moveTo(8f, 20f)
                horizontalLineTo(6f)
                quadTo(4f, 20f, 4f, 18f)
                verticalLineTo(16f)

                moveTo(8.5f, 8.5f)
                horizontalLineTo(15.5f)
                verticalLineTo(15.5f)
                horizontalLineTo(8.5f)
                close()
            }
        }
    }

    /** 极简扁平相册框（从相册选择） */
    val PhotoAlbum: ImageVector by lazy {
        lineIcon("FlatPhotoAlbum") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5.5f, 4f)
                horizontalLineTo(18.5f)
                quadTo(21f, 4f, 21f, 6.5f)
                verticalLineTo(17.5f)
                quadTo(21f, 20f, 18.5f, 20f)
                horizontalLineTo(5.5f)
                quadTo(3f, 20f, 3f, 17.5f)
                verticalLineTo(6.5f)
                quadTo(3f, 4f, 5.5f, 4f)
                close()

                moveTo(10f, 9.5f)
                arcTo(1.5f, 1.5f, 0f, true, true, 7f, 9.5f)
                arcTo(1.5f, 1.5f, 0f, true, true, 10f, 9.5f)

                moveTo(21f, 15.5f)
                lineTo(16f, 10.5f)
                lineTo(6f, 20f)
            }
        }
    }

    /** 极简扁平下载保存箭头 */
    val Download: ImageVector by lazy {
        lineIcon("FlatDownload") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.5f)
                verticalLineTo(15f)
                moveTo(7.5f, 10.5f)
                lineTo(12f, 15f)
                lineTo(16.5f, 10.5f)
                moveTo(5f, 20f)
                horizontalLineTo(19f)
            }
        }
    }

    /** 极简扁平外发分享箭头 */
    val Share: ImageVector by lazy {
        lineIcon("FlatShare") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 12.5f)
                verticalLineTo(18f)
                quadTo(4f, 20f, 6f, 20f)
                horizontalLineTo(18f)
                quadTo(20f, 20f, 20f, 18f)
                verticalLineTo(12.5f)

                moveTo(16f, 6.5f)
                lineTo(12f, 2.5f)
                lineTo(8f, 6.5f)
                moveTo(12f, 2.5f)
                verticalLineTo(15f)
            }
        }
    }

    /** 极简扁平文档/周报线性图标 */
    val Document: ImageVector by lazy {
        lineIcon("FlatDocument") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(14f, 3f)
                horizontalLineTo(6.5f)
                quadTo(4.5f, 3f, 4.5f, 5f)
                verticalLineTo(19f)
                quadTo(4.5f, 21f, 6.5f, 21f)
                horizontalLineTo(17.5f)
                quadTo(19.5f, 21f, 19.5f, 19f)
                verticalLineTo(8.5f)
                lineTo(14f, 3f)
                close()

                moveTo(14f, 3f)
                verticalLineTo(8.5f)
                horizontalLineTo(19.5f)

                moveTo(8.5f, 13f)
                horizontalLineTo(15.5f)
                moveTo(8.5f, 17f)
                horizontalLineTo(13f)
            }
        }
    }

    /** 极简扁平编辑笔 */
    val EditPen: ImageVector by lazy {
        lineIcon("FlatEditPen") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 20f)
                horizontalLineTo(20f)
                moveTo(16.2f, 3.8f)
                quadTo(17.8f, 2.2f, 19.4f, 3.8f)
                quadTo(21.0f, 5.4f, 19.4f, 7.0f)
                lineTo(7.5f, 18.9f)
                lineTo(4f, 20f)
                lineTo(5.1f, 16.5f)
                close()
            }
        }
    }

    /** 图标同款四角 AI 星芒 */
    val Sparkle: ImageVector by lazy {
        lineIcon("FlatSparkle") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 2.5f)
                lineTo(14.3f, 9.7f)
                lineTo(21.5f, 12f)
                lineTo(14.3f, 14.3f)
                lineTo(12f, 21.5f)
                lineTo(9.7f, 14.3f)
                lineTo(2.5f, 12f)
                lineTo(9.7f, 9.7f)
                close()
            }
        }
    }

    private inline fun lineIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()
    }
}
