package io.github.kashish1809.geoimage

import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import io.github.kashish1809.geoimage.Device.picture
import io.github.kashish1809.geoimage.Device.see
import io.github.kashish1809.geoimage.Device.tap
import io.github.kashish1809.geoimage.Device.tapDesc
import io.github.kashish1809.geoimage.Device.ui
import io.github.kashish1809.geoimage.Device.waitFor
import io.github.kashish1809.geoimage.data.MediaType
import io.github.kashish1809.geoimage.data.RecordStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/** Run after the app was removed and installed again, with photos from before still on the phone. */
@RunWith(AndroidJUnit4::class)
class AfterReinstallTest {
    private val context = Device.context
    private val records get() = RecordStore.get(context).state.value

    @Test
    fun earlierPhotosComeBackAndCanBeDeleted() {
        Device.open()
        tap("Preview")
        waitFor("the earlier photos to come back", 40_000) { records.size >= 5 }
        Thread.sleep(3000)
        picture("reinstall_gallery")
        val photos = records.filter { it.type == MediaType.PHOTO }
        val videos = records.filter { it.type == MediaType.VIDEO }
        android.util.Log.i("DeviceTest", "came back: ${photos.size} photos, ${videos.size} videos")
        assertEquals("Listed twice", records.size, records.map { it.uri }.distinct().size)
        assertTrue("Places are missing: ${photos.map { it.title }}", photos.any { "India" in it.title && it.address.isNotBlank() && it.latitude != null })
        assertTrue("Unknown videos: ${videos.map { it.latitude }}", videos.isEmpty() || videos.any { it.latitude != null })

        // The newest is first. It isn't GeoImage's own file any more, so Android asks as well.
        val newest = records.maxByOrNull { it.timestamp }!!
        val title = see(By.text("My captures")).visibleBounds
        ui.click(ui.displayWidth / 6, title.bottom + ui.displayWidth / 3)
        tapDesc("Delete")
        tap("Delete from phone")
        val yes = ui.wait(Until.findObject(By.text(Pattern.compile("(?i)allow|delete|move to trash")).clickable(true)), 6_000)
        picture("reinstall_delete")
        yes?.click()
        waitFor("the photo to leave the list") { records.none { it.uri == newest.uri } }
        val left = context.contentResolver.query(Uri.parse(newest.uri), arrayOf(MediaStore.MediaColumns._ID), null, null, null)?.use { it.count } ?: 0
        assertEquals("The file is still on the phone", 0, left)
    }
}
