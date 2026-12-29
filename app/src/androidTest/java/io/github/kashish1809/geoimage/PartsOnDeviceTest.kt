package io.github.kashish1809.geoimage

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.kashish1809.geoimage.backup.DriveApi
import io.github.kashish1809.geoimage.backup.DriveError
import io.github.kashish1809.geoimage.backup.DriveException
import io.github.kashish1809.geoimage.backup.DriveQueue
import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.data.MediaType
import io.github.kashish1809.geoimage.data.RecordStore
import io.github.kashish1809.geoimage.media.FolderImport
import io.github.kashish1809.geoimage.media.GeoTag
import io.github.kashish1809.geoimage.media.MediaSaver
import io.github.kashish1809.geoimage.media.PhotoMetadataReader
import io.github.kashish1809.geoimage.media.PhotoPlace
import io.github.kashish1809.geoimage.media.PlaceText
import io.github.kashish1809.geoimage.stamp.LogoSize
import io.github.kashish1809.geoimage.stamp.StampBackground
import io.github.kashish1809.geoimage.stamp.StampData
import io.github.kashish1809.geoimage.stamp.StampOptions
import io.github.kashish1809.geoimage.stamp.StampRenderer
import io.github.kashish1809.geoimage.stamp.StampPlacement
import io.github.kashish1809.geoimage.stamp.StampTemplate
import io.github.kashish1809.geoimage.stamp.StampTextSize
import io.github.kashish1809.geoimage.ui.frame
import io.github.kashish1809.geoimage.ui.newMapView
import io.github.kashish1809.geoimage.update.GitHubRelease
import io.github.kashish1809.geoimage.update.InstallState
import io.github.kashish1809.geoimage.update.ReleaseNotes
import io.github.kashish1809.geoimage.update.UpdateCheck
import io.github.kashish1809.geoimage.update.UpdateInstaller
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.TileSystem
import androidx.exifinterface.media.ExifInterface
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kashish1809.geoimage.media.ImageLoading
import java.io.File
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/** The parts that depend on Android itself, on a real Android version. */
@RunWith(AndroidJUnit4::class)
class PartsOnDeviceTest {
    private val context = Device.context

