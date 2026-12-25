package com.benyi.subtrace.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.benyi.subtrace.domain.MonthBucket

/**
 * 月度支出堆叠柱状图（近 12 个月，旧→新）。
 * 柱内按分类着色堆叠；未来月降透明度；点选查看当月明细。
 */
@Composable
fun MonthlyBarChart(
    buckets: List<MonthBucket>,
    topCategories: List<String>,
    modifier: Modifier = Modifier
) {
    var selected by remember { mutableIntStateOf(buckets.lastIndex.coerceAtLeast(0)) }
    val maxTotal = (buckets.maxOf { it.total }).takeIf { it > 0.0 } ?: 1.0
    val onSurfaceVariant = brandSub()
    val primary = Brand.accent

    Column(modifier = modifier.fillMaxWidth()) {
        // 选中月明细
        val b = buckets[selected]
        val detail = buildString {
            append("${b.year}年${b.month}月 · 合计 ${fmtMoney(b.total)}")
            val ordered = orderedSegments(b, topCategories).filter { it.second > 0.0 }
            if (ordered.isNotEmpty()) {
                append(" · ")
                append(ordered.take(3).joinToString(" · ") { "${it.first} ${fmtMoney(it.second)}" })
                if (ordered.size > 3) append(" 等")
            }
        }
        Text(
            detail,
            style = MaterialTheme.typography.labelLarge,
            color = if (b.total > 0.0) MaterialTheme.colorScheme.onSurface else onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(168.dp)
                .pointerInput(buckets) {
                    detectTapGestures { offset ->
                        selected = ((offset.x / size.width) * buckets.size)
                            .toInt().coerceIn(0, buckets.size - 1)
                    }
                }
        ) {
            val n = buckets.size
            val slot = size.width / n
            val barW = slot * 0.42f
            val labelH = 26.dp.toPx()
            val plotBottom = size.height - labelH
            val trackColor = onSurfaceVariant.copy(alpha = 0.18f)
            val labelPaint = android.graphics.Paint().apply {
                textSize = 22f
                isAntiAlias = true
            }

            for ((i, bucket) in buckets.withIndex()) {
                val x0 = slot * i + (slot - barW) / 2
                val bottom = plotBottom

                // 月份标签
                labelPaint.color = android.graphics.Color.argb(
                    if (i == selected) 255 else 150,
                    (onSurfaceVariant.red * 255).toInt(),
                    (onSurfaceVariant.green * 255).toInt(),
                    (onSurfaceVariant.blue * 255).toInt()
                )
                labelPaint.isFakeBoldText = i == selected
                labelPaint.textAlign = android.graphics.Paint.Align.CENTER
                drawContext.canvas.nativeCanvas.drawText(
                    "${bucket.month}月",
                    slot * i + slot / 2,
                    size.height - 4f,
                    labelPaint
                )

                // 零值画短轨道示意
                if (bucket.total <= 0.0) {
                    drawLine(
                        trackColor,
                        Offset(x0 + barW / 2, bottom - 6f),
                        Offset(x0 + barW / 2, bottom),
                        strokeWidth = 6f,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                    if (i == selected) {
                        drawCircle(
                            primary.copy(alpha = 0.9f),
                            radius = 5f,
                            center = Offset(x0 + barW / 2, bottom - 3f)
                        )
                    }
                    continue
                }

                // 堆叠段（分类顺序稳定）
                var yCursor = bottom
                for ((cat, amount) in orderedSegments(bucket, topCategories)) {
                    if (amount <= 0.0) continue
                    val segH = (amount / maxTotal * (plotBottom - 14f)).toFloat().coerceAtLeast(2f)
                    val color = categoryColorOf(cat)
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x0, yCursor - segH),
                        size = Size(barW, segH),
                        cornerRadius = CornerRadius(barW / 3f, barW / 3f)
                    )
                    yCursor -= segH + 2f
                }

                // 选中描边
                if (i == selected) {
                    val totalH = (bucket.total / maxTotal * (plotBottom - 14f)).toFloat()
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset(x0 - 3.dp.toPx(), bottom - totalH - 3.dp.toPx()),
                        size = Size(barW + 6.dp.toPx(), totalH + 6.dp.toPx()),
                        cornerRadius = CornerRadius(barW / 3f + 3f, barW / 3f + 3f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
        }
    }
}

/** 柱内堆叠段顺序：top 分类在前，其余并入「其他」垫底。 */
private fun orderedSegments(bucket: MonthBucket, topCategories: List<String>): List<Pair<String, Double>> {
    val segs = mutableListOf<Pair<String, Double>>()
    var other = 0.0
    val remaining = bucket.byCategory.toMutableMap()
    for (cat in topCategories) {
        val v = remaining.remove(cat)
        if (v != null && v > 0.0) segs += cat to v
    }
    remaining.values.forEach { other += it }
    if (other > 0.0) segs += "其他" to other
    return segs
}
