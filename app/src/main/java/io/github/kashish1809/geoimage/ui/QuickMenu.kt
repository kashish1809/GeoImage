package io.github.kashish1809.geoimage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
fun QuickMenu(tiles: List<QuickTile>, modifier: Modifier = Modifier) {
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
