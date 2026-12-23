package io.github.omegadestroyer.pairfree.status

import android.annotation.SuppressLint
import android.companion.AssociationInfo
import android.companion.CompanionDeviceManager
import android.companion.CompanionDeviceService
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.os.Build
import io.github.omegadestroyer.pairfree.hub

/** Observes the user-associated C30 so Android can restart its connected-device service. */
class C30CompanionService : CompanionDeviceService() {
    @Deprecated("Legacy presence callback")
    override fun onDeviceAppeared(address: String) = appeared(address)

    private fun appeared(address: String?) {
        if (address == null || !hub.hasPermission() || !CompanionLink.isAssociated(this, address)) return
        if (hub.pairedEarbuds().any { it.address.equals(address, ignoreCase = true) }) {
            StatusService.startForDevice(this, address)
        }
    }

    companion object {
        /** Call after the system association has been confirmed. */
        fun observe(context: Context, address: String) {
            if (!CompanionLink.isAssociated(context, address)) return
            val manager = context.getSystemService(CompanionDeviceManager::class.java) ?: return
            try {
                @Suppress("DEPRECATION")
                manager.startObservingDevicePresence(address)
            } catch (_: SecurityException) {
                // The association or permission may have been removed.
            } catch (_: IllegalArgumentException) {
            }
        }
    }
}
