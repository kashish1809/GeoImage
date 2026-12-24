package io.github.kashish1809.geoimage

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import io.github.kashish1809.geoimage.Device.picture
import io.github.kashish1809.geoimage.Device.see
import io.github.kashish1809.geoimage.Device.tap
import io.github.kashish1809.geoimage.Device.tapDesc
import io.github.kashish1809.geoimage.Device.ui
import io.github.kashish1809.geoimage.Device.waitFor
import io.github.kashish1809.geoimage.data.RecordStore
import io.github.kashish1809.geoimage.data.SettingsRepository
import io.github.kashish1809.geoimage.route.RoutePoint
import io.github.kashish1809.geoimage.route.RouteStore
import io.github.kashish1809.geoimage.update.UpdateInstaller
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.regex.Pattern

/**
 * Updating GeoImage without losing anything. scripts/device-tests.sh puts the last release on the
 * phone, runs [filmWithTheLastRelease], [fillTheLastRelease] and [installTheNewerVersion] inside it,
 * then runs [nothingIsLost] in the new version. The first three therefore only use what the last
 * release has as well.
 */
@RunWith(AndroidJUnit4::class)
class UpdateTest {
    private val context = Device.context
    private val kept = File(context.getExternalFilesDir(null), "before_update.json")

    private fun prefs(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)
    private fun captures() = runCatching { JSONArray(File(context.filesDir, "captures.json").readText()) }.getOrDefault(JSONArray())
    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

    /** A step of its own, because version 1.3 crashes on some Android versions when filming goes wrong. */
    @Test
    fun filmWithTheLastRelease() {
        prefs("geoimage_settings").edit().putBoolean("autoCheckUpdates", false).commit()
        Device.holdUpright()
        Device.moveTo(18.92198, 72.83465)
        Device.open()
        val count = captures().length()
        tap("Video")
        tapDesc("Start recording")
        Thread.sleep(5_000)
        tapDesc("Stop recording")
        waitFor("the video", 40_000) { captures().length() > count }
    }

    @Test
    fun fillTheLastRelease() {
        val edit = prefs("geoimage_settings").edit()
        for ((key, value) in mapOf(
            "template" to "BANNER", "showPlusCode" to false, "note" to "Wall 3, ₹500, ಕನ್ನಡ", "folderName" to "Site photos",
            "dateFormat" to "YMD", "use24Hour" to true, "coordinateFormat" to "MGRS", "mapZoom" to 18, "gridEnabled" to true,
            "stampTextSize" to "LARGE", "showAltitude" to true, "appFont" to "SERIF", "appPalette" to "TEAL",
            "photoQuality" to "SMALL", "customFields" to "Project\tBridge 7\t1\nSite\tNorth bank\t0",
            "manualTitle" to "Head office", "manualLat" to "18.92198", "manualLng" to "72.83465", "autoCheckUpdates" to false,
        )) {
            when (value) {
                is Boolean -> edit.putBoolean(key, value)
                is Int -> edit.putInt(key, value)
                else -> edit.putString(key, value.toString())
            }
        }
        edit.commit()
        prefs("geoimage_keys").edit().putString("googleApiKey", "not a real key").commit()

        Device.holdUpright()
        Device.settleAt(18.92198, 72.83465)
        Device.open()
        // On Android 9 and older it first lists the photos it finds in its folder.
        if (Build.VERSION.SDK_INT <= 28) Thread.sleep(8_000)
        var listed = -1
        waitFor("the list to settle", 60_000) { (listed == captures().length()).also { listed = captures().length(); Thread.sleep(3_000) } }
        repeat(2) {
            val count = captures().length()
            tapDesc("Take photo")
            waitFor("photo ${it + 1}", 40_000) { captures().length() > count }
        }
        tap("Preview")
        see(By.text("My captures"))
        Thread.sleep(2_000)
        picture("before_update")
        if (Build.VERSION.SDK_INT > 28) {
            tap("Not now")
            waitFor("the card to go") { !ui.hasObject(By.text("Show your earlier photos")) }
        }

        val route = RouteStore.get(context).run {
            start(System.currentTimeMillis()).also { r ->
                repeat(3) { add(RoutePoint(18.92198 + it * 0.001, 72.83465, r.startedAt + it * 5_000L, 8.0, 5f)) }
                stop(r.startedAt + 20_000)
            }
        }
        val settings = JSONObject()
        prefs("geoimage_settings").all.forEach { (key, value) -> settings.put(key, value.toString()) }
        kept.writeText(JSONObject().put("captures", captures()).put("settings", settings).put("route", route.id).toString())
        Log.i("DeviceTest", "before the update: ${captures().length()} captures, ${settings.length()} settings")
        Thread.sleep(1_000)
    }

