package com.hippo.ehviewer.ui.theme

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FestivalCalendarTest {
    @Test
    fun detectsChristmasAcrossEntireDecemberOnly() {
        // 整个 12 月（12 月 1 日 ~ 12 月 31 日）均自动命中圣诞《蔚蓝》暖极光活景皮肤
        assertEquals(FestivalId.CHRISTMAS_WINTER, FestivalCalendar.detectFestival(LocalDate.of(2026, 12, 1)))
        assertEquals(FestivalId.CHRISTMAS_WINTER, FestivalCalendar.detectFestival(LocalDate.of(2026, 12, 7)))
        assertEquals(FestivalId.CHRISTMAS_WINTER, FestivalCalendar.detectFestival(LocalDate.of(2026, 12, 15)))
        assertEquals(FestivalId.CHRISTMAS_WINTER, FestivalCalendar.detectFestival(LocalDate.of(2026, 12, 25)))
        assertEquals(FestivalId.CHRISTMAS_WINTER, FestivalCalendar.detectFestival(LocalDate.of(2026, 12, 31)))

        // 非 12 月暂未上线其他精品活景皮肤，自动模式返回 null
        assertNull(FestivalCalendar.detectFestival(LocalDate.of(2026, 1, 1)))
        assertNull(FestivalCalendar.detectFestival(LocalDate.of(2026, 3, 20)))
        assertNull(FestivalCalendar.detectFestival(LocalDate.of(2026, 5, 1)))
        assertNull(FestivalCalendar.detectFestival(LocalDate.of(2026, 9, 25)))
        assertNull(FestivalCalendar.detectFestival(LocalDate.of(2026, 10, 1)))
        assertNull(FestivalCalendar.detectFestival(LocalDate.of(2026, 11, 30)))
    }

    @Test
    fun resolvesAutoOffManualAndReleasedEntriesSafely() {
        val nonDecemberDay = LocalDate.of(2026, 6, 15)
        val decemberDay = LocalDate.of(2026, 12, 10)

        // 自动模式：12 月生效、其他月返回 null
        assertEquals(
            FestivalId.CHRISTMAS_WINTER,
            FestivalCalendar.resolveActiveFestival(FESTIVAL_SKIN_MODE_AUTO, decemberDay),
        )
        assertNull(FestivalCalendar.resolveActiveFestival(FESTIVAL_SKIN_MODE_AUTO, nonDecemberDay))

        // 关闭模式：即使在 12 月也返回 null
        assertNull(FestivalCalendar.resolveActiveFestival(FESTIVAL_SKIN_MODE_OFF, decemberDay))

        // 手动选中已开放精品皮肤（圣诞）：全年随时可预览体验
        assertEquals(
            FestivalId.CHRISTMAS_WINTER,
            FestivalCalendar.resolveActiveFestival(FestivalId.CHRISTMAS_WINTER.key, nonDecemberDay),
        )

        // 尚未制作精品活景或已移除的历史旧 key 安全返回 null，不崩溃
        assertNull(FestivalCalendar.resolveActiveFestival("national_day", decemberDay))
        assertNull(FestivalCalendar.resolveActiveFestival(FestivalId.SPRING_EQUINOX.key, nonDecemberDay))
        assertEquals(listOf(FestivalId.CHRISTMAS_WINTER), FestivalId.releasedEntries)
    }
}
