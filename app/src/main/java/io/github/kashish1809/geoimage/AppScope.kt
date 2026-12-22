package io.github.kashish1809.geoimage

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * For saving photos and videos. The view model's own scope ends when the app is closed with Back,
 * which on Android 11 and older would throw away a photo that is still being saved.
 */
val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
