package com.labix

import com.labix.navirom.data.stats.SleepDate
import com.labix.navirom.data.stats.SleepLogEntry
import com.labix.navirom.data.stats.SleepStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class SleepStatsTest {
    private val berlin: TimeZone = TimeZone.getTimeZone("Europe/Berlin")

    private fun epoch(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int
    ): Long = Calendar.getInstance(berlin).apply {
        clear()
        set(year, month - 1, day, hour, minute, 0)
    }.timeInMillis

    private fun entry(year: Int, month: Int, day: Int, hour: Int, minute: Int) =
        SleepLogEntry(
            tappedAt = epoch(year, month, day, hour, minute),
            stickerLabel = "Bedside",
            folderPath = "/music/sleep"
        )

    @Test
    fun `evening tap belongs to the same date`() {
        assertEquals(SleepDate(2026, 12, 15), SleepStats.nightDate(epoch(2026, 12, 15, 23, 59), berlin))
    }

    @Test
    fun `taps before noon belong to the previous night`() {
        assertEquals(SleepDate(2026, 12, 14), SleepStats.nightDate(epoch(2026, 12, 15, 0, 0), berlin))
        assertEquals(SleepDate(2026, 12, 14), SleepStats.nightDate(epoch(2026, 12, 15, 11, 59), berlin))
    }

    @Test
    fun `noon belongs to the current date`() {
        assertEquals(SleepDate(2026, 12, 15), SleepStats.nightDate(epoch(2026, 12, 15, 12, 0), berlin))
    }

    @Test
    fun `first tap of the night is bedtime and repeats are counted`() {
        val entries = listOf(
            entry(2026, 12, 15, 23, 10),
            entry(2026, 12, 15, 23, 40),
            entry(2026, 12, 16, 0, 30)
        )

        val stats = SleepStats.aggregate(
            entries = entries,
            startDate = SleepDate(2026, 12, 14),
            endDate = SleepDate(2026, 12, 16),
            timeZone = berlin
        )

        val night = stats.nights.first { it.nightDate == SleepDate(2026, 12, 15) }
        assertEquals(3, night.tapCount)
        assertEquals(epoch(2026, 12, 15, 23, 10), night.bedtimeAt)
        assertEquals("23:10", night.bedtimeLabel)
        assertEquals("23:10", stats.averageBedtimeLabel)
    }

    @Test
    fun `nights without taps stay in the period as gaps`() {
        val stats = SleepStats.aggregate(
            entries = listOf(entry(2026, 12, 14, 23, 0)),
            startDate = SleepDate(2026, 12, 14),
            endDate = SleepDate(2026, 12, 16),
            timeZone = berlin
        )

        assertEquals(3, stats.nights.size)
        assertNull(stats.nights[1].bedtimeAt)
        assertNull(stats.nights[2].bedtimeLabel)
        assertEquals(1, stats.nights.mapNotNull { it.bedtimeAt }.size)
    }

    @Test
    fun `weekly bounds run monday to sunday`() {
        val bounds = SleepStats.weekOf(SleepDate(2026, 12, 15), berlin)

        assertEquals(SleepDate(2026, 12, 14), bounds.first)
        assertEquals(SleepDate(2026, 12, 20), bounds.second)
    }

    @Test
    fun `weekly bounds cross month boundaries`() {
        val bounds = SleepStats.weekOf(SleepDate(2026, 9, 30), berlin)

        assertEquals(SleepDate(2026, 9, 28), bounds.first)
        assertEquals(SleepDate(2026, 10, 4), bounds.second)
    }

    @Test
    fun `monthly bounds cover the whole calendar month`() {
        val bounds = SleepStats.monthOf(SleepDate(2026, 2, 10), berlin)

        assertEquals(SleepDate(2026, 2, 1), bounds.first)
        assertEquals(SleepDate(2026, 2, 28), bounds.second)
    }

    @Test
    fun `average crosses midnight without skewing`() {
        val entries = listOf(
            entry(2026, 12, 14, 23, 40),
            entry(2026, 12, 16, 0, 20)
        )

        val stats = SleepStats.aggregate(
            entries = entries,
            startDate = SleepDate(2026, 12, 14),
            endDate = SleepDate(2026, 12, 15),
            timeZone = berlin
        )

        assertEquals("00:00", stats.averageBedtimeLabel)
        assertEquals(2, stats.recordedNights)
    }

    @Test
    fun `earliest and latest use the night axis`() {
        val entries = listOf(
            entry(2026, 12, 14, 22, 30),
            entry(2026, 12, 15, 23, 45),
            entry(2026, 12, 17, 0, 15)
        )

        val stats = SleepStats.aggregate(
            entries = entries,
            startDate = SleepDate(2026, 12, 14),
            endDate = SleepDate(2026, 12, 16),
            timeZone = berlin
        )

        assertEquals("22:30", stats.earliestBedtimeLabel)
        assertEquals("00:15", stats.latestBedtimeLabel)
    }

    @Test
    fun `empty history yields an empty average and full night list`() {
        val stats = SleepStats.aggregate(
            entries = emptyList(),
            startDate = SleepDate(2026, 12, 14),
            endDate = SleepDate(2026, 12, 15),
            timeZone = berlin
        )

        assertNull(stats.averageBedtimeMinute)
        assertNull(stats.earliestBedtimeMinute)
        assertEquals(2, stats.nights.size)
    }

    @Test
    fun `entries outside the period are excluded`() {
        val stats = SleepStats.aggregate(
            entries = listOf(entry(2026, 12, 1, 22, 0), entry(2026, 12, 15, 22, 0)),
            startDate = SleepDate(2026, 12, 14),
            endDate = SleepDate(2026, 12, 16),
            timeZone = berlin
        )

        assertEquals(1, stats.nights.mapNotNull { it.bedtimeAt }.size)
        assertEquals("22:00", stats.averageBedtimeLabel)
    }
}
