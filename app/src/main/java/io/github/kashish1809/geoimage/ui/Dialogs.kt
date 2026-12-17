package io.github.kashish1809.geoimage.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.kashish1809.geoimage.data.AppSettings
import io.github.kashish1809.geoimage.location.ResolvedAddress
import io.github.kashish1809.geoimage.stamp.StampData
import io.github.kashish1809.geoimage.stamp.StampRenderer
import io.github.kashish1809.geoimage.stamp.StampTemplate
import io.github.kashish1809.geoimage.ui.theme.Amber
import java.util.Locale

@Composable
fun NoteDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Note on the stamp") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(120) },
                label = { Text("Note") },
                placeholder = { Text("e.g. Site visit, plot 14") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text.trim()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun EditAddressDialog(
    settings: AppSettings,
    current: StampData,
    currentAddress: ResolvedAddress?,
    onDismiss: () -> Unit,
    onSave: ((AppSettings) -> AppSettings) -> Unit,
) {
    var enabled by remember { mutableStateOf(settings.manualEnabled) }
    var title by remember { mutableStateOf(settings.manualTitle) }
    var address by remember { mutableStateOf(settings.manualAddress) }
    var lat by remember { mutableStateOf(settings.manualLat?.toString().orEmpty()) }
    var lng by remember { mutableStateOf(settings.manualLng?.toString().orEmpty()) }

    val latValue = lat.trim().toDoubleOrNull()
    val lngValue = lng.trim().toDoubleOrNull()
    val latError = lat.isNotBlank() && (latValue == null || latValue !in -90.0..90.0)
    val lngError = lng.isNotBlank() && (lngValue == null || lngValue !in -180.0..180.0)
    val pairError = lat.isBlank() != lng.isBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit address") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Use my own address", modifier = Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Text(
                    if (enabled) "The stamp and photo location use what you type here."
                    else "The stamp uses your live GPS location.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = {
                    title = currentAddress?.title ?: current.title
                    address = currentAddress?.fullAddress ?: current.address
                    current.latitude?.let { lat = String.format(Locale.US, "%.6f", it) }
                    current.longitude?.let { lng = String.format(Locale.US, "%.6f", it) }
                }) { Text("Fill from current location") }
                OutlinedTextField(
                    value = title, onValueChange = { title = it }, enabled = enabled,
                    label = { Text("Place (city, state, country)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = address, onValueChange = { address = it }, enabled = enabled,
                    label = { Text("Full address") }, minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row {
                    OutlinedTextField(
                        value = lat, onValueChange = { lat = it }, enabled = enabled,
                        label = { Text("Latitude") }, singleLine = true, isError = latError || pairError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = lng, onValueChange = { lng = it }, enabled = enabled,
                        label = { Text("Longitude") }, singleLine = true, isError = lngError || pairError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    "Leave latitude and longitude empty to keep using GPS coordinates.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !(enabled && (latError || lngError || pairError)),
                onClick = {
                    onSave {
                        it.copy(
                            manualEnabled = enabled,
                            manualTitle = title.trim(),
                            manualAddress = address.trim(),
                            manualLat = latValue,
                            manualLng = lngValue,
                        )
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private val folderPattern = Regex("^[A-Za-z0-9 _.-]{1,40}$")

@Composable
fun StorageDialog(
    folder: String,
    keepOriginal: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(folder) }
    var keep by remember { mutableStateOf(keepOriginal) }
    val valid = folderPattern.matches(name.trim()) && !name.trim().startsWith(".")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Storage") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    isError = !valid,
                    supportingText = {
                        Text(if (valid) "Photos: Pictures/${name.trim()}\nVideos: Movies/${name.trim()}" else "Use letters, numbers, spaces, - _ or .")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Also keep the photo without the stamp")
                        Text("Saved next to it with _original in the name", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    Switch(checked = keep, onCheckedChange = { keep = it })
                }
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onSave(name.trim(), keep) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun TemplateDialog(
    settings: AppSettings,
    map: Bitmap?,
    onDismiss: () -> Unit,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stamp template") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                StampTemplate.entries.forEach { template ->
                    val selected = settings.template == template
                    val preview = remember(template, settings, map) {
                        StampRenderer.render(720, StampData.SAMPLE.copy(note = settings.note), settings.copy(template = template).toStampOptions(), map)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(2.dp, if (selected) Amber else Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                            .background(Color(0xFF3A4A3F))
                            .clickable { onChange { it.copy(template = template) } }
                            .padding(8.dp),
                    ) {
                        Text(template.label, color = if (selected) Amber else Color.White, style = MaterialTheme.typography.titleSmall)
                        Text(template.description, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        Image(
                            bitmap = preview.asImageBitmap(),
                            contentDescription = "${template.label} preview",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Show on the stamp", style = MaterialTheme.typography.titleSmall)
                ToggleRow("Map", settings.showMap) { v -> onChange { it.copy(showMap = v) } }
                ToggleRow("Address", settings.showAddress) { v -> onChange { it.copy(showAddress = v) } }
                ToggleRow("Plus code", settings.showPlusCode) { v -> onChange { it.copy(showPlusCode = v) } }
                ToggleRow("Latitude and longitude", settings.showCoordinates) { v -> onChange { it.copy(showCoordinates = v) } }
                ToggleRow("Date and time", settings.showDateTime) { v -> onChange { it.copy(showDateTime = v) } }
                ToggleRow("Note", settings.showNote) { v -> onChange { it.copy(showNote = v) } }
                ToggleRow("Country flag", settings.showFlag) { v -> onChange { it.copy(showFlag = v) } }
                ToggleRow("GeoImage tag", settings.showBrand) { v -> onChange { it.copy(showBrand = v) } }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
