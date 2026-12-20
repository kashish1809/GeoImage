package io.github.kashish1809.geoimage.stamp

import org.junit.Assert.assertEquals
import org.junit.Test

class ComparisonLayoutTest {
    @Test fun uprightPhotosSitSideBySide() {
        assertEquals(ComparisonLayout.SIDE_BY_SIDE, Comparison.layoutFor(3000, 4000, 3000, 4000))
    }

    @Test fun sidewaysPhotosAreStacked() {
        assertEquals(ComparisonLayout.STACKED, Comparison.layoutFor(4000, 3000, 4000, 3000))
    }

    @Test fun mixedPhotosSitSideBySide() {
        assertEquals(ComparisonLayout.SIDE_BY_SIDE, Comparison.layoutFor(4000, 3000, 3000, 4000))
    }
}
