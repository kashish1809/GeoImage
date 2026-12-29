package io.github.kashish1809.geoimage.media

import io.github.kashish1809.geoimage.location.ResolvedAddress
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoPlaceTest {
    private val own = PhotoPlace(18.921984, 72.834651)
    private val answer = ResolvedAddress("Mumbai", "Colaba", "IN")

    @Test fun aPhotoWithoutAPlaceGetsItByHand() = assertTrue(own.differsFrom(null))

    @Test fun lookingUpThePhotosOwnPlaceIsNotByHand() {
        // The page shows six decimals, so the last digits can differ.
        assertFalse(own.copy(latitude = 18.921984000001).with(answer).differsFrom(own))
    }

    @Test fun movingItOrRenamingItIsByHand() {
        assertTrue(own.copy(latitude = 18.93).differsFrom(own))
        assertTrue(own.with(answer).copy(title = "Our site").differsFrom(own))
        assertTrue(PhotoPlace(null, null, "Mumbai").differsFrom(own))
    }

    @Test fun keepingTheOldWordsIsNotByHand() {
        val before = PhotoPlace(18.9, 72.8, "Mumbai", "Colaba")
        assertFalse(before.differsFrom(before))
    }
}
