package io.github.kashish1809.geoimage.ui

import io.github.kashish1809.geoimage.weather.WeatherNow
import io.github.kashish1809.geoimage.weather.WeatherFormat
import io.github.kashish1809.geoimage.stamp.StampFormatter
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.kashish1809.geoimage.data.AppSettings
import io.github.kashish1809.geoimage.stamp.ReportColor
import io.github.kashish1809.geoimage.stamp.StampAlign
import io.github.kashish1809.geoimage.stamp.StampBackground
import io.github.kashish1809.geoimage.stamp.StampData
import io.github.kashish1809.geoimage.stamp.StampPosition
import io.github.kashish1809.geoimage.stamp.StampRenderer
import io.github.kashish1809.geoimage.stamp.StampTemplate
import io.github.kashish1809.geoimage.stamp.StampTextColor
import io.github.kashish1809.geoimage.stamp.StampTextSize
import io.github.kashish1809.geoimage.ui.theme.LocalHighlight
import io.github.kashish1809.geoimage.ui.theme.Muted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Stands in for a photo behind the stamp previews, so light and dark stamps both show. */
private val PhotoGrey = Color(0xFF6E6E6E)

/** The sample stamp with the lines and formats that are turned on, so every switch shows in the preview. */
private fun sampleFor(s: AppSettings): StampData {
    val sample = StampData.SAMPLE
    val lat = sample.latitude ?: 0.0
    val lng = sample.longitude ?: 0.0
    return sample.copy(
        note = s.note,
        coordinates = StampFormatter.formatCoordinates(lat, lng, s.coordinateFormat),
        details = StampFormatter.formatDetails(
            altitude = if (s.showAltitude) 8.0 else null,
            accuracyMeters = if (s.showAccuracy) 5f else null,
            heading = if (s.showHeading) 245f else null,
        ),
        fields = StampFormatter.fieldLines(s),
        weather = if (s.showWeather) WeatherFormat.line(WeatherNow(28.0, 2, 12.0, 60, lat, lng, 0L), s.temperatureUnit) else "",
    )
}

/**
 * The stamp design screen. A large live preview stays at the top while the design is picked
 * from a row of small previews, and the rest is split into three tabs: what the stamp shows,
 * how it looks, and the user's own logo.
 */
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
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.systemBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
                    Text("Stamp design", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Done") }
                }

                // The design as it will look, with everything chosen below.
                val preview by produceState<Bitmap?>(null, settings, map, activeLogo) {
                    value = withContext(Dispatchers.Default) {
                        StampRenderer.render(
                            1080,
                            sampleFor(settings),
                            settings.copy(stampPosition = StampPosition.BOTTOM).toStampOptions(),
                            map,
                            logo = activeLogo,
                        )
                    }
                }
                Box(
                    Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .heightIn(min = 120.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(PhotoGrey),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    preview?.let {
                        Image(it.asImageBitmap(), contentDescription = "Stamp preview", contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth())
                    }
                }

                // The five designs, side by side.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StampTemplate.entries.forEach { template ->
                        DesignCard(template, settings, map, activeLogo, selected = settings.template == template) {
                            onChange { it.copy(template = template) }
                        }
                    }
                }

                TabRow(selectedTabIndex = tab) {
                    listOf("Details", "Style", "Logo").forEachIndexed { i, title ->
                        Tab(selected = tab == i, onClick = { tab = i }, text = { Text(title) })
                    }
                }
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    when (tab) {
                        0 -> DetailsTab(settings, onChange)
                        1 -> StyleTab(settings, onChange)
                        else -> LogoTab(settings, logo, onChange, onPickLogo, onRemoveLogo)
                    }
                }
            }
        }
    }
}

/** A small preview of one design with its name, to pick it. */
@Composable
internal fun DesignCard(
    template: StampTemplate,
    settings: AppSettings,
    map: Bitmap?,
    logo: Bitmap?,
    selected: Boolean,
    data: StampData = sampleFor(settings),
    onClick: () -> Unit,
) {
    val thumb by produceState<Bitmap?>(null, settings.copy(template = template), map, logo, data) {
        value = withContext(Dispatchers.Default) {
            StampRenderer.render(
                480,
                data,
                settings.copy(template = template, stampPosition = StampPosition.BOTTOM).toStampOptions(),
                map,
                logo = logo,
            )
        }
    }
    val highlight = LocalHighlight.current
    Column(
        Modifier
            .width(132.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(if (selected) 2.dp else 1.dp, if (selected) highlight else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier.fillMaxWidth().height(80.dp).background(PhotoGrey),
            contentAlignment = Alignment.BottomCenter,
        ) {
            thumb?.let { Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth()) }
        }
        Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(template.label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (selected) Icon(Icons.Filled.Check, contentDescription = "Chosen", tint = highlight, modifier = Modifier.height(16.dp))
        }
    }
}

