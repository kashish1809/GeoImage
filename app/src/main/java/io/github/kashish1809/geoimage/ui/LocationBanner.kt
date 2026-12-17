package io.github.kashish1809.geoimage.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.kashish1809.geoimage.location.LocationIssue
import io.github.kashish1809.geoimage.ui.theme.Amber

/** Says why the stamp has no location, or a rough one, with a button to the setting that fixes it. */
@Composable
fun LocationBanner(issue: LocationIssue, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val message = when (issue) {
        LocationIssue.NotAllowed -> "Location access is off, so photos won't have an address."
        LocationIssue.SwitchedOff -> "Your phone's location is off, so photos won't have an address."
        LocationIssue.ApproximateOnly -> "Only approximate location is allowed, so the address may be wrong."
        is LocationIssue.Weak -> "GPS is only accurate to about ${issue.accuracyM} m. Step outside or wait a moment."
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xCC000000), RoundedCornerShape(12.dp))
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.LocationOff, contentDescription = null, tint = Amber, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            message,
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 12.dp),
        )
        when (issue) {
            LocationIssue.SwitchedOff -> TextButton(onClick = { openLocationSettings(context) }) { Text("Turn on") }
            LocationIssue.NotAllowed, LocationIssue.ApproximateOnly ->
                TextButton(onClick = { openAppSettings(context) }) { Text("Open settings") }
            is LocationIssue.Weak -> Unit
        }
    }
}

fun openAppSettings(context: Context) = startSafely(
    context,
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
)

private fun openLocationSettings(context: Context) =
    startSafely(context, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
