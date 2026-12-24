package io.github.kashish1809.geoimage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.io.File
import java.net.Socket

/** What the device tests share: opening the app, finding things on screen, pictures and fake GPS. */
object Device {
    const val APP = "io.github.kashish1809.geoimage"
    val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    val ui: UiDevice get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    fun open() {
        ui.pressHome()
        val intent = context.packageManager.getLaunchIntentForPackage(APP)!!
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        see(By.desc("Take photo"), 30_000)
    }

    /** Opens the app the way tapping its icon does, keeping what was open. */
    fun openFromIcon() {
        context.startActivity(context.packageManager.getLaunchIntentForPackage(APP)!!)
    }

    fun see(what: BySelector, timeout: Long = 10_000): UiObject2 =
        ui.wait(Until.findObject(By.copy(what).pkg(APP)), timeout) ?: run {
            picture("missing_${System.currentTimeMillis() % 100000}")
            throw AssertionError("Not on screen: $what. Showing: ${words()}")
        }

    fun tap(text: String, timeout: Long = 10_000) = tapOn(By.text(text), timeout)
    fun tapDesc(text: String, timeout: Long = 10_000) = tapOn(By.desc(text), timeout)

    private fun tapOn(what: BySelector, timeout: Long) {
        // The screen can be redrawn between finding something and tapping it.
        repeat(12) {
            try {
                val c = see(what, timeout).visibleCenter
                ui.click(c.x, c.y)
                return
            } catch (e: androidx.test.uiautomator.StaleObjectException) {
                forgetOldScreens()
                Thread.sleep(200)
            }
        }
        throw AssertionError("Kept changing: $what")
    }

    /** Android 14 sometimes keeps answering with what was on the screen before, until it is told to forget it. */
    private fun forgetOldScreens() {
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            Log.i("DeviceTest", "cleared the remembered screen: ${InstrumentationRegistry.getInstrumentation().uiAutomation.clearCache()}")
        }
    }

    /** How often the app drew in a few seconds in which nothing was touched. */
    fun framesWhileWaiting(seconds: Int = 5): Int {
        shell("dumpsys gfxinfo $APP reset")
        Thread.sleep(seconds * 1_000L)
        return Regex("Total frames rendered: (\\d+)").find(shell("dumpsys gfxinfo $APP"))?.groupValues?.get(1)?.toInt() ?: -1
    }

    fun words(): String = runCatching {
        ui.findObjects(By.pkg(APP)).mapNotNull { it.text ?: it.contentDescription }.distinct().joinToString(" | ").take(600)
    }.getOrDefault("?")

    fun waitFor(what: String, timeout: Long = 20_000, check: () -> Boolean) {
        val end = System.currentTimeMillis() + timeout
        while (System.currentTimeMillis() < end) {
            if (check()) return
            Thread.sleep(200)
        }
        picture("timeout_${System.currentTimeMillis() % 100000}")
        throw AssertionError("Didn't happen in ${timeout / 1000} s: $what. Showing: ${words()}")
    }

    fun shell(command: String): String = ui.executeShellCommand(command)

    /** Keeps a small picture of the screen. The workflow prints them so they can be looked at. */
    fun picture(name: String) {
        val shot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        keep(name, shot, 400)
    }

    fun keep(name: String, bitmap: Bitmap, width: Int = 480) {
        val soft = if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
        val w = minOf(width, soft.width)
        val small = Bitmap.createScaledBitmap(soft, w, soft.height * w / soft.width, true)
        val dir = File(context.getExternalFilesDir(null), "shots").apply { mkdirs() }
        File(dir, "$name.jpg").outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 72, it) }
        Log.i("DeviceTest", "picture $name ${bitmap.width}x${bitmap.height}")
    }

    /** Talks to the emulator itself, to move the phone or turn it. */
    private fun emulator(vararg commands: String) {
        // The network takes a moment to come back after the offline test.
        for (left in 20 downTo 0) {
            try {
                return ask(commands)
            } catch (e: java.io.IOException) {
                if (left == 0) throw e
                Thread.sleep(1_000)
            }
        }
    }

    private fun ask(commands: Array<out String>) {
        val token = InstrumentationRegistry.getArguments().getString("consoleToken").orEmpty()
        Socket("10.0.2.2", 5554).use { s ->
            s.soTimeout = 5_000
            val out = s.getOutputStream()
            if (token.isNotEmpty()) out.write("auth $token\n".toByteArray())
            commands.forEach { out.write("$it\n".toByteArray()) }
            out.write("quit\n".toByteArray())
            out.flush()
            runCatching { s.getInputStream().readBytes() }
        }
    }

    fun moveTo(latitude: Double, longitude: Double, altitude: Int = 10) = emulator("geo fix $longitude $latitude $altitude 8")

    /** Moves there and stays until the phone has caught up. Older emulators glide over many fixes. */
    fun settleAt(latitude: Double, longitude: Double) {
        repeat(if (android.os.Build.VERSION.SDK_INT < 30) 45 else 8) {
            moveTo(latitude, longitude)
            Thread.sleep(1_000)
        }
    }

    fun holdUpright() = emulator("sensor set acceleration 0:9.81:0")

    /** Turned a quarter to the left, with the top of the phone pointing left. */
    fun holdSideways() = emulator("sensor set acceleration 9.81:0:0")
}
