package io.github.kashish1809.geoimage.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kashish1809.geoimage.BuildConfig
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.update.InstallState
import io.github.kashish1809.geoimage.ui.theme.LocalHighlight
import io.github.kashish1809.geoimage.ui.theme.Muted
import java.util.Locale

/**
 * Offers a newer release from GitHub. Update now downloads the APK inside the app, checks it, and
 * opens Android's installer, which asks the user to confirm.
 */
@Composable
fun UpdateDialog(vm: MainViewModel) {
    val update by vm.availableUpdate.collectAsStateWithLifecycle()
    val shown = update ?: return
    val state by vm.installState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var needsPermission by remember { mutableStateOf(false) }

    fun askPermission() {
        needsPermission = true
        vm.offerUpdateAgain()
        startSafely(context, vm.updateInstaller.allowInstallsIntent())
    }

    // Asked before downloading: Android closes GeoImage when this is allowed, which would waste the download.
    fun updateNow() {
        if (vm.updateInstaller.canInstall()) {
            needsPermission = false
            vm.downloadUpdate()
        } else {
            askPermission()
        }
    }

    fun install(file: java.io.File) {
        if (!vm.updateInstaller.canInstall()) {
            askPermission()
            return
        }
        needsPermission = false
        startSafely(context, vm.updateInstaller.installIntent(file))
    }

    AlertDialog(
        onDismissRequest = { if (state !is InstallState.Downloading) vm.dismissUpdate(skip = false) },
        title = { Text("GeoImage ${shown.version} is out") },
        text = {
            Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                Text("You have ${BuildConfig.VERSION_NAME}.", color = Muted, style = MaterialTheme.typography.bodySmall)
                when (val s = state) {
                    is InstallState.Downloading -> {
                        Spacer(Modifier.height(12.dp))
                        val p = s.progress
                        Text(if (p == null) "Downloading…" else String.format(Locale.US, "Downloading… %d%%", (p * 100).toInt()))
                        Spacer(Modifier.height(8.dp))
                        if (p == null) {
                            LinearProgressIndicator(Modifier.fillMaxWidth(), color = LocalHighlight.current)
                        } else {
                            LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth(), color = LocalHighlight.current)
                        }
                    }
                    is InstallState.Ready -> {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (needsPermission) {
                                "Turn on \"Allow from this source\" for GeoImage, come back, then tap Install."
                            } else {
                                "Downloaded. Android will ask you to confirm the install. Your photos and settings stay."
                            }
                        )
                    }
                    is InstallState.Failed -> {
                        Spacer(Modifier.height(12.dp))
                        Text(s.message, color = MaterialTheme.colorScheme.error)
                    }
                    InstallState.Idle -> if (needsPermission) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Turn on \"Allow from this source\" for GeoImage, then tap Update now. Android may close " +
                                "GeoImage when you do. Open it again and this comes back after a few seconds."
                        )
                    } else if (shown.notes.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(shown.notes)
                    }
                }
            }
        },
        // Stacked, so the buttons never squeeze each other's words.
        confirmButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(0.dp)) {
                when (val s = state) {
                    is InstallState.Downloading -> TextButton(onClick = { vm.cancelUpdateDownload() }) { Text("Cancel") }
                    is InstallState.Ready -> {
                        TextButton(onClick = { install(s.file) }) { Text("Install") }
                        TextButton(onClick = { vm.dismissUpdate(skip = false) }) { Text("Later") }
                    }
                    is InstallState.Failed -> {
                        if (shown.apkUrl != null) TextButton(onClick = { vm.downloadUpdate() }) { Text("Try again") }
                        TextButton(onClick = {
                            openLink(context, shown.pageUrl)
                            vm.dismissUpdate(skip = false)
                        }) { Text("Open the release page") }
                        TextButton(onClick = { vm.dismissUpdate(skip = false) }) { Text("Later") }
                    }
                    InstallState.Idle -> {
                        if (shown.apkUrl != null) {
                            TextButton(onClick = { updateNow() }) { Text("Update now") }
                        } else {
                            TextButton(onClick = {
                                openLink(context, shown.pageUrl)
                                vm.dismissUpdate(skip = false)
                            }) { Text("Open the release page") }
                        }
                        TextButton(onClick = { vm.dismissUpdate(skip = true) }) { Text("Skip this version") }
                        TextButton(onClick = { vm.dismissUpdate(skip = false) }) { Text("Later") }
                    }
                }
            }
        },
    )
}

fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No browser to open the download", Toast.LENGTH_SHORT).show()
    }
}
