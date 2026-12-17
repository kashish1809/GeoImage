package io.github.kashish1809.geoimage.stamp

enum class StampTemplate(val label: String, val description: String) {
    CLASSIC("Classic", "Map thumbnail beside a details card"),
    BANNER("Banner", "Full-width strip along the bottom"),
    MINIMAL("Minimal", "Text only, bottom right"),
}

enum class StampPosition(val label: String) {
    BOTTOM("Bottom"),
    TOP("Top"),
}

enum class StampTextSize(val label: String, val scale: Float) {
    SMALL("Small", 0.8f),
    MEDIUM("Medium", 1f),
    LARGE("Large", 1.25f),
}

/** Text colours offered for the stamp, as ARGB. */
enum class StampTextColor(val label: String, val argb: Int) {
    WHITE("White", 0xFFFFFFFF.toInt()),
    YELLOW("Yellow", 0xFFFFD54F.toInt()),
    CYAN("Cyan", 0xFF80DEEA.toInt()),
    GREEN("Green", 0xFFA5D6A7.toInt()),
    ORANGE("Orange", 0xFFFFB74D.toInt()),
}

/** How dark the panel behind the stamp text is. */
enum class StampBackground(val label: String, val alpha: Int) {
    NONE("None", 0),
    LIGHT("Light", 90),
    MEDIUM("Medium", 150),
    DARK("Dark", 210),
}

/** Which parts of the stamp are drawn, and how it looks. */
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
    val position: StampPosition = StampPosition.BOTTOM,
    val textSize: StampTextSize = StampTextSize.MEDIUM,
    val textColor: StampTextColor = StampTextColor.WHITE,
    val background: StampBackground = StampBackground.MEDIUM,
    /** Credit for the map's provider, shown on the map. */
    val mapCredit: String = "",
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
    /** Optional extra line: altitude, GPS accuracy and compass heading, when turned on. */
    val details: String = "",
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
