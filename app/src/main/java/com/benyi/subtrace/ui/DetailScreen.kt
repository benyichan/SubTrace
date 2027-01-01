package com.benyi.subtrace.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.benyi.subtrace.data.SubPeriod
import com.benyi.subtrace.data.SubStatus
import com.benyi.subtrace.data.Subscription
import com.benyi.subtrace.domain.Calc
import com.benyi.subtrace.icons.SubscriptionIconView
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun DetailScreen(
    sub: Subscription,
    today: LocalDate,
    sharedScope: SharedTransitionScope,
    visibilityScope: AnimatedVisibilityScope,
    sharedKeyPrefix: String = "list",
    onEdit: () -> Unit,
    onAddPeriod: () -> Unit,
    onEditPeriod: (String) -> Unit,
    onDeletePeriod: (String) -> Unit,
    onDeleteSub: () -> Unit
) {
    var confirmDeleteSub by remember { mutableStateOf(false) }
    var deletePeriodId by remember { mutableStateOf<String?>(null) }

    val status = Calc.status(sub, today)
    val total = Calc.totalSpent(sub)
    val subscribedDays = Calc.subscribedDays(sub, today)
    val calendarDays = Calc.calendarDays(sub, today)
    val avgSub = Calc.avgDailyBySubscribed(sub, today)
    val avgCal = Calc.avgDailyByCalendar(sub, today)
    val amort = Calc.amortization(sub, today)
    val gapsByNextId = Calc.gaps(sub).associateBy { it.second.id }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val permanent = status == SubStatus.PERMANENT
            Box(
                Modifier
                    .fillMaxWidth()
                    .then(
                        with(sharedScope) {
                            Modifier.sharedBounds(
                                rememberSharedContentState(
                                    key = "$sharedKeyPrefix-card-${sub.id}"
                                ),
                                animatedVisibilityScope = visibilityScope,
                                boundsTransform = { _, _ ->
                                    spring(
                                        dampingRatio = 0.85f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                }
                            )
                        }
                    )
                    .clip(CardShape)
                    .background(if (isSystemInDarkTheme()) Brand.cardDark else Brand.cardLight)
                    .then(
                        if (permanent) {
                            Modifier.border(1.5.dp, GoldBorderBrush, CardShape)
                        } else {
                            Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                CardShape
                            )
                        }
                    )
            ) {
                if (permanent) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        GoldContainer.copy(alpha = 0.38f),
                                        androidx.compose.ui.graphics.Color.Transparent,
                                        GoldContainer.copy(alpha = 0.18f)
                                    )
                                )
                            )
                    )
                }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(16.dp)
            ) {
                Box(
                    with(sharedScope) {
                        Modifier.sharedElement(
                            rememberSharedContentState(
                                key = "$sharedKeyPrefix-icon-${sub.id}"
                            ),
                            animatedVisibilityScope = visibilityScope,
                            boundsTransform = { _, _ ->
                                spring(
                                    dampingRatio = 0.85f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            }
                        )
                    }
                ) {
                    SubscriptionIconView(
                        iconId = sub.iconId,
                        name = sub.name,
                        customPath = sub.iconCustomPath,
                        size = 72.dp
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            sub.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = brandInk()
                        )
                        Spacer(Modifier.width(8.dp))
                        if (Calc.onTrial(sub, today)) TrialChip() else StatusChip(status)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${sub.category} · 到期前 ${sub.remindDaysBefore} 天提醒",
                        style = MaterialTheme.typography.bodySmall,
                        color = brandSub()
                    )
                    if (sub.note.isNotBlank()) {
                        Text(
                            sub.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = brandSub()
                        )
                    }
                }
            }
            }
        }

        if (amort != null && calendarDays >= 2) {
            item { AmortizationCard(sub, today, amort.first, amort.second, calendarDays) }
        }

        if (sub.periods.isNotEmpty()) {
            item { TimelineCard(sub, today) }
        }

        // 金额未知补录提示
        val unknownCount = Calc.unknownAmountPeriods(sub)
        if (unknownCount > 0) {
            item(key = "unknown-amount-hint") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CardShape)
                        .background(Brand.accentSoft)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        if (unknownCount == 1) {
                            "有 1 个周期金额未知，不记得当时花了多少钱可以留空；点对应周期的「编辑周期」随时补录。"
                        } else {
                            "有 $unknownCount 个周期金额未知，不进总花费等统计；点对应周期的「编辑周期」随时补录。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Brand.accent
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MoneyStatCard("总花费", total, Modifier.weight(1f))
                StatCard("累计订阅", "$subscribedDays 天", Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("首次至今", "$calendarDays 天", Modifier.weight(1f))
                StatCard(
                    "平均每天（订阅天）",
                    avgSub?.let { fmtDaily(it) } ?: "—",
                    Modifier.weight(1f)
                )
            }
            if (avgCal != null && subscribedDays != calendarDays) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        "平均每天（含断档）",
                        fmtDaily(avgCal),
                        Modifier.weight(1f)
                    )
                    StatCard(
                        "断档合计",
                        "${calendarDays - subscribedDays} 天",
                        Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onAddPeriod, modifier = Modifier.weight(1f)) {
                    Text("续订 / 重新订阅")
                }
                OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Text("编辑")
                }
            }
        }

        item {
            Text(
                "订阅周期",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(sub.sortedPeriods.reversed(), key = { it.id }) { period ->
            Column {
                val gap = gapsByNextId[period.id]
                if (gap != null) {
                    GapRow(gapDays = gap.third, from = gap.first.expiry, to = period.start)
                    Spacer(Modifier.height(8.dp))
                }
                PeriodCard(
                    period = period,
                    today = today,
                    onEdit = { onEditPeriod(period.id) },
                    onDelete = { deletePeriodId = period.id }
                )
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { confirmDeleteSub = true }) {
                Text("删除这个订阅", color = Color(0xFFD0453B))
            }
        }
    }

    if (confirmDeleteSub) {
        AlertDialog(
            onDismissRequest = { confirmDeleteSub = false },
            title = { Text("删除订阅") },
            text = { Text("确定删除「${sub.name}」和它的全部周期记录吗？") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteSub = false
                    onDeleteSub()
                }) { Text("删除", color = Color(0xFFD0453B)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSub = false }) { Text("取消") }
            }
        )
    }

    deletePeriodId?.let { periodId ->
        AlertDialog(
            onDismissRequest = { deletePeriodId = null },
            title = { Text("删除周期") },
            text = { Text("确定删除这个订阅周期吗？") },
            confirmButton = {
                TextButton(onClick = {
                    deletePeriodId = null
                    onDeletePeriod(periodId)
                }) { Text("删除", color = Color(0xFFD0453B)) }
            },
            dismissButton = {
                TextButton(onClick = { deletePeriodId = null }) { Text("取消") }
            }
        )
    }
}

