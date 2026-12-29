package io.github.kashish1809.geoimage.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.kashish1809.geoimage.MainViewModel
import io.github.kashish1809.geoimage.R
import io.github.kashish1809.geoimage.ui.theme.LocalHighlight
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How far stamping is: the animation, or a plain circle when it is turned off. */
@Composable
fun StampingProgress(progress: MainViewModel.StampProgress, animate: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (animate) {
            StampingAnimation(progress)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Text(
                    if (progress.total > 1) "Adding the stamp… ${progress.done + 1} of ${progress.total}" else "Adding the stamp…",
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}

/**
 * Shown while photos from the gallery are being stamped: each photo appears, a rubber stamp
 * comes down on it and leaves a GeoImage mark, then lifts for the next one. Turn it off in
 * Settings under Saving to see a plain progress circle instead.
 */
@Composable
fun StampingAnimation(progress: MainViewModel.StampProgress, modifier: Modifier = Modifier) {
    val highlight = LocalHighlight.current
    val drop = remember { Animatable(-1f) }   // -1 above the photo, 0 pressed on it
    val squash = remember { Animatable(1f) }
    val stampAlpha = remember { Animatable(0f) }
    val mark = remember { Animatable(0f) }

    // Runs once for every photo. If a photo is saved faster than this, the next one starts over.
    LaunchedEffect(progress.done) {
        drop.snapTo(-1f)
        squash.snapTo(1f)
        stampAlpha.snapTo(0f)
        mark.snapTo(0f)
        coroutineScope {
            launch { stampAlpha.animateTo(1f, tween(150)) }
            drop.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
        }
        // The press: the stamp squashes, and the ink mark appears under it.
        coroutineScope {
            launch { squash.animateTo(0.82f, tween(90)) }
            launch { mark.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) }
        }
        squash.animateTo(1f, tween(120))
        delay(120)
        coroutineScope {
            launch { drop.animateTo(-0.8f, tween(280, easing = FastOutSlowInEasing)) }
            launch { stampAlpha.animateTo(0f, tween(280)) }
        }
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(200.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                AsyncImage(
                    model = progress.current,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(200.dp),
                )
            }
            // The ink mark left on the photo.
            Row(
                modifier = Modifier
                    .graphicsLayer {
                        val m = mark.value
                        alpha = m.coerceIn(0f, 1f)
                        scaleX = 0.6f + 0.4f * m
                        scaleY = 0.6f + 0.4f * m
                        rotationZ = -12f
                    }
                    .border(3.dp, highlight, RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The app's own logo: its launcher icon on the same black tile.
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black),
                ) {
                    // Launchers show the middle two thirds of the icon, so it is enlarged to match.
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.5f
                                scaleY = 1.5f
                            },
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text("GeoImage", color = highlight, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            // The rubber stamp coming down from above.
            Box(
                Modifier
                    .graphicsLayer {
                        translationY = drop.value * 150.dp.toPx() - 34.dp.toPx()
                        scaleY = squash.value
                        scaleX = 2f - squash.value
                        alpha = stampAlpha.value
                    }
                    .size(72.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .border(2.dp, highlight, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Approval, contentDescription = null, tint = highlight, modifier = Modifier.size(44.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            if (progress.total > 1) "Stamping ${progress.done + 1} of ${progress.total}" else "Stamping your photo",
            style = MaterialTheme.typography.titleMedium,
        )
        if (progress.total > 1) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress.done / progress.total.toFloat() },
                modifier = Modifier.width(200.dp),
                color = highlight,
            )
        }
    }
}
