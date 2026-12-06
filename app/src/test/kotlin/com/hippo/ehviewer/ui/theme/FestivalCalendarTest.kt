package com.hippo.ehviewer.ui.theme

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FestivalCalendarTest {
    @Test
    fun detectsAllTwelveFestivalsAccuratelyIn2026() {
        // 1. 元旦（含跨年夜）
        assertEquals(FestivalId.NEW_YEAR, FestivalCalendar.detectFestival(LocalDate.of(2026, 1, 1)))
        assertEquals(FestivalId.NEW_YEAR, FestivalCalendar.detectFestival(LocalDate.of(2026, 12, 31)))
        // 2. 春节（2026-02-17 正月初一，含除夕 02-16 与初七 02-23）
        assertEquals(FestivalId.SPRING_FESTIVAL, FestivalCalendar.detectFestival(LocalDate.of(2026, 2, 16)))
        assertEquals(FestivalId.SPRING_FESTIVAL, FestivalCalendar.detectFestival(LocalDate.of(2026, 2, 17)))
        assertEquals(FestivalId.SPRING_FESTIVAL, FestivalCalendar.detectFestival(LocalDate.of(2026, 2, 23)))
        // 3. 元宵节（2026-03-03 正月十五 ±1 天）
        assertEquals(FestivalId.LANTERN_FESTIVAL, FestivalCalendar.detectFestival(LocalDate.of(2026, 3, 3)))
        // 4. 情人节（2026-02-14）
        assertEquals(FestivalId.VALENTINES_DAY, FestivalCalendar.detectFestival(LocalDate.of(2026, 2, 14)))
        // 5. 清明节（2026-04-05）
        assertEquals(FestivalId.QINGMING, FestivalCalendar.detectFestival(LocalDate.of(2026, 4, 5)))
        // 6. 劳动节（2026-05-01 ~ 05-03）
        assertEquals(FestivalId.LABOR_DAY, FestivalCalendar.detectFestival(LocalDate.of(2026, 5, 1)))
        // 7. 端午节（2026-06-19）
        assertEquals(FestivalId.DRAGON_BOAT, FestivalCalendar.detectFestival(LocalDate.of(2026, 6, 19)))
        // 8. 七夕节（2026-08-19）
        assertEquals(FestivalId.QIXI, FestivalCalendar.detectFestival(LocalDate.of(2026, 8, 19)))
        // 9. 中秋节（2026-09-25）
        assertEquals(FestivalId.MID_AUTUMN, FestivalCalendar.detectFestival(LocalDate.of(2026, 9, 25)))
        // 10. 国庆节（2026-10-01 ~ 10-07）
        assertEquals(FestivalId.NATIONAL_DAY, FestivalCalendar.detectFestival(LocalDate.of(2026, 10, 4)))
        // 11. 万圣节（2026-10-31）
        assertEquals(FestivalId.HALLOWEEN, FestivalCalendar.detectFestival(LocalDate.of(2026, 10, 31)))
        // 12. 圣诞节（2026-12-25）
        assertEquals(FestivalId.CHRISTMAS, FestivalCalendar.detectFestival(LocalDate.of(2026, 12, 25)))

        // 普通非节日返回 null
        assertNull(FestivalCalendar.detectFestival(LocalDate.of(2026, 12, 6)))
        assertNull(FestivalCalendar.detectFestival(LocalDate.of(2026, 7, 15)))
    }

    @Test
    fun resolvesAutoOffManualOverrideAndPriorityOnOverlap() {
        val normalDay = LocalDate.of(2026, 12, 6)
        assertNull(FestivalCalendar.resolveActiveFestival(FESTIVAL_SKIN_MODE_AUTO, normalDay))
        assertNull(FestivalCalendar.resolveActiveFestival(FESTIVAL_SKIN_MODE_OFF, LocalDate.of(2026, 12, 25)))
        assertEquals(
            FestivalId.HALLOWEEN,
            FestivalCalendar.resolveActiveFestival(FestivalId.HALLOWEEN.key, normalDay),
        )
        // 2031-10-01 中秋撞国庆，传统大节中秋优先
        assertEquals(FestivalId.MID_AUTUMN, FestivalCalendar.detectFestival(LocalDate.of(2031, 10, 1)))
        assertEquals(FestivalId.NATIONAL_DAY, FestivalCalendar.detectFestival(LocalDate.of(2031, 10, 4)))
    }
}
