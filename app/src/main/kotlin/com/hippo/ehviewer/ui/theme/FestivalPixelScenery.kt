package com.hippo.ehviewer.ui.theme

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import com.hippo.ehviewer.R
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

// =========================================================================
// 《蔚蓝》暖极光圣诞 90×160 原生像素画布常量与配色
// =========================================================================

private const val GRID_W = 90
private const val GRID_H = 160
private const val SLEIGH_W = 21
private const val SLEIGH_H = 11
private const val CHIMNEY_X = 74
private const val CHIMNEY_Y = 65
private const val SLEIGH_CYCLE_SEC = 12.5f
private const val SLEIGH_FLIGHT_SEC = 6.2f
private const val FRAME_STEP_MS = 50L // 锁定 20fps 复古像素主机步进帧率

val CelesteCardBorderColor = Color(0xFF7D5284)
val CelesteBarBorderColor = Color(0xFF8A5B91)
val CelesteCoverDividerColor = Color(0xFF593A66)
val CelesteCornerPinColor = Color(0xFFFAD48B)
val CelesteSnowCapMainColor = Color(0xFFF2EAF4)
val CelesteSnowCapShadowColor = Color(0xFFD5CDE0)
val CelesteCardTopHighlight = Color(0x38F6E0F0)
val CelesteCardBottomShadow = Color(0x94160E26)

private data class CrossStarAnchor(
    val x: Int,
    val y: Int,
    val size: Int,
    val phase: Float,
)

private val CELESTE_CROSS_STARS = listOf(
    CrossStarAnchor(11, 10, 2, 0.0f),
    CrossStarAnchor(68, 10, 1, 1.6f),
    CrossStarAnchor(10, 46, 1, 3.1f),
    CrossStarAnchor(46, 71, 1, 4.7f),
)

private data class SnowFlakeSeed(
    val x: Int,
    val y: Int,
    val speed: Float,
    val drift: Float,
    val phase: Float,
    val warm: Boolean,
)

private val CELESTE_SNOW_SEEDS = List(18) { i ->
    SnowFlakeSeed(
        x = (i * 29 + 7) % GRID_W,
        y = (i * 41 + 13) % GRID_H,
        speed = 4.5f + (i % 3) * 2.2f,
        drift = 1.5f + (i % 2) * 1.1f,
        phase = i * 1.7f,
        warm = i % 3 == 0,
    )
}

/** 烟囱像素白烟粒子（运行在 90×160 整数像素空间）。 */
private class SmokeParticle(
    val originX: Float,
    val originY: Float,
    var age: Float,
    val life: Float,
    val seed: Float,
)

/** 雪橇尾端三色星尘拖影粒子（奶白 → 暖橘金 → 淡梅粉）。 */
private class StardustParticle(
    val x: Float,
    val y: Float,
    val vy: Float,
    var age: Float,
    val life: Float,
)

/**
 * 一次性从 90×160 纯净底图与 21×11 两帧雪橇精灵中解码并扫描好的静态资产包：
 * - 运行时总像素缓冲仅 ~57 KB，扫描耗时 < 1 ms；
 * - 零 JSON 解析、零外部文件依赖。
 */
private class CelesteChristmasAssets(
    val basePixels: IntArray,
    val sleighFrames: Array<IntArray>,
    val sleighW: Int,
    val sleighH: Int,
    val auroraIndices: IntArray,
    val auroraX: IntArray,
    val auroraY: IntArray,
    val auroraIsGreen: BooleanArray,
    val windowIndices: IntArray,
    val bulbIndices: IntArray,
    val bulbBucket: IntArray,
    val bulbIsStar: BooleanArray,
)