/** 摊销曲线：横轴天数，纵轴摊到每天的成本；实线至今，虚线为未来 90 天预测。 */
@Composable
private fun AmortizationCard(
    sub: Subscription,
    today: LocalDate,
    todayDaily: Double,
    tomorrowDaily: Double,
    calendarDays: Long
) {
    val primary = Brand.accent
    val onSurfaceVariant = brandSub()
    var scrubDay by remember { mutableStateOf<Float?>(null) }
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val reveal by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "curveReveal"
    )

    Card(
        shape = CardShape,
        colors = softCardColors(),
        elevation = softCardElevation()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        "摊到每天",
                        style = MaterialTheme.typography.labelLarge,
                        color = onSurfaceVariant
                    )
                    AnimatedMoney(
                        value = todayDaily,
                        style = MaterialTheme.typography.headlineMedium,
                        color = primary,
                        daily = true
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "明天",
                        style = MaterialTheme.typography.labelMedium,
                        color = onSurfaceVariant
                    )
                    Text(
                        fmtDaily(tomorrowDaily) + "/天",
                        style = MaterialTheme.typography.titleMedium,
                        color = onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            val firstStart = sub.sortedPeriods.first().start
            val projectionDays = 90L
            val totalSpan = calendarDays + projectionDays
            // 采样点：(天数, 当日摊销)
            val points = remember(sub, today) {
                val sampleCount = 140
                (0..sampleCount).map { i ->
                    val day = 1 + (totalSpan - 1) * i / sampleCount
                    val date = firstStart.plusDays(day - 1)
                    val spent = sub.periods
                        .filter { !it.start.isAfter(date) }
                        .sumOf { it.amount ?: 0.0 }
                    day.toFloat() to (spent / day).toFloat()
                }
            }
            val maxY = points.maxOf { it.second } * 1.08f
            val minY = 0f

            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .pointerInput(totalSpan) {
                        detectTapGestures { offset ->
                            val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                            scrubDay = 1f + fraction * (totalSpan - 1)
                        }
                    }
                    .pointerInput(totalSpan) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                                scrubDay = 1f + fraction * (totalSpan - 1)
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val fraction =
                                    (change.position.x / size.width).coerceIn(0f, 1f)
                                scrubDay = 1f + fraction * (totalSpan - 1)
                            }
                        )
                    }
            ) {
                val w = size.width
                val h = size.height
                val padLeft = 8f
                val padBottom = 22f
                val padTop = 14f
                val plotW = w - padLeft * 2
                val plotH = h - padTop - padBottom

                fun x(day: Float) = padLeft + plotW * (day - 1) / (totalSpan - 1)
                fun y(value: Float) =
                    padTop + plotH * (1 - (value - minY) / (maxY - minY))

                val todayX = x(calendarDays.toFloat())
                val history = points.filter { it.first <= calendarDays }
                val future = points.filter { it.first >= calendarDays }

                fun smoothPath(pts: List<Pair<Float, Float>>): Path {
                    val path = Path()
                    if (pts.isEmpty()) return path
                    val coords = pts.map { Offset(x(it.first), y(it.second)) }
                    path.moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        val prev = coords[i - 1]
                        val cur = coords[i]
                        val midX = (prev.x + cur.x) / 2
                        path.cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
                    }
                    return path
                }

                // 面积填充（历史段）
                val historyPath = smoothPath(history)
                val fillPath = Path().apply {
                    addPath(historyPath)
                    lineTo(todayX, padTop + plotH)
                    lineTo(x(1f), padTop + plotH)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.28f * reveal),
                            primary.copy(alpha = 0.02f)
                        ),
                        startY = padTop,
                        endY = padTop + plotH
                    )
                )
                // 未来虚线
                drawPath(
                    path = smoothPath(future),
                    color = primary.copy(alpha = 0.45f),
                    style = Stroke(
                        width = 2.5f,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                    )
                )
                // 历史实线（reveal 动画：按比例截取绘制用 clip 近似）
                drawPath(
                    path = historyPath,
                    color = primary,
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )
                // 今天标记
                val todayY = y(todayDaily.toFloat())
                drawLine(
                    color = onSurfaceVariant.copy(alpha = 0.35f),
                    start = Offset(todayX, padTop),
                    end = Offset(todayX, padTop + plotH),
                    strokeWidth = 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f))
                )
                drawCircle(color = primary, radius = 7f, center = Offset(todayX, todayY))
                drawCircle(
                    color = Color.White, radius = 3.5f, center = Offset(todayX, todayY)
                )
                // 手指滑动查看任意一天
                scrubDay?.let { day ->
                    val clamped = day.coerceIn(1f, totalSpan.toFloat())
                    val date = firstStart.plusDays(clamped.toLong() - 1)
                    val spent = sub.periods
                        .filter { !it.start.isAfter(date) }
                        .sumOf { it.amount ?: 0.0 }
                    val value = (spent / clamped).toFloat()
                    val sx = x(clamped)
                    val sy = y(value)
                    drawLine(
                        color = primary.copy(alpha = 0.55f),
                        start = Offset(sx, padTop),
                        end = Offset(sx, padTop + plotH),
                        strokeWidth = 2f
                    )
                    drawCircle(color = primary, radius = 11f, center = Offset(sx, sy))
                    drawCircle(color = Color.White, radius = 5.5f, center = Offset(sx, sy))
                }
                // 轴标注
                with(drawContext.canvas.nativeCanvas) {
                    val paint = android.graphics.Paint().apply {
                        color = android.graphics.Color.argb(
                            160,
                            (onSurfaceVariant.red * 255).toInt(),
                            (onSurfaceVariant.green * 255).toInt(),
                            (onSurfaceVariant.blue * 255).toInt()
                        )
                        textSize = 30f
                        isAntiAlias = true
                    }
                    drawText(fmtDateShort(firstStart), padLeft, h - 2f, paint)
                    paint.textAlign = android.graphics.Paint.Align.CENTER
                    drawText("今天 · 第 $calendarDays 天", todayX, h - 2f, paint)
                    paint.textAlign = android.graphics.Paint.Align.RIGHT
                    drawText("+90天", w - padLeft, h - 2f, paint)
                }
            }
            Spacer(Modifier.height(4.dp))
            val scrub = scrubDay
            if (scrub != null) {
                val clamped = scrub.coerceIn(1f, totalSpan.toFloat())
                val date = firstStart.plusDays(clamped.toLong() - 1)
                val spent = sub.periods
                    .filter { !it.start.isAfter(date) }
                    .sumOf { it.amount ?: 0.0 }
                val value = spent / clamped
                Text(
                    "${fmtDate(date)} · 第 ${clamped.toLong()} 天 · 摊到每天 ${fmtDaily(value)}" +
                        if (clamped > calendarDays) "（预测）" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = primary
                )
            } else {
                Text(
                    "总花费 ${fmtMoney(Calc.totalSpent(sub))} 摊到每一天：用得越久，每天越便宜。" +
                        "手指在曲线上滑动可查看任意一天，虚线是未来 90 天不续费的预测。",
                    style = MaterialTheme.typography.bodySmall,
                    color = onSurfaceVariant
                )
            }
        }
    }
}

