package com.benyi.subtrace.ui

import java.text.DecimalFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val dateFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日")
private val dateShortFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日")

fun fmtDate(date: LocalDate): String = date.format(dateFmt)
fun fmtDateShort(date: LocalDate): String = date.format(dateShortFmt)

// 金额只显示纯数字（千分位 + 小数），不带任何货币符号。
private val moneyIntFmt = DecimalFormat("#,##0")
private val money2Fmt = DecimalFormat("#,##0.00")
private val daily3Fmt = DecimalFormat("#,##0.000")
private val daily4Fmt = DecimalFormat("#,##0.0000")

/** 金额：68、1,234.50 */
fun fmtMoney(v: Double): String =
    if (v == v.toLong().toDouble()) moneyIntFmt.format(v)
    else money2Fmt.format(v)

/** 每日成本：小额保留更多小数，方便看摊销变化。 */
fun fmtDaily(v: Double): String = when {
    v >= 1 -> money2Fmt.format(v)
    v >= 0.1 -> daily3Fmt.format(v)
    else -> daily4Fmt.format(v)
}
