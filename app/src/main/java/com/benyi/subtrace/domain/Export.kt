package com.benyi.subtrace.domain

import com.benyi.subtrace.data.Subscription
import java.time.LocalDate

/** 导出工具：CSV 明细行构建（纯逻辑，可单测）。 */
object Export {

    /**
     * 订阅×周期明细 CSV。每个周期一行；金额只写数字不带货币符号，
     * 与 App 内展示口径一致。UTF-8 编码由写文件方负责。
     */
    fun csv(subs: List<Subscription>, today: LocalDate): String {
        val header = listOf(
            "订阅名称", "分类", "状态", "周期类型", "金额", "开始日", "到期日",
            "试用", "每日成本", "订阅备注", "周期备注"
        )
        val rows = mutableListOf(header)
        for (sub in subs) {
            val status = Calc.status(sub, today)
            if (sub.periods.isEmpty()) {
                rows += listOf(sub.name, sub.category, status.label, "", "", "", "", "", "", sub.note, "")
            }
            for (p in sub.sortedPeriods) {
                val daily = when {
                    p.dailyCost != null -> fmtNum(p.dailyCost!!)
                    else -> Calc.displayDailyCost(sub, today)?.let { fmtNum(it) } ?: ""
                }
                rows += listOf(
                    sub.name,
                    sub.category,
                    status.label,
                    p.type.label,
                    p.amount?.let { fmtNum(it) } ?: "",
                    p.start.toString(),
                    p.expiry?.toString() ?: "",
                    if (p.isTrial) "是" else "",
                    daily,
                    sub.note,
                    p.note
                )
            }
        }
        return rows.joinToString("\r\n") { line -> line.joinToString(",") { csvField(it) } }
    }

    private fun fmtNum(v: Double): String =
        if (v == v.toLong().toDouble()) v.toLong().toString() else "%.2f".format(v)

    private fun csvField(raw: String): String {
        val s = raw.replace("\r\n", " ").replace("\r", " ").replace("\n", " ")
        return if (s.contains(',') || s.contains('"')) {
            "\"" + s.replace("\"", "\"\"") + "\""
        } else {
            s
        }
    }
}