/** 周期时间线条：实色=订阅周期，灰色=断档。 */
@Composable
private fun TimelineCard(sub: Subscription, today: LocalDate) {
    val periods = sub.sortedPeriods
    val rangeStart = periods.first().start
    val rangeEnd = maxOf(
        today,
        periods.mapNotNull { it.expiry }.maxOrNull() ?: today,
        periods.maxOf { it.start }
    )
    val totalSpan = max(1L, ChronoUnit.DAYS.between(rangeStart, rangeEnd) + 1)
    val primary = Brand.accent
    val tertiary = MaterialTheme.colorScheme.tertiary
    val gapColor = MaterialTheme.colorScheme.surfaceVariant
    val error = Color(0xFFD0453B)
    // 呼吸动画只在真的有断档时启用，避免详情页空转耗电
    val hasGaps = periods.size > 1
    val breathing = if (hasGaps) rememberInfiniteTransition(label = "gapBreathing") else null
    val hatchState = breathing?.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hatchAlpha"
    ) ?: remember { mutableStateOf(0.38f) }
    val hatchAlpha by hatchState

    Card(
        shape = CardShape,
        colors = softCardColors(),
        elevation = softCardElevation()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "周期时间线",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(primary, "订阅中")
                    Spacer(Modifier.width(10.dp))
                    LegendDot(gapColor, "断档")
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(gapColor)
            ) {
                Canvas(Modifier.fillMaxWidth().height(16.dp)) {
                    val w = size.width
                    val h = size.height
                    fun x(date: LocalDate): Float {
                        val d = ChronoUnit.DAYS.between(rangeStart, date)
                        return w * d.toFloat() / totalSpan.toFloat()
                    }
                    // 断档段斜纹（呼吸感）
                    val sorted = periods
                    for (i in 0 until sorted.size - 1) {
                        val gapStart = sorted[i].expiry ?: continue
                        val gapEnd = sorted[i + 1].start
                        if (!gapEnd.isAfter(gapStart)) continue
                        val gx0 = x(gapStart)
                        val gx1 = x(gapEnd)
                        var hx = gx0 - h
                        while (hx < gx1) {
                            drawLine(
                                color = error.copy(alpha = hatchAlpha),
                                start = Offset(maxOf(hx, gx0), h),
                                end = Offset(minOf(hx + h, gx1), 0f),
                                strokeWidth = 2.5f,
                                cap = StrokeCap.Round
                            )
                            hx += 12f
                        }
                    }
                    for (period in periods) {
                        val startX = x(period.start)
                        val endDate = minOf(period.expiry ?: rangeEnd, rangeEnd)
                        val endX = max(x(endDate), startX + 6f)
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(primary, tertiary),
                                startX = startX,
                                endX = min(endX, w)
                            ),
                            topLeft = Offset(startX, 0f),
                            size = androidx.compose.ui.geometry.Size(
                                min(endX, w) - startX, h
                            ),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2, h / 2)
                        )
                    }
                    // 今天刻度
                    val todayX = x(today)
                    drawLine(
                        color = error,
                        start = Offset(todayX, -2f),
                        end = Offset(todayX, h + 2f),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    fmtDateShort(rangeStart),
                    style = MaterialTheme.typography.labelSmall,
                    color = brandSub()
                )
                Text(
                    "今天",
                    style = MaterialTheme.typography.labelSmall,
                    color = error,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    fmtDateShort(rangeEnd),
                    style = MaterialTheme.typography.labelSmall,
                    color = brandSub()
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(10.dp)
                .height(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = brandSub()
        )
    }
}

