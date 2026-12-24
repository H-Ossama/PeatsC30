package io.github.omegadestroyer.pairfree.status

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import io.github.omegadestroyer.pairfree.MainActivity
import io.github.omegadestroyer.pairfree.R
import io.github.omegadestroyer.pairfree.bluetooth.LinkStatus
import io.github.omegadestroyer.pairfree.bluetooth.Paired
import io.github.omegadestroyer.pairfree.hub
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/** Keeps the shared C30 SPP connection alive while the status notification is active. */
class StatusService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val interactive = MutableStateFlow(false)
    private var device: Paired? = null
    private var showOnConnection = false
    private var watching = false
    private var foregroundStarted = false
    private var receiverRegistered = false
    private var lastNotice: BudsUiState? = null
    private lateinit var popup: C30PopupOverlay

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            interactive.value = getSystemService(PowerManager::class.java).isInteractive
            if (!interactive.value) hub.connection.cancelTelemetryPoll()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        popup = C30PopupOverlay(this)
        createChannel(this)
        interactive.value = getSystemService(PowerManager::class.java).isInteractive
        ContextCompat.registerReceiver(this, screen, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true
    }

    @SuppressLint("MissingPermission") // pairedEarbuds checks Bluetooth permission.
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val address = intent?.getStringExtra(EXTRA_ADDRESS)
            ?: hub.prefs.getString(KEY_ADDRESS, null)
        val target = if (hub.hasPermission()) hub.pairedEarbuds().firstOrNull { it.address == address } else null
        // Start foreground promptly even when a previously saved device is no longer available.
        if (!foregroundStarted) {
            ServiceCompat.startForeground(this, NOTICE_ID, C30Notification.build(this, hub.c30Repository.uiState.value),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            foregroundStarted = true
        }
        if (target == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        device = target
        if (intent?.getBooleanExtra("show_popup_on_connection", false) == true) showOnConnection = true
        C30CompanionService.observe(this, target.address)
        hub.prefs.edit().putString(KEY_ADDRESS, target.address).apply()
        hub.notification(holds = true)
        when (intent?.action) {
            ACTION_ANC -> hub.c30Repository.setMode(BudsAncMode.ANC)
            ACTION_AMBIENT -> hub.c30Repository.setMode(BudsAncMode.AMBIENT)
            ACTION_OFF -> hub.c30Repository.setMode(BudsAncMode.OFF)
            ACTION_RECONNECT -> hub.connection.connect(target)
            ACTION_POPUP -> if (!hub.screenVisibility.value) popup.show(hub.c30Repository.uiState.value)
            else -> if (currentAddress() != target.address) hub.connection.connect(target)
        }
        if (!watching) {
            watching = true
            watch()
        }
        return START_STICKY
    }

    private fun currentAddress(): String? = when (val status = hub.connection.status.value) {
        is LinkStatus.Connected -> status.device.address
        is LinkStatus.Connecting -> status.device.address
        is LinkStatus.Reconnecting -> status.device.address
        else -> null
    }

    private fun watch() {
        val repository = hub.c30Repository
        scope.launch {
            hub.screenVisibility.collect { visible ->
                if (visible) {
                    showOnConnection = false
                    popup.hide()
                }
            }
        }
        scope.launch {
            repository.uiState.collect { state ->
                popup.render(state)
                if (state != lastNotice && canNotify(this@StatusService)) {
                    lastNotice = state
                    @SuppressLint("MissingPermission")
                    fun post() = NotificationManagerCompat.from(this@StatusService)
                        .notify(NOTICE_ID, C30Notification.build(this@StatusService, state))
                    post()
                }
            }
        }
        scope.launch {
            hub.connection.status.map { it is LinkStatus.Connected }.distinctUntilChanged().collect { connected ->
                if (connected) {
                    yield()
                    hub.connection.pollTelemetry()
                    if (showOnConnection) {
                        showOnConnection = false
                        if (!hub.screenVisibility.value) popup.show(repository.uiState.value)
                    }
                }
            }
        }
        scope.launch {
            combine(interactive, hub.connection.status) { screenOn, status -> screenOn && status is LinkStatus.Connected }
                .distinctUntilChanged().collectLatest { enabled ->
                    if (enabled) while (true) {
                        delay(POLL_MS)
                        hub.connection.pollTelemetry()
                    }
                }
        }
        scope.launch {
            hub.connection.userCommands.collect { hub.connection.pollTelemetry() }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        popup.hide()
        if (receiverRegistered) unregisterReceiver(screen)
        hub.notification(holds = false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        const val CHANNEL = "c30_connection"
        private const val NOTICE_ID = 1
        private const val POLL_MS = 90_000L
        private const val EXTRA_ADDRESS = "address"
        private const val KEY_ADDRESS = "c30_service_address"
        private const val ACTION_SHOW = "io.github.omegadestroyer.pairfree.c30.SHOW"
        internal const val ACTION_ANC = "io.github.omegadestroyer.pairfree.c30.ANC"
        internal const val ACTION_AMBIENT = "io.github.omegadestroyer.pairfree.c30.AMBIENT"
        internal const val ACTION_OFF = "io.github.omegadestroyer.pairfree.c30.OFF"
        internal const val ACTION_RECONNECT = "io.github.omegadestroyer.pairfree.c30.RECONNECT"
        internal const val ACTION_POPUP = "io.github.omegadestroyer.pairfree.c30.POPUP"

        fun createChannel(context: Context) {
            val channel = NotificationChannel(CHANNEL, context.getString(R.string.status_channel), NotificationManager.IMPORTANCE_LOW)
            channel.description = context.getString(R.string.status_channel_description)
            channel.setShowBadge(false)
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        /** Start from a visible activity or an eligible companion-device event. */
        fun startForDevice(context: Context, address: String, showPopup: Boolean = false) {
            val intent = Intent(context, StatusService::class.java).setAction(ACTION_SHOW).putExtra(EXTRA_ADDRESS, address)
                .putExtra("show_popup_on_connection", showPopup)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: IllegalStateException) {
                // Android may refuse a background start.
            }
        }

        fun stop(context: Context, address: String? = null) {
            val status = context.hub.connection.status.value
            val current = when (status) {
                is LinkStatus.Connected -> status.device.address
                is LinkStatus.Connecting -> status.device.address
                is LinkStatus.Reconnecting -> status.device.address
                else -> null
            }
            if (address == null || current == null || current == address) context.stopService(Intent(context, StatusService::class.java))
        }
    }
}

/** Receives the system's Bluetooth connection broadcasts. */
class ConnectionReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission") // Bluetooth broadcasts require the granted connection permission.
    override fun onReceive(context: Context, intent: Intent) {
        if (!context.hub.hasPermission()) return
        val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java) ?: return
        io.github.omegadestroyer.pairfree.widget.PairFreeWidget.requestRefresh(context)
        when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                if (CompanionLink.isAssociated(context, device.address) &&
                    context.hub.pairedEarbuds().any { it.address == device.address }) {
                    StatusService.startForDevice(context, device.address, showPopup = true)
                }
            }
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                val status = context.hub.connection.status.value
                val address = when (status) {
                    is LinkStatus.Connected -> status.device.address
                    is LinkStatus.Connecting -> status.device.address
                    is LinkStatus.Reconnecting -> status.device.address
                    else -> null
                }
                if (address == device.address) context.hub.connection.disconnect()
            }
        }
    }
}

