package com.benyi.subtrace.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 自绘细线图标（Clerio 风：2dp 圆头描边），不引入图标库依赖。
 * 所有字形在 0~1 归一化坐标里画，几何重心即视觉重心，避免手调错位。
 */
enum class AppGlyph {
    LIST, CALENDAR, CHART, SLIDERS, CHEVRON_LEFT, CHEVRON_RIGHT, DOWNLOAD, UPLOAD,
    SEARCH, ARROW_UP, ARROW_DOWN, SHARE
}

@Composable
fun AppGlyphIcon(
    glyph: AppGlyph,
    modifier: Modifier = Modifier,
    iconSize: Dp = 20.dp,
    color: Color = Color.Unspecified
) {
    Canvas(modifier.size(iconSize)) {
        val stroke = 2.dp.toPx()
        val c = if (color.isSpecified) color else Color.Black
        val w = size.width
        val h = size.height
        when (glyph) {
            AppGlyph.LIST -> {
                // 三行列表：左侧短点 + 长横线
                for (i in 0..2) {
                    val y = h * (0.22f + i * 0.28f)
                    drawCircle(c, radius = stroke * 0.85f, center = Offset(w * 0.14f, y))
                    drawLine(
                        c,
                        Offset(w * 0.28f, y),
                        Offset(w * 0.86f, y),
                        strokeWidth = stroke, cap = StrokeCap.Round
                    )
                }
            }

            AppGlyph.CALENDAR -> {
                // 日历：圆角矩形 + 两根顶针 + 横隔线 + 两个圆点
                val rectTop = h * 0.22f
                drawRoundRect(
                    c,
                    topLeft = Offset(w * 0.14f, rectTop),
                    size = Size(w * 0.72f, h * 0.62f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
                for (x in listOf(0.34f, 0.66f)) {
                    drawLine(
                        c,
                        Offset(w * x, h * 0.08f),
                        Offset(w * x, rectTop + h * 0.10f),
                        strokeWidth = stroke, cap = StrokeCap.Round
                    )
                }
                drawLine(
                    c,
                    Offset(w * 0.14f, rectTop + h * 0.20f),
                    Offset(w * 0.86f, rectTop + h * 0.20f),
                    strokeWidth = stroke * 0.9f, cap = StrokeCap.Round
                )
                drawCircle(c, radius = stroke * 0.8f, center = Offset(w * 0.38f, rectTop + h * 0.38f))
                drawCircle(c, radius = stroke * 0.8f, center = Offset(w * 0.62f, rectTop + h * 0.38f))
            }

            AppGlyph.CHART -> {
                // 柱状图：三根圆头柱
                val bottom = h * 0.82f
                val heights = listOf(0.42f, 0.62f, 0.30f)
                for ((i, bh) in heights.withIndex()) {
                    val x = w * (0.24f + i * 0.26f)
                    drawLine(
                        c,
                        Offset(x, bottom),
                        Offset(x, bottom - h * bh),
                        strokeWidth = stroke * 1.35f, cap = StrokeCap.Round
                    )
                }
            }

            AppGlyph.SLIDERS -> {
                // 设置：三根带圆钮的滑杆
                val knobs = listOf(0.62f, 0.36f, 0.72f)
                for (i in 0..2) {
                    val y = h * (0.22f + i * 0.28f)
                    drawLine(
                        c,
                        Offset(w * 0.14f, y),
                        Offset(w * 0.86f, y),
                        strokeWidth = stroke, cap = StrokeCap.Round
                    )
                    drawCircle(
                        c,
                        radius = w * 0.10f,
                        center = Offset(w * knobs[i], y),
                        style = Stroke(stroke)
                    )
                }
            }

            AppGlyph.CHEVRON_LEFT -> {
                val path = Path().apply {
                    moveTo(w * 0.60f, h * 0.22f)
                    lineTo(w * 0.34f, h * 0.50f)
                    lineTo(w * 0.60f, h * 0.78f)
                }
                drawPath(path, c, style = Stroke(stroke, cap = StrokeCap.Round))
            }

            AppGlyph.CHEVRON_RIGHT -> {
                val path = Path().apply {
                    moveTo(w * 0.40f, h * 0.22f)
                    lineTo(w * 0.66f, h * 0.50f)
                    lineTo(w * 0.40f, h * 0.78f)
                }
                drawPath(path, c, style = Stroke(stroke, cap = StrokeCap.Round))
            }

            AppGlyph.DOWNLOAD -> {
                val cx = w * 0.5f
                drawLine(c, Offset(cx, h * 0.14f), Offset(cx, h * 0.58f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(c, Offset(cx - w * 0.18f, h * 0.42f), Offset(cx, h * 0.58f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(c, Offset(cx + w * 0.18f, h * 0.42f), Offset(cx, h * 0.58f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(c, Offset(w * 0.16f, h * 0.82f), Offset(w * 0.84f, h * 0.82f), strokeWidth = stroke, cap = StrokeCap.Round)
            }

            AppGlyph.UPLOAD -> {
                val cx = w * 0.5f
                drawLine(c, Offset(cx, h * 0.58f), Offset(cx, h * 0.16f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(c, Offset(cx - w * 0.18f, h * 0.32f), Offset(cx, h * 0.16f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(c, Offset(cx + w * 0.18f, h * 0.32f), Offset(cx, h * 0.16f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(c, Offset(w * 0.16f, h * 0.82f), Offset(w * 0.84f, h * 0.82f), strokeWidth = stroke, cap = StrokeCap.Round)
            }

            AppGlyph.SEARCH -> {
                // 放大镜：圆 + 手柄，包围盒上下对称
                drawCircle(
                    c,
                    radius = w * 0.30f,
                    center = Offset(w * 0.42f, h * 0.42f),
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
                drawLine(
                    c,
                    Offset(w * 0.64f, h * 0.64f),
                    Offset(w * 0.88f, h * 0.88f),
                    strokeWidth = stroke, cap = StrokeCap.Round
                )
            }

            AppGlyph.ARROW_UP -> {
                val cx = w * 0.5f
                drawLine(c, Offset(cx, h * 0.80f), Offset(cx, h * 0.20f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(c, Offset(cx - w * 0.20f, h * 0.38f), Offset(cx, h * 0.20f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(c, Offset(cx + w * 0.20f, h * 0.38f), Offset(cx, h * 0.20f), strokeWidth = stroke, cap = StrokeCap.Round)
            }

            AppGlyph.ARROW_DOWN -> {
                val cx = w * 0.5f
                drawLine(c, Offset(cx, h * 0.20f), Offset(cx, h * 0.80f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(c, Offset(cx - w * 0.20f, h * 0.62f), Offset(cx, h * 0.80f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(c, Offset(cx + w * 0.20f, h * 0.62f), Offset(cx, h * 0.80f), strokeWidth = stroke, cap = StrokeCap.Round)
            }

            AppGlyph.SHARE -> {
                // 三节点分享图：两圆一圆 + 连线
                val r = w * 0.10f
                val n1 = Offset(w * 0.22f, h * 0.5f)
                val n2 = Offset(w * 0.78f, h * 0.22f)
                val n3 = Offset(w * 0.78f, h * 0.78f)
                drawLine(c, n1, n2, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(c, n1, n3, strokeWidth = stroke, cap = StrokeCap.Round)
                drawCircle(c, radius = r, center = n1, style = Stroke(stroke, cap = StrokeCap.Round))
                drawCircle(c, radius = r, center = n2, style = Stroke(stroke, cap = StrokeCap.Round))
                drawCircle(c, radius = r, center = n3, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
    }
}
