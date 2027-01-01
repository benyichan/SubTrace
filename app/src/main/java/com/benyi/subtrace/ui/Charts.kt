package com.benyi.subtrace.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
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
    // 复用同一个 Paint：避免每帧 draw 都新建 android.graphics.Paint
    val labelPaint = remember {
        android.graphics.Paint().apply { textSize = 22f; isAntiAlias = true }
    }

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

// ── 统计页新增图表 ──────────────────────────────────────────────

/** 环比变化 chip：本月 vs 上月，涨红跌绿持平灰（涨=支出变多）。 */
@Composable
fun MonthOverMonthChip(current: Double, previous: Double, modifier: Modifier = Modifier) {
    if (previous <= 0.0 || current <= 0.0) return
    val change = (current - previous) / previous
    if (kotlin.math.abs(change) < 0.005f) {
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(50)) {
            Text(
                "较上月持平",
                style = MaterialTheme.typography.labelSmall,
                color = brandSub(),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        return
    }
    val up = change > 0
    val color = if (up) Color(0xFFD0453B) else Color(0xFF2E9E6B)
    Surface(color = color.copy(alpha = 0.12f), shape = RoundedCornerShape(50)) {
        Row(
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            AppGlyphIcon(
                if (up) AppGlyph.ARROW_UP else AppGlyph.ARROW_DOWN,
                iconSize = 12.dp,
                color = color
            )
            Spacer(Modifier.width(4.dp))
            Text(
                "较上月 " + kotlin.math.abs(change * 100).let { if (it >= 10) "${it.toInt()}%" else String.format("%.1f%%", it) },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = color
            )
        }
    }
}

/** 分类占比数据行。 */
data class CategoryShare(val category: String, val amount: Double, val share: Float)

/** 分类占比环形图 + 右侧图例（金额 / 百分比）。 */
@Composable
fun CategoryDonutChart(
    shares: List<CategoryShare>,
    total: Double,
    modifier: Modifier = Modifier
) {
    val emptyTrack = brandSub().copy(alpha = 0.25f)
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Canvas(Modifier.size(104.dp)) {
            val stroke = 26.dp.toPx()
            var start = -90f
            shares.forEach { s ->
                val sweep = s.share * 360f
                drawArc(
                    color = categoryColorOf(s.category),
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
                start += sweep
            }
            if (shares.isEmpty()) {
                drawArc(
                    color = emptyTrack,
                    startAngle = 0f, sweepAngle = 360f, useCenter = false,
                    style = Stroke(width = stroke)
                )
            }
        }
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            shares.forEach { s ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(categoryColorOf(s.category))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        s.category,
                        style = MaterialTheme.typography.labelLarge,
                        color = brandInk(),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${fmtMoney(s.amount)} · ${(s.share * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = brandSub()
                    )
                }
            }
            if (shares.isEmpty()) {
                Text(
                    "还没有已知金额的扣费记录",
                    style = MaterialTheme.typography.bodySmall,
                    color = brandSub()
                )
            } else {
                Text(
                    "合计 ${fmtMoney(total)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = brandSub()
                )
            }
        }
    }
}

/** 订阅月折算排行行。 */
data class SubRankRow(val sub: com.benyi.subtrace.data.Subscription, val monthly: Double)

/** 订阅排行列表：按月折算降序，占比条相对最大者。 */
@Composable
fun SubscriptionRankList(rows: List<SubRankRow>, modifier: Modifier = Modifier) {
    val max = rows.maxOfOrNull { it.monthly }?.takeIf { it > 0.0 } ?: 1.0
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { row ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                com.benyi.subtrace.icons.SubscriptionIconView(
                    iconId = row.sub.iconId,
                    name = row.sub.name,
                    customPath = row.sub.iconCustomPath,
                    size = 40.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(
                            row.sub.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = brandInk(),
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${fmtMoney(row.monthly)}/月",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Brand.accent
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(brandSub().copy(alpha = 0.22f))
                    ) {
                    Box(
                        Modifier
                            .fillMaxWidth((row.monthly / max).toFloat())
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(categoryColorOf(row.sub.category))
                    )
                    }
                }
            }
        }
    }
}

/** 未来 12 个月续费分布柱图（单色，点选查看当月明细）。 */
@Composable
fun FutureBarChart(
    buckets: List<MonthBucket>,
    modifier: Modifier = Modifier
) {
    // 防御：未来没有任何登记续费时 indexOfFirst 返回 -1 会越界，回退到最后一根
    var selected by remember {
        mutableStateOf(buckets.indexOfFirst { it.total > 0.0 }.takeIf { it >= 0 } ?: buckets.lastIndex.coerceAtLeast(0))
    }
    val maxTotal = (buckets.maxOf { it.total }).takeIf { it > 0.0 } ?: 1.0
    val onSurfaceVariant = brandSub()
    val primary = Brand.accent
    val labelPaint = remember {
        android.graphics.Paint().apply {
            textSize = 22f; isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        val b = buckets[selected]
        Text(
            if (b.total > 0.0) "${b.year}年${b.month}月 · 预计扣费 ${fmtMoney(b.total)}"
            else "${b.year}年${b.month}月 · 没有登记的续费",
            style = MaterialTheme.typography.labelLarge,
            color = if (b.total > 0.0) brandInk() else onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(140.dp)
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
            for ((i, bucket) in buckets.withIndex()) {
                val cx = slot * i + slot / 2
                val bottom = plotBottom
                labelPaint.color = android.graphics.Color.argb(
                    if (i == selected) 255 else 150,
                    (onSurfaceVariant.red * 255).toInt(),
                    (onSurfaceVariant.green * 255).toInt(),
                    (onSurfaceVariant.blue * 255).toInt()
                )
                labelPaint.isFakeBoldText = i == selected
                drawContext.canvas.nativeCanvas.drawText(
                    "${bucket.month}月", cx, size.height - 4f, labelPaint
                )
                if (bucket.total <= 0.0) {
                    drawLine(
                        onSurfaceVariant.copy(alpha = 0.18f),
                        Offset(cx, bottom - 6f), Offset(cx, bottom),
                        strokeWidth = 6f,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                    continue
                }
                val barH = (bucket.total / maxTotal * (plotBottom - 14f)).toFloat().coerceAtLeast(4f)
                drawRoundRect(
                    color = primary.copy(alpha = if (i == selected) 1f else 0.55f),
                    topLeft = Offset(cx - barW / 2, bottom - barH),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 3f, barW / 3f)
                )
            }
        }
    }
}
