package io.github.omegadestroyer.pairfree.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.View
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.omegadestroyer.pairfree.R
import io.github.omegadestroyer.pairfree.bluetooth.Paired
import io.github.omegadestroyer.pairfree.hub
import io.github.omegadestroyer.pairfree.status.C30PopupCard
import io.github.omegadestroyer.pairfree.status.CompanionLink
import io.github.omegadestroyer.pairfree.ui.theme.Look

@Composable
internal fun rememberOverlayPermission(): Boolean {
    val context = LocalContext.current
    var granted by remember(context) { mutableStateOf(Settings.canDrawOverlays(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = Settings.canDrawOverlays(context) }
    return granted
}

private fun openOverlaySettings(context: Context) {
    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName))
    runCatching { context.startActivity(intent) }.onFailure {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)))
    }
}

/** A thumbnail drawn from the same card that the mini window displays. */
@Composable
private fun MiniWindowPreview() {
    val context = LocalContext.current
    val preview = remember(context) {
        val width = (360 * context.resources.displayMetrics.density).toInt()
        val card = C30PopupCard(context) {}
        card.render(context.hub.c30Repository.uiState.value)
        card.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        card.layout(0, 0, width, card.measuredHeight)
        Bitmap.createBitmap(width, card.measuredHeight.coerceAtLeast(1), Bitmap.Config.ARGB_8888).also {
            card.draw(Canvas(it))
        }.asImageBitmap()
    }
    Box(Modifier.fillMaxWidth().height(158.dp).clip(RoundedCornerShape(16.dp))
        .background(Look.colors.background).padding(8.dp), contentAlignment = Alignment.Center) {
        Image(preview, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    }
}

@Composable
internal fun MiniWindowPermissionDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AppDialog(stringResource(R.string.mini_window_enable_title), onDismiss) {
        MiniWindowPreview()
        Text(stringResource(R.string.mini_window_enable_body), style = Look.type.body, color = Look.colors.secondaryText)
        AppButton(stringResource(R.string.mini_window_open_settings), {
            onDismiss()
            openOverlaySettings(context)
        }, Modifier.fillMaxWidth(), primary = true)
        AppButton(stringResource(R.string.mini_window_later), onDismiss, Modifier.fillMaxWidth())
    }
}

@Composable
internal fun MiniWindowSetup(device: Paired?) {
    val context = LocalContext.current
    val overlay = rememberOverlayPermission()
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val notifications = remember(refresh) {
        context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    }
    val associated = remember(device?.address, refresh) {
        device?.let { CompanionLink.isAssociated(context, it.address) }
    }
    val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val link = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { refresh++ }
    var linkFailed by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        MiniWindowPreview()
        Text(stringResource(R.string.mini_window_permissions), style = Look.type.title)
        if (overlay && notifications && associated != false) {
            Text(stringResource(R.string.mini_window_ready), color = Look.colors.secondaryText)
        }
        if (!overlay) PermissionExplanation(
            stringResource(R.string.c30_preferences_overlay),
            stringResource(R.string.mini_window_overlay_explanation),
            stringResource(R.string.mini_window_open_settings),
        ) { openOverlaySettings(context) }
        if (!notifications) PermissionExplanation(
            stringResource(R.string.mini_window_notifications),
            stringResource(R.string.mini_window_notifications_explanation),
            stringResource(R.string.mini_window_enable),
        ) {
            if (Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                notify.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }
        }
        if (device != null && associated == false) PermissionExplanation(
            stringResource(R.string.mini_window_background),
            stringResource(R.string.mini_window_background_explanation),
            stringResource(R.string.mini_window_enable),
        ) {
            linkFailed = false
            CompanionLink.associate(context, device.address,
                { link.launch(IntentSenderRequest.Builder(it).build()) }, { linkFailed = true })
        }
        if (linkFailed) Text(stringResource(R.string.mini_window_link_failed), color = Look.colors.destructive)
    }
}

@Composable
private fun PermissionExplanation(title: String, explanation: String, action: String, onClick: () -> Unit) {
    Panel {
        Text(title, style = Look.type.heading)
        Text(explanation, style = Look.type.body, color = Look.colors.secondaryText)
        AppButton(action, onClick, Modifier.fillMaxWidth())
    }
}
