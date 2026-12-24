package io.github.kashish1809.geoimage.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.kashish1809.geoimage.media.FolderImport

/**
 * Asks for what GeoImage needs to show the photos already in its folder, in two steps: first photos and
 * videos, then where they were taken. Asking for both at once lets Android settle for less on phones that
 * already allowed media location in an older version, so the photos stayed hidden.
 *
 * If Android still doesn't give access to all photos, for example because it doesn't show its question
 * again, a short message offers to open GeoImage's page in Android's settings with the exact steps.
 *
 * Returns the function to call when the person asks to see their earlier photos. [onDone] runs once the
 * asking is over, with true when GeoImage can now read at least some of the folder.
 */
@Composable
fun rememberEarlierPhotosAccess(onDone: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    var showSettingsHelp by remember { mutableStateOf(false) }

    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        onDone(FolderImport.hasAccess(context))
    }
    val askPhotos = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        when {
            !FolderImport.hasAccess(context) || FolderImport.hasOnlyPartAccess(context) -> {
                showSettingsHelp = true
                // Photos picked on Android 14 can still be shown while the person decides.
                if (FolderImport.hasAccess(context)) onDone(true)
            }
            needsMediaLocation(context) -> askLocation.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
            else -> onDone(true)
        }
    }

    if (showSettingsHelp) {
        AlertDialog(
            onDismissRequest = { showSettingsHelp = false },
            title = { Text("Allow all photos") },
            text = {
                Text(
                    "Android hasn't given GeoImage access to all your photos, so some earlier photos can't be shown. " +
                        "In GeoImage's settings, open Permissions, then Photos and videos, and choose Allow all. " +
                        "If it already says Allowed, choose Don't allow and then Allow all.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSettingsHelp = false
                    openAppSettings(context)
                }) { Text("Open settings") }
            },
            dismissButton = { TextButton(onClick = { showSettingsHelp = false }) { Text("Not now") } },
        )
    }

    return {
        when {
            FolderImport.hasAccess(context) && !FolderImport.hasOnlyPartAccess(context) ->
                if (needsMediaLocation(context)) askLocation.launch(Manifest.permission.ACCESS_MEDIA_LOCATION) else onDone(true)
            else -> askPhotos.launch(FolderImport.readPermissions())
        }
    }
}

private fun needsMediaLocation(context: Context) =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !context.hasPermission(Manifest.permission.ACCESS_MEDIA_LOCATION)

private fun openAppSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
