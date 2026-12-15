package com.labix.navirom.data.stats

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/** Calendar date without a time zone, month is 1..12. */
data class SleepDate(val year: Int, val month: Int, val day: Int) : Comparable<SleepDate> {
    override fun compareTo(other: SleepDate): Int = when {
        year != other.year -> year.compareTo(other.year)
        month != other.month -> month.compareTo(other.month)
        else -> day.compareTo(other.day)
    }

    val isoLabel: String
        get() = String.format(Locale.ROOT, "%04d-%02d-%02d", year, month, day)
}

data class SleepLogEntry(
    val tappedAt: Long,
    val stickerLabel: String,
    val folderPath: String
)

data class SleepNight(
    val nightDate: SleepDate,
    val bedtimeAt: Long?,
    val bedtimeLabel: String?,
    val tapCount: Int
)

data class SleepPeriodStats(
    val startDate: SleepDate,
    val endDate: SleepDate,
    val nights: List<SleepNight> = emptyList(),
    val averageBedtimeMinute: Int? = null,
    val earliestBedtimeMinute: Int? = null,
    val latestBedtimeMinute: Int? = null
) {
    val averageBedtimeLabel: String?
        get() = averageBedtimeMinute?.let(SleepStats::formatMinute)

    val earliestBedtimeLabel: String?
        get() = earliestBedtimeMinute?.let(SleepStats::formatMinute)

    val latestBedtimeLabel: String?
        get() = latestBedtimeMinute?.let(SleepStats::formatMinute)

    val recordedNights: Int
        get() = nights.count { it.bedtimeAt != null }
}

object SleepStats {
    private const val MINUTES_PER_DAY = 24 * 60
    private const val NOON_MINUTES = 12 * 60

    /** Taps before noon belong to the previous night; the night is identified by its evening date. */
    fun nightDate(tappedAt: Long, timeZone: TimeZone): SleepDate {
        val calendar = calendarAt(tappedAt, timeZone)
        if (calendar.get(Calendar.HOUR_OF_DAY) < 12) {
            calendar.add(Calendar.DAY_OF_MONTH, -1)
        }
        return calendar.toSleepDate()
    }

    fun minuteOfDay(tappedAt: Long, timeZone: TimeZone): Int {
        val calendar = calendarAt(tappedAt, timeZone)
        return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    }

    /** Night axis: evening stays as-is, after midnight continues past 24:00 so averages do not jump. */
    fun minuteAxis(minuteOfDay: Int): Int =
        if (minuteOfDay < NOON_MINUTES) minuteOfDay + MINUTES_PER_DAY else minuteOfDay

    fun formatMinute(minuteOfDay: Int): String {
        val normalized = ((minuteOfDay % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        return String.format(Locale.ROOT, "%02d:%02d", normalized / 60, normalized % 60)
    }

    fun aggregate(
        entries: List<SleepLogEntry>,
        startDate: SleepDate,
        endDate: SleepDate,
        timeZone: TimeZone
    ): SleepPeriodStats {
        if (startDate > endDate) {
            return SleepPeriodStats(startDate, endDate)
        }

        val byNight = entries.groupBy { nightDate(it.tappedAt, timeZone) }
        val nights = ArrayList<SleepNight>()
        var date = startDate
        while (date <= endDate) {
            val dayEntries = byNight[date].orEmpty()
            val earliest = dayEntries.minByOrNull { it.tappedAt }
            nights += SleepNight(
                nightDate = date,
                bedtimeAt = earliest?.tappedAt,
                bedtimeLabel = earliest?.let { formatMinute(minuteOfDay(it.tappedAt, timeZone)) },
                tapCount = dayEntries.size
            )
            date = addDays(date, 1, timeZone)
        }

        val bedtimes = nights.mapNotNull { it.bedtimeAt }
        if (bedtimes.isEmpty()) {
            return SleepPeriodStats(startDate, endDate, nights)
        }

        val axis = bedtimes.map { minuteAxis(minuteOfDay(it, timeZone)) }
        val average = (axis.sum().toDouble() / axis.size).roundToInt()
        return SleepPeriodStats(
            startDate = startDate,
            endDate = endDate,
            nights = nights,
            averageBedtimeMinute = average % MINUTES_PER_DAY,
            earliestBedtimeMinute = axis.min() % MINUTES_PER_DAY,
            latestBedtimeMinute = axis.max() % MINUTES_PER_DAY
        )
    }

    fun today(timeZone: TimeZone = TimeZone.getDefault()): SleepDate =
        calendarAt(System.currentTimeMillis(), timeZone).toSleepDate()

    /** Monday to Sunday containing [date]. */
    fun weekOf(date: SleepDate, timeZone: TimeZone): Pair<SleepDate, SleepDate> {
        val calendar = calendarFor(date, timeZone)
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
        val daysSinceMonday = (dayOfWeek + 5) % 7
        val monday = addDays(date, -daysSinceMonday, timeZone)
        return monday to addDays(monday, 6, timeZone)
    }

    fun monthOf(
        date: SleepDate,
        timeZone: TimeZone,
        monthOffset: Int = 0
    ): Pair<SleepDate, SleepDate> {
        val calendar = calendarFor(date, timeZone)
        calendar.set(Calendar.DAY_OF_MONTH, 1)
        calendar.add(Calendar.MONTH, monthOffset)
        val first = calendar.toSleepDate()
        val last = addDays(first, calendar.getActualMaximum(Calendar.DAY_OF_MONTH) - 1, timeZone)
        return first to last
    }

    fun addDays(date: SleepDate, days: Int, timeZone: TimeZone): SleepDate {
        val calendar = calendarFor(date, timeZone)
        calendar.add(Calendar.DAY_OF_MONTH, days)
        return calendar.toSleepDate()
    }

    fun weekOffset(date: SleepDate, weeks: Int, timeZone: TimeZone): SleepDate =
        addDays(date, weeks * 7, timeZone)

    fun monthOffset(date: SleepDate, months: Int, timeZone: TimeZone): SleepDate {
        val calendar = calendarFor(date, timeZone)
        calendar.add(Calendar.MONTH, months)
        return calendar.toSleepDate()
    }

    private fun calendarAt(timeMillis: Long, timeZone: TimeZone): Calendar =
        Calendar.getInstance(timeZone).apply { this.timeInMillis = timeMillis }

    private fun calendarFor(date: SleepDate, timeZone: TimeZone): Calendar =
        Calendar.getInstance(timeZone).apply {
            clear()
            set(date.year, date.month - 1, date.day, 12, 0, 0)
        }

    private fun Calendar.toSleepDate(): SleepDate =
        SleepDate(
            year = get(Calendar.YEAR),
            month = get(Calendar.MONTH) + 1,
            day = get(Calendar.DAY_OF_MONTH)
        )
}
