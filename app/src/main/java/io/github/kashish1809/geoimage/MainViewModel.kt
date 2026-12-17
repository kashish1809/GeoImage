package io.github.kashish1809.geoimage

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Location
import android.net.Uri
import androidx.camera.video.OutputOptions
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.kashish1809.geoimage.data.AppSettings
import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.data.MapType
import io.github.kashish1809.geoimage.data.MediaType
import io.github.kashish1809.geoimage.data.RecordStore
import io.github.kashish1809.geoimage.data.SettingsRepository
import io.github.kashish1809.geoimage.location.AddressResolver
import io.github.kashish1809.geoimage.location.HeadingTracker
import io.github.kashish1809.geoimage.location.LocationTracker
import io.github.kashish1809.geoimage.location.ResolvedAddress
import io.github.kashish1809.geoimage.map.MapThumbnailProvider
import io.github.kashish1809.geoimage.media.GeoTag
import io.github.kashish1809.geoimage.media.ImageLoading
import io.github.kashish1809.geoimage.media.MediaSaver
import io.github.kashish1809.geoimage.media.PhotoMetadataReader
import io.github.kashish1809.geoimage.media.ReportExporter
import io.github.kashish1809.geoimage.stamp.StampData
import io.github.kashish1809.geoimage.stamp.StampFormatter
import io.github.kashish1809.geoimage.stamp.StampOptions
import io.github.kashish1809.geoimage.stamp.StampRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToLong

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val settingsRepo = SettingsRepository(app)
    val settings: StateFlow<AppSettings> = settingsRepo.state

    private val recordStore = RecordStore(app)
    val records: StateFlow<List<CaptureRecord>> = recordStore.state

    private val tracker = LocationTracker(app)
    private val headingTracker = HeadingTracker(app)
    private val resolver = AddressResolver(app)
    private val mapProvider = MapThumbnailProvider(app)

    private val _location = MutableStateFlow<Location?>(null)
    val location: StateFlow<Location?> = _location.asStateFlow()

    private val _address = MutableStateFlow<ResolvedAddress?>(null)

    private val _mapBitmap = MutableStateFlow<Bitmap?>(null)
    val mapBitmap: StateFlow<Bitmap?> = _mapBitmap.asStateFlow()

    private val _now = MutableStateFlow(System.currentTimeMillis())

    /** Compass heading, only tracked while the stamp shows it and the app is open. */
    private val _heading = MutableStateFlow<Float?>(null)

    private val logoFile = File(app.filesDir, "stamp_logo.png")
    private val _logo = MutableStateFlow<Bitmap?>(null)
    /** The user's own logo for the stamp, if they picked one. */
    val logo: StateFlow<Bitmap?> = _logo.asStateFlow()

    val stampData: StateFlow<StampData> =
        combine(settings, _location, _address, _now, _heading) { s, loc, address, now, heading ->
            StampFormatter.build(s, loc, address, now, heading)
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            StampFormatter.build(settings.value, null, null, System.currentTimeMillis())
        )

    private var locationJob: Job? = null
    private var headingJob: Job? = null
    private var inForeground = false
    private var geocodeJob: Job? = null
    private var lastGeocoded: Location? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            if (logoFile.exists()) _logo.value = BitmapFactory.decodeFile(logoFile.absolutePath)
        }
        viewModelScope.launch {
            while (true) {
                // The stamp shows hours and minutes, so wake once a minute, right as it changes.
                val now = System.currentTimeMillis()
                _now.value = now
                delay(60_000L - now % 60_000L)
            }
        }
        viewModelScope.launch {
            settings.map { it.showHeading }.distinctUntilChanged().collect { syncHeading() }
        }
        viewModelScope.launch {
            combine(settings, _location) { s, loc -> mapKey(s, loc) }
                .distinctUntilChanged()
                .collect { key ->
                    if (key == null) return@collect
                    val bitmap = mapProvider.thumbnail(key.lat / 1e4, key.lng / 1e4, key.zoom, useSatellite = key.satellite)
                    if (bitmap != null) _mapBitmap.value = bitmap
                }
        }
    }

    // ------------------------------------------------------------------ location

    /** Pauses GPS while the app is in the background, to save battery. */
    fun stopLocationUpdates() {
        inForeground = false
        locationJob?.cancel()
        locationJob = null
        syncHeading()
    }

    fun startLocationUpdates() {
        inForeground = true
        syncHeading()
        if (locationJob?.isActive == true) return
        locationJob = viewModelScope.launch {
            tracker.updates()
                .catch { /* permission revoked or provider unavailable */ }
                .collect { loc ->
                    _location.value = loc
                    maybeGeocode(loc)
                }
        }
    }

    /** Runs the compass only while it is needed, since the sensor costs battery. */
    private fun syncHeading() {
        val wanted = inForeground && settings.value.showHeading
        if (wanted && headingJob?.isActive != true) {
            headingJob = viewModelScope.launch {
                headingTracker.updates()
                    .catch { /* no compass on this device */ }
                    .collect { _heading.value = it }
            }
        } else if (!wanted) {
            headingJob?.cancel()
            headingJob = null
            _heading.value = null
        }
    }

    private fun maybeGeocode(loc: Location) {
        val last = lastGeocoded
        if (last != null && last.distanceTo(loc) < 30f && _address.value != null) return
        if (geocodeJob?.isActive == true) return
        lastGeocoded = loc
        geocodeJob = viewModelScope.launch {
            resolver.resolve(loc.latitude, loc.longitude)?.let { _address.value = it }
        }
    }

    private data class MapKey(val lat: Long, val lng: Long, val zoom: Int, val satellite: Boolean)

    /** Rounded to ~10 m so the map is not re-fetched for tiny GPS jitter. */
    private fun mapKey(s: AppSettings, loc: Location?): MapKey? {
        if (!s.showMap) return null
        val lat = if (s.manualEnabled && s.manualLat != null) s.manualLat else loc?.latitude
        val lng = if (s.manualEnabled && s.manualLng != null) s.manualLng else loc?.longitude
        if (lat == null || lng == null) return null
        val satellite = s.mapType == MapType.SATELLITE && MapThumbnailProvider.satelliteAvailable
        return MapKey((lat * 1e4).roundToLong(), (lng * 1e4).roundToLong(), s.mapZoom, satellite)
    }

    /** Current fix as text for the Edit Address dialog. */
    fun currentAddress(): ResolvedAddress? = _address.value

    // ------------------------------------------------------------------ settings

    fun updateSettings(transform: (AppSettings) -> AppSettings) = settingsRepo.update(transform)

    // ------------------------------------------------------------------ logo

    /** The logo to draw, or null when the user has none or turned it off. */
    fun activeLogo(): Bitmap? = _logo.value.takeIf { settings.value.useLogo }

    /** Copies a picked picture into app storage (at most 512 px) and turns the logo on. */
    suspend fun setLogo(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val app = getApplication<Application>()
        val bitmap = runCatching { ImageLoading.decodeSampled(app, uri, 512) }.getOrNull()
            ?: return@withContext false
        val scaled = ImageLoading.fitWithin(bitmap, 512)
        logoFile.outputStream().use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
        _logo.value = scaled
        settingsRepo.update { it.copy(useLogo = true) }
        true
    }

    fun removeLogo() {
        logoFile.delete()
        _logo.value = null
        settingsRepo.update { it.copy(useLogo = false) }
    }

    // ------------------------------------------------------------------ stamp

    private data class StampCacheKey(
        val width: Int,
        val ref: Int,
        val data: StampData,
        val options: StampOptions,
        val map: Bitmap?,
        val logo: Bitmap?,
    )

    private var stampCache: Pair<StampCacheKey, Bitmap>? = null

    /** Stamp bitmap for the video overlay, re-rendered only when its content changes. */
    @Synchronized
    fun stampBitmapFor(width: Int, scaleReference: Int): Bitmap {
        val key = StampCacheKey(width, scaleReference, stampData.value, settings.value.toStampOptions(), _mapBitmap.value, activeLogo())
        stampCache?.let { (cachedKey, bitmap) -> if (cachedKey == key) return bitmap }
        val bitmap = StampRenderer.render(width, key.data, key.options, key.map, scaleReference, key.logo)
        stampCache = key to bitmap
        return bitmap
    }

    private fun geoTag(s: AppSettings, data: StampData): GeoTag {
        val manualCoords = s.manualEnabled && s.manualLat != null && s.manualLng != null
        return GeoTag(
            latitude = data.latitude,
            longitude = data.longitude,
            altitude = if (manualCoords) null else _location.value?.takeIf { it.hasAltitude() }?.altitude,
            description = listOf(data.title, data.address).filter { it.isNotBlank() }.joinToString(", "),
            note = data.note,
            heading = if (s.showHeading) _heading.value else null,
        )
    }

    // ------------------------------------------------------------------ capture

    /** Stamps and saves a photo, and logs it. */
    suspend fun savePhoto(raw: Bitmap): CaptureRecord = withContext(Dispatchers.Default) {
        val app = getApplication<Application>()
        val s = settings.value
        val data = stampData.value
        val now = System.currentTimeMillis()
        val geo = geoTag(s, data)
        val baseName = "GeoImage_${MediaSaver.fileStamp(now)}"
        if (s.keepOriginal) {
            MediaSaver.savePhoto(app, raw, s.folderName, "${baseName}_original.jpg", geo, now)
        }
        val stamped = StampRenderer.stampOnto(raw, data, s.toStampOptions(), _mapBitmap.value, activeLogo())
        val uri = try {
            MediaSaver.savePhoto(app, stamped, s.folderName, "$baseName.jpg", geo, now)
        } finally {
            stamped.recycle()
            if (!raw.isRecycled) raw.recycle()
        }
        val record = CaptureRecord(
            id = now,
            uri = uri.toString(),
            type = MediaType.PHOTO,
            timestamp = now,
            latitude = data.latitude,
            longitude = data.longitude,
            title = data.title,
            address = data.address,
            note = data.note,
        )
        recordStore.add(record)
        record
    }

    /**
     * Stamps a photo picked from the gallery with the place and time it was taken (from its
     * EXIF), saves the stamped copy and logs it. Returns null if the photo can't be read.
     */
    suspend fun stampExistingPhoto(uri: Uri): CaptureRecord? = withContext(Dispatchers.Default) {
        val app = getApplication<Application>()
        val s = settings.value
        val meta = withContext(Dispatchers.IO) { runCatching { PhotoMetadataReader.read(app, uri) }.getOrNull() }
        val decoded = withContext(Dispatchers.IO) {
            runCatching { ImageLoading.decodeSampled(app, uri, MAX_PICKED_SIDE) }.getOrNull()
        } ?: return@withContext null
        val upright = ImageLoading.applyExifOrientation(
            ImageLoading.fitWithin(decoded, MAX_PICKED_SIDE),
            meta?.orientation ?: ExifInterface.ORIENTATION_NORMAL,
        )

        // The photo's own GPS wins; without it, fall back to a manual location if one is set.
        val manual = s.manualEnabled && s.manualLat != null && s.manualLng != null
        val photoLat = meta?.latitude
        val photoLng = meta?.longitude
        val lat = photoLat ?: s.manualLat.takeIf { manual }
        val lng = photoLng ?: s.manualLng.takeIf { manual }
        val address = when {
            photoLat != null && photoLng != null -> resolver.resolve(photoLat, photoLng)
            manual -> ResolvedAddress(s.manualTitle.ifBlank { "Custom location" }, s.manualAddress, null)
            else -> null
        }
        val map = if (s.showMap && lat != null && lng != null) {
            val satellite = s.mapType == MapType.SATELLITE && MapThumbnailProvider.satelliteAvailable
            mapProvider.thumbnail(lat, lng, s.mapZoom, useSatellite = satellite)
        } else {
            null
        }
        val takenAt = meta?.takenAt ?: System.currentTimeMillis()
        val data = StampFormatter.buildForPhoto(s, lat, lng, address, takenAt, meta?.offsetMinutes)

        val now = System.currentTimeMillis()
        val geo = GeoTag(
            latitude = lat,
            longitude = lng,
            altitude = null,
            description = listOf(data.title, data.address).filter { it.isNotBlank() }.joinToString(", "),
            note = data.note,
            heading = if (s.showHeading) _heading.value else null,
        )
        val stamped = StampRenderer.stampOnto(upright, data, s.toStampOptions(), map, activeLogo())
        val saved = try {
            MediaSaver.savePhoto(app, stamped, s.folderName, "GeoImage_${MediaSaver.fileStamp(now)}_stamped.jpg", geo, takenAt)
        } finally {
            stamped.recycle()
            if (!upright.isRecycled) upright.recycle()
            map?.recycle()
        }
        val record = CaptureRecord(
            id = now,
            uri = saved.toString(),
            type = MediaType.PHOTO,
            timestamp = takenAt,
            latitude = lat,
            longitude = lng,
            title = data.title,
            address = data.address,
            note = data.note,
        )
        recordStore.add(record)
        record
    }

    private var pendingVideo: Pair<Long, StampData>? = null

    fun createVideoOutput(): OutputOptions {
        val s = settings.value
        val data = stampData.value
        val now = System.currentTimeMillis()
        pendingVideo = now to data
        val location = if (data.latitude != null && data.longitude != null) {
            Location("geoimage").apply {
                latitude = data.latitude
                longitude = data.longitude
            }
        } else {
            null
        }
        return MediaSaver.videoOutput(getApplication(), s.folderName, "GeoImage_${MediaSaver.fileStamp(now)}.mp4", location)
    }

    suspend fun onVideoSaved(outputUri: Uri): CaptureRecord {
        val uri = MediaSaver.finalizeVideoUri(getApplication(), outputUri)
        val (startedAt, data) = pendingVideo ?: (System.currentTimeMillis() to stampData.value)
        pendingVideo = null
        val record = CaptureRecord(
            id = startedAt,
            uri = uri.toString(),
            type = MediaType.VIDEO,
            timestamp = startedAt,
            latitude = data.latitude,
            longitude = data.longitude,
            title = data.title,
            address = data.address,
            note = data.note,
        )
        recordStore.add(record)
        return record
    }

    // ------------------------------------------------------------------ gallery & reports

    fun record(id: Long): CaptureRecord? = recordStore.find(id)

    /** Deletes the file (if this app may) and removes it from the log. */
    suspend fun delete(record: CaptureRecord): Boolean = withContext(Dispatchers.IO) {
        val deleted = runCatching {
            getApplication<Application>().contentResolver.delete(Uri.parse(record.uri), null, null) > 0
        }.getOrDefault(false)
        if (deleted) recordStore.remove(record.id)
        deleted
    }

    fun forget(record: CaptureRecord) = recordStore.remove(record.id)

    suspend fun exportCsv(): File = ReportExporter.exportCsv(getApplication(), records.value)

    suspend fun exportKml(): File = ReportExporter.exportKml(getApplication(), records.value)

    private companion object {
        /** Picked photos are stamped at up to this many pixels on the long side. */
        const val MAX_PICKED_SIDE = 4096
    }
}
