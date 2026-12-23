package io.github.omegadestroyer.pairfree

/** Selects the C30 by its advertised Bluetooth name before opening a control channel. */
internal object C30DeviceSelection {
    fun matches(name: String): Boolean = name.trim().equals("SOUNDPEATS C30", ignoreCase = true)
}
