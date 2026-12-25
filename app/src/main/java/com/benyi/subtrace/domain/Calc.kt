package com.benyi.subtrace.domain

import com.benyi.subtrace.data.SubPeriod
import com.benyi.subtrace.data.SubStatus
import com.benyi.subtrace.data.Subscription
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object Calc {

    fun currentPeriod(sub: Subscription, today: LocalDate): SubPeriod? =
        sub.sortedPeriods.lastOrNull { it.covers(today) }

    /** 当前周期是否处于试用。 */
    fun onTrial(sub: Subscription, today: LocalDate): Boolean =
        currentPeriod(sub, today)?.isTrial == true

    fun nextPeriod(sub: Subscription, today: LocalDate): SubPeriod? =
        sub.sortedPeriods.firstOrNull { it.start.isAfter(today) }

    fun status(sub: Subscription, today: LocalDate): SubStatus {
        val current = currentPeriod(sub, today)
        if (current != null) {
            return if (current.isPermanent) SubStatus.PERMANENT else SubStatus.ACTIVE
        }
        val periods = sub.sortedPeriods
        if (periods.isEmpty()) return SubStatus.EXPIRED
        val hasPast = periods.any { !it.start.isAfter(today) }
        val hasFuture = periods.any { it.start.isAfter(today) }
        return when {
            hasPast && hasFuture -> SubStatus.GAP
            hasFuture -> SubStatus.UPCOMING
            else -> SubStatus.EXPIRED
        }
    }

    fun totalSpent(sub: Subscription): Double = sub.periods.sumOf { it.amount }

    /** 累计订阅天数（各周期截至今天已历天数之和，断档不计）。 */
    fun subscribedDays(sub: Subscription, today: LocalDate): Long =
        sub.periods.sumOf { it.elapsedDays(today) }

    /** 从首次订阅到今天（含今天）的日历天数，含断档。 */
    fun calendarDays(sub: Subscription, today: LocalDate): Long {
        val first = sub.sortedPeriods.firstOrNull()?.start ?: return 0
        if (today.isBefore(first)) return 0
        return ChronoUnit.DAYS.between(first, today) + 1
    }

    /** 平均每日成本：总花费 / 累计订阅天数。 */
    fun avgDailyBySubscribed(sub: Subscription, today: LocalDate): Double? {
        val days = subscribedDays(sub, today)
        return if (days > 0) totalSpent(sub) / days else null
    }

    /** 平均每日成本：总花费 / 日历天数（含断档）。 */
    fun avgDailyByCalendar(sub: Subscription, today: LocalDate): Double? {
        val days = calendarDays(sub, today)
        return if (days > 0) totalSpent(sub) / days else null
    }

    /**
     * 「每多过一天」摊销：把总花费摊到从首次订阅至今的每一天。
     * 返回 (今天摊到每天, 明天摊到每天)。永久/买断越用越便宜，这里最直观。
     */
    fun amortization(sub: Subscription, today: LocalDate): Pair<Double, Double>? {
        val days = calendarDays(sub, today)
        if (days <= 0) return null
        val total = totalSpent(sub)
        return total / days to total / (days + 1)
    }

    /** 列表里展示的每日成本：当前固定周期用周期口径，永久用摊销口径，其余用日历口径。 */
    fun displayDailyCost(sub: Subscription, today: LocalDate): Double? {
        val current = currentPeriod(sub, today)
        if (current != null) {
            current.dailyCost?.let { return it }
            val used = current.elapsedDays(today)
            if (used > 0) return current.amount / used
        }
        return avgDailyByCalendar(sub, today)
    }

    /** 周期之间的断档：(上一周期, 下一周期, 断档天数)，仅含真正断档（>0 天）。 */
    fun gaps(sub: Subscription): List<Triple<SubPeriod, SubPeriod, Long>> {
        val periods = sub.sortedPeriods
        val result = mutableListOf<Triple<SubPeriod, SubPeriod, Long>>()
        for (i in 0 until periods.size - 1) {
            val prev = periods[i]
            val next = periods[i + 1]
            val prevExpiry = prev.expiry ?: continue
            val gap = ChronoUnit.DAYS.between(prevExpiry, next.start)
            if (gap > 0) result += Triple(prev, next, gap)
        }
        return result
    }

    /** 列表排序键：生效中按到期升序，断档/未开始按下一周期开始，永久靠后，已到期最后。 */
    fun sortKey(sub: Subscription, today: LocalDate): Pair<Int, Long> {
        return when (status(sub, today)) {
            SubStatus.ACTIVE -> 0 to (currentPeriod(sub, today)?.expiry?.toEpochDay() ?: Long.MAX_VALUE)
            SubStatus.GAP, SubStatus.UPCOMING ->
                1 to (nextPeriod(sub, today)?.start?.toEpochDay() ?: Long.MAX_VALUE)
            SubStatus.PERMANENT -> 2 to (currentPeriod(sub, today)?.start?.toEpochDay() ?: 0)
            SubStatus.EXPIRED ->
                3 to -(sub.sortedPeriods.lastOrNull()?.expiry?.toEpochDay() ?: 0)
        }
    }

    fun sorted(subs: List<Subscription>, today: LocalDate): List<Subscription> =
        subs.sortedWith(compareBy({ sortKey(it, today).first }, { sortKey(it, today).second }))
}
