package com.hippo.ehviewer.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

private data class PixelSprite(
    val grid: List<String>,
    val palette: Map<Char, Color>,
)

/**
 * 纯矢量 8-bit 像素精灵绘制器：零位图膨胀、任意 DPI 刀锋锐利。
 */
@Composable
fun FestivalPixelIcon(
    festival: FestivalId,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    val sprite = remember(festival) { spriteFor(festival) }
    Canvas(modifier = modifier.size(size)) {
        val rows = sprite.grid.size
        val cols = sprite.grid.firstOrNull()?.length ?: return@Canvas
        val cellW = this.size.width / cols
        val cellH = this.size.height / rows
        // 像素格略微重叠 0.35px 消除抗锯齿缝隙
        val drawW = cellW + 0.35f
        val drawH = cellH + 0.35f
        sprite.grid.forEachIndexed { r, row ->
            row.forEachIndexed { c, ch ->
                val color = sprite.palette[ch] ?: return@forEachIndexed
                drawRect(
                    color = color,
                    topLeft = Offset(c * cellW, r * cellH),
                    size = Size(drawW, drawH),
                )
            }
        }
    }
}

/**
 * 像素风节日小挂件徽章（复古硬边描边 + 8-bit 点阵图标 + 节日名）。
 */
@Composable
fun FestivalPixelBadge(
    festival: FestivalId,
    modifier: Modifier = Modifier,
) {
    val spec = remember(festival) { FestivalSkins.specOf(festival) }
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            FestivalPixelIcon(festival = festival, size = 16.dp)
            Text(
                text = stringResource(id = spec.nameRes),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
            )
        }
    }
}

private data class PixelParticleSeed(
    val xFraction: Float,
    val phase: Float,
    val speed: Float,
    val sizeDp: Float,
    val swayAmplitudeDp: Float,
    val colorIndex: Int,
    val kind: Int,
)

/**
 * 进阶动感像素飘落粒子层：
 * - 仅在非阅读器主界面上层轻量绘制，完全不拦截任何点击/滑动手势；
 * - 14 颗低透明像素方块/十字星/像素心/雪花缓慢飘落，氛围感拉满且不遮挡文字与封面。
 */
