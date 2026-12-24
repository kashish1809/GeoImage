package io.github.kashish1809.geoimage.data

import android.content.Context
import io.github.kashish1809.geoimage.map.MapThumbnailProvider
import io.github.kashish1809.geoimage.stamp.LogoPlacement
import io.github.kashish1809.geoimage.stamp.LogoSize
import io.github.kashish1809.geoimage.stamp.ReportColor
import io.github.kashish1809.geoimage.stamp.StampBackground
import io.github.kashish1809.geoimage.stamp.StampOptions
import io.github.kashish1809.geoimage.map.GoogleFreeTier
import io.github.kashish1809.geoimage.stamp.StampAlign
import io.github.kashish1809.geoimage.stamp.StampPosition
import io.github.kashish1809.geoimage.stamp.StampTemplate
import io.github.kashish1809.geoimage.stamp.StampTextColor
import io.github.kashish1809.geoimage.stamp.StampTextSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class DateFormatOption(val label: String, val pattern: String) {
    DMY("31/12/2026", "dd/MM/yyyy"),
    MDY("12/31/2026", "MM/dd/yyyy"),
    YMD("2026-12-31", "yyyy-MM-dd"),
}

enum class CoordinateFormat(val label: String) {
    DECIMAL("Decimal (18.92198°)"),
    DMS("Degrees, minutes, seconds (18°55'19.1\"N)"),
    UTM("UTM (43P 472616 E 1477479 N)"),
    MGRS("MGRS (43P DQ 72616 77479)"),
}

enum class AspectOption(val label: String, val portraitRatio: Float) {
    RATIO_4_3("4:3", 3f / 4f),
    RATIO_16_9("16:9", 9f / 16f),
}

enum class FlashOption { OFF, ON, AUTO }

/** Self-timer delay before a photo is taken. */
enum class TimerOption(val seconds: Int) {
    OFF(0),
    THREE(3),
    TEN(10);

    fun next(): TimerOption = entries[(ordinal + 1) % entries.size]
}

/** JPEG quality for saved photos. */
enum class PhotoQuality(val label: String, val jpegQuality: Int) {
    HIGH("High (largest files)", 95),
    STANDARD("Standard", 88),
    SMALL("Smaller files", 75),
}

/** Video resolution. The camera drops to the next lower size it supports. */
enum class VideoQuality(val label: String) {
    HD("720p (HD)"),
    FHD("1080p (Full HD)"),
    UHD("2160p (4K), if the camera supports it"),
}

/** Where the stamp's map picture and address come from. */
enum class MapSource(val label: String) {
    OPEN_STREET_MAP("OpenStreetMap (free, no key needed)"),
    GOOGLE("Google Maps (needs your own API key)"),
}

/** The app's font. These come with every Android phone, so nothing is downloaded. */
enum class AppFont(val label: String) {
    SYSTEM("Phone default"),
    SANS("Clean (sans serif)"),
    SERIF("Classic (serif)"),
    MONO("Typewriter (monospace)"),
    HANDWRITTEN("Handwritten"),
}

/** The app's main colour. Classic is black and white, with red for options that are on. */
enum class AppPalette(val label: String, val accent: Long) {
    CLASSIC("Classic", 0xFFFFFFFF),
    RED("Red", 0xFFE53935),
    ORANGE("Orange", 0xFFFB8C00),
    YELLOW("Yellow", 0xFFFFC107),
    GREEN("Green", 0xFF43A047),
    TEAL("Teal", 0xFF00ACC1),
    BLUE("Blue", 0xFF1E88E5),
    PURPLE("Purple", 0xFF8E24AA),
    PINK("Pink", 0xFFD81B60),
    CUSTOM("Custom", 0xFFFFFFFF),
}

/** The colour behind the app's screens. The camera's viewfinder stays black. */
enum class AppBackground(val label: String, val argb: Long) {
    BLACK("Black", 0xFF000000),
    CHARCOAL("Charcoal", 0xFF1C1C1E),
    NAVY("Midnight blue", 0xFF0D1B2A),
    FOREST("Deep green", 0xFF0F1F17),
}

/** Units for the weather line: temperature, and wind speed to match. */
enum class TemperatureUnit(val label: String) {
    CELSIUS("Celsius (°C, km/h)"),
    FAHRENHEIT("Fahrenheit (°F, mph)"),
}

