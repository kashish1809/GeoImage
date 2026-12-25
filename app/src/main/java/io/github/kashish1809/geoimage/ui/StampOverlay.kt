package io.github.kashish1809.geoimage.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.data.AppSettings
import io.github.kashish1809.geoimage.stamp.StampAlign
import io.github.kashish1809.geoimage.stamp.StampPosition
import io.github.kashish1809.geoimage.stamp.StampRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The live stamp on the viewfinder. It collects the stamp data itself, so a GPS update redraws
 * only this overlay and not the whole camera screen, and it draws the bitmap off the main thread.
 * The previous stamp stays on screen until the new one is ready, so it never flickers.
 */
@Composable
fun StampOverlay(vm: MainViewModel, settings: AppSettings, modifier: Modifier = Modifier) {
    val stamp by vm.stampData.collectAsStateWithLifecycle()
    val map by vm.mapBitmap.collectAsStateWithLifecycle()
    val logo by vm.logo.collectAsStateWithLifecycle()
    val activeLogo = logo.takeIf { settings.useLogo }
    val options = remember(settings) { settings.toStampOptions() }

    BoxWithConstraints(modifier.fillMaxSize()) {
        // Held sideways, the stamp stops short of the far end, as it does on the saved photo.
        val widthPx = StampRenderer.stampWidth(constraints.maxWidth, constraints.maxHeight)
        val widthDp = with(LocalDensity.current) { widthPx.toDp() }
        // Text is sized from the frame's short side, as on the saved photo, so it stays the
        // same size when the phone is turned and the stamp runs along the long side.
        val scalePx = minOf(constraints.maxWidth, constraints.maxHeight)
        val tallest = StampRenderer.maxStampHeight(constraints.maxHeight)
        val bitmap by produceState<Bitmap?>(null, stamp, options, map, activeLogo, widthPx, scalePx, tallest) {
            if (widthPx > 0 && scalePx > 0) {
                value = withContext(Dispatchers.Default) {
                    StampRenderer.render(widthPx, stamp, options, map, scalePx, activeLogo, tallest)
                }
            }
        }
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = "Location stamp preview",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .align(stampAlignment(options.position, options.align))
                    .width(widthDp),
            )
        }
    }
}

/**
 * Where the stamp sits on the viewfinder: top or bottom, and left, center or right. Left and right
 * stay put in right to left languages, as they do on the saved photo.
 */
internal fun stampAlignment(position: StampPosition, align: StampAlign): Alignment = when (position) {
    StampPosition.TOP -> when (align) {
        StampAlign.LEFT -> AbsoluteAlignment.TopLeft
        StampAlign.CENTER -> Alignment.TopCenter
        StampAlign.RIGHT -> AbsoluteAlignment.TopRight
    }
    StampPosition.BOTTOM -> when (align) {
        StampAlign.LEFT -> AbsoluteAlignment.BottomLeft
        StampAlign.CENTER -> Alignment.BottomCenter
        StampAlign.RIGHT -> AbsoluteAlignment.BottomRight
    }
}
