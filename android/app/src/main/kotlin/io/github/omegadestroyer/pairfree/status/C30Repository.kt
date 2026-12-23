package io.github.omegadestroyer.pairfree.status

import io.github.omegadestroyer.pairfree.bluetooth.EarbudsConnection
import io.github.omegadestroyer.pairfree.bluetooth.LinkStatus
import io.github.omegadestroyer.pairfree.protocol.Command
import io.github.omegadestroyer.pairfree.protocol.EarbudState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class BudsVisualState { CLOSED, CASE_OPEN_BUDS_IN, LEFT_OUT_ONLY, RIGHT_OUT_ONLY, BOTH_OUT, UNKNOWN }
enum class BudsAncMode { OFF, ANC, AMBIENT, UNKNOWN }

data class BudsUiState(
    val visualState: BudsVisualState = BudsVisualState.CLOSED,
    val leftBattery: Int? = null,
    val caseBattery: Int? = null,
    val rightBattery: Int? = null,
    val ancMode: BudsAncMode = BudsAncMode.UNKNOWN,
    val ambientVolume: Int? = null,
    val gameMode: Boolean? = null,
    val codec: String? = null,
    val isConnected: Boolean = false,
    val rawDebugLine: String? = null,
    val ldacEnabled: Boolean = false,
)

/** C30 does not report lid, insertion or ambient volume in the known replies. */
internal fun mapBudsUiState(state: EarbudState, connected: Boolean, raw: String?): BudsUiState {
    if (!connected) return BudsUiState()
    val mode = when (state.number(Command.ANC_MODE)) {
        0 -> BudsAncMode.OFF
        1 -> BudsAncMode.ANC
        2 -> BudsAncMode.AMBIENT
        else -> BudsAncMode.UNKNOWN
    }
    val codec = state.number(Command.PHONE_CODEC)?.let { Command.PHONE_CODEC.labels[it] }
        ?.takeUnless { it == "other" }?.uppercase()
    return BudsUiState(
        visualState = BudsVisualState.UNKNOWN,
        leftBattery = state.batteryLeft,
        caseBattery = state.batteryCase,
        rightBattery = state.batteryRight,
        ancMode = mode,
        gameMode = state.switch(Command.GAME_MODE),
        codec = codec,
        isConnected = true,
        rawDebugLine = raw,
        ldacEnabled = state.switch(Command.LDAC) == true,
    )
}

/** Shared local state for the foreground service and future C30 screens. */
class C30Repository(val connection: EarbudsConnection, scope: CoroutineScope) {
    val uiState: StateFlow<BudsUiState> = combine(connection.state, connection.status, connection.extra) { state, status, extra ->
        mapBudsUiState(state, status is LinkStatus.Connected, extra as? String)
    }.stateIn(scope, SharingStarted.Eagerly, BudsUiState())

    fun setMode(mode: BudsAncMode) {
        val value = when (mode) {
            BudsAncMode.OFF -> 0
            BudsAncMode.ANC -> 1
            BudsAncMode.AMBIENT -> 2
            BudsAncMode.UNKNOWN -> return
        }
        connection.set(Command.ANC_MODE, value)
    }
}