/** The kind of map on the stamp. [googleName] is the maptype Google's Static Maps API takes. */
enum class MapType(val label: String, val googleName: String) {
    STANDARD("Road", "roadmap"),
    SATELLITE("Satellite", "satellite"),
    TERRAIN("Terrain", "terrain"),
    HYBRID("Hybrid", "hybrid"),
}

data class AppSettings(
    val template: StampTemplate = StampTemplate.CLASSIC,
    val showMap: Boolean = true,
    val showAddress: Boolean = true,
    val showPlusCode: Boolean = true,
    val showCoordinates: Boolean = true,
    val showDateTime: Boolean = true,
    val showNote: Boolean = true,
    val showFlag: Boolean = true,
    val showBrand: Boolean = true,
    val note: String = "Captured by GeoImage",
    val folderName: String = "GeoImage",
    val dateFormat: DateFormatOption = DateFormatOption.DMY,
    val use24Hour: Boolean = false,
    val coordinateFormat: CoordinateFormat = CoordinateFormat.DECIMAL,
    val mapZoom: Int = 17,
    val keepOriginal: Boolean = false,
    val gridEnabled: Boolean = false,
    val aspectRatio: AspectOption = AspectOption.RATIO_4_3,
    val flashMode: FlashOption = FlashOption.OFF,
    val manualEnabled: Boolean = false,
    val manualTitle: String = "",
    val manualAddress: String = "",
    val manualLat: Double? = null,
    val manualLng: Double? = null,
    val stampPosition: StampPosition = StampPosition.BOTTOM,
    val stampAlign: StampAlign = StampAlign.LEFT,
    val stampTextSize: StampTextSize = StampTextSize.MEDIUM,
    val stampTextColor: StampTextColor = StampTextColor.WHITE,
    val stampBackground: StampBackground = StampBackground.MEDIUM,
    val useLogo: Boolean = false,
    val logoSize: LogoSize = LogoSize.MEDIUM,
    val logoPlacement: LogoPlacement = LogoPlacement.BOTTOM_RIGHT,
    val mapType: MapType = MapType.STANDARD,
    val timer: TimerOption = TimerOption.OFF,
    val volumeShutter: Boolean = true,
    val showAltitude: Boolean = false,
    val showAccuracy: Boolean = false,
    val showHeading: Boolean = false,
    val shutterSound: Boolean = true,
    /** Play a stamping animation while gallery photos are stamped. */
    val stampAnimation: Boolean = true,
    /** Show every setting on one long page, the way Settings looked before it was split into sections. */
    val settingsClassic: Boolean = false,
    /** The person said "Not now" to showing photos from before a reinstall in the gallery. */
    val folderPromptDismissed: Boolean = false,
    /** Which of Google's free allowances the user's billing account gets, for the usage meter. */
    val googleFreeTier: GoogleFreeTier = GoogleFreeTier.OTHER,
    /** Upload each capture to the GeoImage folder in the user's Google Drive. */
    val autoUploadDrive: Boolean = false,
    /** Only upload on Wi-Fi or another unmetered connection. */
    val driveWifiOnly: Boolean = true,
    val showLevel: Boolean = false,
    val photoQuality: PhotoQuality = PhotoQuality.HIGH,
    val videoQuality: VideoQuality = VideoQuality.FHD,
    /** Extra lines the user writes for the stamp, like a project name or employee ID. */
    val customFields: List<CustomField> = emptyList(),
    /** Adds the temperature and sky to the stamp. Off until turned on, since it asks Open-Meteo. */
    val showWeather: Boolean = false,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    /** Look for a newer release on GitHub once a day. */
    val autoCheckUpdates: Boolean = true,
    /** Open the share menu as soon as a photo or video is saved. */
    val shareAfterCapture: Boolean = false,
    /** The label on the Reporting design. */
    val reportLabel: String = "Check In",
    val reportColor: ReportColor = ReportColor.GREEN,
    val appFont: AppFont = AppFont.SYSTEM,
    val appPalette: AppPalette = AppPalette.CLASSIC,
    /** Hue, 0 to 360, for the Custom palette. */
    val customHue: Float = 200f,
    val appBackground: AppBackground = AppBackground.BLACK,
    val mapSource: MapSource = MapSource.OPEN_STREET_MAP,
    /** Kept in its own file, which is left out of backups. */
    val googleApiKey: String = "",
) {
    /** True when Google Maps is picked and a key has been entered. */
    val usesGoogle: Boolean get() = mapSource == MapSource.GOOGLE && googleApiKey.isNotBlank()

    /**
     * Road and terrain maps work everywhere. Satellite needs Google, or a satellite tile server set
     * in gradle.properties. Hybrid (satellite with road names) needs Google.
     */
    fun mapTypeAvailable(type: MapType): Boolean = when (type) {
        MapType.STANDARD, MapType.TERRAIN -> true
        MapType.SATELLITE -> usesGoogle || MapThumbnailProvider.satelliteAvailable
        MapType.HYBRID -> usesGoogle
    }

    /** The chosen map type, or the road map when the chosen one can't be drawn right now. */
    val mapTypeInUse: MapType get() = mapType.takeIf { mapTypeAvailable(it) } ?: MapType.STANDARD

    /** The Google key to use for maps and addresses, or null for OpenStreetMap and the phone. */
    val googleKeyInUse: String? get() = googleApiKey.trim().takeIf { usesGoogle }

    fun toStampOptions() = StampOptions(
        template = template,
        showMap = showMap,
        showAddress = showAddress,
        showPlusCode = showPlusCode,
        showCoordinates = showCoordinates,
        showDateTime = showDateTime,
        showNote = showNote,
        showFlag = showFlag,
        showBrand = showBrand,
        position = stampPosition,
        align = stampAlign,
        textSize = stampTextSize,
        textColor = stampTextColor,
        background = stampBackground,
        mapCredit = if (usesGoogle) MapThumbnailProvider.GOOGLE_CREDIT else MapThumbnailProvider.credit(mapTypeInUse),
        reportLabel = reportLabel,
        reportColor = reportColor,
        logoSize = logoSize,
        logoPlacement = logoPlacement,
    )
}

