package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.data.MediaType
import io.github.kashish1809.geoimage.media.ReportExporter
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.TimeZone

class ReportExporterTest {
    private fun record(title: String = "Mumbai", note: String = "", latitude: Double? = -22.9519) = CaptureRecord(
        id = 1, uri = "content://media/1", type = MediaType.PHOTO, timestamp = 0,
        latitude = latitude, longitude = latitude, title = title, address = "", note = note,
    )

    @Test
    fun csvStartsWithTheUtf8Mark() {
        assertTrue(ReportExporter.buildCsv(emptyList()).startsWith("\uFEFFtype,"))
    }

    @Test
    fun notesNeverBecomeFormulas() {
        val csv = ReportExporter.buildCsv(listOf(record(note = "=1+1")))
        assertTrue(csv, csv.contains(",'=1+1,"))
    }

    @Test
    fun addressesAddedByHandAreMarked() {
        val csv = ReportExporter.buildCsv(listOf(record().copy(byHand = true), record()))
        assertTrue(csv, csv.contains(",content://media/1,yes\n"))
        assertTrue(csv, csv.contains(",content://media/1,\n"))
    }

    @Test
    fun negativeCoordinatesStayNumbers() {
        val csv = ReportExporter.buildCsv(listOf(record()))
        assertTrue(csv, csv.contains(",-22.951900,-22.951900,"))
    }

    @Test
    fun commasAndQuotesAreEscaped() {
        val csv = ReportExporter.buildCsv(listOf(record(title = "Colaba, \"Mumbai\"")))
        assertTrue(csv, csv.contains("\"Colaba, \"\"Mumbai\"\"\""))
    }

    @Test
    fun kmlNamesACaptureWithoutAnAddress() {
        val kml = ReportExporter.buildKml(listOf(record(title = "")))
        assertTrue(kml, kml.contains("<name>No address</name>"))
    }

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