internal object C30Notification {
    fun build(context: Context, state: BudsUiState): Notification {
        fun battery(value: Int?) = value?.let { "$it%" } ?: "—"
        val connection = if (state.isConnected) {
            val codec = state.codec ?: "LDAC".takeIf { state.ldacEnabled }
            listOfNotNull(context.getString(R.string.c30_connected), codec).joinToString(" · ")
        } else context.getString(R.string.c30_disconnected)
        val levels = "L ${battery(state.leftBattery)}  ·  ${context.getString(R.string.c30_case)} ${battery(state.caseBattery)}  ·  R ${battery(state.rightBattery)}"
        fun action(action: String): PendingIntent = PendingIntent.getService(context, action.hashCode(),
            Intent(context, StatusService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(context, 0,
            Intent(context, C30PopupActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = NotificationCompat.Builder(context, StatusService.CHANNEL)
            .setSmallIcon(R.drawable.ic_status)
            .setColor(android.graphics.Color.rgb(40, 105, 237))
            .setContentTitle("SOUNDPEATS C30")
            .setContentText("$connection · $levels")
            .setStyle(NotificationCompat.BigTextStyle().bigText("$connection\n$levels"))
            .setContentIntent(open)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (state.isConnected) {
            builder.addAction(R.drawable.c30_action_off, context.getString(R.string.c30_off), action(StatusService.ACTION_OFF))
            builder.addAction(R.drawable.c30_action_ambient, context.getString(R.string.c30_ambient), action(StatusService.ACTION_AMBIENT))
            builder.addAction(R.drawable.c30_action_anc, context.getString(R.string.c30_anc), action(StatusService.ACTION_ANC))
        } else {
            builder.addAction(R.drawable.c30_action_anc, "Reconnect", action(StatusService.ACTION_RECONNECT))
        }
        return builder.build()
    }
}
