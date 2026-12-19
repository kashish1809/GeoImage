package io.github.kashish1809.geoimage.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PickedPhotosTest {

    @Test fun oneStampedPhotoNeedsNoMessage() {
        assertNull(PickedPhotos.summary(1, 1, 0, 0, canReadLocation = true))
    }

    @Test fun onePhotoWithoutLocation() {
        assertEquals(
            "This photo has no location saved in it, so it can't be stamped. Chat apps and some cloud photo apps remove the location when a photo is sent or downloaded.",
            PickedPhotos.summary(1, 0, 1, 0, canReadLocation = true),
        )
    }

    @Test fun onePhotoWithoutPermissionPointsToSettings() {
        assertTrue(PickedPhotos.summary(1, 0, 1, 0, canReadLocation = false)!!.contains("media location"))
    }

    @Test fun batchCountsEachOutcome() {
        assertEquals(
            "Stamped 3 photos, 2 had no location and were skipped, 1 could not be opened.",
            PickedPhotos.summary(6, 3, 2, 1, canReadLocation = true),
        )
    }

    @Test fun batchWithOneSkipped() {
        assertEquals(
            "Stamped 1 photo, 1 had no location and was skipped.",
            PickedPhotos.summary(2, 1, 1, 0, canReadLocation = true),
        )
    }

    @Test fun batchWithNothingStamped() {
        assertEquals(
            "No photos were stamped, 2 had no location and were skipped.",
            PickedPhotos.summary(2, 0, 2, 0, canReadLocation = true),
        )
    }
}
