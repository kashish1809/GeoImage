package io.github.kashish1809.geoimage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import io.github.kashish1809.geoimage.data.AspectOption
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kashish1809.geoimage.ui.theme.LocalHighlight

private val PanelColor = Color(0xF01E1E1E)
private val CellLine = Color(0x33FFFFFF)
private val FooterColor = Color(0xF0101010)

/** One option in the drop-down menu. [active] shows it in red. */
class QuickTile(
    val label: String,
    val icon: ImageVector,
    val active: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/** The menu that drops down from the top-right arrow: a grid of options, four to a row. */
@Composable
fun QuickMenu(tiles: List<QuickTile>, modifier: Modifier = Modifier, footer: (@Composable () -> Unit)? = null) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PanelColor, shape)
    ) {
        tiles.chunked(4).forEach { row ->
            // Every cell in a row takes the height of the tallest, so the lines between them meet.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                row.forEach { tile -> Tile(tile, Modifier.weight(1f).fillMaxHeight()) }
                // Keeps a short last row lined up with the rows above it.
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (footer != null) {
            // A darker strip under the grid, like a phone camera's own ratio picker.
            Box(Modifier.fillMaxWidth().background(FooterColor)) { footer() }
        }
    }
}

/** The aspect ratio picker at the bottom of the menu: each ratio drawn as a frame of that shape. */
@Composable
fun RatioRow(selected: AspectOption, enabled: Boolean, onSelect: (AspectOption) -> Unit) {
    val highlight = LocalHighlight.current
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
        AspectOption.entries.forEach { ratio ->
            val on = ratio == selected
            val tint = when {
                !enabled -> Color.Gray
                on -> highlight
                else -> Color.White
            }
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .selectable(selected = on, enabled = enabled, role = Role.RadioButton) { onSelect(ratio) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Drawn lying down, the way the phone's own camera shows them.
                Box(
                    Modifier
                        .height(22.dp)
                        .width(22.dp / ratio.portraitRatio)
                        .border(2.dp, tint, RoundedCornerShape(4.dp))
                )
                Spacer(Modifier.height(8.dp))
                Text(ratio.label, color = tint, fontSize = 14.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Tile(tile: QuickTile, modifier: Modifier) {
    val highlight = LocalHighlight.current
    val tint = when {
        !tile.enabled -> Color.Gray
        tile.active -> highlight
        else -> Color.White
    }
    Column(
        modifier
            .border(0.5.dp, CellLine)
            .clickable(enabled = tile.enabled, role = Role.Button, onClick = tile.onClick)
            .semantics { stateDescription = if (tile.active) "On" else "Off" }
            .padding(vertical = 18.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(tile.icon, contentDescription = null, tint = tint, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(10.dp))
        Text(
            tile.label,
            color = tint,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
