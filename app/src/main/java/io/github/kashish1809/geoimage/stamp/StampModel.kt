package io.github.kashish1809.geoimage.stamp

enum class StampTemplate(val label: String, val description: String) {
    CLASSIC("Classic", "Map thumbnail beside a details card"),
    BANNER("Banner", "Full-width strip along the bottom"),
    MINIMAL("Minimal", "Text only, bottom right"),
}

/** Which parts of the stamp are drawn. */
data class StampOptions(
    val template: StampTemplate = StampTemplate.CLASSIC,
    val showMap: Boolean = true,
    val showAddress: Boolean = true,
    val showPlusCode: Boolean = true,
    val showCoordinates: Boolean = true,
    val showDateTime: Boolean = true,
    val showNote: Boolean = true,
    val showFlag: Boolean = true,
    val showBrand: Boolean = true,
)

/** Already-formatted text for the stamp. */
data class StampData(
    val title: String,
    val flag: String,
    val address: String,
    val plusCode: String,
    val coordinates: String,
    val dateTime: String,
    val note: String,
    val latitude: Double?,
    val longitude: Double?,
    val waitingForLocation: Boolean,
) {
    companion object {
        val SAMPLE = StampData(
            title = "Mangaluru, Karnataka, India",
            flag = "\uD83C\uDDEE\uD83C\uDDF3",
            address = "Kodikal, Mangaluru, Karnataka 575006, India",
            plusCode = "WR8H+3MW",
            coordinates = "Lat 12.91524° Long 74.82921°",
            dateTime = "Thursday, 17/12/2026 03:19 PM GMT +05:30",
            note = "Captured by GeoImage",
            latitude = 12.91524,
            longitude = 74.82921,
            waitingForLocation = false,
        )
    }
}
