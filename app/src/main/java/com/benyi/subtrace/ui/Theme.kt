package com.benyi.subtrace.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Material You 动态色：Android 12+ 取系统壁纸色；
 * 低版本用一套调好的青绿种子色回退。深色模式一等公民。
 */
@Composable
fun SubscriptionTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(
            primary = Color(0xFF5EEAD4),
            onPrimary = Color(0xFF04211D),
            primaryContainer = Color(0xFF134E4A),
            onPrimaryContainer = Color(0xFFCCFBF1),
            secondary = Color(0xFF99F6E4),
            tertiary = Color(0xFFFCD34D),
            background = Color(0xFF0C1210),
            surface = Color(0xFF111816),
            surfaceVariant = Color(0xFF1E2A27),
            onSurface = Color(0xFFE6F0ED),
            onSurfaceVariant = Color(0xFF9DB4AE),
            outline = Color(0xFF3A4A46),
            outlineVariant = Color(0xFF27332F)
        )
        else -> lightColorScheme(
            primary = Color(0xFF0F766E),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFCCFBF1),
            onPrimaryContainer = Color(0xFF134E4A),
            secondary = Color(0xFF0E7490),
            tertiary = Color(0xFFB45309),
            background = Color(0xFFF7FAF9),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFE3EDEA),
            onSurface = Color(0xFF14201D),
            onSurfaceVariant = Color(0xFF4E615C),
            outline = Color(0xFF8AA39C),
            outlineVariant = Color(0xFFD3E0DC)
        )
    }

    val shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(32.dp)
    )

    // 数字等宽 tabular，避免计数/金额跳动时宽度抖动
    fun TextStyle.tnum() = copy(fontFeatureSettings = "tnum")
    val base = Typography()
    val typography = Typography(
        displayLarge = base.displayLarge.tnum(),
        displayMedium = base.displayMedium.tnum(),
        displaySmall = base.displaySmall.tnum(),
        headlineLarge = base.headlineLarge.tnum(),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold).tnum(),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold).tnum(),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold).tnum(),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold).tnum(),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold).tnum(),
        bodyLarge = base.bodyLarge.tnum(),
        bodyMedium = base.bodyMedium.tnum(),
        bodySmall = base.bodySmall.tnum(),
        labelLarge = base.labelLarge.tnum(),
        labelMedium = base.labelMedium.tnum(),
        labelSmall = base.labelSmall.tnum()
    )

    MaterialTheme(
        colorScheme = scheme,
        shapes = shapes,
        typography = typography,
        content = content
    )
}

// ── 品牌化视觉体系（Clerio 风格，固定品牌色板，不随壁纸漂移）─────────────

/**
 * 品牌色板：从参考图（Clerio）取色的固定色。
 * 浅色 = 清透浅蓝紫渐变画布 + 纯白卡 + 深藏蓝墨字；
 * 深色 = 深藏蓝夜空画布 + 深蓝卡 + 亮字。
 * 壁纸动态色只保留给 M3 控件（TextField/Dialog），主界面全部走这里的固定色。
 */
object Brand {
    // 画布
    val canvasTopLight = Color(0xFFE1E8F8)
    val canvasMidLight = Color(0xFFD3DFF5)
    val canvasBottomLight = Color(0xFFC7D7F1)
    val canvasTopDark = Color(0xFF121C33)
    val canvasBottomDark = Color(0xFF0A1020)

    // 卡片与文字
    val cardLight = Color(0xFFFFFFFF)
    val cardDark = Color(0xFF18233E)
    val inkLight = Color(0xFF1D2C4E)   // 深藏蓝墨（标题/大数字）
    val inkDark = Color(0xFFE9EEFB)
    val subLight = Color(0xFF6B7C9E)   // 次级文字（浅灰蓝）
    val subDark = Color(0xFF93A2C4)

    // 强调与点缀
    val accent = Color(0xFF3D66D6)     // 强调蓝（数字/进度/选中态）
    val accentSoft = Color(0xFFE5EDFB) // 浅蓝 chip 底
    val dockDark = Color(0xFF1C2542)   // 深色 dock 底栏
    val dockLightOnDark = Color(0xFFF2F5FC)
}

/** 全局卡片圆角：白色悬浮大圆角卡片。 */
val CardShape = RoundedCornerShape(26.dp)

/** 画布背景：浅蓝紫渐变 + 顶部柔光斑（参考图的天空感）；深色为深藏蓝夜空。 */
@Composable
fun CanvasBackground(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val vertical = if (dark) {
        listOf(Brand.canvasTopDark, Brand.canvasBottomDark)
    } else {
        listOf(Brand.canvasTopLight, Brand.canvasMidLight, Brand.canvasBottomLight)
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(vertical))
    ) {
        if (!dark) {
            // 左上柔光斑 + 右下冷光斑，制造参考图的通透感
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFFFBFDFF), Color.Transparent),
                            center = Offset(120f, 80f),
                            radius = 900f
                        )
                    )
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFFC9E2F6).copy(alpha = 0.75f), Color.Transparent),
                            center = Offset(1000f, 1900f),
                            radius = 950f
                        )
                    )
            )
        }
        content()
    }
}

/** 悬浮卡片配色：固定品牌卡色（浅色纯白 / 深色深蓝），配 6dp 柔和阴影。 */
@Composable
fun softCardColors(container: Color = if (isSystemInDarkTheme()) Brand.cardDark else Brand.cardLight) =
    CardDefaults.cardColors(containerColor = container)

@Composable
fun softCardElevation() = CardDefaults.cardElevation(defaultElevation = 6.dp)

/** 主文字/标题色（固定品牌墨色）。 */
@Composable
fun brandInk() = if (isSystemInDarkTheme()) Brand.inkDark else Brand.inkLight

/** 次级文字色（固定浅灰蓝）。 */
@Composable
fun brandSub() = if (isSystemInDarkTheme()) Brand.subDark else Brand.subLight

/** 分类点缀色（图表/日历圆点/堆叠柱），按分类名稳定哈希取色。 */
val CategoryPalette = listOf(
    Color(0xFF34A853), // 绿
    Color(0xFF4285F4), // 蓝
    Color(0xFFF9AB00), // 琥珀
    Color(0xFFEA4335), // 红
    Color(0xFF9B72F2), // 紫
    Color(0xFF14B8A6), // 青
    Color(0xFFEC4899)  // 粉
)

fun categoryColorOf(category: String): Color =
    CategoryPalette[(category.hashCode() and Int.MAX_VALUE) % CategoryPalette.size]
