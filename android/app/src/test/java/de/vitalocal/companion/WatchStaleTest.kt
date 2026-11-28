package de.vitalocal.companion

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.OffsetDateTime

class WatchStaleTest {
    private val last = "2026-09-30T08:00:00+02:00"
    private val lastMs = OffsetDateTime.parse(last).toInstant().toEpochMilli()

    private fun ms(hoursAfterLast: Long): Long = lastMs + hoursAfterLast * 3_600_000L

    @Test
    fun noWatchDataNeverNotifies() {
        assertEquals(WatchStale.Action.NONE, WatchStale.decide(null, ms(12), ms(12), null))
    }

    @Test
    fun elevenHoursIsNotStale() {
        assertEquals(WatchStale.Action.NONE, WatchStale.decide(last, ms(11), ms(11), null))
    }

    @Test
    fun twelveHoursNotifiesOnce() {
        assertEquals(WatchStale.Action.NOTIFY, WatchStale.decide(last, ms(12), ms(12), null))
    }

    @Test
    fun alreadyNotifiedForSameValueDoesNothing() {
        assertEquals(WatchStale.Action.NONE, WatchStale.decide(last, ms(13), ms(13), last))
    }

    @Test
    fun newerValueClearsTheNotification() {
        val newer = "2026-09-30T09:00:00+02:00"
        val newerMs = OffsetDateTime.parse(newer).toInstant().toEpochMilli()
        assertEquals(WatchStale.Action.CLEAR, WatchStale.decide(newer, newerMs + 3_600_000L, newerMs + 3_600_000L, last))
    }

    @Test
    fun staleFetchDoesNotNotify() {
        assertEquals(WatchStale.Action.NONE, WatchStale.decide(last, ms(10), ms(12), null))
    }

    @Test
    fun unparsableTimestampDoesNothing() {
        assertEquals(WatchStale.Action.NONE, WatchStale.decide("not a timestamp", ms(12), ms(12), null))
    }
}
