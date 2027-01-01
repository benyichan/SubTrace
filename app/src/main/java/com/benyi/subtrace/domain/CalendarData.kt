package com.benyi.subtrace.domain

import com.benyi.subtrace.data.SubPeriod
import com.benyi.subtrace.data.Subscription
import java.time.LocalDate
import java.time.YearMonth

/** 日历视图聚合（纯逻辑，可单测）。 */
object CalendarData {

    /** 一条日历到期项：订阅 + 到期周期。 */
    data class Entry(val sub: Subscription, val period: SubPeriod)

    /** 月历网格参数（周一开头）：前导留白格数 与 总行数。 */
    fun gridLayout(month: YearMonth): Pair<Int, Int> {
        val leadingBlank = (month.atDay(1).dayOfWeek.value + 6) % 7
        val cells = leadingBlank + month.lengthOfMonth()
        return leadingBlank to (cells + 6) / 7
    }

    /**
     * 某月「到期日 → 到期项」映射。同一订阅同一天多周期到期只保留最近一条，
     * 避免日历点重复。
     */
    fun expiriesInMonth(
        subs: List<Subscription>,
        month: YearMonth
    ): Map<LocalDate, List<Entry>> {
        val first = month.atDay(1)
        val last = month.atEndOfMonth()
        val result = mutableMapOf<LocalDate, MutableList<Entry>>()
        for (sub in subs) {
            sub.periods
                .mapNotNull { p -> p.expiry?.let { it to p } }
                .filter { (expiry, _) -> !expiry.isBefore(first) && !expiry.isAfter(last) }
                .groupBy { it.first }
                .forEach { (date, pairs) ->
                    val entry = Entry(sub, pairs.maxByOrNull { it.second.start }!!.second)
                    result.getOrPut(date) { mutableListOf() } += entry
                }
        }
        return result
    }

    /** 当月到期合计金额（金额未知的周期按 0 计）。 */
    fun monthExpiryTotal(entriesByDate: Map<LocalDate, List<Entry>>): Double =
        entriesByDate.values.sumOf { list -> list.sumOf { it.period.amount ?: 0.0 } }

    /** 排序：今天到期 > 未来按天数升序 > 已过期按最近过期在前。 */
    fun sortedEntries(entries: List<Entry>, today: LocalDate): List<Entry> =
        entries.sortedWith(
            compareBy<Entry>(
                { e ->
                    val d = e.period.remainingDays(today) ?: Long.MIN_VALUE
                    when {
                        d > 0 -> 1
                        d == 0L -> 0
                        else -> 2
                    }
                },
                { e ->
                    val d = e.period.remainingDays(today) ?: 0
                    if (d > 0) d else -d
                }
            )
        )

    /** 某月「扣费日 → 当日开始周期数」（周期开始日 = 扣费日）。 */
    fun startsInMonth(subs: List<Subscription>, month: YearMonth): Map<LocalDate, Int> {
        val first = month.atDay(1)
        val last = month.atEndOfMonth()
        val result = mutableMapOf<LocalDate, Int>()
        for (sub in subs) {
            for (p in sub.periods) {
                if (!p.start.isBefore(first) && !p.start.isAfter(last)) {
                    result[p.start] = (result[p.start] ?: 0) + 1
                }
            }
        }
        return result
    }

    /** 某日仍然有效的订阅（当前周期覆盖该日，每订阅一条）。 */
    fun activeOn(subs: List<Subscription>, date: LocalDate): List<Entry> =
        subs.mapNotNull { sub ->
            sub.periods.lastOrNull { it.covers(date) }?.let { Entry(sub, it) }
        }

    /** 全局下一个到期项：从今天起未来最近的一次到期；没有固定周期到期返回 null。 */
    fun nextExpiry(subs: List<Subscription>, today: LocalDate): Entry? =
        subs.flatMap { sub ->
            sub.periods.mapNotNull { p ->
                p.expiry?.takeIf { !it.isBefore(today) }?.let { Entry(sub, p) }
            }
        }.minByOrNull { it.period.expiry!! }
}