    private fun drawing(w: Int, h: Int): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
        Canvas(it).drawColor(Color.rgb(70, 110, 90))
    }

    @Test
    fun aPhotoKeepsItsPlaceInAnyLanguage() = runBlocking {
        val folder = "GeoTest_A"
        val words = PlaceText("मुंबई, महाराष्ट्र, भारत", "ಅಪೋಲೋ ಬಂದರ್ 400001", "₹500 paid \uD83D\uDE00")
        for ((lat, lng) in listOf(18.92198 to 72.83465, -33.8568 to -151.2153)) {
            val time = System.currentTimeMillis()
            val uri = MediaSaver.savePhoto(
                context, drawing(640, 480), folder, "GeoTest_$time.jpg",
                GeoTag(lat, lng, -12.5, "${words.title}, ${words.address}", words.note, 245f, words), time,
            )
            val found = FolderImport.find(context, listOf(folder)).first { it.uri.lastPathSegment == uri.lastPathSegment }
            val r = FolderImport.toRecord(context, found)
            assertEquals(words, PlaceText(r.title, r.address, r.note))
            assertEquals(lat, r.latitude!!, 0.0001)
            assertEquals(lng, r.longitude!!, 0.0001)
            assertEquals(time / 1000, r.timestamp / 1000)
            // An underscore must not match other folders.
            assertTrue(FolderImport.find(context, listOf("GeoTestXA")).isEmpty())
            context.contentResolver.delete(uri, null, null)
        }
    }

    /** Several photos share an address, and one of only words, without coordinates, is enough. */
    @Test
    fun severalPhotosGetOneAddress() = runBlocking {
        val folder = "GeoTest_B"
        val time = System.currentTimeMillis()
        val own = GeoTag(48.8584, 2.2945, null, "Paris", "", 0f, PlaceText("Paris", "", ""))
        val uris = (1..2).map { MediaSaver.savePhoto(context, drawing(900, 1200), folder, "GeoTest_${time}_$it.jpg", own, time - it * 3_600_000L) }
        val app = context.applicationContext as android.app.Application
        lateinit var vm: MainViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync { vm = MainViewModel(app) }
        assertTrue(vm.openDraft(uris))
        // Where the first one was taken is not where they all were.
        assertEquals(null, vm.draft.value!!.place)
        vm.editDraft { it.copy(place = PhotoPlace(null, null, "Site office", "Plot 14")) }
        val result = vm.saveDraft()!!
        assertEquals(2, result.stamped)
        val saved = RecordStore.get(context).state.value.filter { it.title == "Site office" && it.address == "Plot 14" }
        assertEquals(2, saved.size)
        // Each keeps the time it was taken, and nothing says it was in Paris.
        assertEquals(setOf(1L, 2L), saved.map { (time / 1000 - it.timestamp / 1000) / 3600 }.toSet())
        assertTrue(saved.all { it.byHand && it.latitude == null })
        for (r in saved) {
            assertEquals(null, PhotoMetadataReader.read(context, Uri.parse(r.uri)).latitude)
            Device.keep("words_only", ImageLoading.decodeSampled(context, Uri.parse(r.uri), 1200)!!)
            vm.delete(r)
        }
        uris.forEach { context.contentResolver.delete(it, null, null) }
        Unit
    }

    @Test
    fun theSameFileIsListedOnce() {
        val store = RecordStore.get(context)
        val a = CaptureRecord(5, "content://media/external/images/media/987654", MediaType.PHOTO, 5, null, null, "", "", "")
        store.addAll(listOf(a))
        val fuller = store.add(a.copy(id = 77, uri = "content://media/external_primary/images/media/987654", title = "Place"))
        val same = store.state.value.filter { it.uri.endsWith("987654") }
        assertEquals(1, same.size)
        assertEquals("Place", same[0].title)
        assertTrue(File(context.filesDir, "captures.json").readText().contains("987654"))
        store.remove(fuller.id)
        assertTrue(store.state.value.none { it.uri.endsWith("987654") })
    }

    @Test
    fun everyStampFitsEveryPhotoShape() {
        val long = StampData.SAMPLE.copy(
            address = List(3) { StampData.SAMPLE.address }.joinToString(" "),
            note = "A long note about the work done at this place today, and what is left for tomorrow",
            details = "Altitude 8 m  •  GPS ±5 m  •  Facing 245° SW",
            weather = "28°C Partly cloudy  •  Wind 12 km/h  •  Humidity 60%",
            fields = List(5) { "Field $it: some value that is long" },
        )
        val arabic = StampData.SAMPLE.copy(title = "دبي، الإمارات العربية المتحدة", address = "شارع الشيخ محمد بن راشد، وسط مدينة دبي", dateTime = "الخميس 17/12/2026")
        val map = drawing(320, 320)
        val logo = drawing(200, 200)
        for (t in StampTemplate.entries) for ((name, data) in listOf("plain" to StampData.SAMPLE, "long" to long, "arabic" to arabic)) {
            for ((w, h) in listOf(1080 to 1440, 1440 to 1080, 1080 to 1920, 1920 to 1080)) {
                for (size in listOf(StampTextSize.MEDIUM, StampTextSize.entries.last())) {
                    val o = StampOptions(template = t, textSize = size, logoSize = LogoSize.LARGE, background = StampBackground.entries.last())
                    val max = StampRenderer.maxStampHeight(h)
                    val stamp = StampRenderer.render(StampRenderer.stampWidth(w, h), data, o, map, minOf(w, h), logo, max)
                    assertTrue("$t $name $size ${w}x$h is ${stamp.height}, over $max", stamp.height <= max)
                }
            }
            val o = StampOptions(template = t, logoSize = LogoSize.LARGE)
            Device.keep("stamp_${t}_$name", StampRenderer.stampOnto(drawing(1080, 1440), data, o, map, logo), 360)
        }
    }

    @Test
    fun theInstalledAppsSignatureCanBeRead() {
        val check = UpdateInstaller::class.java.getDeclaredMethod("check", File::class.java).apply { isAccessible = true }
        // The installed app's own file: right signer, same version, so only "isn't newer" may stop it.
        val own = File(context.applicationInfo.sourceDir)
        assertEquals("The download isn't newer than the GeoImage you have.", check.invoke(UpdateInstaller(context), own))
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val flags = android.content.pm.PackageManager.GET_SIGNATURES or
            if (android.os.Build.VERSION.SDK_INT >= 28) android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES else 0
        val signers = UpdateInstaller::class.java.getDeclaredMethod("signers", android.content.pm.PackageInfo::class.java).apply { isAccessible = true }
        val archive = signers.invoke(UpdateInstaller(context), pm.getPackageArchiveInfo(own.path, flags)) as Set<*>
        val installed = signers.invoke(UpdateInstaller(context), pm.getPackageInfo(context.packageName, flags)) as Set<*>
        assertEquals(1, archive.size)
        assertEquals(installed, archive)
    }

    /** On a phone held upright and on one lying down, near and far, and across the date line. */
    @Test
    fun theReportsMapShowsEveryPin() {
        val places = mapOf(
            "one city" to listOf(GeoPoint(18.92198, 72.83465), GeoPoint(18.95, 72.80)),
            "India and Australia" to listOf(GeoPoint(18.92198, 72.83465), GeoPoint(-33.8568, 151.2153)),
            "California and New Zealand" to listOf(GeoPoint(37.77, -122.42), GeoPoint(-36.85, 174.76)),
            "north to south" to listOf(GeoPoint(64.15, -21.94), GeoPoint(-54.8, -21.9)),
            "four continents" to listOf(GeoPoint(18.92198, 72.83465), GeoPoint(-33.8568, 151.2153), GeoPoint(51.5, -0.13), GeoPoint(-22.9, -43.2)),
        )
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val density = context.resources.displayMetrics.density
            for ((w, h) in listOf(365 to 505, 700 to 400).map { (it.first * density).toInt() to (it.second * density).toInt() }) {
                for ((name, points) in places) {
                    val map = newMapView(context)
                    map.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                    map.layout(0, 0, w, h)
                    frame(map, points)
                    for (p in points) {
                        val at = map.projection.toPixels(p, null)
                        assertTrue("$name in ${w}x$h at zoom ${map.zoomLevelDouble}: $p is at $at", at.x in 0..w && at.y in 0..h)
                    }
                    assertTrue("The world doesn't fill the map", TileSystem.getTileSize() * Math.pow(2.0, map.zoomLevelDouble) >= h - 1)
                    map.onDetach()
                }
            }
        }
    }

    /** Android reads text patterns with a different engine from the one the unit tests run on. */
    @Test
    fun releaseNotesBecomePlainWords() {
        val notes = "GeoImage 2.0\r\n\r\n![A map](https://example.com/a.jpg)\r\n\r\n## Fixes\r\n\r\n- **Videos.** See [the list](https://example.com/a) or `Help`."
        assertEquals("GeoImage 2.0\n\nFixes\n\n• Videos. See the list or Help.", ReleaseNotes.plain(notes, 600))
    }

    /** The real thing: GitHub's answer about the last release, then the file itself. */
    @Test
    fun theLastReleaseCanBeDownloaded() = runBlocking {
        val answer = runCatching { java.net.URL(GitHubRelease.latestUrl("kashish1809/GeoImage")).readText() }.getOrNull()
        // GitHub limits how often one address may ask, and test machines share theirs.
        assumeNotNull(answer)
        val update = (GitHubRelease.parse(answer!!, "0.9") as UpdateCheck.Found).update
        var progress = 0f
        val result = UpdateInstaller(context).download(update) { if (it != null) progress = it }
        android.util.Log.i("DeviceTest", "release ${update.version}: $result")
        assertEquals("$result", 1f, progress)
        // It has the release key and this app the test key, and it may be older too.
        val message = (result as InstallState.Failed).message
        assertTrue(message, "different key" in message || "isn't newer" in message)
    }

    /** A photo saved on its side with a note saying how to turn it, as most phones do. Red is at the top when upright. */
    private fun photoOnItsSide(withPlace: Boolean): Uri {
        val file = File(context.cacheDir, "side_$withPlace.jpg")
        val b = drawing(1600, 1200)
        Canvas(b).drawRect(0f, 0f, 300f, 1200f, android.graphics.Paint().apply { color = Color.RED })
        file.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            if (withPlace) setLatLong(18.92198, 72.83465)
            saveAttributes()
        }
        return Uri.fromFile(file)
    }

    private fun isRed(c: Int) = Color.red(c) > 180 && Color.green(c) < 90

    @Test
    fun pickedPhotosAndLogosAreUpright() = runBlocking {
        val uri = photoOnItsSide(withPlace = true)
        val small = ImageLoading.decodeSampled(context, uri, 800)!!
        assertEquals(800, small.width)
        val app = context.applicationContext as android.app.Application
        lateinit var vm: MainViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync { vm = MainViewModel(app) }

        assertTrue("The logo wasn't accepted", vm.setLogo(uri))
        val logo = vm.logo.value!!
        assertTrue("Logo ${logo.width}x${logo.height} isn't upright", logo.height > logo.width && isRed(logo.getPixel(logo.width / 2, 5)))
        vm.updateSettings { it.copy(useLogo = false) }

        val result = vm.stampPickedPhotos(listOf(uri, photoOnItsSide(withPlace = false), Uri.fromFile(File("/none.jpg"))))
        assertEquals("$result", 1, result.stamped)
        assertEquals("$result", 1, result.withoutLocation.size)
        assertEquals("$result", 1, result.failed)
        val saved = ImageLoading.decodeSampled(context, Uri.parse(result.last!!.uri), 4000)!!
        Device.keep("picked_photo", saved)
        assertTrue("Stamped ${saved.width}x${saved.height} isn't upright", saved.height > saved.width && isRed(saved.getPixel(saved.width / 2, 5)))
        assertEquals(18.92198, result.last!!.latitude!!, 0.001)

        // A photo without a location, with everything entered and moved by hand.
        val before = vm.settings.value
        assertTrue("The photo didn't open", vm.openDraft(result.withoutLocation))
        assertEquals(null, vm.draft.value!!.place)
        val time = 1_700_000_000_000L
        vm.editDraft {
            it.copy(
                place = PhotoPlace(-33.8688, 151.2093, "My place", "1 My Street"),
                chosenTime = time,
                settings = it.settings.copy(note = "By hand", template = StampTemplate.MINIMAL),
                placement = StampPlacement(scale = 0.5f, x = 0f, y = 0f),
            )
        }
        val record = vm.saveDraft()!!.last!!
        assertEquals(null, vm.draft.value)
        assertEquals("My place", record.title)
        assertEquals("1 My Street", record.address)
        assertEquals("By hand", record.note)
        assertEquals(time, record.timestamp)
        val inFile = PhotoMetadataReader.read(context, Uri.parse(record.uri))
        assertEquals("$inFile", -33.8688, inFile.latitude!!, 0.0001)
        assertEquals("$inFile", 151.2093, inFile.longitude!!, 0.0001)
        assertEquals("$inFile", time, inFile.takenAt)
        assertEquals("Editing a photo changed the camera's stamp", before, vm.settings.value)
        Device.keep("edited_photo", ImageLoading.decodeSampled(context, Uri.parse(record.uri), 4000)!!)
    }

    /** A pretend Google Drive that loses the connection partway, then remembers what it got. */
    private class FakeDrive(val dropAfter: Int) : AutoCloseable {
        private val server = ServerSocket(0, 5, java.net.InetAddress.getByName("127.0.0.1"))
        val address = "http://127.0.0.1:${server.localPort}"
        val log = CopyOnWriteArrayList<String>()
        @Volatile var got = ByteArray(0)
        @Volatile var total = -1
        private var dropped = false

        init {
            thread(isDaemon = true) { while (!server.isClosed) runCatching { server.accept().use(::answer) } }
        }

        private fun answer(s: java.net.Socket) {
            val input = s.getInputStream().buffered()
            val head = StringBuilder()
            while (!head.endsWith("\r\n\r\n")) { val c = input.read(); if (c < 0) return; head.append(c.toChar()) }
            val lines = head.lines()
            fun header(n: String) = lines.firstOrNull { it.startsWith("$n:", true) }?.substringAfter(':')?.trim()
            val length = header("Content-Length")?.toInt() ?: 0
            val range = header("Content-Range")
            log += lines[0].substringBeforeLast(' ') + (range?.let { " [$it]" } ?: "")
            fun reply(status: String, extra: String = "", body: String = "") = s.getOutputStream().run {
                write("HTTP/1.1 $status\r\nContent-Length: ${body.length}\r\nConnection: close\r\n$extra\r\n$body".toByteArray()); flush()
            }
            val path = lines[0].split(' ')[1]
            when {
                path.startsWith("/upload/") -> {
                    repeat(length) { input.read() }
                    total = header("X-Upload-Content-Length")!!.toInt()
                    reply("200 OK", "Location: $address/session\r\n")
                }
                path == "/session" && range?.startsWith("bytes */") == true ->
                    if (got.size == total) reply("200 OK") else
                        reply("308 Resume Incomplete", if (got.isEmpty()) "" else "Range: bytes=0-${got.size - 1}\r\n")
                path == "/session" -> {
                    val body = java.io.ByteArrayOutputStream().apply { write(got) }
                    var left = length
                    val buffer = ByteArray(8192)
                    while (left > 0) {
                        val n = input.read(buffer, 0, minOf(left, buffer.size))
                        if (n < 0) break
                        body.write(buffer, 0, n); left -= n
                        if (!dropped && body.size() >= dropAfter) { dropped = true; got = body.toByteArray(); return }
                    }
                    got = body.toByteArray()
                    reply("200 OK", body = "{}")
                }
                path.startsWith("/drive/v3/files/trashed") -> reply("200 OK", body = "{\"trashed\": true}")
                path.startsWith("/drive/v3/files/gone") -> reply("404 Not Found", body = "{}")
                path.startsWith("/drive/v3/files?pageSize") -> reply("200 OK", body = "{\"files\":[{\"id\":\"old\"}]}")
                else -> reply("403 Forbidden", body = "{\"error\":{\"errors\":[{\"reason\":\"storageQuotaExceeded\"}]}}")
            }
        }

        override fun close() = server.close()
    }

    @Test
    fun anInterruptedUploadCarriesOn() {
        val file = File(context.cacheDir, "upload.bin").apply { writeBytes(ByteArray(3_000_000) { (it * 31 % 251).toByte() }) }
        val queue = DriveQueue.get(context)
        val entry = DriveQueue.Entry(42, Uri.fromFile(file).toString(), video = true)
        queue.setSession(42, null)
        FakeDrive(dropAfter = 1_000_000).use { fake ->
            val drive = DriveApi("token", fake.address)
            val first = runCatching { drive.upload(context, queue, entry, "folder") { false } }
            assertTrue("The first try should fail: $first", first.exceptionOrNull() is java.io.IOException)
            assertNotNull(queue.session(42))
            assertEquals(DriveApi.Outcome.DONE, drive.upload(context, queue, entry, "folder") { false })
            assertTrue("Not resumed: ${fake.log}", fake.log.last().contains("-2999999/3000000") && !fake.log.last().contains("bytes 0-"))
            assertTrue(file.readBytes().contentEquals(fake.got))
            // Already there: asking again must not send it twice.
            val asked = fake.log.size
            assertEquals(DriveApi.Outcome.DONE, drive.upload(context, queue, entry, "folder") { false })
            assertEquals(asked + 1, fake.log.size)

            assertEquals(false, drive.folderInUse("trashed"))
            assertEquals(false, drive.folderInUse("gone"))
            assertEquals("old", drive.findFolder("GeoImage"))
            val full = runCatching { drive.createFolder("GeoImage") }.exceptionOrNull()
            assertEquals(DriveError.FULL, (full as DriveException).error)
        }
        queue.setSession(42, null)
        assertEquals(DriveApi.Outcome.GONE, DriveApi("t", "http://127.0.0.1:1").upload(context, queue, entry.copy(uri = "file:///data/local/tmp/none.bin"), "f") { false })
        file.delete()
    }
}
