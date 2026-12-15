package com.labix

import com.labix.navirom.data.stats.SleepDate
import com.labix.navirom.ui.screens.SleepPeriodMode
import com.labix.navirom.ui.screens.SleepPeriodNavigation
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

class SleepHistoryPresentationTest {
    private val utc = TimeZone.getTimeZone("UTC")

    @Test
    fun `week navigation moves by seven calendar days`() {
        assertEquals(
            SleepDate(2026, 12, 8),
            SleepPeriodNavigation.move(SleepDate(2026, 12, 15), SleepPeriodMode.WEEK, -1, utc)
        )
        assertEquals(
            SleepDate(2026, 12, 22),
            SleepPeriodNavigation.move(SleepDate(2026, 12, 15), SleepPeriodMode.WEEK, 1, utc)
        )
    }

    @Test
    fun `month navigation moves by whole calendar months and crosses year`() {
        assertEquals(
            SleepDate(2027, 1, 1),
            SleepPeriodNavigation.move(SleepDate(2026, 12, 31), SleepPeriodMode.MONTH, 1, utc)
        )
    }
}
