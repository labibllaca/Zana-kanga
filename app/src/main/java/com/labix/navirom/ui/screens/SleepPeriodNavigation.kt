package com.labix.navirom.ui.screens

import com.labix.navirom.data.stats.SleepDate
import com.labix.navirom.data.stats.SleepStats
import java.util.TimeZone

enum class SleepPeriodMode { WEEK, MONTH }

object SleepPeriodNavigation {
    fun move(anchor: SleepDate, mode: SleepPeriodMode, amount: Int, timeZone: TimeZone): SleepDate =
        when (mode) {
            SleepPeriodMode.WEEK -> SleepStats.weekOffset(anchor, amount, timeZone)
            SleepPeriodMode.MONTH -> SleepStats.monthOffset(
                SleepStats.monthOf(anchor, timeZone).first,
                amount,
                timeZone
            )
        }

    fun bounds(anchor: SleepDate, mode: SleepPeriodMode, timeZone: TimeZone): Pair<SleepDate, SleepDate> =
        when (mode) {
            SleepPeriodMode.WEEK -> SleepStats.weekOf(anchor, timeZone)
            SleepPeriodMode.MONTH -> SleepStats.monthOf(anchor, timeZone)
        }
}
