package com.benyi.subtrace.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.content.FileProvider
import com.benyi.subtrace.domain.PosterData
import com.benyi.subtrace.domain.PosterRow
import com.benyi.subtrace.domain.PosterTotals
import com.benyi.subtrace.icons.renderIconBitmap
import com.benyi.subtrace.icons.roundedCorners
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * 订阅海报：把全部/某段时间的订阅排成一张竖版分享图。
 * android.graphics 手绘（复用 renderIconBitmap 画图标），保存到相册 / 分享。
 */
object Poster {

    private const val W = 1080

    fun build(
        context: Context,
        rows: List<PosterRow>,
        totals: PosterTotals,
        rangeLabel: String,
        today: LocalDate,
        /** 输出宽度（px）：按设备屏宽生成，查看/分享时与手机完全等宽无黑边。 */
        targetWidthPx: Int = W
    ): Bitmap {
        val pad = 64f
        val gap = 24f
        val statCardH = 190f
        val rowH = 168f
        val shown = rows.take(PosterData.MAX_ROWS)
        val overflow = rows.size - shown.size
        val listH = shown.size * rowH + if (shown.isNotEmpty()) (shown.size - 1) * gap else 0f
        val overflowH = if (overflow > 0) 90f else 0f
        val H = (pad + 96f + 150f + 60f + 110f + statCardH * 2 + gap + 90f +
            70f + listH + overflowH + pad + 200f).toInt().coerceAtLeast(1600)

        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val ink = android.graphics.Color.rgb(0x1D, 0x2C, 0x4E)
        val sub = android.graphics.Color.rgb(0x6B, 0x7C, 0x9E)
        val accent = android.graphics.Color.rgb(0x3D, 0x66, 0xD6)
        val white = android.graphics.Color.WHITE

        // 背景渐变 + 光斑（与 App 画布同款气质）
        val bg = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, H.toFloat(),
                android.graphics.Color.rgb(0xE1, 0xE8, 0xF8),
                android.graphics.Color.rgb(0xC7, 0xD7, 0xF1),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), bg)
        val glow1 = Paint().apply {
            shader = RadialGradient(
                120f, 120f, 900f,
                android.graphics.Color.argb(220, 0xFB, 0xFD, 0xFF), 0,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), glow1)

        var y = pad

        // 标题区
        canvas.drawText("SubTrace · 订迹", pad, y + 36f, text(36f, sub, false))
        y += 60f
        canvas.drawText("我的订阅报告", pad, y + 62f, text(76f, ink, true))
        y += 88f
        canvas.drawText(rangeLabel, pad, y + 40f, text(44f, sub, false))
        y += 80f

        // 2×2 数字白卡
        val cardW = (W - pad * 2 - gap) / 2f
        val dailyText = totals.daily?.let { fmtDaily(it) } ?: "—"
        val stats = listOf(
            "订阅数" to "${totals.count} 个",
            "总花费" to fmtMoney(totals.total),
            "日均" to dailyText,
            "最长订阅" to "${totals.longestDays} 天"
        )
        stats.forEachIndexed { i, (label, value) ->
            val cx = pad + (i % 2) * (cardW + gap)
            val cy = y + (i / 2) * (statCardH + gap)
            drawWhiteCard(canvas, cx, cy, cardW, statCardH)
            canvas.drawText(label, cx + 40f, cy + 56f, text(34f, sub, false))
            canvas.drawText(value, cx + 40f, cy + 130f, text(58f, ink, true))
        }
        y += statCardH * 2 + gap + 50f

        // 清单区标题
        canvas.drawText("订阅清单", pad, y + 44f, text(44f, ink, true))
        y += 76f

        // 清单行
        shown.forEachIndexed { i, row ->
            val ry = y + i * (rowH + gap)
            drawWhiteCard(canvas, pad, ry, W - pad * 2, rowH)
            // 图标（圆角，与 App 内显示形态一致）
            val icon = roundedCorners(
                renderIconBitmap(context, row.sub.iconId, row.sub.name, row.sub.iconCustomPath, 96)
            )
            canvas.drawBitmap(icon, null, RectF(pad + 32f, ry + 36f, pad + 32f + 96f, ry + 36f + 96f), null)
            val textX = pad + 32f + 96f + 36f
            val amountPaint = textRight(52f, accent, true)
            val amountText = if (row.spent > 0.0) fmtMoney(row.spent) else "—"
            val amountW = amountPaint.measureText(amountText)
            // 副行可用宽度 = 行卡右缘 - 金额宽 - 间距；按像素截断而非字符数，保证「已订 X 天」显示完整
            val subLineMaxW = W - pad - 40f - amountW - 28f - textX
            val namePaint = text(46f, ink, true)
            val subPaint = text(34f, sub, false)
            canvas.drawText(
                clipToWidth(row.sub.name, namePaint, subLineMaxW),
                textX, ry + 66f, namePaint
            )
            canvas.drawText(
                clipToWidth("${row.sub.category} · ${fmtDateShort(row.firstStart)}起 · 已订 ${row.subscribedDays} 天", subPaint, subLineMaxW),
                textX, ry + 122f, subPaint
            )
            canvas.drawText(amountText, W - pad - 40f, ry + 96f, amountPaint)
        }
        y += listH

        // 溢出折叠
        if (overflow > 0) {
            canvas.drawText(
                "…等 $overflow 个订阅",
                pad, y + 50f, text(38f, sub, false)
            )
            y += 90f
        }
        if (totals.unknownAmountPeriods > 0) {
            canvas.drawText(
                "其中 ${totals.unknownAmountPeriods} 个周期金额未知，未计入花费",
                pad, y + 46f, text(32f, sub, false)
            )
            y += 70f
        }

        // footer
        val fy = H - 120f
        canvas.drawLine(pad, fy - 40f, W - pad, fy - 40f, line(sub, 0.35f))
        canvas.drawText(
            "生成于 ${fmtDateShort(today)} · SubTrace · 看清每一笔订阅",
            pad, fy + 16f, text(34f, sub, false)
        )
        // 等比缩放到设备屏宽：与手机完全适配，预览/查看无黑边
        return if (targetWidthPx > 0 && targetWidthPx != W) {
            val outH = (H.toLong() * targetWidthPx / W).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, targetWidthPx, outH, true)
        } else {
            bitmap
        }
    }

    private fun text(size: Float, color: Int, bold: Boolean): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            isFakeBoldText = bold
        }

    private fun textRight(size: Float, color: Int, bold: Boolean): Paint =
        text(size, color, bold).apply { textAlign = Paint.Align.RIGHT }

    private fun line(color: Int, alpha: Float): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = android.graphics.Color.argb((alpha * 255).toInt(), 0x6B, 0x7C, 0x9E)
            strokeWidth = 2f
        }

    private fun drawWhiteCard(canvas: Canvas, x: Float, y: Float, w: Float, h: Float) {
        val radius = 40f
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(20, 0x1D, 0x2C, 0x4E)
        }
        canvas.drawRoundRect(RectF(x + 6f, y + 8f, x + w + 6f, y + h + 8f), radius, radius, shadow)
        val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        canvas.drawRoundRect(RectF(x, y, x + w, y + h), radius, radius, card)
    }

    private fun clipText(s: String, max: Int): String =
        if (s.length <= max) s else s.take(max - 1) + "…"

    /** 按像素宽度截断：超宽时逐字删尾加省略号（中文等宽场景下近似）。 */
    private fun clipToWidth(s: String, paint: Paint, maxW: Float): String {
        if (paint.measureText(s) <= maxW) return s
        var t = s
        while (t.isNotEmpty() && paint.measureText("$t…") > maxW) {
            t = t.dropLast(1)
        }
        return "$t…"
    }

    /** 保存到系统相册（Pictures/SubTrace），返回可读提示。 */
    fun saveToGallery(context: Context, bitmap: Bitmap): String {
        val name = "SubTrace_poster_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SubTrace")
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return "保存失败"
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            "已保存到相册 Pictures/SubTrace"
        }.getOrElse { "保存失败：${it.message}" }
    }

    /** 分享海报（FileProvider + 系统分享面板）。 */
    fun share(context: Context, bitmap: Bitmap) {
        runCatching {
            val dir = File(context.cacheDir, "shares").apply { mkdirs() }
            val file = File(dir, "subtrace_poster_${System.currentTimeMillis()}.png")
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "分享订阅海报"))
        }.onFailure {
            Toast.makeText(context, "分享失败：${it.message}", Toast.LENGTH_SHORT).show()
        }
    }
}