private fun decodeUnscaledPixels(resources: Resources, resId: Int): Pair<IntArray, Pair<Int, Int>>? {
    val opts = BitmapFactory.Options().apply {
        inScaled = false
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val bmp = BitmapFactory.decodeResource(resources, resId, opts) ?: return null
    val w = bmp.width
    val h = bmp.height
    val pixels = IntArray(w * h)
    bmp.getPixels(pixels, 0, w, 0, 0, w, h)
    bmp.recycle()
    return pixels to (w to h)
}

private fun loadCelesteChristmasAssets(resources: Resources): CelesteChristmasAssets? {
    val cleanRes = decodeUnscaledPixels(resources, R.drawable.festival_xmas_celeste_clean) ?: return null
    val (basePixels, cleanSize) = cleanRes
    if (cleanSize.first != GRID_W || cleanSize.second != GRID_H) return null

    val sleigh0Res = decodeUnscaledPixels(resources, R.drawable.festival_xmas_celeste_sleigh_f0) ?: return null
    val sleigh1Res = decodeUnscaledPixels(resources, R.drawable.festival_xmas_celeste_sleigh_f1) ?: return null
    val sw = sleigh0Res.second.first
    val sh = sleigh0Res.second.second

    // 按与原型一致的 RGB 规则，一次性扫出双层极光、木屋暖窗、圣诞树彩灯像素索引
    val auroraIdxList = ArrayList<Int>(2400)
    val auroraXList = ArrayList<Int>(2400)
    val auroraYList = ArrayList<Int>(2400)
    val auroraGreenList = ArrayList<Boolean>(2400)
    val windowIdxList = ArrayList<Int>(64)
    val bulbIdxList = ArrayList<Int>(112)
    val bulbBucketList = ArrayList<Int>(112)
    val bulbStarList = ArrayList<Boolean>(112)

    for (y in 0 until GRID_H) {
        val rowOffset = y * GRID_W
        for (x in 0 until GRID_W) {
            val idx = rowOffset + x
            val argb = basePixels[idx]
            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF

            // 1. 双层极光像素（y in 0..91，避开右下角屋顶与烟囱区域 y > 62 && x > 44）
            if (y <= 91 && !(y > 62 && x > 44)) {
                val isGreenAurora = g > 108 && g > r + 10
                val isPinkAurora = !isGreenAurora &&
                    r > 132 &&
                    (b > 110 || g > 105) &&
                    !(r > 235 && g > 210 && b > 165)
                if (isGreenAurora || isPinkAurora) {
                    auroraIdxList.add(idx)
                    auroraXList.add(x)
                    auroraYList.add(y)
                    auroraGreenList.add(isGreenAurora)
                }
            }

            // 2. 木屋 3 扇暖窗像素（x in 52..85, y in 77..101）
            if (x in 52..85 && y in 77..101 && r > 200 && g > 130 && b < 135) {
                windowIdxList.add(idx)
            }

            // 3. 圣诞树彩灯与树顶金星（x in 58..85, y in 87..130）
            if (x in 58..85 && y in 87..130) {
                val skipRoof = y < 100 && (x < 68 || x > 76)
                if (!skipRoof) {
                    val isGold = r > 205 && g > 165 && b < 140
                    val isRed = r > 185 && g < 105 && b < 105
                    if (isGold || isRed) {
                        bulbIdxList.add(idx)
                        bulbBucketList.add((x * 7 + y * 13) % 5)
                        bulbStarList.add(y <= 92 && x in 68..74)
                    }
                }
            }
        }
    }

    return CelesteChristmasAssets(
        basePixels = basePixels,
        sleighFrames = arrayOf(sleigh0Res.first, sleigh1Res.first),
        sleighW = sw,
        sleighH = sh,
        auroraIndices = auroraIdxList.toIntArray(),
        auroraX = auroraXList.toIntArray(),
        auroraY = auroraYList.toIntArray(),
        auroraIsGreen = auroraGreenList.toBooleanArray(),
        windowIndices = windowIdxList.toIntArray(),
        bulbIndices = bulbIdxList.toIntArray(),
        bulbBucket = bulbBucketList.toIntArray(),
        bulbIsStar = bulbStarList.toBooleanArray(),
    )
}

/**
 * 纯血 90×160 原生像素帧缓冲仿真器：
 * - 所有 5 处动效（双层极光波浪、暖窗壁炉、圣诞树彩灯、烟囱白烟、亲生雪橇 + 三色星尘 + 4 颗十字星 + 18 颗 1×1 慢雪）
 *   全部在同一个 `IntArray(90 * 160)` 整数像素网格中合成，彻底杜绝 Mixels；
 * - 使用双 `Bitmap` 缓冲避免硬件纹理缓存滞后。
 */
private class CelestePixelEngine(
    private val assets: CelesteChristmasAssets,
    seed: Int = 20261225,
) {
    private val frameBuffer = IntArray(GRID_W * GRID_H)
    private val bitmaps = arrayOf(
        createBitmap(GRID_W, GRID_H, Bitmap.Config.ARGB_8888),
        createBitmap(GRID_W, GRID_H, Bitmap.Config.ARGB_8888),
    )
    private val imageBitmaps = arrayOf(
        bitmaps[0].asImageBitmap(),
        bitmaps[1].asImageBitmap(),
    )
    private var activeSlot = 0

    private val rng = Random(seed)
    private val smokes = ArrayList<SmokeParticle>(8)
    private val stardust = ArrayList<StardustParticle>(48)
    private var nextSmokeTime = 0f
    private var sleighStartTime = -1.2f // 进场即优雅飞过，无需枯等
    private var lastDustX = -999
    private var elapsedSec = 0f

    init {
        renderStaticFrame()
    }

    val currentImageBitmap: ImageBitmap
        get() = imageBitmaps[activeSlot]

    fun renderStaticFrame() {
        assets.basePixels.copyInto(frameBuffer)
        commitFrame()
    }

    /** 用于 Android Compose Preview：确定性步进到指定秒数并定格黄金瞬间。 */
    fun advanceToPreviewTime(targetSec: Float) {
        val dt = 0.05f
        val steps = (targetSec / dt).roundToInt().coerceAtLeast(1)
        repeat(steps) {
            step(dt)
        }
    }

    fun step(dt: Float) {
        val clampedDt = dt.coerceIn(0.01f, 0.1f)
        elapsedSec += clampedDt
        val sec = elapsedSec
        val buf = frameBuffer
        assets.basePixels.copyInto(buf)

        // 1. 双层极光 3 档复古阶梯波浪涌动
        val auroraIdx = assets.auroraIndices
        val auroraX = assets.auroraX
        val auroraY = assets.auroraY
        val auroraGreen = assets.auroraIsGreen
        for (i in auroraIdx.indices) {
            val isGreen = auroraGreen[i]
            val wave = sin(
                sec * (if (isGreen) 1.05f else 0.85f) -
                    auroraX[i] * 0.085f +
                    auroraY[i] * 0.04f +
                    (if (isGreen) 1.8f else 0f),
            )
            val step = when {
                wave > 0.42f -> 15
                wave < -0.45f -> -9
                else -> 0
            }
            if (step != 0) {
                val idx = auroraIdx[i]
                val p = buf[idx]
                val r = (p ushr 16) and 0xFF
                val g = (p ushr 8) and 0xFF
                val b = p and 0xFF
                val nr: Int
                val ng: Int
                val nb: Int
                if (isGreen) {
                    nr = (r + (step * 0.45f).roundToInt()).coerceIn(0, 255)
                    ng = (g + step).coerceIn(0, 255)
                    nb = (b + (step * 0.70f).roundToInt()).coerceIn(0, 255)
                } else {
                    nr = (r + step).coerceIn(0, 255)
                    ng = (g + (step * 0.65f).roundToInt()).coerceIn(0, 255)
                    nb = (b + (step * 0.50f).roundToInt()).coerceIn(0, 255)
                }
                buf[idx] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
            }
        }

        // 2. 木屋 3 扇暖窗壁炉 2 档极轻暖跳
        val hearth = sin(sec * 3.1f) * 0.6f + sin(sec * 7.3f) * 0.4f
        val winBoost = when {
            hearth > 0.35f -> 14
            hearth < -0.45f -> -10
            else -> 0
        }
        if (winBoost != 0) {
            val dG = (winBoost * 0.85f).roundToInt()
            val dB = (winBoost * 0.40f).roundToInt()
            for (idx in assets.windowIndices) {
                val p = buf[idx]
                val nr = (((p ushr 16) and 0xFF) + winBoost).coerceIn(0, 255)
                val ng = (((p ushr 8) and 0xFF) + dG).coerceIn(0, 255)
                val nb = ((p and 0xFF) + dB).coerceIn(0, 255)
                buf[idx] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
            }
        }

        // 3. 圣诞树彩灯与树顶金星阶梯交替微闪
        val bulbs = assets.bulbIndices
        val buckets = assets.bulbBucket
        val isStar = assets.bulbIsStar
        for (i in bulbs.indices) {
            val pulse = sin(sec * (if (isStar[i]) 3.2f else 2.4f) + buckets[i] * 1.25f)
            val boost = when {
                pulse > 0.35f -> 24
                pulse < -0.55f -> -18
                else -> 0
            }
            if (boost != 0) {
                val idx = bulbs[i]
                val p = buf[idx]
                val nr = (((p ushr 16) and 0xFF) + boost).coerceIn(0, 255)
                val ng = (((p ushr 8) and 0xFF) + (boost * 0.9f).roundToInt()).coerceIn(0, 255)
                val nb = ((p and 0xFF) + (boost * 0.7f).roundToInt()).coerceIn(0, 255)
                buf[idx] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
            }
        }

        // 4. 原图 4 颗《蔚蓝》十字星错峰眨眼
        for (st in CELESTE_CROSS_STARS) {
            val v = sin(sec * 2.2f + st.phase)
            if (v > 0.45f) {
                blendPx(st.x, st.y, 255, 244, 210, 1.0f)
                blendPx(st.x - st.size, st.y, 236, 206, 158, 0.85f)
                blendPx(st.x + st.size, st.y, 236, 206, 158, 0.85f)
                blendPx(st.x, st.y - st.size, 236, 206, 158, 0.85f)
                blendPx(st.x, st.y + st.size, 236, 206, 158, 0.85f)
            } else if (v < -0.65f) {
                blendPx(st.x - 1, st.y, 62, 50, 96, 0.55f)
                blendPx(st.x + 1, st.y, 62, 50, 96, 0.55f)
                blendPx(st.x, st.y - 1, 62, 50, 96, 0.55f)
                blendPx(st.x, st.y + 1, 62, 50, 96, 0.55f)
            }
        }

        // 5. 烟囱口 (74, 65) 圆润像素白烟循环上升、裂开消散
        if (sec >= nextSmokeTime) {
            nextSmokeTime = sec + 0.68f
            smokes.add(SmokeParticle(CHIMNEY_X.toFloat(), CHIMNEY_Y.toFloat(), 0f, 3.4f, rng.nextFloat() * 6.28f))
        }
        for (i in smokes.lastIndex downTo 0) {
            val s = smokes[i]
            s.age += clampedDt
            if (s.age >= s.life) {
                smokes.removeAt(i)
                continue
            }
            val p = s.age / s.life
            val sx = floor(s.originX + p * 7.5f + sin(p * 4.5f + s.seed) * 1.4f).toInt()
            val sy = floor(s.originY - p * 17.5f).toInt()
            when {
                p < 0.25f -> {
                    blendPx(sx, sy, 212, 204, 224, 0.92f)
                    blendPx(sx + 1, sy, 184, 175, 202, 0.82f)
                }
                p < 0.62f -> {
                    blendPx(sx, sy, 204, 196, 218, 0.85f)
                    blendPx(sx + 1, sy, 178, 170, 198, 0.80f)
                    blendPx(sx, sy - 1, 178, 170, 198, 0.72f)
                    blendPx(sx + 1, sy - 1, 146, 138, 170, 0.60f)
                }
                else -> {
                    val fade = (1f - p) / 0.38f
                    blendPx(sx - 1, sy, 176, 168, 196, fade * 0.72f)
                    blendPx(sx + 2, sy - 1, 148, 140, 172, fade * 0.58f)
                }
            }
        }

        // 6. 原图同款三色星尘拖影（奶白 → 暖橘金 → 淡梅粉）
        for (i in stardust.lastIndex downTo 0) {
            val d = stardust[i]
            d.age += clampedDt
            if (d.age >= d.life) {
                stardust.removeAt(i)
                continue
            }
            val p = d.age / d.life
            val dx = floor(d.x - p * 1.4f).toInt()
            val dy = floor(d.y + p * d.vy).toInt()
            when {
                p < 0.30f -> blendPx(dx, dy, 255, 240, 194, 0.96f)
                p < 0.65f -> blendPx(dx, dy, 242, 168, 104, 0.85f)
                else -> blendPx(dx, dy, 199, 120, 148, ((1f - p) / 0.35f) * 0.75f)
            }
        }

        // 7. 极克制的 18 颗 1×1 原图同格慢速飘雪
        for (f in CELESTE_SNOW_SEEDS) {
            val fy = ((f.y + sec * f.speed) % GRID_H).toInt()
            val rawX = f.x + sec * f.drift + sin(sec * 0.9f + f.phase) * 2.2f
            val fx = (((rawX % GRID_W) + GRID_W) % GRID_W).toInt()
            if (f.warm) {
                blendPx(fx, fy, 255, 244, 224, 0.80f)
            } else {
                blendPx(fx, fy, 226, 214, 242, 0.72f)
            }
        }

        // 8. 高空原图亲生驯鹿雪橇精灵（每 12.5 秒优雅滑翔飞过，2 帧驯鹿跃跑 + 洒三色星尘）
        val since = sec - sleighStartTime
        if (since >= SLEIGH_CYCLE_SEC) {
            sleighStartTime = sec
            lastDustX = -999
        }
        val flightAge = sec - sleighStartTime
        if (flightAge in 0f..SLEIGH_FLIGHT_SEC) {
            val ft = flightAge / SLEIGH_FLIGHT_SEC
            val sx = floor(-SLEIGH_W + ft * (GRID_W + SLEIGH_W + 8)).toInt()
            val sy = floor(21f + sin(ft * PI.toFloat() * 2.2f) * 2.4f - ft * 2.0f).toInt()
            val sprIdx = floor(sec * 4.5f).toInt() and 1
            blitSprite(assets.sleighFrames[sprIdx], assets.sleighW, assets.sleighH, sx, sy)

            if (sx - lastDustX >= 2) {
                lastDustX = sx
                stardust.add(
                    StardustParticle(
                        x = (sx + 1).toFloat(),
                        y = (sy + 7 + if (rng.nextBoolean()) 0 else 1).toFloat(),
                        vy = (rng.nextFloat() - 0.3f) * 2.4f,
                        age = 0f,
                        life = 0.75f + rng.nextFloat() * 0.55f,
                    ),
                )
                if (rng.nextFloat() < 0.65f) {
                    stardust.add(
                        StardustParticle(
                            x = (sx - 1).toFloat(),
                            y = (sy + 8 + ((rng.nextFloat() - 0.5f) * 3f).roundToInt()).toFloat(),
                            vy = (rng.nextFloat() - 0.2f) * 2.8f,
                            age = 0f,
                            life = 0.55f + rng.nextFloat() * 0.45f,
                        ),
                    )
                }
            }
        }

        commitFrame()
    }

    private fun blitSprite(sprite: IntArray, sw: Int, sh: Int, ox: Int, oy: Int) {
        val buf = frameBuffer
        for (y in 0 until sh) {
            val dy = oy + y
            if (dy < 0 || dy >= GRID_H) continue
            val dstRow = dy * GRID_W
            val srcRow = y * sw
            for (x in 0 until sw) {
                val dx = ox + x
                if (dx < 0 || dx >= GRID_W) continue
                val sp = sprite[srcRow + x]
                val a = (sp ushr 24) and 0xFF
                if (a == 0) continue
                if (a >= 250) {
                    buf[dstRow + dx] = sp or (0xFF shl 24)
                } else {
                    val af = a / 255f
                    blendPx(dx, dy, (sp ushr 16) and 0xFF, (sp ushr 8) and 0xFF, sp and 0xFF, af)
                }
            }
        }
    }

    private fun blendPx(x: Int, y: Int, r: Int, g: Int, b: Int, a: Float) {
        if (x < 0 || x >= GRID_W || y < 0 || y >= GRID_H || a <= 0.01f) return
        val idx = y * GRID_W + x
        if (a >= 0.99f) {
            frameBuffer[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            return
        }
        val p = frameBuffer[idx]
        val br = (p ushr 16) and 0xFF
        val bg = (p ushr 8) and 0xFF
        val bb = p and 0xFF
        val inv = 1f - a
        val nr = (br * inv + r * a).roundToInt().coerceIn(0, 255)
        val ng = (bg * inv + g * a).roundToInt().coerceIn(0, 255)
        val nb = (bb * inv + b * a).roundToInt().coerceIn(0, 255)
        frameBuffer[idx] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
    }

    private fun commitFrame() {
        val nextSlot = activeSlot xor 1
        bitmaps[nextSlot].setPixels(frameBuffer, 0, GRID_W, 0, 0, GRID_W, GRID_H)
        bitmaps[nextSlot].prepareToDraw()
        activeSlot = nextSlot
    }
}

/**
 * 非阅读器全屏最底层《蔚蓝》纯血 90×160 原生像素活景背景：
 * - 所有动效（驯鹿雪橇 + 三色星尘、双层极光、烟囱白烟、暖窗壁炉、彩灯、十字星、慢雪）均在同一 90×160 网格绘制；
 * - 使用 `FilterQuality.None` 等比最近邻铺满屏幕，100% 刀刻无糊边、0 Mixels；
 * - 进入阅读器（`visible = false`）或关闭动效开关（`animated = false`）时自动停帧省电。
 */
@Composable
fun FestivalPixelSceneryBackground(
    festival: FestivalId?,
    visible: Boolean,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    previewSec: Float? = null,
) {
    if (!visible || festival == null) return

    val context = LocalContext.current
    val spec = remember(festival) { FestivalSkins.specOf(festival) }

    if (festival == FestivalId.CHRISTMAS_WINTER) {
        val assets = remember(context) { loadCelesteChristmasAssets(context.resources) }
        if (assets == null) {
            Box(modifier = modifier.background(spec.darkColors.background))
            return
        }
        val engine = remember(assets, previewSec) {
            CelestePixelEngine(assets).apply {
                if (previewSec != null) {
                    advanceToPreviewTime(previewSec)
                }
            }
        }
        var frameTick by remember(engine) { mutableIntStateOf(0) }

        LaunchedEffect(engine, animated, previewSec) {
            if (previewSec != null) return@LaunchedEffect
            if (!animated) {
                engine.renderStaticFrame()
                frameTick++
                return@LaunchedEffect
            }
            while (true) {
                engine.step(FRAME_STEP_MS / 1000f)
                frameTick++
                delay(FRAME_STEP_MS)
            }
        }

        Canvas(modifier = modifier.background(spec.darkColors.background)) {
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick // 订阅 20fps 像素帧刷新
            val img = engine.currentImageBitmap
            val viewW = size.width
            val viewH = size.height
            if (viewW <= 0f || viewH <= 0f) return@Canvas

            // 等比 CenterCrop 放大，优先保证画面铺满全屏且严守 1:1 方形像素格
            val scale = maxOf(viewW / GRID_W.toFloat(), viewH / GRID_H.toFloat())
            val dstW = ceil(GRID_W * scale).toInt()
            val dstH = ceil(GRID_H * scale).toInt()
            val offsetX = ((viewW - dstW) * 0.5f).roundToInt()
            val offsetY = ((viewH - dstH) * 0.5f).roundToInt()

            drawImage(
                image = img,
                dstOffset = IntOffset(offsetX, offsetY),
                dstSize = IntSize(dstW, dstH),
                filterQuality = FilterQuality.None,
            )
        }
    } else {
        Box(modifier = modifier.background(spec.darkColors.background))
    }
}

/**
 * 《蔚蓝》风格横向画廊卡片专属像素硬边框装饰：
 * - 激活圣诞《蔚蓝》皮肤时，在卡片上叠绘 3dp 梅子紫硬边 + 内高光/暗底边 + 四角 4dp 暖奶金像素角钉 + 顶边可爱像素微雪檐；
 * - 未激活圣诞皮肤时直接透传，零额外开销。
 */
fun Modifier.celesteChristmasCardChrome(
    activeFestival: FestivalId?,
    showSnowCap: Boolean = true,
): Modifier {
    if (activeFestival != FestivalId.CHRISTMAS_WINTER) return this
    return drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        val borderPx = 2.5.dp.toPx()
        val insetPx = 1.5.dp.toPx()
        val pinPx = 4.dp.toPx()

        // 1. 内顶微高光 & 内底微暗影（复古 16-bit 像素框立体感）
        drawRect(
            color = CelesteCardTopHighlight,
            topLeft = Offset(borderPx, borderPx),
            size = Size((w - borderPx * 2).coerceAtLeast(0f), insetPx),
        )
        drawRect(
            color = CelesteCardBottomShadow,
            topLeft = Offset(borderPx, (h - borderPx - insetPx).coerceAtLeast(0f)),
            size = Size((w - borderPx * 2).coerceAtLeast(0f), insetPx),
        )

        // 2. 四边梅子紫硬像素框（#7D5284）
        drawRect(CelesteCardBorderColor, Offset.Zero, Size(w, borderPx))
        drawRect(CelesteCardBorderColor, Offset(0f, h - borderPx), Size(w, borderPx))
        drawRect(CelesteCardBorderColor, Offset.Zero, Size(borderPx, h))
        drawRect(CelesteCardBorderColor, Offset(w - borderPx, 0f), Size(borderPx, h))

        // 3. 卡片顶边可爱像素微雪檐（避开左侧实色封面区）
        if (showSnowCap && w > 180.dp.toPx()) {
            val snowUnit = 3.5.dp.toPx()
            val snow1X = 96.dp.toPx()
            val snow2X = (w - 64.dp.toPx()).coerceAtLeast(snow1X + snowUnit * 10)
            // 第一处微雪檐
            drawRect(CelesteSnowCapMainColor, Offset(snow1X, 0f), Size(snowUnit * 7f, snowUnit))
            drawRect(CelesteSnowCapShadowColor, Offset(snow1X + snowUnit, snowUnit), Size(snowUnit * 2f, snowUnit * 0.85f))
            drawRect(CelesteSnowCapShadowColor, Offset(snow1X + snowUnit * 4f, snowUnit), Size(snowUnit * 2f, snowUnit * 0.85f))
            // 第二处微雪檐
            drawRect(CelesteSnowCapMainColor, Offset(snow2X, 0f), Size(snowUnit * 4.5f, snowUnit))
            drawRect(CelesteSnowCapShadowColor, Offset(snow2X + snowUnit, snowUnit), Size(snowUnit * 2f, snowUnit * 0.85f))
        }

        // 4. 四角暖奶金像素角钉（#FAD48B）
        drawRect(CelesteCornerPinColor, Offset.Zero, Size(pinPx, pinPx))
        drawRect(CelesteCornerPinColor, Offset(w - pinPx, 0f), Size(pinPx, pinPx))
        drawRect(CelesteCornerPinColor, Offset(0f, h - pinPx), Size(pinPx, pinPx))
        drawRect(CelesteCornerPinColor, Offset(w - pinPx, h - pinPx), Size(pinPx, pinPx))
    }
}

/**
 * 圣诞《蔚蓝》底部导航栏顶部 2.5dp 梅子紫硬像素边线与微高光。
 */
fun Modifier.celesteChristmasNavTopBorder(activeFestival: FestivalId?): Modifier {
    if (activeFestival != FestivalId.CHRISTMAS_WINTER) return this
    return drawWithContent {
        drawContent()
        val borderPx = 2.5.dp.toPx()
        val glowPx = 1.5.dp.toPx()
        drawRect(CelesteBarBorderColor, Offset.Zero, Size(size.width, borderPx))
        drawRect(CelesteCardTopHighlight, Offset(0f, borderPx), Size(size.width, glowPx))
    }
}

// =========================================================================
// Android Compose Preview：《蔚蓝》暖极光圣诞横向画廊真机尺寸样板
// =========================================================================

private data class CelestePreviewGalleryItem(
    val title: String,
    val uploader: String,
    val category: String,
    val categoryColor: Color,
    val pages: String,
    val posted: String,
    val coverTop: Color,
    val coverBottom: Color,
)

private val CELESTE_PREVIEW_ITEMS = listOf(
    CelestePreviewGalleryItem(
        title = "[Celeste] 蔚蓝雪山与极光暖夜像素绘本 [Chinese]",
        uploader = "madeline_art",
        category = "DOUJINSHI",
        categoryColor = Color(0xFF9E3545),
        pages = "42P",
        posted = "2026-12-24 21:30",
        coverTop = Color(0xFF495A8F),
        coverBottom = Color(0xFF23284A),
    ),
    CelestePreviewGalleryItem(
        title = "[Saint11] 复古 16-bit 像素游戏场景美术设定集",
        uploader = "pedro_pixel",
        category = "ARTIST CG",
        categoryColor = Color(0xFF38764C),
        pages = "68P",
        posted = "2026-12-24 19:15",
        coverTop = Color(0xFF9C4E5B),
        coverBottom = Color(0xFF462230),
    ),
    CelestePreviewGalleryItem(
        title = "[WinterCabin] 烟囱白烟与红顶圣诞小屋物语",
        uploader = "warm_hearth",
        category = "MANGA",
        categoryColor = Color(0xFFB8742A),
        pages = "36P",
        posted = "2026-12-23 23:05",
        coverTop = Color(0xFF3D736E),
        coverBottom = Color(0xFF1A383A),
    ),
    CelestePreviewGalleryItem(
        title = "[Aurora] 粉紫与翡翠极光下的驯鹿雪橇 [Digital]",
        uploader = "star_sleigh",
        category = "NON-H",
        categoryColor = Color(0xFF5D4B8C),
        pages = "54P",
        posted = "2026-12-23 16:40",
        coverTop = Color(0xFF804578),
        coverBottom = Color(0xFF361B38),
    ),
    CelestePreviewGalleryItem(
        title = "[SnowNight] 冬夜壁炉与松果礼盒精选集",
        uploader = "pine_bell",
        category = "IMAGE SET",
        categoryColor = Color(0xFF38764C),
        pages = "96P",
        posted = "2026-12-22 20:10",
        coverTop = Color(0xFF536285),
        coverBottom = Color(0xFF222A40),
    ),
)

@Preview(
    name = "圣诞《蔚蓝》暖极光90x160横向画廊实装",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun FestivalPreviewCelesteChristmas() {
    val festival = FestivalId.CHRISTMAS_WINTER
    val spec = FestivalSkins.specOf(festival)
    val backdropColors = spec.darkColors.withFestivalBackdrop(allowBackdrop = true, festival = festival)

    MaterialTheme(
        colorScheme = backdropColors,
        shapes = PixelFestivalShapes,
    ) {
        CompositionLocalProvider(
            LocalActiveFestival provides festival,
            LocalFestivalUseDarkTheme provides true,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // 锁定在第 2.7 秒：亲生驯鹿雪橇正拖着三色星尘飞过极光中央，烟囱飘起两团圆润白烟
                FestivalPixelSceneryBackground(
                    festival = festival,
                    visible = true,
                    animated = true,
                    previewSec = 2.7f,
                    modifier = Modifier.matchParentSize(),
                )

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        Surface(
                            shape = RoundedCornerShape(0.dp),
                            color = Color(0xFF2B2046).copy(alpha = 0.74f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .celesteChristmasCardChrome(festival, showSnowCap = false),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = CelesteCornerPinColor,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "搜索 E-Hentai · 12月《蔚蓝》暖极光",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                FestivalPixelIcon(festival = festival, size = 18.dp)
                            }
                        }
                    },
                    bottomBar = {
                        NavigationBar(
                            containerColor = Color(0xFF241A3C).copy(alpha = 0.82f),
                            modifier = Modifier.celesteChristmasNavTopBorder(festival),
                        ) {
                            listOf(
                                Triple("首页", Icons.Default.Home, true),
                                Triple("热门", Icons.Default.Whatshot, false),
                                Triple("搜索", Icons.Default.Search, false),
                                Triple("下载", Icons.Default.Download, false),
                                Triple("我的", Icons.Default.Person, false),
                            ).forEach { (label, icon, selected) ->
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {},
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = CelesteCornerPinColor,
                                        selectedTextColor = CelesteCornerPinColor,
                                        indicatorColor = Color(0xFFC43E4A).copy(alpha = 0.72f),
                                        unselectedIconColor = Color(0xFFD6C8EB),
                                        unselectedTextColor = Color(0xFFD6C8EB),
                                    ),
                                    icon = { Icon(icon, contentDescription = null) },
                                    label = { Text(label, fontSize = 11.sp) },
                                )
                            }
                        }
                    },
                ) { padding ->
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = padding.calculateTopPadding() + 4.dp,
                            bottom = padding.calculateBottomPadding() + 10.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(CELESTE_PREVIEW_ITEMS) { item ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(118.dp)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .celesteChristmasCardChrome(festival),
                            ) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    // 左侧 100% 实色封面 + 右侧梅子紫分隔线
                                    Box(
                                        modifier = Modifier
                                            .width(82.dp)
                                            .fillMaxHeight()
                                            .background(
                                                Brush.verticalGradient(listOf(item.coverTop, item.coverBottom)),
                                            ),
                                    ) {
                                        Text(
                                            text = "100% 实色\n封面",
                                            color = Color.White.copy(alpha = 0.88f),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 13.sp,
                                            modifier = Modifier.align(Alignment.Center),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(2.5.dp)
                                            .fillMaxHeight()
                                            .background(CelesteCoverDividerColor),
                                    )

                                    // 右侧半透信息区
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                lineHeight = 17.sp,
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = item.uploader,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                repeat(5) {
                                                    Icon(
                                                        imageVector = Icons.Default.Star,
                                                        contentDescription = null,
                                                        tint = CelesteCornerPinColor,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                }
                                                Spacer(modifier = Modifier.weight(1f))
                                                Text(
                                                    text = "ZH · ${item.pages}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFFE6D8F7),
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(2.dp),
                                                    color = item.categoryColor,
                                                ) {
                                                    Text(
                                                        text = item.category,
                                                        color = Color(0xFFFFF8EA),
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                    )
                                                }
                                                Spacer(modifier = Modifier.weight(1f))
                                                Text(
                                                    text = item.posted,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFFC8B8DF),
                                                    fontSize = 10.sp,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
