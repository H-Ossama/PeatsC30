package io.github.omegadestroyer.pairfree.status

import io.github.omegadestroyer.pairfree.protocol.Command
import io.github.omegadestroyer.pairfree.protocol.EarbudState
import io.github.omegadestroyer.pairfree.protocol.Value
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class C30RepositoryTest {
    @Test fun mapsReportedTelemetryWithoutInventingInsertionOrVolume() {
        val state = EarbudState(mapOf(
            Command.BATTERY_LEFT to Value.Number(82),
            Command.BATTERY_CASE to Value.Number(61),
            Command.BATTERY_RIGHT to Value.Number(75),
            Command.ANC_MODE to Value.Number(2),
            Command.GAME_MODE to Value.Switch(true),
            Command.PHONE_CODEC to Value.Number(4),
        ))
        val ui = mapBudsUiState(state, true, "frame")
        assertEquals(BudsVisualState.UNKNOWN, ui.visualState)
        assertEquals(listOf(82, 61, 75), listOf(ui.leftBattery, ui.caseBattery, ui.rightBattery))
        assertEquals(BudsAncMode.AMBIENT, ui.ancMode)
        assertEquals(true, ui.gameMode)
        assertEquals("LDAC", ui.codec)
        assertEquals("frame", ui.rawDebugLine)
        assertNull(ui.ambientVolume)
    }

    @Test fun clearsStaleTelemetryWhenDisconnected() {
        val ui = mapBudsUiState(EarbudState(mapOf(Command.BATTERY_LEFT to Value.Number(99))), false, "old")
        assertFalse(ui.isConnected)
        assertEquals(BudsVisualState.CLOSED, ui.visualState)
        assertNull(ui.leftBattery)
        assertNull(ui.rawDebugLine)
    }

    @Test fun mapsNoiseModesAndUnknownValues() {
        for ((value, mode) in listOf(0 to BudsAncMode.OFF, 1 to BudsAncMode.ANC, 2 to BudsAncMode.AMBIENT, 7 to BudsAncMode.UNKNOWN)) {
            assertEquals(mode, mapBudsUiState(EarbudState(mapOf(Command.ANC_MODE to Value.Number(value))), true, null).ancMode)
        }
    }
}
