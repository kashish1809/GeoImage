package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.data.MediaType
import io.github.kashish1809.geoimage.media.ReportExporter
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.TimeZone

class ReportExporterTest {
    @Test
    fun kmlTimesCarryTheirUtcOffset() {
        val previous = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
        try {
            val record = CaptureRecord(
                id = 1,
                uri = "content://media/1",
                type = MediaType.PHOTO,
                timestamp = Instant.parse("2026-01-26T04:00:00Z").toEpochMilli(),
                latitude = 18.92198,
                longitude = 72.83465,
                title = "Mumbai, Maharashtra, India",
                address = "Gateway of India",
                note = "",
            )
            val kml = ReportExporter.buildKml(listOf(record))
            assertTrue(kml, kml.contains("<when>2026-01-26T09:30:00+05:30</when>"))
        } finally {
            TimeZone.setDefault(previous)
        }
    }
}
