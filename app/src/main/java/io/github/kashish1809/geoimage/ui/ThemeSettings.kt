package io.github.kashish1809.geoimage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.data.AppBackground
import io.github.kashish1809.geoimage.data.AppFont
import io.github.kashish1809.geoimage.data.AppPalette
import io.github.kashish1809.geoimage.data.AppSettings
import io.github.kashish1809.geoimage.ui.theme.Muted
import io.github.kashish1809.geoimage.ui.theme.customAccent
import io.github.kashish1809.geoimage.ui.theme.family
import kotlin.math.roundToInt

/** The Theme part of Settings: font, colour palette and background. Changes show at once. */
@Composable
fun ThemeSettings(s: AppSettings, vm: MainViewModel) {
    Text("Font")
    AppFont.entries.forEach { font ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(selected = s.appFont == font, role = Role.RadioButton) {
                    vm.updateSettings { it.copy(appFont = font) }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = s.appFont == font, onClick = null, modifier = Modifier.padding(12.dp))
            // Each name is written in its own font, so it's a preview too.
            Text(font.label, style = LocalStyle().copy(fontFamily = font.family()))
        }
    }

    Spacer(Modifier.height(12.dp))
    Text("Colour")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppPalette.entries.forEach { palette ->
            Swatch(
                name = palette.label,
                selected = s.appPalette == palette,
                fill = when (palette) {
                    AppPalette.CUSTOM -> Brush.sweepGradient(RAINBOW)
                    // Classic shows its black, white and red.
                    AppPalette.CLASSIC -> Brush.linearGradient(listOf(Color.White, Color.White, Color(0xFFE53935)))
                    else -> Brush.linearGradient(listOf(Color(palette.accent), Color(palette.accent)))
                },
            ) { vm.updateSettings { it.copy(appPalette = palette) } }
        }
    }
    Text(s.appPalette.label, color = Muted, style = MaterialTheme.typography.bodySmall)
    if (s.appPalette == AppPalette.CUSTOM) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(customAccent(s.customHue))
            )
            Spacer(Modifier.width(12.dp))
            Slider(
                value = s.customHue,
                onValueChange = { v -> vm.updateSettings { it.copy(customHue = v) } },
                valueRange = 0f..359f,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Custom colour, hue ${s.customHue.roundToInt()}" },
            )
        }
        // The slider's track as a colour strip, so it's clear what each position gives.
        Box(
            Modifier
                .fillMaxWidth()
                .padding(start = 40.dp)
                .height(6.dp)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(RAINBOW))
        )
    }

    Spacer(Modifier.height(12.dp))
    Text("Background")
    AppBackground.entries.forEach { bg ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(selected = s.appBackground == bg, role = Role.RadioButton) {
                    vm.updateSettings { it.copy(appBackground = bg) }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = s.appBackground == bg, onClick = null, modifier = Modifier.padding(12.dp))
            Box(
                Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color(bg.argb))
                    .border(1.dp, Color(0x66FFFFFF), CircleShape)
            )
            Spacer(Modifier.width(10.dp))
            Text(bg.label)
        }
    }
    Text(
        "The camera screen stays black so photos are easy to judge.",
        color = Muted,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun LocalStyle(): TextStyle = MaterialTheme.typography.bodyLarge

@Composable
private fun Swatch(name: String, selected: Boolean, fill: Brush, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else Color(0x44FFFFFF), CircleShape)
            .padding(5.dp)
            .clip(CircleShape)
            .background(fill)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "$name colour" },
    )
}

private val RAINBOW = listOf(
    Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00), Color(0xFF00FFFF),
    Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000),
)
