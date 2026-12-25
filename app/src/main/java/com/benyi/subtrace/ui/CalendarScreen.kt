package com.benyi.subtrace.ui

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benyi.subtrace.data.Subscription
import com.benyi.subtrace.domain.CalendarData
import com.benyi.subtrace.icons.SubscriptionIconView
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** 订阅日历页：月历上按分类着色标注到期日，点选日期查看当天到期明细。 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun CalendarScreen(
    subs: List<Subscription>,
    today: LocalDate,
    sharedScope: SharedTransitionScope,
    visibilityScope: AnimatedVisibilityScope,
    onOpen: (String) -> Unit
) {
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var selected by remember { mutableStateOf(today) }
    val entriesByDate = remember(subs, month) {
        CalendarData.expiriesInMonth(subs, month)
    }
    val monthTotal = remember(entriesByDate) { CalendarData.monthExpiryTotal(entriesByDate) }
    val monthCount = entriesByDate.values.sumOf { it.size }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "cal-hero") {
            Card(
                shape = CardShape,
                colors = softCardColors(),
                elevation = softCardElevation()
            ) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MonthNavButton(AppGlyph.CHEVRON_LEFT) { month = month.minusMonths(1) }
                        Text(
                            "${month.year}年${month.monthValue}月",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = brandInk()
                        )
                        MonthNavButton(AppGlyph.CHEVRON_RIGHT) { month = month.plusMonths(1) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (monthCount > 0) {
                            "本月到期 $monthCount 个 · 合计 ${fmtMoney(monthTotal)}"
                        } else {
                            "本月没有订阅到期"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (monthCount > 0) {
                            Brand.accent
                        } else {
                            brandSub()
                        }
                    )
                }
            }
        }
        item(key = "cal-grid") {
            Card(
                shape = CardShape,
                colors = softCardColors(),
                elevation = softCardElevation()
            ) {
                CalendarGrid(
                    month = month,
                    today = today,
                    selected = selected,
                    entriesByDate = entriesByDate,
                    onPick = { selected = it },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp)
                )
            }
        }
        item(key = "cal-day-title") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val rel = when {
                    selected == today -> "今天"
                    selected.isAfter(today) ->
                        "还有 ${ChronoUnit.DAYS.between(today, selected)} 天"
                    else ->
                        "已过 ${ChronoUnit.DAYS.between(selected, today)} 天"
                }
                Text(
                    "${selected.monthValue}月${selected.dayOfMonth}日到期",
                    style = MaterialTheme.typography.titleMedium,
                    color = brandInk()
                )
                Text(
                    rel,
                    style = MaterialTheme.typography.labelMedium,
                    color = brandSub()
                )
            }
        }
        val dayEntries = CalendarData.sortedEntries(entriesByDate[selected].orEmpty(), today)
        if (dayEntries.isEmpty()) {
            item(key = "cal-day-empty") {
                Text(
                    "这一天没有订阅到期",
                    style = MaterialTheme.typography.bodyMedium,
                    color = brandSub(),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                )
            }
        } else {
            items(dayEntries, key = { it.sub.id + "-" + it.period.id }) { entry ->
                CalendarEntryRow(
                    entry = entry,
                    today = today,
                    sharedScope = sharedScope,
                    visibilityScope = visibilityScope,
                    onClick = { onOpen(entry.sub.id) }
                )
            }
        }
    }
}

@Composable
private fun MonthNavButton(glyph: AppGlyph, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Brand.accentSoft)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        AppGlyphIcon(glyph, iconSize = 16.dp, color = Brand.accent)
    }
}

/** 周一开头的月历网格。 */
@Composable
private fun CalendarGrid(
    month: YearMonth,
    today: LocalDate,
    selected: LocalDate,
    entriesByDate: Map<LocalDate, List<CalendarData.Entry>>,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val weekdays = listOf("一", "二", "三", "四", "五", "六", "日")
    val (leadingBlank, rows) = CalendarData.gridLayout(month)
    val daysInMonth = month.lengthOfMonth()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            weekdays.forEach { w ->
                Text(
                    w,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        repeat(rows) { row ->
            Row(Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val index = row * 7 + col
                    val day = index - leadingBlank + 1
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (day in 1..daysInMonth) {
                            val date = month.atDay(day)
                            CalendarCell(
                                date = date,
                                isToday = date == today,
                                isSelected = date == selected,
                                dots = entriesByDate[date].orEmpty()
                                    .take(3)
                                    .map { categoryColorOf(it.sub.category) },
                                onClick = { onPick(date) }
                            )
                        } else {
                            Spacer(Modifier.height(52.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarCell(
    date: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    dots: List<androidx.compose.ui.graphics.Color>,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isSelected -> Brand.accent
                        isToday -> Brand.accentSoft
                        else -> androidx.compose.ui.graphics.Color.Transparent
                    }
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "${date.dayOfMonth}",
                fontSize = 13.sp,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    isSelected -> Color.White
                    isToday -> Brand.accent
                    else -> brandInk()
                }
            )
        }
        Spacer(Modifier.height(3.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(maxOf(dots.size, 1)) { i ->
                Box(
                    Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(dots.getOrNull(i) ?: androidx.compose.ui.graphics.Color.Transparent)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

/** 当天到期明细行。 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun CalendarEntryRow(
    entry: CalendarData.Entry,
    today: LocalDate,
    sharedScope: SharedTransitionScope,
    visibilityScope: AnimatedVisibilityScope,
    onClick: () -> Unit
) {
    val sub = entry.sub
    val period = entry.period
    val remaining = period.remainingDays(today)
    Card(
        shape = CardShape,
        colors = softCardColors(),
        elevation = softCardElevation(),
        modifier = with(sharedScope) {
            Modifier
                .fillMaxWidth()
                .sharedBounds(
                    rememberSharedContentState(key = "calendar-card-${sub.id}"),
                    animatedVisibilityScope = visibilityScope,
                    boundsTransform = { _, _ ->
                        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                    }
                )
                .clickable(onClick = onClick)
        }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                with(sharedScope) {
                    Modifier.sharedElement(
                        rememberSharedContentState(key = "calendar-icon-${sub.id}"),
                        animatedVisibilityScope = visibilityScope,
                        boundsTransform = { _, _ ->
                            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                        }
                    )
                }
            ) {
                SubscriptionIconView(
                    iconId = sub.iconId,
                    name = sub.name,
                    customPath = sub.iconCustomPath,
                    size = 44.dp
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    sub.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = brandInk()
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    buildString {
                        append(sub.category)
                        append(" · ")
                        append(
                            when {
                                remaining == 0L -> "今天到期"
                                remaining != null && remaining > 0 -> "剩 $remaining 天"
                                else -> "已到期 ${remaining?.let { -it } ?: 0} 天"
                            }
                        )
                        if (period.isTrial) append(" · 试用")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = brandSub()
                )
            }
            Text(
                period.amount?.let { fmtMoney(it) } ?: "—",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (period.amount == null) brandSub() else brandInk()
            )
        }
    }
}