@Composable
fun FestivalPixelParticlesOverlay(
    festival: FestivalId?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (festival == null || !enabled) return

    val spec = remember(festival) { FestivalSkins.specOf(festival) }
    val seeds = remember(festival) {
        val baseSeed = festival.ordinal * 31 + 17
        List(14) { i ->
            val h1 = ((i * 73 + baseSeed * 19) % 100) / 100f
            val h2 = ((i * 41 + baseSeed * 11) % 100) / 100f
            val speed = 0.75f + ((i * 29 + baseSeed) % 5) * 0.14f
            val sizeDp = 4.5f + ((i + baseSeed) % 3) * 2f
            val swayDp = 8f + ((i * 7 + baseSeed) % 4) * 5f
            PixelParticleSeed(
                xFraction = (0.04f + h1 * 0.92f).coerceIn(0.03f, 0.97f),
                phase = h2,
                speed = speed,
                sizeDp = sizeDp,
                swayAmplitudeDp = swayDp,
                colorIndex = i % spec.particleColors.size,
                kind = (i + festival.ordinal) % 3,
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "festival_pixel_particles")
    val clock by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pixel_clock",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas
        val colors = spec.particleColors

        seeds.forEach { p ->
            val rawProgress = (clock * p.speed + p.phase) % 1f
            val y = -24f + rawProgress * (height + 48f)
            val sway = sin((rawProgress * 2.0 * PI + p.phase * 6.0)).toFloat() * p.swayAmplitudeDp.dp.toPx()
            val pxSize = p.sizeDp.dp.toPx()
            // 像素网格对齐（2px 量化）让飘落更有 8-bit 复古质感
            val x = floor((p.xFraction * width + sway) / 2f) * 2f
            val quantizedY = floor(y / 2f) * 2f
            val edgeAlpha = when {
                rawProgress < 0.08f -> rawProgress / 0.08f
                rawProgress > 0.88f -> (1f - rawProgress) / 0.12f
                else -> 1f
            }
            val color = colors[p.colorIndex].copy(alpha = 0.42f * edgeAlpha.coerceIn(0f, 1f))
            when (festival) {
                FestivalId.CHRISTMAS, FestivalId.NEW_YEAR, FestivalId.QIXI -> {
                    // 像素十字星 / 雪花
                    if (p.kind == 0) {
                        val unit = pxSize * 0.45f
                        drawRect(color, Offset(x, quantizedY - unit), Size(unit, unit * 3f))
                        drawRect(color, Offset(x - unit, quantizedY), Size(unit * 3f, unit))
                    } else {
                        drawRect(color, Offset(x, quantizedY), Size(pxSize, pxSize))
                    }
                }
                FestivalId.VALENTINES_DAY -> {
                    // 迷你像素爱心
                    val u = pxSize * 0.4f
                    drawRect(color, Offset(x, quantizedY), Size(u, u))
                    drawRect(color, Offset(x + u * 2f, quantizedY), Size(u, u))
                    drawRect(color, Offset(x, quantizedY + u), Size(u * 3f, u))
                    drawRect(color, Offset(x + u, quantizedY + u * 2f), Size(u, u))
                }
                FestivalId.QINGMING -> {
                    // 像素斜细雨 / 嫩叶方块
                    if (p.kind != 2) {
                        drawRect(color, Offset(x, quantizedY), Size(pxSize * 0.35f, pxSize * 1.9f))
                    } else {
                        drawRect(color, Offset(x, quantizedY), Size(pxSize, pxSize * 0.7f))
                    }
                }
                else -> {
                    // 像素灯笼点 / 金币块 / 南瓜星 / 艾叶方块
                    if (p.kind == 0) {
                        val unit = pxSize * 0.5f
                        drawRect(color, Offset(x, quantizedY), Size(unit * 2f, unit * 2f))
                        drawRect(color.copy(alpha = color.alpha * 0.7f), Offset(x + unit, quantizedY - unit), Size(unit, unit))
                    } else {
                        drawRect(color, Offset(x, quantizedY), Size(pxSize, pxSize))
                    }
                }
            }
        }
    }
}

private fun spriteFor(festival: FestivalId): PixelSprite = when (festival) {
    FestivalId.NEW_YEAR -> PixelSprite(
        // 像素烟花礼花
        grid = listOf(
            "....Y....",
            ".B..Y..P.",
            "..B.Y.P..",
            "...WYB...",
            "YYYWWYYYY",
            "...BYW...",
            "..P.Y.B..",
            ".P..Y..B.",
            "....Y....",
        ),
        palette = mapOf(
            'Y' to Color(0xFFFFD54F),
            'W' to Color(0xFFFFFFFF),
            'B' to Color(0xFF38BDF8),
            'P' to Color(0xFFFF6B9D),
        ),
    )
    FestivalId.SPRING_FESTIVAL -> PixelSprite(
        // 像素红金灯笼
        grid = listOf(
            "...GGG...",
            "..GGRGG..",
            ".RRYRYRR.",
            "RRRYRYRRR",
            "RRRYRYRRR",
            ".RRYRYRR.",
            "..GGGGG..",
            "...G.G...",
            "...Y.Y...",
        ),
        palette = mapOf(
            'R' to Color(0xFFE53935),
            'G' to Color(0xFFFFB300),
            'Y' to Color(0xFFFFE082),
        ),
    )
    FestivalId.LANTERN_FESTIVAL -> PixelSprite(
        // 像素元宵花灯碗
        grid = listOf(
            "....G....",
            "..OOOOO..",
            ".OYYOYYO.",
            ".OYYYYYO.",
            "..OOOOO..",
            "...GGG...",
            ".WWWWWWW.",
            "..WWWWW..",
            "...RRR...",
        ),
        palette = mapOf(
            'O' to Color(0xFFFF7043),
            'Y' to Color(0xFFFFE082),
            'G' to Color(0xFFFFB300),
            'W' to Color(0xFFFFF8E1),
            'R' to Color(0xFFD84315),
        ),
    )
    FestivalId.VALENTINES_DAY -> PixelSprite(
        // 像素双色爱心
        grid = listOf(
            ".........",
            ".PP...PP.",
            "PWPP.PPPP",
            "PWPPPPPPP",
            "PPPPPPPPP",
            ".PPPPPPP.",
            "..PPPPP..",
            "...PPP...",
            "....P....",
        ),
        palette = mapOf(
            'P' to Color(0xFFEC4899),
            'W' to Color(0xFFFFC1DC),
        ),
    )
    FestivalId.QINGMING -> PixelSprite(
        // 像素青绿嫩芽
        grid = listOf(
            "....B....",
            ".GG...GG.",
            "GLLG.GLLG",
            ".GGG.GGG.",
            "...G.G...",
            "....G....",
            "....G....",
            "..BBGBB..",
            ".........",
        ),
        palette = mapOf(
            'G' to Color(0xFF22C55E),
            'L' to Color(0xFF86EFAC),
            'B' to Color(0xFF38BDF8),
        ),
    )
    FestivalId.LABOR_DAY -> PixelSprite(
        // 像素向日葵勋章
        grid = listOf(
            "..Y.Y.Y..",
            ".YYBBBYY.",
            "YBBDDDBBY",
            ".BDDDDDB.",
            "YBBDDDBBY",
            ".YYBBBYY.",
            "..Y.G.Y..",
            "...GGG...",
            "....G....",
        ),
        palette = mapOf(
            'Y' to Color(0xFFFACC15),
            'B' to Color(0xFFF59E0B),
            'D' to Color(0xFF78350F),
            'G' to Color(0xFF22C55E),
        ),
    )
    FestivalId.DRAGON_BOAT -> PixelSprite(
        // 像素翡翠粽子
        grid = listOf(
            "....G....",
            "...GLG...",
            "..GLLLG..",
            ".GGRRRGG.",
            "GGLRGRLGG",
            "GGLRGRLGG",
            "GGGGGGGGG",
            ".GGGGGGG.",
            ".........",
        ),
        palette = mapOf(
            'G' to Color(0xFF10B981),
            'L' to Color(0xFF6EE7B7),
            'R' to Color(0xFFEF4444),
        ),
    )
    FestivalId.QIXI -> PixelSprite(
        // 像素星夜鹊桥双星
        grid = listOf(
            ".Y.......",
            "YYY....Y.",
            ".Y....YYY",
            ".......Y.",
            "...P.P...",
            "..PPPPP..",
            "...PPP...",
            "....P....",
            ".BBBBBBB.",
        ),
        palette = mapOf(
            'Y' to Color(0xFFFDE047),
            'P' to Color(0xFFF472B6),
            'B' to Color(0xFF818CF8),
        ),
    )
    FestivalId.MID_AUTUMN -> PixelSprite(
        // 像素满月玉兔
        grid = listOf(
            "..YYYYY..",
            ".YYYYYYY.",
            "YYYWYWWYY",
            "YYYWYWWYY",
            "YYYWWWWYY",
            "YYWWWWWYY",
            ".YYWWWYY.",
            "..YYYYY..",
            ".........",
        ),
        palette = mapOf(
            'Y' to Color(0xFFFBBF24),
            'W' to Color(0xFFFFFBEB),
        ),
    )
    FestivalId.NATIONAL_DAY -> PixelSprite(
        // 像素红底金五角星
        grid = listOf(
            "RRRRRRRRR",
            "RRRRG.RRR",
            "RRRGGRRRR",
            "RGGGGGGGR",
            "RRGGGGGRR",
            "RRGGRGGRR",
            "RGRRRGRRR",
            "RRRRRRRRR",
            "RRRRRRRRR",
        ),
        palette = mapOf(
            'R' to Color(0xFFDC2626),
            'G' to Color(0xFFFACC15),
        ),
    )
    FestivalId.HALLOWEEN -> PixelSprite(
        // 像素发光南瓜灯
        grid = listOf(
            "....G....",
            "...GG....",
            ".OOOOOOO.",
            "OOYOOOYOO",
            "OOOOOOOOO",
            "OOYOYOYOO",
            ".OYYYYYO.",
            "..OOOOO..",
            ".........",
        ),
        palette = mapOf(
            'G' to Color(0xFF4ADE80),
            'O' to Color(0xFFFF7A00),
            'Y' to Color(0xFFFEF08A),
        ),
    )
    FestivalId.CHRISTMAS -> PixelSprite(
        // 像素圣诞树
        grid = listOf(
            "....Y....",
            "...GGG...",
            "..GRGGG..",
            ".GGGGGYY.",
            "..GGGGG..",
            ".GGYGGGR.",
            "GGGGGGGGG",
            "...BBB...",
            "...BBB...",
        ),
        palette = mapOf(
            'Y' to Color(0xFFFACC15),
            'G' to Color(0xFF16A34A),
            'R' to Color(0xFFEF4444),
            'B' to Color(0xFF92400E),
        ),
    )
}