/** 海报预览弹窗：范围选择 + 预览 + 保存/分享。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosterDialog(subs: List<com.benyi.subtrace.data.Subscription>, today: LocalDate, onDismiss: () -> Unit) {
    val context = LocalContext.current
    // 范围：0 全部 / 1 今年 / 2 近 12 个月 / 3 自定义
    var mode by remember { mutableStateOf(0) }
    var customFrom by remember { mutableStateOf<LocalDate?>(null) }
    var customTo by remember { mutableStateOf<LocalDate?>(null) }
    var picking by remember { mutableStateOf<Int?>(null) } // 0=起 1=止

    val earliest = remember(subs) {
        subs.flatMap { it.periods }.minOfOrNull { it.start } ?: today
    }
    val (from, to, label) = when (mode) {
        0 -> Triple(earliest, today, "全部订阅 · ${earliest.year}年${earliest.monthValue}月至今")
        1 -> Triple(LocalDate.of(today.year, 1, 1), today, "${today.year} 年度")
        2 -> Triple(today.minusMonths(11).withDayOfMonth(1), today, "近 12 个月 · ${today.year}年${today.monthValue}月前推一年")
        else -> {
            val f = customFrom ?: earliest
            val t = customTo ?: today
            Triple(f, t, "自定义 · ${f.year}年${f.monthValue}月${f.dayOfMonth}日 ~ ${t.year}年${t.monthValue}月${t.dayOfMonth}日")
        }
    }
    val rows = remember(subs, from, to, today) { PosterData.rangeRows(subs, from, to, today) }
    val totals = remember(rows, from, to) { PosterData.totals(rows, from, to) }
    // 按设备屏宽生成：分享/保存的图与手机等宽，无黑边
    val screenWidthPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp.toPx()
    }.toInt().coerceIn(720, 1440)
    val bitmap = remember(rows, totals, label, today, screenWidthPx) {
        Poster.build(context, rows, totals, label, today, screenWidthPx)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.94f)
                .clip(RoundedCornerShape(28.dp))
                .background(if (isSystemInDarkTheme()) Brand.cardDark else Brand.cardLight)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "订阅海报",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = brandInk(),
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
            Spacer(Modifier.height(6.dp))
            // 范围 chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("全部", "今年", "近 12 个月", "自定义").forEachIndexed { i, label ->
                    val sel = mode == i
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (sel) Brand.accent else Brand.accentSoft,
                        modifier = Modifier.clickable { mode = i }
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (sel) Color.White else Brand.accent,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            if (mode == 3) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Brand.accentSoft,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { picking = 0 }
                    ) {
                        Text(
                            "起 " + (customFrom?.let { fmtDateShort(it) } ?: "选择"),
                            style = MaterialTheme.typography.labelLarge,
                            color = Brand.accent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Brand.accentSoft,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { picking = 1 }
                    ) {
                        Text(
                            "止 " + (customTo?.let { fmtDateShort(it) } ?: "选择"),
                            style = MaterialTheme.typography.labelLarge,
                            color = Brand.accent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            // 预览可上下滚动，看完整海报
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .verticalScroll(rememberScrollState())
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "订阅海报预览",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brand.accentSoft)
                        .clickable {
                            Toast.makeText(context, Poster.saveToGallery(context, bitmap), Toast.LENGTH_SHORT).show()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("保存到相册", color = Brand.accent, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brand.dockDark)
                        .clickable { Poster.share(context, bitmap) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("分享", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    // 自定义起止日期选择
    picking?.let { which ->
        val initial = (if (which == 0) from else to)
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val d = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        if (which == 0) customFrom = d else customTo = d
                    }
                    picking = null
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { picking = null }) { Text("取消") }
            }
        ) {
            androidx.compose.material3.DatePicker(state = state)
        }
    }
}
