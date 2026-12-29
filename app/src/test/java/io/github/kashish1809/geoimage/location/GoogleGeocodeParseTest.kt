package io.github.kashish1809.geoimage.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GoogleGeocodeParseTest {
    private val answer = """
        {
          "status": "OK",
          "results": [
            {
              "types": ["plus_code"],
              "formatted_address": "WR8H+3MW Mumbai, Maharashtra, India",
              "address_components": [
                {"long_name": "WR8H+3MW", "short_name": "WR8H+3MW", "types": ["plus_code"]}
              ]
            },
            {
              "types": ["street_address"],
              "formatted_address": "12, Marine Drive, Churchgate, Mumbai, Maharashtra 400020, India",
              "address_components": [
                {"long_name": "Churchgate", "short_name": "Churchgate", "types": ["sublocality_level_1", "sublocality", "political"]},
                {"long_name": "Mumbai", "short_name": "Mumbai", "types": ["locality", "political"]},
                {"long_name": "Mumbai City", "short_name": "Mumbai City", "types": ["administrative_area_level_2", "political"]},
                {"long_name": "Maharashtra", "short_name": "MH", "types": ["administrative_area_level_1", "political"]},
                {"long_name": "India", "short_name": "IN", "types": ["country", "political"]}
              ]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun skipsThePlusCodeResultAndBuildsTheTitle() {
        val resolved = parseGoogle(answer)!!
        assertEquals("Mumbai, Maharashtra, India", resolved.title)
        assertEquals("12, Marine Drive, Churchgate, Mumbai, Maharashtra 400020, India", resolved.fullAddress)
        assertEquals("IN", resolved.countryCode)
    }

    @Test
    fun refusedKeyGivesNothing() {
        assertNull(parseGoogle("""{"status": "REQUEST_DENIED", "error_message": "The provided API key is invalid.", "results": []}"""))
    }

    @Test
    fun usesTheDistrictWhenThereIsNoTown() {
        val json = """
            {"status": "OK", "results": [{"types": ["route"], "formatted_address": "NH 48, Rajasthan, India",
              "address_components": [
                {"long_name": "Ajmer", "short_name": "Ajmer", "types": ["administrative_area_level_2", "political"]},
                {"long_name": "Rajasthan", "short_name": "RJ", "types": ["administrative_area_level_1", "political"]},
                {"long_name": "India", "short_name": "IN", "types": ["country", "political"]}
              ]}]}
        """.trimIndent()
        assertEquals("Ajmer, Rajasthan, India", parseGoogle(json)!!.title)
    }

    @Test
    fun aSearchGivesEveryPlaceWithItsPosition() {
        val json = """
            {"status": "OK", "results": [
              {"types": ["tourist_attraction"], "formatted_address": "Gateway of India, Apollo Bandar, Mumbai, Maharashtra 400001, India",
               "geometry": {"location": {"lat": 18.92198, "lng": 72.83465}},
               "address_components": [
                 {"long_name": "Mumbai", "short_name": "Mumbai", "types": ["locality", "political"]},
                 {"long_name": "Maharashtra", "short_name": "MH", "types": ["administrative_area_level_1", "political"]},
                 {"long_name": "India", "short_name": "IN", "types": ["country", "political"]}
               ]},
              {"types": ["route"], "formatted_address": "No position", "address_components": []}
            ]}
        """.trimIndent()
        val places = parseGooglePlaces(json)
        assertEquals(1, places.size)
        assertEquals("Gateway of India", places[0].name)
        assertEquals("Mumbai, Maharashtra, India", places[0].address.title)
        assertEquals(18.92198, places[0].latitude, 0.0)
    }

    @Test
    fun aSearchThatFindsNothingIsEmpty() {
        assertEquals(0, parseGooglePlaces("""{"status": "ZERO_RESULTS", "results": []}""").size)
    }
}
