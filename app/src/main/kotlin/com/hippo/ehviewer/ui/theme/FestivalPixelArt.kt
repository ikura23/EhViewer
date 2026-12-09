package com.hippo.ehviewer.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

private data class PixelSprite(
    val grid: List<String>,
    val palette: Map<Char, Color>,
)

/**
 * 纯矢量 8-bit 像素精灵绘制器（用于徽章与皮肤选择器预览）：任意 DPI 刀锋锐利。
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

private fun spriteFor(festival: FestivalId): PixelSprite = when (festival) {
    FestivalId.SPRING_EQUINOX -> PixelSprite(
        // 像素垂柳绿树
        grid = listOf(
            "..GGGGG..",
            ".GLLGLLG.",
            "GLGGLGGLG",
            "G.GBBBG.G",
            "G..GBG..G",
            "L..GBG..L",
            "...GBG...",
            "..EEBEE..",
            ".EEEEEEE.",
        ),
        palette = mapOf(
            'G' to Color(0xFF2E9E47),
            'L' to Color(0xFF7CE88C),
            'B' to Color(0xFF8D5B3A),
            'E' to Color(0xFF4CAF50),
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
        // 像素孔明灯
        grid = listOf(
            "..OOOOO..",
            ".OOYYYOO.",
            "OOYYWYYOO",
            "OOYYWYYOO",
            ".OOYYYOO.",
            "..OYYYO..",
            "...OGG...",
            "....Y....",
            ".........",
        ),
        palette = mapOf(
            'O' to Color(0xFFFF7043),
            'Y' to Color(0xFFFFD54F),
            'W' to Color(0xFFFFF9C4),
            'G' to Color(0xFFBF360C),
        ),
    )
    FestivalId.SAKURA_VALENTINE -> PixelSprite(
        // 像素樱花
        grid = listOf(
            "...PP....",
            "..PWWP...",
            ".PPWWPP..",
            "PPWYYWPP.",
            ".PPWWPP..",
            "..PWWP...",
            "...PP..P.",
            "......PP.",
            ".........",
        ),
        palette = mapOf(
            'P' to Color(0xFFF472B6),
            'W' to Color(0xFFFCE7F3),
            'Y' to Color(0xFFFDE047),
        ),
    )
    FestivalId.SUMMER_DRAGON_BOAT -> PixelSprite(
        // 像素荷花与碧叶
        grid = listOf(
            "....P....",
            "...PPP...",
            "..PWWWP..",
            ".PPWWWPP.",
            "..PPPPP..",
            ".GGGLGGG.",
            "GGGGGGGGG",
            ".BBBBBBB.",
            ".........",
        ),
        palette = mapOf(
            'P' to Color(0xFFF472B6),
            'W' to Color(0xFFFDF2F8),
            'G' to Color(0xFF10B981),
            'L' to Color(0xFF6EE7B7),
            'B' to Color(0xFF38BDF8),
        ),
    )
    FestivalId.QIXI -> PixelSprite(
        // 像素星河流星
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
    FestivalId.LATE_AUTUMN -> PixelSprite(
        // 像素红枫叶
        grid = listOf(
            "....R....",
            "...RRR...",
            ".R.ROR.R.",
            "RRROOORRR",
            ".RROOORR.",
            "..ROOOR..",
            "...RRR...",
            "....B....",
            "....B....",
        ),
        palette = mapOf(
            'R' to Color(0xFFDC2626),
            'O' to Color(0xFFF97316),
            'B' to Color(0xFF78350F),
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
    FestivalId.CHRISTMAS_WINTER -> PixelSprite(
        // 像素圣诞雪松
        grid = listOf(
            "....Y....",
            "...GWG...",
            "..GRGGG..",
            ".GGWGGYY.",
            "..GGGGG..",
            ".GGYGGGR.",
            "GWGWGWGWG",
            "...BBB...",
            "...BBB...",
        ),
        palette = mapOf(
            'Y' to Color(0xFFFACC15),
            'W' to Color(0xFFE0F2FE),
            'G' to Color(0xFF16A34A),
            'R' to Color(0xFFEF4444),
            'B' to Color(0xFF92400E),
        ),
    )
}
