package io.github.kashish1809.geoimage.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kashish1809.geoimage.BuildConfig
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.ui.theme.Muted

/** Offers a newer release from GitHub. Download opens the APK in the browser to install. */
@Composable
fun UpdateDialog(vm: MainViewModel) {
    val update by vm.availableUpdate.collectAsStateWithLifecycle()
    val shown = update ?: return
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = { vm.dismissUpdate(skip = false) },
        title = { Text("GeoImage ${shown.version} is out") },
        text = {
            Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                Text("You have ${BuildConfig.VERSION_NAME}.", color = Muted, style = MaterialTheme.typography.bodySmall)
                if (shown.notes.isNotBlank()) Text(shown.notes, modifier = Modifier.heightIn(min = 0.dp))
            }
        },
        // Stacked, so the three buttons never squeeze each other's words.
        confirmButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(0.dp)) {
                TextButton(onClick = {
                    openLink(context, shown.apkUrl ?: shown.pageUrl)
                    vm.dismissUpdate(skip = false)
                }) { Text("Download") }
                TextButton(onClick = { vm.dismissUpdate(skip = true) }) { Text("Skip this version") }
                TextButton(onClick = { vm.dismissUpdate(skip = false) }) { Text("Later") }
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
