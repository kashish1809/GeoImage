package io.github.kashish1809.geoimage.backup

import org.junit.Assert.assertEquals
import org.junit.Test

class DriveErrorTest {
    private fun body(reason: String) = """{"error":{"code":403,"errors":[{"domain":"usageLimits","reason":"$reason"}]}}"""

    @Test
    fun aFullDriveIsNotASignInProblem() {
        assertEquals(DriveError.FULL, DriveError.of(403, body("storageQuotaExceeded")))
        assertEquals(DriveError.NOT_SET_UP, DriveError.of(403, body("accessNotConfigured")))
        assertEquals(DriveError.SIGN_IN, DriveError.of(401, body("authError")))
    }

    @Test
    fun limitsAndServerTroubleAreTriedAgain() {
        assertEquals(DriveError.BUSY, DriveError.of(403, body("userRateLimitExceeded")))
        assertEquals(DriveError.BUSY, DriveError.of(403, body("rateLimitExceeded")))
        assertEquals(DriveError.BUSY, DriveError.of(429, ""))
        assertEquals(DriveError.BUSY, DriveError.of(503, "<html>"))
    }

    @Test
    fun otherAnswers() {
        assertEquals(DriveError.NOT_FOUND, DriveError.of(404, ""))
        assertEquals(DriveError.REFUSED, DriveError.of(403, "not json"))
    }

    @Test
    fun readsHowMuchArrived() {
        assertEquals(524_288L, DriveApi.sentBytes("bytes=0-524287"))
        assertEquals(0L, DriveApi.sentBytes(null))
        assertEquals(0L, DriveApi.sentBytes("odd"))
    }
}
