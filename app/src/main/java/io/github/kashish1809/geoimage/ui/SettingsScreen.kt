@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.kashish1809.geoimage.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kashish1809.geoimage.BuildConfig
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.data.CoordinateFormat
import io.github.kashish1809.geoimage.data.DateFormatOption
import io.github.kashish1809.geoimage.data.MapType
import io.github.kashish1809.geoimage.data.PhotoQuality
import io.github.kashish1809.geoimage.data.VideoQuality
import io.github.kashish1809.geoimage.map.MapThumbnailProvider
import kotlin.math.roundToInt
import io.github.kashish1809.geoimage.ui.theme.Muted

@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    Scaffold(
        topBar = { TopAppBar(title = { Text("Settings") }, navigationIcon = { BackButton(onBack) }) }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Section("Date format")
            DateFormatOption.entries.forEach { option ->
                RadioRow(option.label, s.dateFormat == option) { vm.updateSettings { it.copy(dateFormat = option) } }
            }
            ToggleRow("24-hour clock", s.use24Hour) { v -> vm.updateSettings { it.copy(use24Hour = v) } }

            Section("Coordinates")
            CoordinateFormat.entries.forEach { option ->
                RadioRow(option.label, s.coordinateFormat == option) { vm.updateSettings { it.copy(coordinateFormat = option) } }
            }

            Section("Map thumbnail")
            val satelliteReady = MapThumbnailProvider.satelliteAvailable
            MapType.entries.forEach { option ->
                val enabled = option == MapType.STANDARD || satelliteReady
                RadioRow(option.label, s.mapType == option && enabled, enabled) {
                    vm.updateSettings { it.copy(mapType = option) }
                }
            }
            if (!satelliteReady) {
                Text(
                    "Satellite needs a satellite map provider set in gradle.properties (geoimage.satelliteTileUrl). See the README.",
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text("Zoom level: ${s.mapZoom} (${zoomHint(s.mapZoom)})")
            Slider(
                value = s.mapZoom.toFloat(),
                onValueChange = { v -> vm.updateSettings { it.copy(mapZoom = v.roundToInt()) } },
                valueRange = 12f..19f,
                steps = 6,
            )

            Section("Camera")
            ToggleRow("Volume buttons take a photo or start a video", s.volumeShutter) { v -> vm.updateSettings { it.copy(volumeShutter = v) } }
            ToggleRow("Shutter sound", s.shutterSound) { v -> vm.updateSettings { it.copy(shutterSound = v) } }
            ToggleRow("Show a level line on the viewfinder", s.showLevel) { v -> vm.updateSettings { it.copy(showLevel = v) } }

            Section("Saving")
            Text("Video quality")
            VideoQuality.entries.forEach { option ->
                RadioRow(option.label, s.videoQuality == option) { vm.updateSettings { it.copy(videoQuality = option) } }
            }
            Text("Photo quality")
            PhotoQuality.entries.forEach { option ->
                RadioRow(option.label, s.photoQuality == option) { vm.updateSettings { it.copy(photoQuality = option) } }
            }
            ToggleRow("Also keep the photo without the stamp", s.keepOriginal) { v -> vm.updateSettings { it.copy(keepOriginal = v) } }
            Text("Folder: Pictures/${s.folderName} and Movies/${s.folderName}", color = Muted, style = MaterialTheme.typography.bodySmall)

            Section("About")
            Text("GeoImage ${BuildConfig.VERSION_NAME}")
            Text("Map data ${BuildConfig.TILE_ATTRIBUTION}", color = Muted, style = MaterialTheme.typography.bodySmall)
            if (BuildConfig.SATELLITE_ATTRIBUTION.isNotBlank()) {
                Text("Satellite imagery ${BuildConfig.SATELLITE_ATTRIBUTION}", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            Text("Addresses come from your phone's built-in geocoder.", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun zoomHint(z: Int) = when {
    z <= 13 -> "town"
    z <= 15 -> "neighbourhood"
    z <= 17 -> "street"
    else -> "building"
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(16.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    HorizontalDivider(Modifier.padding(vertical = 6.dp))
}

@Composable
private fun RadioRow(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick, enabled = enabled)
        Text(label, color = if (enabled) Color.Unspecified else Color.Gray)
    }
}
