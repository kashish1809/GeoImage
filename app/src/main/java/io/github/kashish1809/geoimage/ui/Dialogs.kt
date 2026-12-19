package io.github.kashish1809.geoimage.ui

import android.graphics.Bitmap
import android.location.Location
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.produceState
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
import io.github.kashish1809.geoimage.stamp.ReportColor
import io.github.kashish1809.geoimage.stamp.StampBackground
import io.github.kashish1809.geoimage.stamp.StampData
import io.github.kashish1809.geoimage.stamp.StampAlign
import io.github.kashish1809.geoimage.stamp.StampPosition
import io.github.kashish1809.geoimage.stamp.StampRenderer
import io.github.kashish1809.geoimage.stamp.StampTemplate
import io.github.kashish1809.geoimage.stamp.StampTextColor
import io.github.kashish1809.geoimage.stamp.StampTextSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import io.github.kashish1809.geoimage.ui.theme.Muted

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
    location: Location?,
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
                    color = Muted,
                )
                Spacer(Modifier.height(8.dp))
                TextButton(enabled = location != null, onClick = {
                    title = currentAddress?.title.orEmpty()
                    address = currentAddress?.fullAddress.orEmpty()
                    location?.let {
                        lat = String.format(Locale.US, "%.6f", it.latitude)
                        lng = String.format(Locale.US, "%.6f", it.longitude)
                    }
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
                    color = Muted,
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
                        Text("Saved next to it with _original in the name", style = MaterialTheme.typography.bodySmall, color = Muted)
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
    logo: Bitmap?,
    onDismiss: () -> Unit,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    onPickLogo: () -> Unit,
    onRemoveLogo: () -> Unit,
) {
    val activeLogo = logo.takeIf { settings.useLogo }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stamp design") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                StampTemplate.entries.forEach { template ->
                    val selected = settings.template == template
                    // Drawn in the background so the dialog opens and scrolls without stutter.
                    val preview by produceState<Bitmap?>(null, template, settings, map, activeLogo) {
                        value = withContext(Dispatchers.Default) {
                            StampRenderer.render(
                                720,
                                StampData.SAMPLE.copy(note = settings.note),
                                settings.copy(template = template, stampPosition = StampPosition.BOTTOM).toStampOptions(),
                                map,
                                logo = activeLogo,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, if (selected) Color.White else Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                            .background(Color(0xFF6E6E6E))
                            .clickable { onChange { it.copy(template = template) } }
                            .padding(8.dp),
                    ) {
                        Text(template.label, color = Color.White, style = MaterialTheme.typography.titleSmall)
                        Text(template.description, color = Muted, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        preview?.let {
                            Image(
                                bitmap = it.asImageBitmap(),
                                contentDescription = "${template.label} preview",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } ?: Spacer(Modifier.height(72.dp))
                    }
                }
                if (settings.template == StampTemplate.REPORTING) {
                    Spacer(Modifier.height(8.dp))
                    Text("Reporting label", style = MaterialTheme.typography.titleSmall)
                    ChoiceRow("Quick pick", REPORT_LABELS, settings.reportLabel.takeIf { it in REPORT_LABELS }, { it }) { v ->
                        onChange { it.copy(reportLabel = v) }
                    }
                    OutlinedTextField(
                        value = settings.reportLabel,
                        onValueChange = { v -> onChange { it.copy(reportLabel = v.take(MAX_REPORT_LABEL)) } },
                        label = { Text("Label text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ChoiceRow("Label colour", ReportColor.entries, settings.reportColor, { it.label }, { Color(it.argb) }) { v ->
                        onChange { it.copy(reportColor = v) }
                    }
                }
                if (settings.template == StampTemplate.SCAN_LOCATION) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Anyone who scans the QR code on the photo can open the place in a maps app.",
                        color = Muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text("Show on the stamp", style = MaterialTheme.typography.titleSmall)
                ToggleRow("Map", settings.showMap) { v -> onChange { it.copy(showMap = v) } }
                ToggleRow("Address", settings.showAddress) { v -> onChange { it.copy(showAddress = v) } }
                ToggleRow("Plus code", settings.showPlusCode) { v -> onChange { it.copy(showPlusCode = v) } }
                ToggleRow("Latitude and longitude", settings.showCoordinates) { v -> onChange { it.copy(showCoordinates = v) } }
                ToggleRow("Altitude", settings.showAltitude) { v -> onChange { it.copy(showAltitude = v) } }
                ToggleRow("GPS accuracy", settings.showAccuracy) { v -> onChange { it.copy(showAccuracy = v) } }
                ToggleRow("Compass direction", settings.showHeading) { v -> onChange { it.copy(showHeading = v) } }
                ToggleRow("Date and time", settings.showDateTime) { v -> onChange { it.copy(showDateTime = v) } }
                ToggleRow("Note", settings.showNote) { v -> onChange { it.copy(showNote = v) } }
                ToggleRow("Country flag", settings.showFlag) { v -> onChange { it.copy(showFlag = v) } }
                ToggleRow("GeoImage tag", settings.showBrand) { v -> onChange { it.copy(showBrand = v) } }

                Spacer(Modifier.height(8.dp))
                Text("Style", style = MaterialTheme.typography.titleSmall)
                ChoiceRow("Position", StampPosition.entries, settings.stampPosition, { it.label }) { v ->
                    onChange { it.copy(stampPosition = v) }
                }
                // Only shows on sideways photos, where the stamp is narrower than the photo.
                ChoiceRow("Side", StampAlign.entries, settings.stampAlign, { it.label }) { v ->
                    onChange { it.copy(stampAlign = v) }
                }
                ChoiceRow("Text size", StampTextSize.entries, settings.stampTextSize, { it.label }) { v ->
                    onChange { it.copy(stampTextSize = v) }
                }
                ChoiceRow("Text colour", StampTextColor.entries, settings.stampTextColor, { it.label }, { Color(it.argb) }) { v ->
                    onChange { it.copy(stampTextColor = v) }
                }
                ChoiceRow("Background", StampBackground.entries, settings.stampBackground, { it.label }) { v ->
                    onChange { it.copy(stampBackground = v) }
                }

                Spacer(Modifier.height(8.dp))
                Text("Logo", style = MaterialTheme.typography.titleSmall)
                if (logo != null) {
                    ToggleRow("Show my logo on the stamp", settings.useLogo) { v -> onChange { it.copy(useLogo = v) } }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            bitmap = logo.asImageBitmap(),
                            contentDescription = "Your logo",
                            modifier = Modifier.height(40.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = onPickLogo) { Text("Change") }
                        TextButton(onClick = onRemoveLogo) { Text("Remove") }
                    }
                } else {
                    Text(
                        "Add your own logo or picture to the corner of the stamp.",
                        color = Muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = onPickLogo) { Text("Choose a picture") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

private val REPORT_LABELS = listOf("Check In", "Check Out", "Site Visit", "Delivered", "Inspection")
private const val MAX_REPORT_LABEL = 24

/** A label and a row of options to pick one from. [swatch] adds a colour dot to each option. */
@Composable
fun <T> ChoiceRow(
    label: String,
    options: List<T>,
    selected: T?,
    optionLabel: (T) -> String,
    swatch: ((T) -> Color)? = null,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) Color.White else Color(0x22FFFFFF))
                        .clickable { onSelect(option) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (swatch != null) {
                        Box(
                            Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(swatch(option))
                                .border(1.dp, Color(0x66000000), CircleShape)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        optionLabel(option),
                        color = if (isSelected) Color.Black else Color.White,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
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
