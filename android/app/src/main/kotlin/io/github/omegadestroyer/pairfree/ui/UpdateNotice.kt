package io.github.omegadestroyer.pairfree.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.omegadestroyer.pairfree.BuildConfig
import io.github.omegadestroyer.pairfree.R
import io.github.omegadestroyer.pairfree.ui.theme.Look
import io.github.omegadestroyer.pairfree.updates.GitHubUpdates
import kotlinx.coroutines.launch

@Composable
internal fun CheckForUpdates() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch { GitHubUpdates.check(context) }
    }
}

@Composable
internal fun UpdateNotice() {
    val release by GitHubUpdates.available.collectAsStateWithLifecycle()
    val current = release ?: return
    val context = LocalContext.current
    Panel {
        Text(stringResource(R.string.update_available, current.tag), style = Look.type.heading)
        Text(stringResource(R.string.update_description), style = Look.type.small, color = Look.colors.secondaryText)
        AppButton(stringResource(R.string.update_view_release), {
            val repo = BuildConfig.GITHUB_REPOSITORY.split("/")
            val uri = Uri.Builder().scheme("https").authority("github.com")
                .appendPath(repo[0]).appendPath(repo[1]).appendPath("releases").appendPath("tag")
                .appendPath(current.tag).build()
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }, Modifier.fillMaxWidth(), primary = true)
    }
}
