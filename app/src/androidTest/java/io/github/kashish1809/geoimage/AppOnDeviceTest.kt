package io.github.kashish1809.geoimage

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import io.github.kashish1809.geoimage.Device.open
import io.github.kashish1809.geoimage.Device.picture
import io.github.kashish1809.geoimage.Device.see
import io.github.kashish1809.geoimage.Device.tap
import io.github.kashish1809.geoimage.Device.tapDesc
import io.github.kashish1809.geoimage.Device.ui
import io.github.kashish1809.geoimage.Device.waitFor
import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.data.MediaType
import io.github.kashish1809.geoimage.data.RecordStore
import io.github.kashish1809.geoimage.data.SettingsRepository
import io.github.kashish1809.geoimage.media.ImageLoading
import io.github.kashish1809.geoimage.media.PhotoMetadataReader
import io.github.kashish1809.geoimage.route.RouteStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/** Uses the app the way a person does: tapping, turning the phone, leaving and coming back. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class AppOnDeviceTest {
    private val context = Device.context
    private val store get() = RecordStore.get(context)
    private val records: List<CaptureRecord> get() = store.state.value
    private val lat = 18.92198
    private val lng = 72.83465

    @Before
    fun start() {
        android.util.Log.i("DeviceTest", "start")
        Device.holdUpright()
        Device.moveTo(lat, lng)
        SettingsRepository.get(context).update { it.copy(autoCheckUpdates = false, manualEnabled = false) }
        open()
        repeat(4) { Device.moveTo(lat, lng); Thread.sleep(700) }
    }

    @After
    fun upright() = Device.holdUpright()

    private fun newCapture(before: Set<Long>, timeout: Long = 40_000): CaptureRecord {
        waitFor("a new capture on the list", timeout) { records.any { it.id !in before } }
        return records.first { it.id !in before }
    }

    private fun ids() = records.map { it.id }.toSet()

    private fun takePhoto(): CaptureRecord {
        val before = ids()
        tapDesc("Take photo")
        return newCapture(before)
    }

    private fun load(r: CaptureRecord): Bitmap = ImageLoading.decodeSampled(context, Uri.parse(r.uri), 2000)!!

    @Test
    fun a_photoIsSavedWithItsPlace() {
        Device.settleAt(lat, lng)
        picture("camera")
        val r = takePhoto()
        val photo = load(r)
        Device.keep("photo", photo)
        assertTrue("Portrait photo expected, got ${photo.width}x${photo.height}", photo.height > photo.width)
        assertEquals(lat, r.latitude ?: 0.0, 0.01)
        assertEquals(lng, r.longitude ?: 0.0, 0.01)
        val inFile = PhotoMetadataReader.read(context, Uri.parse(r.uri))
        assertEquals(lat, inFile.latitude ?: 0.0, 0.01)
        assertEquals(1, records.count { it.uri == r.uri })
    }

    @Test
    fun b_sidewaysPhotoIsSavedSideways() {
        Device.holdSideways()
        Thread.sleep(2500)
        picture("camera_sideways")
        val photo = load(takePhoto())
        Device.keep("photo_sideways", photo)
        assertTrue("Landscape photo expected, got ${photo.width}x${photo.height}", photo.width > photo.height)
    }

    @Test
    fun c_backStraightAfterAPhotoKeepsIt() {
        val before = ids()
        tapDesc("Take photo")
        repeat(4) { ui.pressBack(); Thread.sleep(150) }
        newCapture(before)
    }

    @Test
    fun d_previewStraightAfterAPhotoKeepsIt() {
        val before = ids()
        tapDesc("Take photo")
        Thread.sleep(150)
        repeat(20) { if (!ui.hasObject(By.text("My captures"))) { runCatching { ui.findObject(By.text("Preview"))?.click() }; Thread.sleep(250) } }
        see(By.text("My captures"))
        newCapture(before)
    }

    @Test
    fun e_manyPhotosQuickly() {
        val before = ids()
        repeat(12) { ui.pressKeyCode(android.view.KeyEvent.KEYCODE_VOLUME_DOWN); Thread.sleep(500) }
        Thread.sleep(15_000)
        val made = records.filter { it.id !in before }
        assertTrue("Only ${made.size} saved", made.size >= 3)
        assertEquals(made.size, made.map { it.uri }.distinct().size)
        made.forEach { load(it) }
    }

    private fun startVideo() {
        tapDesc("Start recording")
        see(By.desc("Stop recording"))
        Thread.sleep(2500)
    }

    private fun stopVideo(before: Set<Long>): CaptureRecord {
        tapDesc("Stop recording")
        return newCapture(before, 60_000)
    }

    private fun frames(r: CaptureRecord, name: String): String {
        val m = MediaMetadataRetriever()
        m.setDataSource(context, Uri.parse(r.uri))
        val ms = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong()
        val turn = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)!!
        m.getFrameAtTime(300_000)?.let { Device.keep("${name}_start", it, 400) }
        m.getFrameAtTime((ms - 400) * 1000, MediaMetadataRetriever.OPTION_CLOSEST)?.let { Device.keep("${name}_end", it, 400) }
        val shape = m.getFrameAtTime(300_000)!!.let { if (it.width > it.height) "landscape" else "portrait" }
        android.util.Log.i("DeviceTest", "$name $ms ms rotation $turn $shape")
        m.release()
        return shape
    }

    @Test
    fun f_videoTurnedWhileFilmingKeepsItsStamp() {
        tap("Video")
        Thread.sleep(2000)
        var before = ids()
        startVideo()
        Device.holdSideways()
        Thread.sleep(3000)
        picture("video_turned")
        val first = stopVideo(before)
        assertEquals(MediaType.VIDEO, first.type)
        assertEquals("portrait", frames(first, "video1"))
        // Still sideways: the next one must be a landscape video.
        before = ids()
        startVideo()
        val second = stopVideo(before)
        assertEquals("landscape", frames(second, "video2"))
        assertEquals(1, records.count { it.uri == second.uri })
    }

    @Test
    fun g_darkModeChangeWhileFilming() {
        tap("Video")
        Thread.sleep(1500)
        val before = ids()
        startVideo()
        Device.shell("cmd uimode night yes")
        Device.shell("settings put system font_scale 1.3")
        Thread.sleep(2500)
        val still = ui.hasObject(By.desc("Stop recording"))
        picture("video_large_text")
        Device.shell("cmd uimode night no")
        Device.shell("settings put system font_scale 1.0")
        Thread.sleep(1500)
        assertTrue("The recording stopped by itself", still)
        frames(stopVideo(before), "video3")
    }

    @Test
    fun h_leavingWhileFilmingKeepsTheVideo() {
        tap("Video")
        Thread.sleep(1500)
        val before = ids()
        startVideo()
        ui.pressHome()
        val r = newCapture(before, 60_000)
        assertEquals(MediaType.VIDEO, r.type)
        Device.openFromIcon()
        see(By.desc("Start recording"))
    }

    @Test
    fun i_frontCamera() {
        openMenu()
        tap("Flip")
        Thread.sleep(3000)
        ui.pressBack()
        picture("front")
        Device.keep("photo_front", load(takePhoto()))
    }

    private fun openMenu() {
        tapDesc("Open menu")
        see(By.text("Settings"))
    }

    private val sections = listOf("Stamp", "Map", "Camera", "My addresses", "Saving", "Backup", "Updates", "Help and about", "Look")

    @Test
    fun j_everySettingsPageOpens() {
        openMenu()
        picture("menu")
        tap("Settings")
        see(By.text("Photos"))
        picture("settings")
        for (name in sections) {
            scrollTo(name)
            tap(name)
            Thread.sleep(700)
            picture("settings_${name.replace(' ', '_')}")
            ui.pressBack()
            Thread.sleep(500)
            assertTrue("Back from $name left Settings: ${Device.words()}", ui.hasObject(By.desc("Show settings in sections")) || ui.hasObject(By.text("Settings")))
        }
        scrollTo("Show all settings on one page", desc = true)
        tapDesc("Show all settings on one page")
        Thread.sleep(1000)
        repeat(12) { ui.swipe(ui.displayWidth / 2, ui.displayHeight * 3 / 4, ui.displayWidth / 2, ui.displayHeight / 4, 15) }
        picture("settings_one_page_end")
        repeat(14) { ui.swipe(ui.displayWidth / 2, ui.displayHeight / 4, ui.displayWidth / 2, ui.displayHeight * 3 / 4, 10) }
        tapDesc("Show settings in sections")
    }

    private fun scrollTo(name: String, desc: Boolean = false) {
        val what = if (desc) By.desc(name) else By.text(name)
        for (down in listOf(true, false)) repeat(6) {
            if (ui.hasObject(what)) return
            val (a, b) = if (down) 3 to 1 else 1 to 3
            ui.swipe(ui.displayWidth / 2, ui.displayHeight * a / 4, ui.displayWidth / 2, ui.displayHeight * b / 4, 25)
            Thread.sleep(300)
        }
    }

    @Test
    fun k_helpReturnsToTheSamePage() {
        openMenu()
        tap("Settings")
        scrollTo("Backup")
        tap("Backup")
        scrollTo("Setting up Drive uploads")
        tap("Setting up Drive uploads")
        Thread.sleep(1000)
        picture("help")
        ui.pressBack()
        see(By.textStartsWith("Setting up Drive uploads"))
    }

    @Test
    fun l_designScreen() {
        tap("Design")
        see(By.text("Stamp design"))
        Thread.sleep(1500)
        picture("design_details")
        for (tab in listOf("Style", "Logo", "Details")) {
            ui.findObject(By.text(tab))?.click()
            Thread.sleep(700)
            picture("design_$tab")
        }
        for (name in listOf("Banner", "Minimal", "Reporting", "Classic")) {
            ui.findObject(By.text(name))?.click()
            Thread.sleep(500)
        }
        tap("Done")
        see(By.desc("Take photo"))
    }

    @Test
    fun m_ownAddressWithoutGps() {
        tap("Address")
        see(By.text("Use my own address"))
        picture("address")
        ui.pressBack()
        SettingsRepository.get(context).update {
            it.copy(manualEnabled = true, manualLat = -33.8568, manualLng = 151.2153, manualTitle = "Sydney", manualAddress = "Bennelong Point")
        }
        Thread.sleep(1500)
        val r = takePhoto()
        Device.keep("photo_own_address", load(r))
        SettingsRepository.get(context).update { it.copy(manualEnabled = false) }
        assertEquals(-33.8568, r.latitude!!, 0.0001)
        assertEquals("Sydney", r.title)
    }

    @Test
    fun n_galleryViewerAndDelete() {
        val r = takePhoto()
        tap("Preview")
        see(By.text("My captures"))
        Thread.sleep(1500)
        picture("gallery")
        // The newest capture is first in the grid.
        val title = see(By.text("My captures")).visibleBounds
        ui.click(ui.displayWidth / 6, title.bottom + ui.displayWidth / 3)
        see(By.desc("Delete"))
        Thread.sleep(1000)
        picture("viewer")
        ui.swipe(ui.displayWidth * 4 / 5, ui.displayHeight / 2, ui.displayWidth / 5, ui.displayHeight / 2, 15)
        Thread.sleep(600)
        ui.swipe(ui.displayWidth / 5, ui.displayHeight / 2, ui.displayWidth * 4 / 5, ui.displayHeight / 2, 15)
        Thread.sleep(600)
        tapDesc("Delete")
        tap("Delete from phone")
        waitFor("the photo to be deleted") { records.none { it.uri == r.uri } }
        val left = context.contentResolver.query(Uri.parse(r.uri), arrayOf(MediaStore.MediaColumns._ID), null, null, null)?.use { it.count } ?: 0
        assertEquals(0, left)
    }

    @Test
    fun o_reportsMapAndExports() {
        takePhoto()
        tap("Reports")
        see(By.text("Export"))
        picture("reports")
        tapDesc("Show on a map")
        Thread.sleep(3000)
        picture("reports_map")
        tapDesc("Show as list")
        tap("Export")
        Thread.sleep(800)
        picture("export")
        ui.findObject(By.textContains("CSV"))?.click()
        Thread.sleep(5000)
        picture("export_share")
        ui.pressBack()
    }

    @Test
    fun p_routeRecordsWhileMoving() {
        openMenu()
        tap("Route")
        Thread.sleep(1000)
        // The first route asks to show notifications on newer phones; the tests allow it beforehand.
        waitFor("the route to start") { RouteStore.get(context).active != null }
        repeat(12) { Device.moveTo(lat + it * 0.0006, lng); Thread.sleep(2000) }
        picture("route")
        val points = RouteStore.get(context).active!!.points.size
        assertTrue("Only $points points", points >= 3)
        context.startService(android.content.Intent(context, io.github.kashish1809.geoimage.route.RouteService::class.java).setAction("x"))
        io.github.kashish1809.geoimage.route.RouteService.stop(context)
        waitFor("the route to stop") { RouteStore.get(context).active == null }
        Thread.sleep(1500)
        val left = Device.shell("dumpsys notification --noredact").contains("Recording your route")
        assertTrue("The notification stayed", !left)
    }

    @Test
    fun q_offlinePhotoStillHasCoordinates() {
        Device.settleAt(12.9716, 77.5946)
        Device.shell("svc wifi disable")
        Device.shell("svc data disable")
        try {
            Thread.sleep(3000)
            picture("offline")
            val r = takePhoto()
            Device.keep("photo_offline", load(r))
            assertEquals(12.9716, r.latitude ?: 0.0, 0.2)
        } finally {
            Device.shell("svc wifi enable")
            Device.shell("svc data enable")
        }
    }

    @Test
    fun r_beforeAndAfter() {
        takePhoto()
        tap("Preview")
        val title = see(By.text("My captures")).visibleBounds
        Thread.sleep(1000)
        ui.click(ui.displayWidth / 6, title.bottom + ui.displayWidth / 3)
        tapDesc("Take an after photo")
        see(By.desc("Take photo"))
        Thread.sleep(2500)
        picture("after_mode")
        val before = ids()
        tapDesc("Take photo")
        // Leaving straight away must not lose the picture with both.
        Thread.sleep(1200)
        runCatching { ui.findObject(By.text("Preview"))?.click() }
        waitFor("the after photo and the picture with both", 40_000) { records.count { it.id !in before } == 2 }
        records.filter { it.id !in before }.maxByOrNull { load(it).width }?.let { Device.keep("before_after", load(it)) }
    }

    /** The text boxes on screen, from the top. */
    private fun boxes() = ui.findObjects(By.clazz("android.widget.EditText")).sortedWith(compareBy({ it.visibleBounds.top }, { it.visibleBounds.left }))

    private fun hideKeyboard() {
        if ("mInputShown=true" in Device.shell("dumpsys input_method")) ui.pressBack()
        Thread.sleep(700)
    }

    @Test
    fun w_searchPinAndSavedAddresses() {
        val settings = SettingsRepository.get(context)
        settings.update { it.copy(savedPlaces = emptyList(), manualTitle = "", manualAddress = "", manualLat = null, manualLng = null) }
        tap("Address")
        see(By.text("Use my own address"))
        boxes()[0].text = "Gateway of India Mumbai"
        hideKeyboard()
        tapDesc("Search for this place")
        waitFor("an answer to the search") { ui.hasObject(By.text("Places found")) || ui.hasObject(By.text("The search can't be reached")) }
        picture("address_search")
        val searched = ui.hasObject(By.text("Places found"))
        android.util.Log.i("DeviceTest", "search answered: $searched. ${Device.words()}")
        if (searched) {
            val heading = see(By.text("Places found")).visibleBounds
            ui.click(ui.displayWidth / 2, heading.bottom + heading.height() * 2)
            waitFor("the result to fill in the page") { !ui.hasObject(By.text("Places found")) }
        } else {
            boxes()[0].text = "Mumbai"
        }
        Thread.sleep(2500)
        picture("address_filled")

        tapDesc("Put a pin on the map")
        val map = see(By.desc("Map with a pin")).visibleBounds
        Thread.sleep(6000)
        picture("pin")
        // Take the pin by its head and put it down and to the right.
        val head = map.centerY() - (28 * context.resources.displayMetrics.density).toInt()
        ui.drag(map.centerX(), head, map.centerX() + map.width() / 5, head + map.height() / 6, 40)
        Thread.sleep(6000)
        picture("pin_dragged")
        tap("Use this place")
        see(By.text("Use my own address"))
        Thread.sleep(2500)
        picture("address_from_pin")
        val button = "Save to my addresses"
        scrollTo(button)
        tap(button)
        see(By.text("Save address"))
        boxes()[0].text = "Test site"
        Thread.sleep(1500)
        picture("save_address")
        tap("Save")
        waitFor("the address to be saved") { settings.state.value.savedPlaces.size == 1 }
        val saved = settings.state.value.savedPlaces.single()
        android.util.Log.i("DeviceTest", "saved $saved")
        assertEquals("Test site", saved.name)
        assertTrue("The pin should be near where it was dropped: $saved", saved.latitude != null && saved.longitude != null)
        if (searched) assertEquals(18.92, saved.latitude!!, 0.05)
        // Two more, so the list has something to choose from.
        settings.update {
            it.copy(
                savedPlaces = it.savedPlaces + listOf(
                    io.github.kashish1809.geoimage.data.SavedPlace(2, "India Gate", "New Delhi, Delhi, India", "Kartavya Path, New Delhi 110001, India", 28.6129, 77.2295, "IN"),
                    io.github.kashish1809.geoimage.data.SavedPlace(3, "Paris office", "Paris, Île-de-France, France", "Champ de Mars, Paris, France", 48.8584, 2.2945, "FR"),
                ),
            )
        }
        scrollTo("Load my address")
        tap("Load my address")
        see(By.text("Search my addresses"))
        // The list slides up first.
        Thread.sleep(1200)
        tap("India Gate")
        Thread.sleep(3000)
        picture("load_address")
        tap("Use India Gate")
        waitFor("the saved address on the page") { ui.hasObject(By.text("28.6129")) }
        tap("Save")
        see(By.desc("Take photo"))
        assertTrue(settings.state.value.manualEnabled)
        assertEquals("New Delhi, Delhi, India", settings.state.value.manualTitle)
        Thread.sleep(3000)
        val r = takePhoto()
        settings.update { it.copy(manualEnabled = false) }
        Device.keep("photo_saved_address", load(r))
        assertEquals(28.6129, r.latitude!!, 0.0001)
        assertTrue("An own address counts as given by hand", r.byHand)
        openMenu()
        tap("Settings")
        scrollTo("My addresses")
        tap("My addresses")
        see(By.text("Paris office"))
        Thread.sleep(2500)
        picture("my_addresses")
        tapDesc("More for Paris office")
        tap("Edit or rename")
        see(By.text("Edit address"))
        Thread.sleep(2000)
        picture("edit_address")
        boxes()[0].text = "Paris"
        tap("Save")
        see(By.text("Paris"))
        tapDesc("More for Paris")
        tap("Delete")
        see(By.text("Delete Paris?"))
        tap("Delete")
        waitFor("the address to be deleted") { settings.state.value.savedPlaces.none { it.id == 3L } }
        settings.update { it.copy(savedPlaces = emptyList()) }
    }

    /** Opens the newest capture and adds the address of India Gate to it. */
    private fun addAddressToNewest(name: String): CaptureRecord {
        tap("Preview")
        val title = see(By.text("My captures")).visibleBounds
        Thread.sleep(1500)
        ui.click(ui.displayWidth / 6, title.bottom + ui.displayWidth / 3)
        see(By.text("Add address"))
        Thread.sleep(800)
        picture("${name}_viewer")
        tap("Add address")
        see(By.text("Next"))
        Thread.sleep(800)
        picture("${name}_page")
        // Both numbers pasted into one box.
        boxes()[2].text = "28.6129, 77.2295"
        hideKeyboard()
        waitFor("both numbers") { ui.hasObject(By.text("77.2295")) }
        Thread.sleep(5000)
        picture("${name}_filled")
        val before = ids()
        tap("Next")
        see(By.text("Edit stamp"))
        Thread.sleep(3500)
        picture("${name}_stamp")
        tap("Save")
        val saved = newCapture(before)
        see(By.text("Address added by hand"))
        Thread.sleep(1500)
        picture("${name}_saved")
        Device.keep("${name}_photo", load(saved))
        return saved
    }

    @Test
    fun x_addAnAddressToAPhotoWithoutOne() {
        // A picture that says nothing about where or when it was taken.
        val plain = Bitmap.createBitmap(1200, 1600, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.rgb(70, 110, 90)) }
        val values = android.content.ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "plain_${System.currentTimeMillis()}.jpg")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
        context.contentResolver.openOutputStream(uri)!!.use { plain.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val now = System.currentTimeMillis()
        val first = store.add(CaptureRecord(now, uri.toString(), MediaType.PHOTO, now, null, null, "", "", ""))
        val saved = addAddressToNewest("plain")
        assertEquals(28.6129, saved.latitude!!, 0.0001)
        assertEquals(77.2295, saved.longitude!!, 0.0001)
        assertTrue(saved.byHand)
        assertEquals("The photo it was made from must stay as it was", first, store.find(first.id))
        val inFile = PhotoMetadataReader.read(context, Uri.parse(saved.uri))
        assertEquals(28.6129, inFile.latitude ?: 0.0, 0.001)
    }

    @Test
    fun y_addressForAPhotoTakenWithoutLocation() {
        Device.shell("settings put secure location_mode 0")
        try {
            Thread.sleep(2000)
            open()
            Thread.sleep(2500)
            val r = takePhoto()
            Device.keep("no_location_photo", load(r))
            android.util.Log.i("DeviceTest", "without location: ${r.latitude} ${r.title}")
            org.junit.Assume.assumeTrue("The emulator still gave a place", r.latitude == null)
            // Kept just after the photo is on the list.
            val copies = io.github.kashish1809.geoimage.media.UnstampedCopies(context)
            waitFor("a copy without the stamp", 5_000) { copies.of(Uri.parse(r.uri)) != null }
            val saved = addAddressToNewest("no_location")
            assertTrue(!ui.hasObject(By.textStartsWith("This photo already has a stamp")))
            assertEquals(28.6129, saved.latitude!!, 0.0001)
        } finally {
            Device.shell("settings put secure location_mode 3")
        }
    }

    /** The screen being closed must not switch the camera off for the one that took its place. */
    @Test
    fun z_reopeningStraightAwayKeepsTheCamera() {
        repeat(2) { open(); Thread.sleep(300) }
        Thread.sleep(4000)
        picture("reopened")
        val photo = load(takePhoto())
        assertTrue(photo.width > 0)
    }

    @Test
    fun u_addressBelongsToThePlace() {
        // Straight from one city to another: the old city's name must not stay with the new position.
        for ((la, ln, word) in listOf(Triple(28.6129, 77.2295, "India"), Triple(48.8584, 2.2945, "France"), Triple(18.92198, 72.83465, "India"))) {
            Device.settleAt(la, ln)
            val r = takePhoto()
            android.util.Log.i("DeviceTest", "$word -> ${r.latitude} ${r.title} | ${r.address}")
            assertEquals(la, r.latitude ?: 0.0, 0.3)
            assertTrue("$word expected, got ${r.title} ${r.address}", r.title.isBlank() || r.title == "No address" || word in r.title + r.address)
        }
    }

    /** Drawing all the time would warm the phone and drain its battery. */
    @Test
    fun v_stillScreensDontKeepDrawing() {
        Thread.sleep(3_000)
        val camera = Device.framesWhileWaiting()
        openMenu()
        tap("Settings")
        see(By.text("Photos"))
        Thread.sleep(2_000)
        val settings = Device.framesWhileWaiting()
        ui.pressBack()
        tap("Preview")
        see(By.text("My captures"))
        Thread.sleep(3_000)
        val preview = Device.framesWhileWaiting()
        android.util.Log.i("DeviceTest", "frames drawn in 5 s: camera $camera, settings $settings, preview $preview")
        assertTrue("Settings drew $settings times in 5 s", settings < 60)
        assertTrue("Preview drew $preview times in 5 s", preview < 60)
    }

    @Test
    fun s_iconTapKeepsTheOpenScreen() {
        tap("Preview")
        see(By.text("My captures"))
        ui.pressHome()
        Device.openFromIcon()
        see(By.text("My captures"))
    }

    @Test
    fun t_modeIsRememberedAfterSettings() {
        tap("Video")
        see(By.desc("Start recording"))
        tap("Preview")
        see(By.text("My captures"))
        ui.pressBack()
        see(By.desc("Start recording"))
    }
}
