package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.map.GoogleCounts
import io.github.kashish1809.geoimage.map.GoogleFreeTier
import io.github.kashish1809.geoimage.map.GoogleUsage
import org.junit.Assert.assertEquals
import org.junit.Test

class GoogleUsageTest {
    @Test fun nothingToPayWithinTheFreeAllowance() {
        assertEquals(0.0, GoogleFreeTier.INDIA.costOf(GoogleCounts("2026-12", 70_000, 500)), 0.0)
    }

    @Test fun payOnlyForWhatGoesOver() {
        // 10,000 maps over at $2 per 1,000, and 2,000 addresses over at $5 per 1,000.
        assertEquals(30.0, GoogleFreeTier.OTHER.costOf(GoogleCounts("2026-12", 20_000, 12_000)), 0.001)
    }

    @Test fun monthFollowsPacificTime() {
        // 1 January 2027, 05:00 in India is still 31 December in California.
        assertEquals("2026-12", GoogleUsage.monthKey(1798761600000L - 30L * 60 * 1000))
    }
}
