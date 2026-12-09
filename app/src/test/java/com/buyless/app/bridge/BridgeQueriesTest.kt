package com.buyless.app.bridge

import com.buyless.app.data.model.ALL_CATEGORIES
import com.buyless.app.data.model.LimitPeriod
import com.buyless.app.limits.Limit
import com.buyless.app.limits.LimitPeriods
import com.buyless.app.limits.LimitStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

// The bridge is a promise to another app, so what it accepts and what it returns is pinned down here.
class BridgeQueriesTest {

    private val zone = ZoneId.of("Asia/Kuala_Lumpur")
    private val today = LocalDate.of(2026, 12, 9)

    @Test
    fun missingRangeMeansToday() {
        val r = BridgeQueries.parseRange(null, null, today, zone)!!
        assertEquals(today, r.fromDay)
        assertEquals(today, r.toDay)
        assertEquals(24L * 60 * 60 * 1000, r.to - r.from)
    }

    @Test
    fun toIsInclusive() {
        val r = BridgeQueries.parseRange("2026-12-01", "2026-12-07", today, zone)!!
        assertEquals(LocalDate.of(2026, 12, 8).atStartOfDay(zone).toInstant().toEpochMilli(), r.to)
    }

    @Test
    fun fromAloneMeansThatOneDay() {
        val r = BridgeQueries.parseRange("2026-12-01", null, today, zone)!!
        assertEquals(r.fromDay, r.toDay)
    }

    @Test
    fun rejectsMalformedReversedAndTooLong() {
        assertNull(BridgeQueries.parseRange("9 Dec", null, today, zone))
        assertNull(BridgeQueries.parseRange("2026-12-01", "yesterday", today, zone))
        assertNull(BridgeQueries.parseRange("2026-12-09", "2026-12-01", today, zone))
        assertNull(BridgeQueries.parseRange("2025-01-01", "2026-12-31", today, zone))
        assertNotNull(BridgeQueries.parseRange("2026-01-01", "2026-12-31", today, zone))
        // Valid ISO dates at the edge of the calendar must fail cleanly, not throw.
        assertNull(BridgeQueries.parseRange("+999999999-12-31", null, today, zone))
    }

    @Test
    fun limitRowsSendLocalPeriodBounds() {
        val at = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val window = LimitPeriods.window(LimitPeriod.WEEK, at, zone)
        val status = LimitStatus(Limit(1, LimitPeriod.WEEK, ALL_CATEGORIES, 20_000), 12_345, window)
        val row = BridgeQueries.limitRows(listOf(status), zone).single()
        assertEquals("WEEK", row[0])
        assertEquals(ALL_CATEGORIES, row[1])
        assertEquals(20_000L, row[2])
        assertEquals(12_345L, row[3])
        assertEquals("2026-12-07", row[4]) // Monday
        assertEquals("2026-12-13", row[5]) // Sunday, inclusive
    }

    @Test
    fun categoriesSkipTransferAndIncome() {
        val keys = BridgeQueries.categoryRows(listOf("custom:3" to "Kucing")).map { it[0] }
        assertEquals(ALL_CATEGORIES, keys.first())
        assertTrue("FOOD" in keys)
        assertTrue("custom:3" in keys)
        assertTrue("TRANSFER" !in keys)
        assertTrue("INCOME" !in keys)
    }
}
