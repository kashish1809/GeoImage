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
    fun hugePhotosAreReducedToFitTheTarget() {
        // A 50 megapixel photo is read at half size instead of in full.
        assertEquals(2, ImageLoading.sampleSizeFor(longest = 8160, maxSide = 4096))
        assertEquals(4, ImageLoading.sampleSizeFor(longest = 12_000, maxSide = 4096))
        assertEquals(8, ImageLoading.sampleSizeFor(longest = 4032, maxSide = 512))
    }
}
