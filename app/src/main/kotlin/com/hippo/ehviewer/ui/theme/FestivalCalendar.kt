package com.hippo.ehviewer.ui.theme

import java.time.LocalDate
import java.time.Month
import kotlin.math.floor

const val FESTIVAL_SKIN_MODE_AUTO = "auto"
const val FESTIVAL_SKIN_MODE_OFF = "off"

/**
 * 节日像素风皮肤枚举。
 * 采用「做一个放一个」的精品策略：仅已完成原生 90×160 像素活景打磨的节日才加入 [releasedEntries] 对外开放。
 */
enum class FestivalId(val key: String) {
    SPRING_FESTIVAL("spring_festival"),
    LANTERN_FESTIVAL("lantern_festival"),
    SAKURA_VALENTINE("sakura_valentine"),
    SPRING_EQUINOX("spring_equinox"),
    SUMMER_DRAGON_BOAT("summer_dragon_boat"),
    QIXI("qixi"),
    MID_AUTUMN("mid_autumn"),
    LATE_AUTUMN("late_autumn"),
    HALLOWEEN("halloween"),
    CHRISTMAS_WINTER("christmas_winter"),
    ;

    companion object {
        /** 当前已完成《蔚蓝》级 90×160 原生像素活景制作并正式开放的节日列表。 */
        val releasedEntries: List<FestivalId> = listOf(
            CHRISTMAS_WINTER,
        )

        fun fromKey(key: String?): FestivalId? = entries.firstOrNull {
            it.key.equals(key?.trim(), ignoreCase = true)
        }
    }
}

private data class LunarYearFestivals(
    val springFestival: LocalDate,
    val dragonBoat: LocalDate,
    val qixi: LocalDate,
    val midAutumn: LocalDate,
) {
    val eve: LocalDate get() = springFestival.minusDays(1)
    val lanternFestival: LocalDate get() = springFestival.plusDays(14)
}

/**
 * 离线公历 + 精确农历 + 节气日期引擎：
 * - 当前正式开放：整个 12 月（12 月 1 日 ~ 12 月 31 日）自动启用《蔚蓝》暖极光圣诞活景皮肤；
 * - 其余节日保留完整农历/节气推算能力，待后续逐一完成原生 90×160 像素活景后依次解锁开放。
 */
object FestivalCalendar {
    @Suppress("unused")
    private val lunarTable: Map<Int, LunarYearFestivals> = mapOf(
        2024 to LunarYearFestivals(LocalDate.of(2024, 2, 10), LocalDate.of(2024, 6, 10), LocalDate.of(2024, 8, 10), LocalDate.of(2024, 9, 17)),
        2025 to LunarYearFestivals(LocalDate.of(2025, 1, 29), LocalDate.of(2025, 5, 31), LocalDate.of(2025, 8, 29), LocalDate.of(2025, 10, 6)),
        2026 to LunarYearFestivals(LocalDate.of(2026, 2, 17), LocalDate.of(2026, 6, 19), LocalDate.of(2026, 8, 19), LocalDate.of(2026, 9, 25)),
        2027 to LunarYearFestivals(LocalDate.of(2027, 2, 6), LocalDate.of(2027, 6, 9), LocalDate.of(2027, 8, 8), LocalDate.of(2027, 9, 15)),
        2028 to LunarYearFestivals(LocalDate.of(2028, 1, 26), LocalDate.of(2028, 5, 28), LocalDate.of(2028, 8, 26), LocalDate.of(2028, 10, 3)),
        2029 to LunarYearFestivals(LocalDate.of(2029, 2, 13), LocalDate.of(2029, 6, 16), LocalDate.of(2029, 8, 16), LocalDate.of(2029, 9, 22)),
        2030 to LunarYearFestivals(LocalDate.of(2030, 2, 3), LocalDate.of(2030, 6, 5), LocalDate.of(2030, 8, 5), LocalDate.of(2030, 9, 12)),
        2031 to LunarYearFestivals(LocalDate.of(2031, 1, 23), LocalDate.of(2031, 6, 24), LocalDate.of(2031, 8, 24), LocalDate.of(2031, 10, 1)),
        2032 to LunarYearFestivals(LocalDate.of(2032, 2, 11), LocalDate.of(2032, 6, 12), LocalDate.of(2032, 8, 12), LocalDate.of(2032, 9, 19)),
        2033 to LunarYearFestivals(LocalDate.of(2033, 1, 31), LocalDate.of(2033, 6, 1), LocalDate.of(2033, 8, 1), LocalDate.of(2033, 9, 8)),
        2034 to LunarYearFestivals(LocalDate.of(2034, 2, 19), LocalDate.of(2034, 6, 20), LocalDate.of(2034, 8, 20), LocalDate.of(2034, 9, 27)),
        2035 to LunarYearFestivals(LocalDate.of(2035, 2, 8), LocalDate.of(2035, 6, 10), LocalDate.of(2035, 8, 10), LocalDate.of(2035, 9, 16)),
    )

    fun resolveActiveFestival(
        mode: String,
        today: LocalDate = LocalDate.now(),
    ): FestivalId? = when (mode.trim().lowercase()) {
        FESTIVAL_SKIN_MODE_OFF -> null
        FESTIVAL_SKIN_MODE_AUTO, "" -> detectFestival(today)
        else -> FestivalId.fromKey(mode)?.takeIf { it in FestivalId.releasedEntries }
    }

    /**
     * 检测指定日期是否处于已开放精品节日皮肤的生效窗口内：
     * - 每年 12 月整月（12 月 1 日 ~ 12 月 31 日）自动启用圣诞节《蔚蓝》暖极光雪夜皮肤；
     * - 其他月份暂返回 `null`，等待后续精品像素皮肤逐一打磨上线。
     */
    fun detectFestival(date: LocalDate = LocalDate.now()): FestivalId? {
        if (date.month == Month.DECEMBER) {
            return FestivalId.CHRISTMAS_WINTER
        }
        return null
    }

    internal fun springEquinoxDate(year: Int): LocalDate = solarTermDate(year, Month.MARCH, 20.646, 19..22)

    internal fun summerSolsticeDate(year: Int): LocalDate = solarTermDate(year, Month.JUNE, 21.37, 20..22)

    internal fun frostDescentDate(year: Int): LocalDate = solarTermDate(year, Month.OCTOBER, 23.438, 22..24)

    internal fun winterSolsticeDate(year: Int): LocalDate = solarTermDate(year, Month.DECEMBER, 21.94, 21..23)

    private fun solarTermDate(year: Int, month: Month, constantC: Double, clampRange: IntRange): LocalDate {
        val y = year % 100
        val day = (floor(y * 0.2422 + constantC) - floor(y / 4.0)).toInt().coerceIn(clampRange.first, clampRange.last)
        return LocalDate.of(year, month, day)
    }
}
