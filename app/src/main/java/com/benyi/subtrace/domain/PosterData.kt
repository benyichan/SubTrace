package com.benyi.subtrace.domain

import com.benyi.subtrace.data.Subscription
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 订阅海报聚合（纯逻辑，可单测）。 */

/** 海报里的单个订阅行：范围内扣费与订阅时长。 */
data class PosterRow(
    val sub: Subscription,
    /** 范围内扣费合计（金额未知的周期不计）。 */
    val spent: Double,
    /** 范围内首次扣费日。 */
    val firstStart: LocalDate,
    /** 截至今日的累计订阅天数（该订阅全部周期）。 */
    val subscribedDays: Long
)

data class PosterTotals(
    val count: Int,
    val total: Double,
    /** 范围内日均花费；范围内无已知花费时为 null。 */
    val daily: Double?,
    val longestDays: Long,
    /** 范围内因金额未知而未计入扣费的周期数。 */
    val unknownAmountPeriods: Int
)

object PosterData {

    /**
     * 范围 [from, to]（含两端）内「付过钱」的订阅清单。
     * 口径：每笔周期按其「开始日」落在范围内计一次扣费（与月度柱状图一致）；
     * 金额未知周期不计花费但该订阅仍出现（spent 含 0）；按花费降序。
     */
    fun rangeRows(subs: List<Subscription>, from: LocalDate, to: LocalDate, today: LocalDate): List<PosterRow> =
        subs.mapNotNull { sub ->
            val periods = sub.periods.filter { !it.start.isBefore(from) && !it.start.isAfter(to) }
            if (periods.isEmpty()) return@mapNotNull null // 范围内没有扣费记录
            PosterRow(
                sub = sub,
                spent = periods.sumOf { it.amount ?: 0.0 },
                firstStart = periods.minOfOrNull { it.start }!!,
                subscribedDays = Calc.subscribedDays(sub, today)
            )
        }.sortedByDescending { it.spent }

    fun totals(rows: List<PosterRow>, from: LocalDate, to: LocalDate): PosterTotals {
        val days = ChronoUnit.DAYS.between(from, to) + 1
        val total = rows.sumOf { it.spent }
        val unknown = rows.sumOf { r ->
            r.sub.periods.count { p ->
                !p.start.isBefore(from) && !p.start.isAfter(to) && p.amount == null
            }
        }
        return PosterTotals(
            count = rows.size,
            total = total,
            daily = if (days > 0 && total > 0) total / days else null,
            longestDays = rows.maxOfOrNull { it.subscribedDays } ?: 0,
            unknownAmountPeriods = unknown
        )
    }

    /** 海报清单行数上限（超出折叠为「…等 N 个订阅」）。 */
    const val MAX_ROWS = 10
}