/** What the stamp shows. Without [live] it leaves out what only the camera knows as it takes a photo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DetailsTab(settings: AppSettings, onChange: ((AppSettings) -> AppSettings) -> Unit, live: Boolean = true) {
    Text(settings.template.description, color = Muted, style = MaterialTheme.typography.bodySmall)
    if (settings.template == StampTemplate.REPORTING) {
        Spacer(Modifier.height(12.dp))
        SectionLabel("Label")
        // The box keeps its own text, so typing fast doesn't lose letters or move the cursor.
        var labelText by rememberSaveable { mutableStateOf(settings.reportLabel) }
        ChoiceRow("Quick pick", REPORT_LABELS, labelText.takeIf { it in REPORT_LABELS }, { it }) { v ->
            labelText = v
            onChange { it.copy(reportLabel = v) }
        }
        OutlinedTextField(
            value = labelText,
            onValueChange = { v ->
                val next = v.take(MAX_REPORT_LABEL)
                labelText = next
                onChange { it.copy(reportLabel = next) }
            },
            label = { Text("Label text") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        ChoiceRow("Label colour", ReportColor.entries, settings.reportColor, { it.label }, { Color(it.argb) }) { v ->
            onChange { it.copy(reportColor = v) }
        }
    }
    Spacer(Modifier.height(12.dp))
    SectionLabel("Show on the stamp")
    val parts: List<Triple<String, Boolean, (AppSettings, Boolean) -> AppSettings>> = listOf(
        Triple("Map", settings.showMap) { s, v -> s.copy(showMap = v) },
        Triple("Address", settings.showAddress) { s, v -> s.copy(showAddress = v) },
        Triple("Plus code", settings.showPlusCode) { s, v -> s.copy(showPlusCode = v) },
        Triple("Coordinates", settings.showCoordinates) { s, v -> s.copy(showCoordinates = v) },
        Triple("Date and time", settings.showDateTime) { s, v -> s.copy(showDateTime = v) },
        Triple("Note", settings.showNote) { s, v -> s.copy(showNote = v) },
        Triple("Country flag", settings.showFlag) { s, v -> s.copy(showFlag = v) },
        Triple("Altitude", settings.showAltitude) { s, v -> s.copy(showAltitude = v) },
        Triple("GPS accuracy", settings.showAccuracy) { s, v -> s.copy(showAccuracy = v) },
        Triple("Compass", settings.showHeading) { s, v -> s.copy(showHeading = v) },
        Triple("GeoImage tag", settings.showBrand) { s, v -> s.copy(showBrand = v) },
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        parts.filter { live || it.first !in LIVE_PARTS }.forEach { (label, on, set) ->
            FilterChip(
                selected = on,
                onClick = { onChange { set(it, !on) } },
                label = { Text(label) },
                leadingIcon = if (on) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.height(16.dp)) }
                } else {
                    null
                },
            )
        }
    }
}

private val LIVE_PARTS = setOf("Altitude", "GPS accuracy", "Compass")

@Composable
internal fun StyleTab(settings: AppSettings, onChange: ((AppSettings) -> AppSettings) -> Unit, placement: Boolean = true) {
    if (placement) {
        ChoiceRow("Position", StampPosition.entries, settings.stampPosition, { it.label }) { v -> onChange { it.copy(stampPosition = v) } }
        ChoiceRow("Side, when the photo is sideways", StampAlign.entries, settings.stampAlign, { it.label }) { v ->
            onChange { it.copy(stampAlign = v) }
        }
    }
    ChoiceRow("Text size", StampTextSize.entries, settings.stampTextSize, { it.label }) { v -> onChange { it.copy(stampTextSize = v) } }
    ChoiceRow("Text colour", StampTextColor.entries, settings.stampTextColor, { it.label }, { Color(it.argb) }) { v ->
        onChange { it.copy(stampTextColor = v) }
    }
    ChoiceRow("Background", StampBackground.entries, settings.stampBackground, { it.label }) { v -> onChange { it.copy(stampBackground = v) } }
}

/** Without [onRemoveLogo] the logo can be hidden here but not deleted. */
@Composable
internal fun LogoTab(
    settings: AppSettings,
    logo: Bitmap?,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    onPickLogo: () -> Unit,
    onRemoveLogo: (() -> Unit)?,
) {
    if (logo == null) {
        Text("Add your own logo or picture to the corner of the stamp.", color = Muted, style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = onPickLogo) { Text("Choose a picture") }
        return
    }
    ToggleRow("Show my logo on the stamp", settings.useLogo) { v -> onChange { it.copy(useLogo = v) } }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Image(logo.asImageBitmap(), contentDescription = "Your logo", modifier = Modifier.height(48.dp))
        Spacer(Modifier.width(8.dp))
        TextButton(onClick = onPickLogo) { Text("Change") }
        if (onRemoveLogo != null) TextButton(onClick = onRemoveLogo) { Text("Remove") }
    }
    if (onRemoveLogo != null) Text("Size and corner are in Settings, under Stamp, then Your sign.", color = Muted, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 6.dp))
}
