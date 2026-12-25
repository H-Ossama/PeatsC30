package io.github.omegadestroyer.pairfree.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.omegadestroyer.pairfree.ui.theme.Look

@Composable
internal fun batteryStatusColor(level: Int): Color = when {
    level <= 20 -> if (Look.colors.dark) Color(0xFFFF7777) else Color(0xFFB3261E)
    level <= 50 -> if (Look.colors.dark) Color(0xFFFFB454) else Color(0xFF925300)
    else -> if (Look.colors.dark) Color(0xFF62D993) else Color(0xFF18733C)
}

internal val modeColors @Composable get() = listOf(
    Look.colors.accent, Color(0xFF219889), Color(0xFFBD8435), Look.colors.outline
)