/** Settings persisted in SharedPreferences and exposed as a StateFlow. */
class SettingsRepository private constructor(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("geoimage_settings", Context.MODE_PRIVATE)

    /** The Google key lives apart from the other settings so backups can leave it out. */
    private val keys = context.applicationContext
        .getSharedPreferences("geoimage_keys", Context.MODE_PRIVATE)

    /** What only makes sense on this phone, and is left out of backups too. */
    private val phone = context.applicationContext
        .getSharedPreferences("geoimage_phone", Context.MODE_PRIVATE)

    /** False on a new install, also when Android has just put old settings back from a backup. */
    private val wasUpdated = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).let { it.lastUpdateTime > it.firstInstallTime }
    }.getOrDefault(false)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    @Synchronized
    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_state.value)
        _state.value = next
        save(next)
    }

    private fun load(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            template = enumOr(prefs.getString("template", null), d.template),
            showMap = prefs.getBoolean("showMap", d.showMap),
            showAddress = prefs.getBoolean("showAddress", d.showAddress),
            showPlusCode = prefs.getBoolean("showPlusCode", d.showPlusCode),
            showCoordinates = prefs.getBoolean("showCoordinates", d.showCoordinates),
            showDateTime = prefs.getBoolean("showDateTime", d.showDateTime),
            showNote = prefs.getBoolean("showNote", d.showNote),
            // A new name, so phones that saved "off" under the old default show the flag too.
            showFlag = prefs.getBoolean("showCountryFlag", d.showFlag),
            showBrand = prefs.getBoolean("showBrand", d.showBrand),
            note = prefs.getString("note", d.note) ?: d.note,
            folderName = prefs.getString("folderName", d.folderName) ?: d.folderName,
            dateFormat = enumOr(prefs.getString("dateFormat", null), d.dateFormat),
            use24Hour = prefs.getBoolean("use24Hour", d.use24Hour),
            coordinateFormat = enumOr(prefs.getString("coordinateFormat", null), d.coordinateFormat),
            mapZoom = prefs.getInt("mapZoom", d.mapZoom),
            keepOriginal = prefs.getBoolean("keepOriginal", d.keepOriginal),
            gridEnabled = prefs.getBoolean("gridEnabled", d.gridEnabled),
            aspectRatio = enumOr(prefs.getString("aspectRatio", null), d.aspectRatio),
            flashMode = enumOr(prefs.getString("flashMode", null), d.flashMode),
            manualEnabled = prefs.getBoolean("manualEnabled", d.manualEnabled),
            manualTitle = prefs.getString("manualTitle", "") ?: "",
            manualAddress = prefs.getString("manualAddress", "") ?: "",
            manualLat = prefs.getString("manualLat", null)?.toDoubleOrNull(),
            manualLng = prefs.getString("manualLng", null)?.toDoubleOrNull(),
            stampPosition = enumOr(prefs.getString("stampPosition", null), d.stampPosition),
            stampAlign = enumOr(prefs.getString("stampAlign", null), d.stampAlign),
            stampTextSize = enumOr(prefs.getString("stampTextSize", null), d.stampTextSize),
            stampTextColor = enumOr(prefs.getString("stampTextColor", null), d.stampTextColor),
            stampBackground = enumOr(prefs.getString("stampBackground", null), d.stampBackground),
            useLogo = prefs.getBoolean("useLogo", d.useLogo),
            logoSize = enumOr(prefs.getString("logoSize", null), d.logoSize),
            logoPlacement = enumOr(prefs.getString("logoPlacement", null), d.logoPlacement),
            mapType = enumOr(prefs.getString("mapType", null), d.mapType),
            timer = enumOr(prefs.getString("timer", null), d.timer),
            volumeShutter = prefs.getBoolean("volumeShutter", d.volumeShutter),
            showAltitude = prefs.getBoolean("showAltitude", d.showAltitude),
            showAccuracy = prefs.getBoolean("showAccuracy", d.showAccuracy),
            showHeading = prefs.getBoolean("showHeading", d.showHeading),
            shutterSound = prefs.getBoolean("shutterSound", d.shutterSound),
            stampAnimation = prefs.getBoolean("stampAnimation", d.stampAnimation),
            settingsClassic = prefs.getBoolean("settingsClassic", d.settingsClassic),
            // Up to 1.3 this was kept with the other settings.
            folderPromptDismissed = phone.getBoolean(
                "folderPromptDismissed",
                if (wasUpdated) prefs.getBoolean("folderPromptDismissed", d.folderPromptDismissed) else d.folderPromptDismissed,
            ),
            // Until the user picks, guess from the phone's country.
            googleFreeTier = enumOr(prefs.getString("googleFreeTier", null), if (inIndia()) GoogleFreeTier.INDIA else GoogleFreeTier.OTHER),
            autoUploadDrive = prefs.getBoolean("autoUploadDrive", d.autoUploadDrive),
            driveWifiOnly = prefs.getBoolean("driveWifiOnly", d.driveWifiOnly),
            showLevel = prefs.getBoolean("showLevel", d.showLevel),
            photoQuality = enumOr(prefs.getString("photoQuality", null), d.photoQuality),
            videoQuality = enumOr(prefs.getString("videoQuality", null), d.videoQuality),
            shareAfterCapture = prefs.getBoolean("shareAfterCapture", d.shareAfterCapture),
            customFields = CustomField.decode(prefs.getString("customFields", null)),
            showWeather = prefs.getBoolean("showWeather", d.showWeather),
            autoCheckUpdates = prefs.getBoolean("autoCheckUpdates", d.autoCheckUpdates),
            temperatureUnit = enumOr(prefs.getString("temperatureUnit", null), d.temperatureUnit),
            reportLabel = prefs.getString("reportLabel", d.reportLabel) ?: d.reportLabel,
            reportColor = enumOr(prefs.getString("reportColor", null), d.reportColor),
            appFont = enumOr(prefs.getString("appFont", null), d.appFont),
            appPalette = enumOr(prefs.getString("appPalette", null), d.appPalette),
            customHue = prefs.getFloat("customHue", d.customHue),
            appBackground = enumOr(prefs.getString("appBackground", null), d.appBackground),
            mapSource = enumOr(prefs.getString("mapSource", null), d.mapSource),
            googleApiKey = keys.getString("googleApiKey", "") ?: "",
        )
    }

    private fun save(s: AppSettings) {
        prefs.edit()
            .putString("template", s.template.name)
            .putBoolean("showMap", s.showMap)
            .putBoolean("showAddress", s.showAddress)
            .putBoolean("showPlusCode", s.showPlusCode)
            .putBoolean("showCoordinates", s.showCoordinates)
            .putBoolean("showDateTime", s.showDateTime)
            .putBoolean("showNote", s.showNote)
            .putBoolean("showCountryFlag", s.showFlag)
            .putBoolean("showBrand", s.showBrand)
            .putString("note", s.note)
            .putString("folderName", s.folderName)
            .putString("dateFormat", s.dateFormat.name)
            .putBoolean("use24Hour", s.use24Hour)
            .putString("coordinateFormat", s.coordinateFormat.name)
            .putInt("mapZoom", s.mapZoom)
            .putBoolean("keepOriginal", s.keepOriginal)
            .putBoolean("gridEnabled", s.gridEnabled)
            .putString("aspectRatio", s.aspectRatio.name)
            .putString("flashMode", s.flashMode.name)
            .putBoolean("manualEnabled", s.manualEnabled)
            .putString("manualTitle", s.manualTitle)
            .putString("manualAddress", s.manualAddress)
            .putString("manualLat", s.manualLat?.toString())
            .putString("manualLng", s.manualLng?.toString())
            .putString("stampPosition", s.stampPosition.name)
            .putString("stampAlign", s.stampAlign.name)
            .putString("stampTextSize", s.stampTextSize.name)
            .putString("stampTextColor", s.stampTextColor.name)
            .putString("stampBackground", s.stampBackground.name)
            .putBoolean("useLogo", s.useLogo)
            .putString("logoSize", s.logoSize.name)
            .putString("logoPlacement", s.logoPlacement.name)
            .putString("mapType", s.mapType.name)
            .putString("timer", s.timer.name)
            .putBoolean("volumeShutter", s.volumeShutter)
            .putBoolean("showAltitude", s.showAltitude)
            .putBoolean("showAccuracy", s.showAccuracy)
            .putBoolean("showHeading", s.showHeading)
            .putBoolean("shutterSound", s.shutterSound)
            .putBoolean("stampAnimation", s.stampAnimation)
            .putBoolean("settingsClassic", s.settingsClassic)
            .putString("googleFreeTier", s.googleFreeTier.name)
            .putBoolean("autoUploadDrive", s.autoUploadDrive)
            .putBoolean("driveWifiOnly", s.driveWifiOnly)
            .putBoolean("showLevel", s.showLevel)
            .putString("photoQuality", s.photoQuality.name)
            .putString("videoQuality", s.videoQuality.name)
            .putBoolean("shareAfterCapture", s.shareAfterCapture)
            .putString("customFields", CustomField.encode(s.customFields))
            .putBoolean("showWeather", s.showWeather)
            .putBoolean("autoCheckUpdates", s.autoCheckUpdates)
            .putString("temperatureUnit", s.temperatureUnit.name)
            .putString("reportLabel", s.reportLabel)
            .putString("reportColor", s.reportColor.name)
            .putString("appFont", s.appFont.name)
            .putString("appPalette", s.appPalette.name)
            .putFloat("customHue", s.customHue)
            .putString("appBackground", s.appBackground.name)
            .putString("mapSource", s.mapSource.name)
            .remove("folderPromptDismissed")
            .apply()
        // The offer to show earlier photos must come back after a reinstall, so this isn't backed up.
        phone.edit().putBoolean("folderPromptDismissed", s.folderPromptDismissed).apply()
        if (keys.getString("googleApiKey", "") != s.googleApiKey) {
            keys.edit().putString("googleApiKey", s.googleApiKey).apply()
        }
    }

    companion object {
        @Volatile private var instance: SettingsRepository? = null

        /** One for the whole app: every change saves all the settings, so two copies would undo each other. */
        fun get(context: Context): SettingsRepository =
            instance ?: synchronized(this) { instance ?: SettingsRepository(context).also { instance = it } }
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
        name?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default
}

/** Whether the phone looks to be in India, from its region or time zone. */
private fun inIndia(): Boolean =
    java.util.Locale.getDefault().country == "IN" || java.util.TimeZone.getDefault().id in setOf("Asia/Kolkata", "Asia/Calcutta")
