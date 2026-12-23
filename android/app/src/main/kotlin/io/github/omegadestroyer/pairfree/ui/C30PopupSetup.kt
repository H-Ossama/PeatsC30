package io.github.omegadestroyer.pairfree.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.omegadestroyer.pairfree.status.C30CompanionService
import io.github.omegadestroyer.pairfree.status.CompanionLink

@Composable
internal fun C30PopupSetup(address: String) {
    val context = LocalContext.current
    var associated by remember(address) { mutableStateOf(CompanionLink.isAssociated(context, address)) }
    var overlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var failed by remember { mutableStateOf(false) }
    val link = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        associated = CompanionLink.isAssociated(context, address)
        if (associated) C30CompanionService.observe(context, address)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        overlay = Settings.canDrawOverlays(context)
    }
    Panel {
        Label("C30 popup")
        if (!associated) AppButton("Associate C30 for background reconnect", {
            CompanionLink.associate(context, address, { link.launch(IntentSenderRequest.Builder(it).build()) }, { failed = true })
        }, Modifier.fillMaxWidth())
        if (failed) Label("Association was not completed")
        if (!overlay) AppButton("Allow display over other apps", {
            permission.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName)))
        }, Modifier.fillMaxWidth())
    }
}
