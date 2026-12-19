package io.github.kashish1809.geoimage.stamp

enum class StampTemplate(val label: String, val description: String) {
    CLASSIC("Classic", "Map thumbnail beside a details card"),
    SCAN_LOCATION("Scan Location", "Adds a QR code that opens the spot in a maps app"),
    REPORTING("Reporting", "A coloured label such as Check In above the map"),
    BANNER("Banner", "Full-width strip along the bottom"),
    MINIMAL("Minimal", "Text only, bottom right"),
}

enum class StampPosition(val label: String) {
    BOTTOM("Bottom"),
    TOP("Top"),
}

/**
 * Where the stamp sits across the photo when it is narrower than the photo, as on a sideways
 * photo. [factor] is how far along the free space it moves: 0 at the left edge, 1 at the right.
 */
enum class StampAlign(val label: String, val factor: Float) {
    LEFT("Left", 0f),
    CENTER("Center", 0.5f),
    RIGHT("Right", 1f);

    /** Where a stamp [stampW] wide starts on a frame [frameW] wide. */
    fun leftOf(frameW: Int, stampW: Int): Float = Math.round((frameW - stampW).coerceAtLeast(0) * factor).toFloat()
}

enum class StampTextSize(val label: String, val scale: Float) {
    SMALL("Small", 0.8f),
    MEDIUM("Medium", 1f),
    LARGE("Large", 1.25f),
}

/** Stamp text colour, as ARGB. The panel behind it takes the opposite shade. */
enum class StampTextColor(val label: String, val argb: Int, val panel: Int) {
    WHITE("White", argb = 0xFFFFFFFF.toInt(), panel = 0),
    BLACK("Black", argb = 0xFF000000.toInt(), panel = 255),
}

/** Colour of the label on the Reporting design. */
enum class ReportColor(val label: String, val argb: Int) {
    GREEN("Green", 0xFF1FA83F.toInt()),
    RED("Red", 0xFFE53935.toInt()),
    BLUE("Blue", 0xFF1E88E5.toInt()),
    ORANGE("Orange", 0xFFF57C00.toInt()),
}

/** How big the user's own sign or logo is drawn on the stamp. */
enum class LogoSize(val label: String, val scale: Float) {
    SMALL("Small", 0.75f),
    MEDIUM("Medium", 1f),
    LARGE("Large", 1.4f),
}

/** Where the sign sits on the Classic, Scan Location and Reporting designs. */
enum class LogoPlacement(val label: String) {
    TOP_RIGHT("Top right"),
    BOTTOM_RIGHT("Bottom right"),
}

/** How solid the panel behind the stamp text is. */
enum class StampBackground(val label: String, val alpha: Int) {
    NONE("None", 0),
    LIGHT("Light", 90),
    MEDIUM("Medium", 150),
    DARK("Strong", 210),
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
    val align: StampAlign = StampAlign.LEFT,
    val textSize: StampTextSize = StampTextSize.MEDIUM,
    val textColor: StampTextColor = StampTextColor.WHITE,
    val background: StampBackground = StampBackground.MEDIUM,
    /** Credit for the map's provider, shown on the map. */
    val mapCredit: String = "",
    /** The label on the Reporting design, e.g. "Check In". */
    val reportLabel: String = "Check In",
    val reportColor: ReportColor = ReportColor.GREEN,
    val logoSize: LogoSize = LogoSize.MEDIUM,
    val logoPlacement: LogoPlacement = LogoPlacement.BOTTOM_RIGHT,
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
    /** The user's own lines, such as "Project: Office Tower", already formatted. */
    val fields: List<String> = emptyList(),
    /** Temperature and sky, e.g. "28°C Partly cloudy", when weather is turned on. */
    val weather: String = "",
) {
    companion object {
        val SAMPLE = StampData(
            title = "Mumbai, Maharashtra, India",
            flag = "\uD83C\uDDEE\uD83C\uDDF3",
            address = "Gateway of India, Apollo Bandar, Colaba, Mumbai, Maharashtra 400001, India",
            plusCode = "WRCM+QVR",
            coordinates = "Lat 18.92198° Long 72.83465°",
            dateTime = "Thursday, 17/12/2026 03:19 PM GMT +05:30",
            note = "Captured by GeoImage",
            latitude = 18.92198,
            longitude = 72.83465,
            waitingForLocation = false,
        )
    }
}
