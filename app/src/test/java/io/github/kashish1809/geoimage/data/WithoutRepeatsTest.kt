package io.github.kashish1809.geoimage.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WithoutRepeatsTest {
    private fun video(id: Long, address: String, title: String) = CaptureRecord(id, address, MediaType.VIDEO, id, null, null, title, "", "")
    private val number = { address: String -> address.substringAfterLast('/').toLongOrNull() }

    @Test
    fun aVideoFromAnOlderVersionIsListedOnce() {
        val scanned = video(1, "external/video/7", "")
        val own = video(2, "external_primary/video/7", "Mumbai")
        val other = video(3, "external/video/8", "")
        assertEquals(listOf(own, other), withoutRepeats(listOf(scanned, own, other), number))
        assertEquals(listOf(own, other), withoutRepeats(listOf(own, scanned, other), number))
    }

    @Test
    fun theLaterEntryStaysWhenBothKnowThePlace() {
        val earlier = video(1, "external/video/7", "Pune")
        val later = video(2, "external/video/7", "Mumbai")
        assertEquals(listOf(later), withoutRepeats(listOf(earlier, later), number))
    }

    @Test
    fun filesWithoutANumberAreAllKept() {
        val a = video(1, "file:a", "")
        assertEquals(listOf(a, a.copy(id = 2)), withoutRepeats(listOf(a, a.copy(id = 2)), number))
    }
}
