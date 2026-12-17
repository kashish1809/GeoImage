package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.media.ImageLoading
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageLoadingTest {
    @Test
    fun ordinaryPhotosAreLoadedInFull() {
        assertEquals(1, ImageLoading.sampleSizeFor(longest = 4032, maxSide = 4096))
    }

    @Test
    fun hugePhotosAreReducedButNeverBelowTheTarget() {
        assertEquals(2, ImageLoading.sampleSizeFor(longest = 12_000, maxSide = 4096))
        assertEquals(4, ImageLoading.sampleSizeFor(longest = 4032, maxSide = 512))
    }
}
