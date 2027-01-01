package com.benyi.subtrace.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

private fun parseHex(hex: String): Int =
    android.graphics.Color.parseColor("#" + hex.removePrefix("#"))

private fun luminance(colorInt: Int): Double {
    val r = android.graphics.Color.red(colorInt) / 255.0
    val g = android.graphics.Color.green(colorInt) / 255.0
    val b = android.graphics.Color.blue(colorInt) / 255.0
    return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

/** 品牌色底上的图形颜色：浅色底用深色图形，其余用白色。 */
private fun glyphColorInt(icon: BrandIcon): Int {
    icon.fallbackFg?.let { return parseHex(it) }
    return if (luminance(parseHex(icon.hex)) > 0.72) 0xFF1A1A1A.toInt() else 0xFFFFFFFF.toInt()
}

private val letterPalette = listOf(
    0xFF0F766E, 0xFF2563EB, 0xFF7C3AED, 0xFFDB2777,
    0xFFEA580C, 0xFF0891B2, 0xFF65A30D, 0xFF475569
).map { it.toInt() }

fun letterColorInt(name: String): Int =
    letterPalette[(name.hashCode() and Int.MAX_VALUE) % letterPalette.size]

// 图标 Bitmap 只解码一次并缓存（assets 与自定义文件），避免列表滚动/重组时重复解码。
private val assetBitmapCache = mutableMapOf<String, Bitmap?>()
private val fileBitmapCache = mutableMapOf<String, Bitmap?>()
private val dominantColorCache = mutableMapOf<String, Int?>()

fun loadAssetBitmap(context: Context, file: String): Bitmap? =
    assetBitmapCache.getOrPut(file) {
        runCatching {
            context.assets.open("appicons/$file").use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }

// 自定义图片（相册）解码上限：图标显示最大 72dp，512px 足够 3x 屏，避免整图驻留内存
private const val MAX_ICON_SIDE = 512

fun loadFileBitmap(path: String): Bitmap? =
    fileBitmapCache.getOrPut(path) {
        runCatching {
            val file = File(path)
            if (!file.exists()) return@runCatching null
            // 相册图可能 12MP+，先探尺寸再按 inSampleSize 下采样解码
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxSide / (sample * 2) >= MAX_ICON_SIDE) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

private fun dominantColorInt(bitmap: Bitmap): Int? {
    val small = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
    // 批量取像素：逐 getPixel 每次都是 JNI 调用，是列表首滚卡顿的主因之一
    val pixels = IntArray(24 * 24)
    small.getPixels(pixels, 0, 24, 0, 0, 24, 24)
    var rSum = 0.0; var gSum = 0.0; var bSum = 0.0; var wSum = 0.0
    val hsv = FloatArray(3)
    for (px in pixels) {
        if (android.graphics.Color.alpha(px) < 200) continue
        android.graphics.Color.colorToHSV(px, hsv)
        if (hsv[1] < 0.22f || hsv[2] < 0.12f || hsv[2] > 0.98f) continue
        val w = hsv[1].toDouble()
        rSum += android.graphics.Color.red(px) * w
        gSum += android.graphics.Color.green(px) * w
        bSum += android.graphics.Color.blue(px) * w
        wSum += w
    }
    if (wSum <= 0.0) return null
    return android.graphics.Color.rgb(
        (rSum / wSum).toInt(), (gSum / wSum).toInt(), (bSum / wSum).toInt()
    )
}

/**
 * 订阅图标主色（卡片品牌色调）：真实图标/自定义图取像素主色，
 * 品牌图形取品牌色，兜底取首字块色。结果缓存，只算一次。
 */
fun iconDominantColor(
    context: Context,
    iconId: String?,
    name: String,
    customPath: String?
): Color? {
    val key = customPath ?: iconId ?: "name:$name"
    val cached = dominantColorCache[key]
    if (cached != null || dominantColorCache.containsKey(key)) {
        return cached?.let { Color(it) }
    }
    val bitmap = when {
        customPath != null -> loadFileBitmap(customPath)
        iconId != null && !iconId.startsWith("brand:") ->
            AppIcons.byId(iconId)?.let { loadAssetBitmap(context, it.file) }
        iconId == null ->
            AppIcons.match(name)?.let { loadAssetBitmap(context, it.file) }
        else -> null
    }
    val result: Int? = when {
        bitmap != null -> dominantColorInt(bitmap)
        else -> {
            val rawId = iconId?.removePrefix("brand:")
            val brand = BrandIcons.byId(rawId)
                ?: if (iconId == null) BrandIcons.match(name) else null
            if (brand != null) parseHex(brand.hex) else letterColorInt(name)
        }
    }
    dominantColorCache[key] = result
    return result?.let { Color(it) }
}

/**
 * 订阅图标，优先级：
 * 相册自定义图片 > App Store 真实图标（assets）> Simple Icons 品牌图形
 * > 按名称自动匹配真实图标/品牌图形 > 名称首字块。
 * 真实图标按 App Store 原图样式圆角裁切显示。
 */
@Composable
fun SubscriptionIconView(
    iconId: String?,
    name: String,
    customPath: String?,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val corner = size * 0.28f
    val shape = RoundedCornerShape(corner)

    val customBitmap = remember(customPath) {
        customPath?.let { loadFileBitmap(it) }
    }
    val appEntry = remember(iconId, name) {
        if (iconId != null && iconId.startsWith("brand:")) null
        else AppIcons.byId(iconId) ?: if (iconId == null) AppIcons.match(name) else null
    }
    val appBitmap = remember(appEntry?.file) {
        appEntry?.let { loadAssetBitmap(context, it.file) }
    }
    val brand = remember(iconId, name) {
        val rawId = iconId?.removePrefix("brand:")
        BrandIcons.byId(rawId) ?: if (iconId == null) BrandIcons.match(name) else null
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                when {
                    customBitmap != null || appBitmap != null -> Color.Transparent
                    brand != null -> Color(parseHex(brand.hex))
                    else -> Color(letterColorInt(name))
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            customBitmap != null -> Image(
                bitmap = customBitmap.asImageBitmap(),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            appBitmap != null -> Image(
                bitmap = appBitmap.asImageBitmap(),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            brand?.path != null -> {
                val glyph = Color(glyphColorInt(brand))
                val path = remember(brand.id) {
                    runCatching { PathParser().parsePathString(brand.path).toPath() }.getOrNull()
                }
                if (path != null) {
                    ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                        val pad = this.size.minDimension * 0.21f
                        val scaleFactor = (this.size.minDimension - pad * 2) / 24f
                        translate(pad, pad) {
                            scale(scaleFactor, scaleFactor, pivot = Offset.Zero) {
                                drawPath(path = path, color = glyph)
                            }
                        }
                    }
                } else {
                    FallbackText(brand.fallbackText ?: name.take(1), glyph, size)
                }
            }
            brand != null -> FallbackText(
                brand.fallbackText ?: name.take(1),
                Color(glyphColorInt(brand)),
                size
            )
            else -> FallbackText(name.trim().take(1).ifEmpty { "订" }, Color.White, size)
        }
    }
}

/** 图标选择器里展示单个品牌图形（Simple Icons 兜底区）。 */
@Composable
fun BrandIconView(
    icon: BrandIcon,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier
) {
    SubscriptionIconView(
        iconId = icon.id,
        name = icon.name,
        customPath = null,
        size = size,
        modifier = modifier
    )
}

@Composable
private fun FallbackText(text: String, color: Color, size: Dp) {
    val fontSize = when {
        text.length <= 1 -> size.value * 0.46f
        text.length == 2 -> size.value * 0.38f
        text.length == 3 -> size.value * 0.30f
        else -> size.value * 0.24f
    }
    Text(
        text = text,
        color = color,
        fontSize = fontSize.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1
    )
}

/** 通知大图标：优先真实 App 图标，其次品牌图形/字块。 */
fun renderIconBitmap(
    context: Context,
    iconId: String?,
    name: String,
    customPath: String?,
    sizePx: Int = 192
): Bitmap {
    if (customPath != null) {
        runCatching {
            val src = BitmapFactory.decodeFile(customPath)
            if (src != null) return centerCropScale(src, sizePx)
        }
    }
    val appEntry = if (iconId != null && iconId.startsWith("brand:")) null
        else AppIcons.byId(iconId) ?: if (iconId == null) AppIcons.match(name) else null
    if (appEntry != null) {
        loadAssetBitmap(context, appEntry.file)?.let { return centerCropScale(it, sizePx) }
    }
    val icon = BrandIcons.byId(iconId?.removePrefix("brand:"))
        ?: if (iconId == null) BrandIcons.match(name) else null

    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (icon != null) parseHex(icon.hex) else letterColorInt(name)
    }
    val radius = sizePx * 0.28f
    canvas.drawRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), radius, radius, bgPaint)

    val glyphInt = if (icon != null) glyphColorInt(icon) else 0xFFFFFFFF.toInt()
    val pathData = icon?.path
    if (pathData != null) {
        val composePath = runCatching { PathParser().parsePathString(pathData).toPath() }.getOrNull()
        if (composePath != null) {
            val pad = sizePx * 0.21f
            val scaleFactor = (sizePx - pad * 2) / 24f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = glyphInt
                style = Paint.Style.FILL
            }
            canvas.save()
            canvas.translate(pad, pad)
            canvas.scale(scaleFactor, scaleFactor)
            canvas.drawPath(composePath.asAndroidPath(), paint)
            canvas.restore()
            return bitmap
        }
    }
    val text = icon?.fallbackText ?: name.trim().take(1).ifEmpty { "订" }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = glyphInt
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        textSize = sizePx * when {
            text.length <= 1 -> 0.46f
            text.length == 2 -> 0.38f
            text.length == 3 -> 0.30f
            else -> 0.24f
        }
    }
    val metrics = textPaint.fontMetrics
    val y = sizePx / 2f - (metrics.ascent + metrics.descent) / 2f
    canvas.drawText(text, sizePx / 2f, y, textPaint)
    return bitmap
}

private fun centerCropScale(src: Bitmap, sizePx: Int): Bitmap {
    val side = minOf(src.width, src.height)
    val cropped = Bitmap.createBitmap(
        src, (src.width - side) / 2, (src.height - side) / 2, side, side
    )
    return Bitmap.createScaledBitmap(cropped, sizePx, sizePx, true)
}

/** 位图圆角裁切（App 内图标显示为圆角，海报等手绘场景需要同样形态）。 */
fun roundedCorners(src: Bitmap, radiusRatio: Float = 0.28f): Bitmap {
    val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }
    val r = src.width * radiusRatio
    c.drawRoundRect(RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()), r, r, paint)
    return out
}
