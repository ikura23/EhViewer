package com.hippo.ehviewer.ui.theme

import java.time.LocalDate
import java.time.Month
import kotlin.math.floor

const val FESTIVAL_SKIN_MODE_AUTO = "auto"
const val FESTIVAL_SKIN_MODE_OFF = "off"

/**
 * 覆盖全部 12 个常见中外节日的像素风皮肤枚举。
 */
enum class FestivalId(val key: String) {
    NEW_YEAR("new_year"),
    SPRING_FESTIVAL("spring_festival"),
    LANTERN_FESTIVAL("lantern_festival"),
    VALENTINES_DAY("valentines_day"),
    QINGMING("qingming"),
    LABOR_DAY("labor_day"),
    DRAGON_BOAT("dragon_boat"),
    QIXI("qixi"),
    MID_AUTUMN("mid_autumn"),
    NATIONAL_DAY("national_day"),
    HALLOWEEN("halloween"),
    CHRISTMAS("christmas"),
    ;

    companion object {
        fun fromKey(key: String?): FestivalId? = entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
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
 * 离线公历 + 精确农历节日检测引擎（2024–2035 使用官方天文核定日期表，超出年份回退系统 ICU 农历）。
 */
object FestivalCalendar {
    // 2024–2035 官方核定农历大节公历对照表（春节正月初一、端午五月初五、七夕七月初七、中秋八月十五）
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

    /**
     * 解析当前生效的节日皮肤：
     * - `off`：关闭；
     * - `auto`：按今日日期自动匹配对应节日；
     * - 指定节日 key：手动预览/常驻该节日皮肤。
     */
    fun resolveActiveFestival(
        mode: String,
        today: LocalDate = LocalDate.now(),
    ): FestivalId? = when (mode.trim().lowercase()) {
        FESTIVAL_SKIN_MODE_OFF -> null
        FESTIVAL_SKIN_MODE_AUTO, "" -> detectFestival(today)
        else -> FestivalId.fromKey(mode)
    }

    /**
     * 按日期识别当前是否处于 12 个常见节日的生效窗口内；
     * 若农历传统大节与公历节日重合（如 2031-10-01 中秋撞国庆），优先呈现传统大节。
     */
    fun detectFestival(date: LocalDate = LocalDate.now()): FestivalId? {
        // 1. 先检查当年与次年（处理跨公历年的除夕）的农历节日窗口
        for (year in listOf(date.year, date.year + 1)) {
            val lunar = lunarTable[year] ?: continue
            // 春节：除夕 ~ 正月初七
            if (!date.isBefore(lunar.eve) && !date.isAfter(lunar.springFestival.plusDays(6))) {
                return FestivalId.SPRING_FESTIVAL
            }
            // 元宵节：正月十四 ~ 正月十六
            if (isWithinDays(date, lunar.lanternFestival, 1)) {
                return FestivalId.LANTERN_FESTIVAL
            }
            // 端午节：五月初四 ~ 五月初六
            if (isWithinDays(date, lunar.dragonBoat, 1)) {
                return FestivalId.DRAGON_BOAT
            }
            // 七夕节：七月初六 ~ 七月初八
            if (isWithinDays(date, lunar.qixi, 1)) {
                return FestivalId.QIXI
            }
            // 中秋节：八月十四 ~ 八月十六
            if (isWithinDays(date, lunar.midAutumn, 1)) {
                return FestivalId.MID_AUTUMN
            }
        }

        // 2. 查表年份之外（如 2036+）尝试通过系统 Android ICU ChineseCalendar 动态计算农历
        if (date.year !in lunarTable) {
            detectLunarViaIcuOrNull(date)?.let { return it }
        }

        // 3. 公历与节气节日窗口
        val m = date.month
        val d = date.dayOfMonth
        return when {
            // 圣诞节：12.24 ~ 12.26
            m == Month.DECEMBER && d in 24..26 -> FestivalId.CHRISTMAS
            // 元旦：12.31 ~ 1.2
            (m == Month.DECEMBER && d == 31) || (m == Month.JANUARY && d in 1..2) -> FestivalId.NEW_YEAR
            // 万圣节：10.30 ~ 11.1
            (m == Month.OCTOBER && d in 30..31) || (m == Month.NOVEMBER && d == 1) -> FestivalId.HALLOWEEN
            // 国庆节：10.1 ~ 10.7
            m == Month.OCTOBER && d in 1..7 -> FestivalId.NATIONAL_DAY
            // 情人节：2.13 ~ 2.15
            m == Month.FEBRUARY && d in 13..15 -> FestivalId.VALENTINES_DAY
            // 劳动节：5.1 ~ 5.3
            m == Month.MAY && d in 1..3 -> FestivalId.LABOR_DAY
            // 清明节：当年清明 ±1 天
            isWithinDays(date, qingmingDate(date.year), 1) -> FestivalId.QINGMING
            else -> null
        }
    }

    /**
     * 2000–2099 年清明节气公历精确日期计算（4 月 4 日或 4 月 5 日）。
     */
    internal fun qingmingDate(year: Int): LocalDate {
        val y = year % 100
        val day = (floor(y * 0.2422 + 4.81) - floor(y / 4.0)).toInt().coerceIn(4, 6)
        return LocalDate.of(year, Month.APRIL, day)
    }

    private fun isWithinDays(date: LocalDate, anchor: LocalDate, radiusDays: Long): Boolean =
        !date.isBefore(anchor.minusDays(radiusDays)) && !date.isAfter(anchor.plusDays(radiusDays))

    /**
     * 超出内置年份表时，通过反射安全调用 Android ICU `ChineseCalendar`（纯 JVM 测试环境自动安全返回 `null`）。
     */
    private fun detectLunarViaIcuOrNull(date: LocalDate): FestivalId? = runCatching {
        val calClass = Class.forName("android.icu.util.ChineseCalendar")
        val cal = calClass.getDeclaredConstructor().newInstance()
        val setMethod = calClass.getMethod("set", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
        val getMethod = calClass.getMethod("get", Int::class.javaPrimitiveType)
        val monthField = calClass.getField("MONTH").getInt(null)
        val dayField = calClass.getField("DAY_OF_MONTH").getInt(null)
        val isLeapField = calClass.getField("IS_LEAP_MONTH").getInt(null)

        fun lunarOf(target: LocalDate): Triple<Int, Int, Boolean> {
            setMethod.invoke(cal, target.year, target.monthValue - 1, target.dayOfMonth)
            val lMonth = (getMethod.invoke(cal, monthField) as Int) + 1
            val lDay = getMethod.invoke(cal, dayField) as Int
            val leap = (getMethod.invoke(cal, isLeapField) as Int) != 0
            return Triple(lMonth, lDay, leap)
        }

        val (lm, ld, leap) = lunarOf(date)
        val tomorrow = lunarOf(date.plusDays(1))
        when {
            !tomorrow.third && tomorrow.first == 1 && tomorrow.second == 1 -> FestivalId.SPRING_FESTIVAL
            !leap && lm == 1 && ld in 1..7 -> FestivalId.SPRING_FESTIVAL
            !leap && lm == 1 && ld in 14..16 -> FestivalId.LANTERN_FESTIVAL
            !leap && lm == 5 && ld in 4..6 -> FestivalId.DRAGON_BOAT
            !leap && lm == 7 && ld in 6..8 -> FestivalId.QIXI
            !leap && lm == 8 && ld in 14..16 -> FestivalId.MID_AUTUMN
            else -> null
        }
    }.getOrNull()
}
