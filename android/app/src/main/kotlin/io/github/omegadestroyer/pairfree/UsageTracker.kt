package io.github.omegadestroyer.pairfree

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import io.github.omegadestroyer.pairfree.status.BudsAncMode
import io.github.omegadestroyer.pairfree.bluetooth.LinkStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate

/** Local estimates sampled while the app or its connected-device service is running. */
data class UsageDay(
    val date: String,
    val connectedSeconds: Long = 0,
    val playingSeconds: Long = 0,
    val volumeSeconds: Long = 0,
    val volumeWeight: Long = 0,
    val peakVolume: Int = 0,
    val sessions: Int = 0,
    val ancSeconds: Long = 0,
    val ambientSeconds: Long = 0,
    val offSeconds: Long = 0,
) {
    val averageVolume: Int? get() = if (volumeSeconds > 0) (volumeWeight / volumeSeconds).toInt() else null
}

/** Attribute the sampled interval to the mode reported at its start. */
internal fun UsageDay.withModeSample(mode: BudsAncMode, seconds: Long): UsageDay {
    val elapsed = seconds.coerceAtLeast(0)
    return when (mode) {
        BudsAncMode.ANC -> copy(ancSeconds = ancSeconds + elapsed)
        BudsAncMode.AMBIENT -> copy(ambientSeconds = ambientSeconds + elapsed)
        BudsAncMode.OFF -> copy(offSeconds = offSeconds + elapsed)
        BudsAncMode.UNKNOWN -> this
    }
}

class UsageTracker(private val context: Context, private val hub: Hub, scope: CoroutineScope) {
    private val prefs = context.getSharedPreferences("c30_usage", Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(load())
    val days = mutable.asStateFlow()

    private fun load(): List<UsageDay> = try {
        val json = JSONObject(prefs.getString("days", "{}") ?: "{}")
        json.keys().asSequence().mapNotNull { key ->
            json.optJSONObject(key)?.let { row ->
                UsageDay(key, row.optLong("connected"), row.optLong("playing"), row.optLong("volumeSeconds"),
                    row.optLong("weight"), row.optInt("peak"), row.optInt("sessions"),
                    row.optLong("anc"), row.optLong("ambient"), row.optLong("off"))
            }
        }.sortedByDescending { it.date }.toList()
    } catch (_: Exception) { emptyList() }

    private fun save(days: List<UsageDay>) {
        val json = JSONObject()
        for (day in days.take(365)) json.put(day.date, JSONObject().apply {
            put("connected", day.connectedSeconds); put("playing", day.playingSeconds)
            put("volumeSeconds", day.volumeSeconds); put("weight", day.volumeWeight)
            put("peak", day.peakVolume); put("sessions", day.sessions)
            put("anc", day.ancSeconds); put("ambient", day.ambientSeconds); put("off", day.offSeconds)
        })
        prefs.edit().putString("days", json.toString()).apply()
        mutable.value = days.take(365)
    }

    init {
        scope.launch {
            val audio = context.getSystemService(AudioManager::class.java)
            var previousTime = 0L
            var previousAddress: String? = null
            var previousPlaying = false
            var previousVolume: Int? = null
            var previousMode = BudsAncMode.UNKNOWN
            while (true) {
                val now = SystemClock.elapsedRealtime()
                val address = if (hub.hasPermission()) hub.pairedEarbuds()
                    .firstOrNull { it.name.contains("C30", ignoreCase = true) && hub.audio.connected(it.address) == true }?.address else null
                val max = audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 0
                val volume = if (max > 0) ((audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0) * 100 / max) else null
                val playing = audio?.isMusicActive == true
                val controlAddress = (hub.connection.status.value as? LinkStatus.Connected)?.device?.address
                val buds = hub.c30Repository.uiState.value
                val mode = if (address != null && address == controlAddress && buds.isConnected)
                    buds.ancMode else BudsAncMode.UNKNOWN
                val date = LocalDate.now().toString()
                val elapsed = if (previousTime > 0) ((now - previousTime) / 1000).coerceIn(0, 45) else 0
                if (address != null) {
                    val same = address == previousAddress
                    val seconds = if (same) elapsed else 0
                    val old = mutable.value.firstOrNull { it.date == date } ?: UsageDay(date)
                    val updated = old.copy(
                        connectedSeconds = old.connectedSeconds + seconds,
                        playingSeconds = old.playingSeconds + if (same && previousPlaying) seconds else 0,
                        volumeSeconds = old.volumeSeconds + if (same && previousVolume != null) seconds else 0,
                        volumeWeight = old.volumeWeight + if (same && previousVolume != null) seconds * previousVolume else 0,
                        peakVolume = maxOf(old.peakVolume, volume ?: 0),
                        sessions = old.sessions + if (!same) 1 else 0,
                    ).withModeSample(previousMode, seconds)
                    save((mutable.value.filterNot { it.date == date } + updated).sortedByDescending { it.date })
                }
                publishWeeklyReport(context, mutable.value)
                previousTime = now
                previousAddress = address
                previousPlaying = playing
                previousVolume = volume
                previousMode = mode
                delay(30_000)
            }
        }
    }
}