    /**
     * Hands Android a newer GeoImage the way Update now does, and agrees to install it. Android closes
     * the app to replace it, and this test with it, so the script checks what is installed afterwards.
     */
    @Test
    fun installTheNewerVersion() {
        val installed = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        // Every version's file has its own name, or Android's installer shows its last screen again.
        val file = File(context.cacheDir, "updates/GeoImage-after-$installed.apk").apply { parentFile!!.mkdirs() }
        val given = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("cat /data/local/tmp/newer.apk")
        ParcelFileDescriptor.AutoCloseInputStream(given).use { from -> file.outputStream().use { from.copyTo(it) } }

        val check = UpdateInstaller::class.java.getDeclaredMethod("check", File::class.java).apply { isAccessible = true }
        val problem = check.invoke(UpdateInstaller(context), file) as String?
        Log.i("DeviceTest", "GeoImage $installed about the newer version: ${problem ?: "fine"}")
        // Versions 1.1 to 1.3 couldn't read a file's signature on Android 9 and 10.
        if (installed in listOf("1.1", "1.2", "1.3") && Build.VERSION.SDK_INT in 28..29) {
            assertTrue("$problem", problem.orEmpty().contains("different key"))
            return
        }
        assertEquals(null, problem)

        context.startActivity(UpdateInstaller(context).installIntent(file))
        val yes = ui.wait(Until.findObject(By.text(Pattern.compile("(?i)install|update")).clickable(true)), 30_000)
        picture("installer_$installed")
        assertNotNull("Android's installer didn't open. Showing: ${ui.currentPackageName}", yes)
        yes.click()
        Thread.sleep(90_000)
        picture("installer_stuck")
        throw AssertionError("Not replaced after 90 seconds")
    }

    @Test
    fun nothingIsLost() {
        val before = JSONObject(kept.readText())
        Device.holdUpright()
        Device.moveTo(18.92198, 72.83465)
        Device.open()
        val count = RecordStore.get(context).state.value.size
        tapDesc("Take photo")
        waitFor("a photo from the new version", 40_000) { RecordStore.get(context).state.value.size > count }
        // Both files are now written by the new version, so anything it misread would show.
        SettingsRepository.get(context).update { it }

        val settings = prefs("geoimage_settings").all
        val was = before.getJSONObject("settings")
        for (key in was.keys()) if (key != "folderPromptDismissed") assertEquals("Setting $key", was.getString(key), settings[key].toString())
        assertEquals("not a real key", SettingsRepository.get(context).state.value.googleApiKey)

        val now = captures().objects()
        for (old in before.getJSONArray("captures").objects()) {
            val same = now.firstOrNull { it.getLong("id") == old.getLong("id") } ?: throw AssertionError("Gone from the list: $old")
            for (key in old.keys()) assertEquals("Capture's $key", old.get(key).toString(), same.get(key).toString())
            context.contentResolver.openInputStream(Uri.parse(old.getString("uri")))!!.use { assertTrue(it.read() >= 0) }
        }
        assertEquals("Listed twice", now.size, now.map { it.getString("uri") }.distinct().size)

        val route = RouteStore.get(context).routes.value.firstOrNull { it.id == before.getLong("route") }
        assertEquals("The route", 3, route?.points?.size)
        assertNotNull(route?.endedAt)

        tap("Preview")
        see(By.text("My captures"))
        Thread.sleep(3_000)
        val version = context.packageManager.getPackageInfo(context.packageName, 0)
        @Suppress("DEPRECATION")
        picture("after_update_${version.versionCode}")
        // Dismissed in the old version, so it stays away.
        assertFalse("The earlier photos card came back", ui.hasObject(By.text("Show your earlier photos")))
        Log.i("DeviceTest", "after the update to ${version.versionName}: ${now.size} captures, ${was.length()} settings kept")
    }
}
