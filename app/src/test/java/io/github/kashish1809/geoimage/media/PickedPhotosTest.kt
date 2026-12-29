package io.github.kashish1809.geoimage.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PickedPhotosTest {

    @Test fun oneStampedPhotoNeedsNoMessage() {
        assertNull(PickedPhotos.summary(1, 1, 0, 0))
    }

    @Test fun batchCountsEachOutcome() {
        assertEquals(
            "Stamped 3 photos, 2 had no location and were skipped, 1 could not be opened.",
            PickedPhotos.summary(6, 3, 2, 1),
        )
    }

    @Test fun batchWithOneSkipped() {
        assertEquals(
            "Stamped 1 photo, 1 had no location and was skipped.",
            PickedPhotos.summary(2, 1, 1, 0),
        )
    }

    @Test fun batchWithNothingStamped() {
        assertEquals(
            "No photos were stamped, 2 had no location and were skipped.",
            PickedPhotos.summary(2, 0, 2, 0),
        )
    }
}
