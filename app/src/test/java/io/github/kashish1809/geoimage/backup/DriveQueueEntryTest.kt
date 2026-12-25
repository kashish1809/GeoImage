package io.github.kashish1809.geoimage.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DriveQueueEntryTest {
    @Test fun roundTrip() {
        val entry = DriveQueue.Entry(1734600000000, "content://media/external/images/media/42", video = false)
        assertEquals(entry, DriveQueue.Entry.decode(entry.encode()))
        val video = DriveQueue.Entry(5, "content://media/external/video/media/7|odd", video = true)
        assertEquals(video, DriveQueue.Entry.decode(video.encode()))
    }

    @Test fun badLinesAreSkipped() {
        assertNull(DriveQueue.Entry.decode(""))
        assertNull(DriveQueue.Entry.decode("abc|p|content://x"))
        // A cut off line that ran into the next one.
        assertNull(DriveQueue.Entry.decode("1|p|content://media/external/images/media/4|p|content://media/external/images/media/5"))
    }
}
