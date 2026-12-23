package io.github.omegadestroyer.pairfree.protocol

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class C30RepliesTest {
    @Test fun firmwareAndTouchPairsWithoutStatusByte() {
        val firmware = "S22_20251209_v0.7.5"
        assertEquals(Value.Text(firmware), Replies.decode(Command.FIRMWARE_VERSION, firmware.encodeToByteArray()))
        val keys = byteArrayOf(1, 2, 2, 1, 3, 7, 4, 3, 5, 4, 6, 8, 7, 5, 8, 6)
        assertEquals(
            Value.Keys(listOf(KeyBinding(1, 2), KeyBinding(2, 1), KeyBinding(3, 7), KeyBinding(4, 3),
                KeyBinding(5, 4), KeyBinding(6, 8), KeyBinding(7, 5), KeyBinding(8, 6))),
            Replies.decode(Command.CUSTOM_KEYS, keys),
        )
    }

    @Test fun recordedBatteryPercentages() {
        for (command in listOf(Command.BATTERY_LEFT, Command.BATTERY_RIGHT, Command.BATTERY_CASE)) {
            assertEquals(Value.Number(100), Replies.decode(command, byteArrayOf(0, 100)))
        }
    }
}