@Composable
private fun GapRow(gapDays: Long, from: LocalDate?, to: LocalDate) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "┆",
            color = Color(0xFFD0453B),
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.width(10.dp))
        Text(
            buildString {
                append("断档 $gapDays 天")
                if (from != null) append("（${fmtDateShort(from)} ~ ${fmtDateShort(to)}）")
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFD0453B),
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun PeriodCard(
    period: SubPeriod,
    today: LocalDate,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isCurrent = period.covers(today)
    val remaining = period.remainingDays(today)
    Card(
        shape = CardShape,
        colors = softCardColors(),
        elevation = softCardElevation()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    period.type.label,
                    style = MaterialTheme.typography.titleSmall
                )
                if (period.isTrial) {
                    Spacer(Modifier.width(8.dp))
                    TrialChip()
                }
                if (period.autoRenew) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = Brand.accentSoft,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            "自动续费",
                            color = Brand.accent,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (isCurrent) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "当前周期",
                        style = MaterialTheme.typography.labelSmall,
                        color = Brand.accent,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    period.amount?.let { fmtMoney(it) } ?: "金额未知",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (period.amount == null) brandSub() else brandInk()
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                buildString {
                    append(fmtDate(period.start))
                    val expiry = period.expiry
                    if (expiry != null) {
                        append(" → ${fmtDate(expiry)} 到期")
                        append(" · 共 ${period.totalDays} 天")
                        when {
                            remaining == null -> {}
                            remaining > 0 -> append(" · 还剩 $remaining 天")
                            remaining == 0L -> append(" · 今天到期")
                            else -> append(" · 已到期 ${-remaining} 天")
                        }
                    } else {
                        val used = period.elapsedDays(today)
                        append(" 起 · 永久有效 · 已使用 $used 天")
                        val amt = period.amount
                        if (used > 0 && amt != null) {
                            append(" · 摊到今天 ${fmtDaily(amt / used)}/天")
                            append("，明天 ${fmtDaily(amt / (used + 1))}/天")
                        }
                        if (amt == null) append(" · 金额未知")
                    }
                    period.dailyCost?.let { append(" · ${fmtDaily(it)}/天") }
                },
                style = MaterialTheme.typography.bodySmall,
                color = brandSub()
            )
            if (period.note.isNotBlank()) {
                Text(
                    period.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = brandSub()
                )
            }
            Row {
                TextButton(onClick = onEdit) { Text("编辑周期") }
                TextButton(onClick = onDelete) {
                    Text("删除", color = Color(0xFFD0453B))
                }
            }
        }
    }
}
