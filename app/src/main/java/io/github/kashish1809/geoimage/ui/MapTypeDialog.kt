package io.github.kashish1809.geoimage.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Satellite
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.data.AppSettings
import io.github.kashish1809.geoimage.data.MapType
import io.github.kashish1809.geoimage.ui.theme.LocalHighlight
import io.github.kashish1809.geoimage.ui.theme.Muted

/**
 * Picks the stamp's map type. Each row shows a small map of where you are, drawn in that type.
 * Types that need a Google key are greyed out with a line saying so.
 */
@Composable
fun MapTypeDialog(vm: MainViewModel, settings: AppSettings, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(vertical = 20.dp)) {
                Text(
                    "Map type",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp),
                )
                MapType.entries.forEach { type ->
                    MapTypeRow(
                        vm = vm,
                        type = type,
                        available = settings.mapTypeAvailable(type),
                        selected = settings.mapTypeInUse == type,
                    ) {
                        vm.updateSettings { it.copy(mapType = type) }
                        onDismiss()
                    }
                }
            }
        }
    }
}

@Composable
private fun MapTypeRow(vm: MainViewModel, type: MapType, available: Boolean, selected: Boolean, onPick: () -> Unit) {
    // Each preview is fetched once while the dialog is open; tiles come from the same cache as the stamp.
    val preview by produceState<Bitmap?>(null, type, available) {
        value = if (available) runCatching { vm.mapPreview(type) }.getOrNull() else null
    }
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, enabled = available, role = Role.RadioButton, onClick = onPick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF2A2A2A)),
            contentAlignment = Alignment.Center,
        ) {
            val bitmap = preview
            if (bitmap != null) {
                Image(bitmap.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(type.icon(), contentDescription = null, tint = Muted)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(type.label, color = if (available) Color.Unspecified else Muted, style = MaterialTheme.typography.titleMedium)
            if (!available) {
                Text("Needs Google Maps and your key", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (selected) Icon(Icons.Filled.CheckCircle, contentDescription = "Chosen", tint = LocalHighlight.current)
    }
}

private fun MapType.icon(): ImageVector = when (this) {
    MapType.STANDARD -> Icons.Outlined.Map
    MapType.SATELLITE -> Icons.Outlined.Satellite
    MapType.TERRAIN -> Icons.Outlined.Terrain
    MapType.HYBRID -> Icons.Outlined.Layers
}
