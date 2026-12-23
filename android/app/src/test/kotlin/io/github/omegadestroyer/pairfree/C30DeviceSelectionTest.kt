package io.github.omegadestroyer.pairfree

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class C30DeviceSelectionTest {
    @Test fun acceptsOnlyTheC30AdvertisedName() {
        assertTrue(C30DeviceSelection.matches("SOUNDPEATS C30"))
        assertTrue(C30DeviceSelection.matches(" soundpeats c30 "))
        assertFalse(C30DeviceSelection.matches("SOUNDPEATS C30 Pro"))
        assertFalse(C30DeviceSelection.matches("SOUNDPEATS H3"))
        assertFalse(C30DeviceSelection.matches("Sony WH-1000XM5"))
    }
}
