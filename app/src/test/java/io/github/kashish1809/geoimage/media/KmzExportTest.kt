package io.github.kashish1809.geoimage.media

import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.data.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class KmzExportTest {
    private val utc = TimeZone.getTimeZone("UTC")

    private fun record(
        id: Long,
        type: MediaType = MediaType.PHOTO,
        title: String = "Colaba",
        note: String = "",
        latitude: Double? = 18.9067,
        longitude: Double? = 72.8147,
    ) = CaptureRecord(
        id = id, uri = "content://media/$id", type = type, timestamp = 0,
        latitude = latitude, longitude = longitude, title = title, address = "", note = note,
    )

    @Test fun photoPlacemarkShowsItsImage() {
        val kml = ReportExporter.buildKmzKml(listOf(record(1)), mapOf(1L to "IMG_1.jpg"), utc)
        assertTrue(kml, kml.contains("<img src=\"files/IMG_1.jpg\" width=\"400\"/>"))
        assertTrue(kml, kml.contains("<description><![CDATA["))
    }

    @Test fun videoPlacemarkHasNoImage() {
        val kml = ReportExporter.buildKmzKml(listOf(record(2, type = MediaType.VIDEO)), mapOf(2L to "VID_2.jpg"), utc)
        assertTrue(kml, kml.contains("<Placemark>"))
        assertFalse(kml, kml.contains("<img"))
    }

    @Test fun capturesWithoutLocationAreLeftOut() {
        val kml = ReportExporter.buildKmzKml(
            listOf(record(1, title = "Here"), record(2, title = "Nowhere", latitude = null, longitude = null)),
            emptyMap(),
            utc,
        )
        assertEquals(1, Regex("<Placemark>").findAll(kml).count())
        assertFalse(kml, kml.contains("Nowhere"))
    }

    @Test fun specialCharactersAreEscaped() {
        val kml = ReportExporter.buildKmzKml(listOf(record(1, title = "Tom & Jerry <Café>", note = "a ]]> b")), emptyMap(), utc)
        assertTrue(kml, kml.contains("<name>Tom &amp; Jerry &lt;Café&gt;</name>"))
        // "]]>" in a note must not end the CDATA section early.
        assertEquals(1, Regex("]]>").findAll(kml).count())
    }

    @Test fun timesUseTheGivenZone() {
        val kml = ReportExporter.buildKmzKml(listOf(record(1)), emptyMap(), TimeZone.getTimeZone("Asia/Kolkata"))
        assertTrue(kml, kml.contains("<when>1970-01-01T05:30:00+05:30</when>"))
    }

    @Test fun clashingNamesGetANumber() {
        val used = mutableSetOf<String>()
        assertEquals("IMG.jpg", ReportExporter.uniqueName("IMG.jpg", used))
        assertEquals("IMG_2.jpg", ReportExporter.uniqueName("IMG.jpg", used))
        assertEquals("img_3.JPG", ReportExporter.uniqueName("img.JPG", used))
    }

    @Test fun namesAreMadeSafe() {
        assertEquals("a_b.jpg", ReportExporter.safeFileName("a/b.jpg", "x.jpg"))
        assertEquals("x.jpg", ReportExporter.safeFileName("   ", "x.jpg"))
        assertEquals("My_photo_1.jpg", ReportExporter.kmzImageName("My photo 1.jpg", "x.jpg"))
        assertEquals("scan.jpg", ReportExporter.kmzImageName("scan", "x.jpg"))
    }
}
