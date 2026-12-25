package io.github.omegadestroyer.pairfree

import io.github.omegadestroyer.pairfree.status.BudsAncMode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UsageTrackerTest {
    @Test fun attributesEachReportedModeToItsOwnTotal() {
        val day = UsageDay("2026-12-25")
            .withModeSample(BudsAncMode.ANC, 30)
            .withModeSample(BudsAncMode.AMBIENT, 60)
            .withModeSample(BudsAncMode.OFF, 90)
            .withModeSample(BudsAncMode.UNKNOWN, 120)
        assertEquals(30L, day.ancSeconds)
        assertEquals(60L, day.ambientSeconds)
        assertEquals(90L, day.offSeconds)
        assertEquals(day, day.withModeSample(BudsAncMode.ANC, -1))
    }
}
