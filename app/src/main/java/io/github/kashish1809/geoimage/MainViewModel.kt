package io.github.kashish1809.geoimage

import io.github.kashish1809.geoimage.ui.hasPermission
import android.util.LruCache
import io.github.kashish1809.geoimage.location.Altitude
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.conflate
import io.github.kashish1809.geoimage.map.MapPicture
import io.github.kashish1809.geoimage.media.PhotoPlace
import io.github.kashish1809.geoimage.media.PickedPhotos
import io.github.kashish1809.geoimage.media.PlaceText
import android.app.RecoverableSecurityException
import io.github.kashish1809.geoimage.data.SavedPlace
import io.github.kashish1809.geoimage.data.mediaIdOf
import io.github.kashish1809.geoimage.location.FoundPlace
import io.github.kashish1809.geoimage.media.UnstampedCopies
import io.github.kashish1809.geoimage.stamp.StampPosition
import io.github.kashish1809.geoimage.ui.parseCoordinate
import io.github.kashish1809.geoimage.ui.splitCoordinates
import io.github.kashish1809.geoimage.media.FolderImport
import android.provider.MediaStore
import android.os.Build
import android.content.IntentSender
import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.SystemClock
import androidx.camera.video.OutputOptions
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.kashish1809.geoimage.data.AppSettings
import io.github.kashish1809.geoimage.backup.DriveQueue
import io.github.kashish1809.geoimage.stamp.Comparison
import io.github.kashish1809.geoimage.map.GoogleCounts
import io.github.kashish1809.geoimage.map.GoogleUsage
import io.github.kashish1809.geoimage.backup.DriveState
import io.github.kashish1809.geoimage.data.CaptureRecord
import io.github.kashish1809.geoimage.data.MapType
import io.github.kashish1809.geoimage.data.MediaType
import io.github.kashish1809.geoimage.data.RecordStore
import io.github.kashish1809.geoimage.data.SettingsRepository
import io.github.kashish1809.geoimage.location.AddressPolicy
import io.github.kashish1809.geoimage.location.AddressResolver
import io.github.kashish1809.geoimage.location.HeadingTracker
import io.github.kashish1809.geoimage.location.LocationFreshness
import io.github.kashish1809.geoimage.location.LocationIssue
import io.github.kashish1809.geoimage.location.LocationTracker
import io.github.kashish1809.geoimage.location.ResolvedAddress
import io.github.kashish1809.geoimage.map.MapKey
import io.github.kashish1809.geoimage.map.MapThumbnailProvider
import io.github.kashish1809.geoimage.media.GeoTag
import io.github.kashish1809.geoimage.media.ImageLoading
import io.github.kashish1809.geoimage.media.MediaSaver
import io.github.kashish1809.geoimage.media.PhotoMetadata
import io.github.kashish1809.geoimage.media.PhotoMetadataReader
import io.github.kashish1809.geoimage.media.ReportExporter
import io.github.kashish1809.geoimage.media.StampDraft
import io.github.kashish1809.geoimage.stamp.StampData
import io.github.kashish1809.geoimage.stamp.StampFormatter
import io.github.kashish1809.geoimage.stamp.StampOptions
import io.github.kashish1809.geoimage.stamp.StampPlacement
import io.github.kashish1809.geoimage.stamp.StampRenderer
import io.github.kashish1809.geoimage.update.AvailableUpdate
import io.github.kashish1809.geoimage.update.UpdateCheck
import io.github.kashish1809.geoimage.update.UpdateChecker
import io.github.kashish1809.geoimage.route.Gpx
import io.github.kashish1809.geoimage.route.Route
import io.github.kashish1809.geoimage.route.RouteNames
import io.github.kashish1809.geoimage.route.RouteService
import io.github.kashish1809.geoimage.route.RouteStore
import io.github.kashish1809.geoimage.update.InstallState
import io.github.kashish1809.geoimage.update.UpdateInstaller
import io.github.kashish1809.geoimage.weather.WeatherClient
import io.github.kashish1809.geoimage.weather.WeatherFormat
import io.github.kashish1809.geoimage.weather.WeatherNow
import io.github.kashish1809.geoimage.weather.WeatherPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val settingsRepo = SettingsRepository.get(app)
    val settings: StateFlow<AppSettings> = settingsRepo.state

    private val recordStore = RecordStore.get(app)
    /** The scan running now, so every caller waits for the same one and hears how many it added. */
    private var scan: Deferred<Int?>? = null
    /** Captures already looked at again for a missing location since the app started. */
    private val positionChecked = HashSet<Long>()

    val records: StateFlow<List<CaptureRecord>> = recordStore.state

    private val tracker = LocationTracker(app)
    private val headingTracker = HeadingTracker(app)
    private val resolver = AddressResolver(app)
    private val mapProvider = MapThumbnailProvider(app)
    private val unstamped = UnstampedCopies(app)

    private val _location = MutableStateFlow<Location?>(null)
    val location: StateFlow<Location?> = _location.asStateFlow()

    private val _address = MutableStateFlow<ResolvedAddress?>(null)

    private val _locationLocked = MutableStateFlow(false)
    /** True while the stamp keeps one position instead of following the GPS. */
    val locationLocked: StateFlow<Boolean> = _locationLocked.asStateFlow()

    private val _locationIssue = MutableStateFlow<LocationIssue?>(null)
    /** Why the stamp has no location, or a rough one. */
    val locationIssue: StateFlow<LocationIssue?> = _locationIssue.asStateFlow()

    private val _mapBitmap = MutableStateFlow<Bitmap?>(null)
    val mapBitmap: StateFlow<Bitmap?> = _mapBitmap.asStateFlow()

    private val _now = MutableStateFlow(System.currentTimeMillis())

    /** Compass heading, only tracked while the stamp shows it and the app is open. */
    private val _rawHeading = MutableStateFlow<Float?>(null)
    /** True while the front camera is in use: it faces the other way from the back camera the compass reads. */
    private val frontLens = MutableStateFlow(false)
    private val _heading: StateFlow<Float?> = combine(_rawHeading, frontLens) { h, front ->
        if (h != null && front) (h + 180f) % 360f else h
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setFrontLens(front: Boolean) {
        frontLens.value = front
    }

    private val logoFile = File(app.filesDir, "stamp_logo.png")
    private val _logo = MutableStateFlow<Bitmap?>(null)
    /** The user's own logo for the stamp, if they picked one. */
    val logo: StateFlow<Bitmap?> = _logo.asStateFlow()

    private val updateChecker = UpdateChecker(app)
    private val _update = MutableStateFlow<AvailableUpdate?>(null)
    /** A newer release to offer, until the user answers. */
    val availableUpdate: StateFlow<AvailableUpdate?> = _update.asStateFlow()
    val updateInstaller = UpdateInstaller(app)
    private val _install = MutableStateFlow<InstallState>(InstallState.Idle)
    /** Where downloading the offered update stands. */
    val installState: StateFlow<InstallState> = _install.asStateFlow()
    private var installJob: Job? = null

    private val weatherClient = WeatherClient()
    private val _weather = MutableStateFlow<WeatherNow?>(null)
    private var weatherJob: Job? = null
    private var lastWeatherTry = 0L

    val stampData: StateFlow<StampData> =
        combine(settings, _location, _address, _now, combine(_heading, _weather) { h, w -> h to w }) { s, loc, address, now, (heading, weather) ->
            StampFormatter.build(s, loc, address, now, heading, weather = weatherLine(s, loc, weather, now))
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            StampFormatter.build(settings.value, null, null, System.currentTimeMillis())
        )

    private var locationJob: Job? = null
    private var headingJob: Job? = null
    /** True while the app is on screen. */
    private val foreground = MutableStateFlow(false)
    private var updateCheckJob: Job? = null
    private var geocodeJob: Job? = null

    /** Where the current address was looked up. */
    private var addressFrom: Location? = null
    private var lastLookupAt: Long? = null
    /** The map source changed, so the address is looked up again although the phone hasn't moved. */
    private var lookUpAgain = false

    /** When the newest fix was measured, on the boot clock. */
    private var lastFixNanos: Long? = null

    /** Counts up to load the map again after it failed. */
    private val mapAttempt = MutableStateFlow(0)
    private var mapRetryJob: Job? = null
    private var mapFailures = 0

    /**
     * The last few Google maps. Standing still, GPS wanders between neighbouring spots, and asking
     * Google again each time would use up the free allowance.
     */
    private val googleMaps = object : LinkedHashMap<MapKey, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<MapKey, Bitmap>?) = size > 8
    }

    /** What the current map shows. */
    private var mapShown: MapKey? = null

    init {
        viewModelScope.launch { mapProvider.removeOldTiles() }
        viewModelScope.launch { importFolder() }
        // Runs again whenever a photo leaves the list, so its copy without the stamp goes too.
        viewModelScope.launch(Dispatchers.IO) { records.collect { unstamped.tidy(it) } }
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
        // An update that was downloaded earlier has been installed, or isn't wanted now.
        viewModelScope.launch(Dispatchers.IO) { updateInstaller.clearOld() }
        viewModelScope.launch {
            // Checked each minute and on every move; refreshWeather only asks when it's due.
            combine(settings, _location, _now) { s, loc, now -> Triple(s.showWeather, coordsFor(s, loc), now) }
                .collect { (on, coords, now) -> if (on && coords != null) refreshWeather(coords.first, coords.second, now) }
        }
        viewModelScope.launch {
            // Switching between OpenStreetMap and Google looks the address up again straight away.
            settings.map { it.googleKeyInUse }.distinctUntilChanged().drop(1).collect {
                geocodeJob?.cancel()
                lastLookupAt = null
                lookUpAgain = true
                _location.value?.let { loc -> updateAddress(loc) }
            }
        }
        viewModelScope.launch {
            // On its own, so the last place's map goes at once, even while a new one is downloading.
            combine(settings, _location) { s, loc -> mapKey(s, loc) }.distinctUntilChanged().collect { key ->
                if (key == null || mapShown?.isFarFrom(key) == true) showMap(null, null)
            }
        }
        viewModelScope.launch {
            combine(settings, _location, mapAttempt) { s, loc, attempt -> mapKey(s, loc) to attempt }
                .distinctUntilChanged()
                // Places passed while a map was downloading are skipped; only the newest one counts.
                .conflate()
                .collect { (key, _) -> loadMap(key) }
        }
    }

    // ------------------------------------------------------------------ location

    /** Call whenever the app comes on screen, with or without location permission. */
    fun enterForeground() {
        foreground.value = true
        mapFailures = 0
        syncHeading()
        checkForUpdatesIfDue()
    }

    /** Pauses GPS while the app is in the background, to save battery. */
    fun leaveForeground() {
        foreground.value = false
        locationJob?.cancel()
        locationJob = null
        syncHeading()
    }

    fun startLocationUpdates() {
        if (locationJob?.isActive == true) return
        locationJob = viewModelScope.launch {
            tracker.updates()
                .catch { /* permission revoked or provider unavailable */ }
                .map { loc -> withContext(Dispatchers.IO) { Altitude.addSeaLevel(getApplication(), loc) }; loc }
                .collect { loc ->
                    lastFixNanos = loc.elapsedRealtimeNanos
                    // A locked position stays put, so GPS drift indoors doesn't move the stamp.
                    if (_locationLocked.value) {
                        // Its address may still be missing, for example when it was locked without internet.
                        _location.value?.let(::updateAddress)
                        return@collect
                    }
                    // Skip GPS jitter under a metre, so the stamp isn't redrawn for nothing.
                    val shown = _location.value
                    if (shown == null || shown.distanceTo(loc) >= MIN_MOVE_M || saysMore(shown, loc)) _location.value = loc
                    updateAddress(loc)
                }
        }
    }

    /** True when a fix at the same spot has a first altitude, or a clearly different accuracy. */
    private fun saysMore(shown: Location, next: Location): Boolean =
        (next.hasAltitude() && !shown.hasAltitude()) ||
            (next.hasAccuracy() && (!shown.hasAccuracy() || abs(next.accuracy - shown.accuracy) >= MIN_ACCURACY_CHANGE_M))

    /**
     * Keeps the current position for every capture until unlocked, for indoor or close-up work
     * where GPS wanders. Returns false when there is no position yet to lock.
     */
    fun lockLocation(): Boolean {
        if (_location.value == null) return false
        _locationLocked.value = true
        return true
    }

    fun unlockLocation() {
        _locationLocked.value = false
    }

    /** Runs the compass only while it is needed, since the sensor costs battery. */
    private fun syncHeading() {
        val wanted = foreground.value && settings.value.showHeading
        if (wanted && headingJob?.isActive != true) {
            headingJob = viewModelScope.launch {
                headingTracker.updates()
                    .catch { /* no compass on this device */ }
                    .collect { _rawHeading.value = it }
            }
        } else if (!wanted) {
            headingJob?.cancel()
            headingJob = null
            _rawHeading.value = null
        }
    }

    /**
     * Call every few seconds while the app is on screen. Goes back to "Waiting for GPS" once fixes
     * stop arriving, for example when location is switched off.
     */
    fun checkLocation() {
        // The clock's own timer stands still while the phone sleeps.
        _now.value = System.currentTimeMillis()
        _locationIssue.value = findLocationIssue()
        if (_locationLocked.value) return
        val fix = lastFixNanos ?: return
        val approximate = ContextCompat.checkSelfPermission(getApplication(), Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        if (!LocationFreshness.isLost(fix, SystemClock.elapsedRealtimeNanos(), approximate)) return
        lastFixNanos = null
        _location.value = null
        _address.value = null
        addressFrom = null
    }

    private fun findLocationIssue(): LocationIssue? {
        val s = settings.value
        if (s.manualEnabled && s.manualLat != null && s.manualLng != null) return null
        // A locked position is used whatever the GPS says.
        if (_locationLocked.value) return null
        val app = getApplication<Application>()
        fun allowed(permission: String) =
            ContextCompat.checkSelfPermission(app, permission) == PackageManager.PERMISSION_GRANTED
        val manager = ContextCompat.getSystemService(app, LocationManager::class.java)
        return LocationIssue.find(
            precise = allowed(Manifest.permission.ACCESS_FINE_LOCATION),
            approximate = allowed(Manifest.permission.ACCESS_COARSE_LOCATION),
            switchedOn = manager == null || LocationManagerCompat.isLocationEnabled(manager),
            accuracyM = _location.value?.takeIf { it.hasAccuracy() }?.accuracy,
        )
    }

    private fun updateAddress(loc: Location) {
        var moved = addressFrom?.distanceTo(loc)
        if (AddressPolicy.isWrong(moved)) {
            _address.value = null
            addressFrom = null
            moved = null
        }
        if (!lookUpAgain && !AddressPolicy.needsLookup(moved)) return
        if (geocodeJob?.isActive == true) return
        val now = SystemClock.elapsedRealtime()
        if (!AddressPolicy.mayLookUp(now, lastLookupAt)) return
        lastLookupAt = now
        geocodeJob = viewModelScope.launch {
            val address = resolver.resolve(loc.latitude, loc.longitude, settings.value.googleKeyInUse) ?: return@launch
            // The phone may have moved on, or got its first good fix, during the lookup.
            val here = _location.value
            if (here != null && AddressPolicy.isWrong(loc.distanceTo(here))) {
                lastLookupAt = null
                return@launch
            }
            _address.value = address
            addressFrom = loc
            lookUpAgain = false
        }
    }

    private fun showMap(key: MapKey?, bitmap: Bitmap?) {
        _mapBitmap.value = bitmap
        mapShown = key.takeIf { bitmap != null }
    }

    private suspend fun loadMap(key: MapKey?) {
        if (key == null) return showMap(null, null)
        val kept = googleMaps[key]
        val picture = if (kept != null) MapPicture(kept, complete = true) else
            mapProvider.picture(key.latitude, key.longitude, key.zoom, type = key.type, googleKey = key.googleKey)
        if (picture != null && key.googleKey != null) googleMaps[key] = picture.bitmap
        // The phone may have moved on while the map was downloading.
        val wanted = mapKey(settings.value, _location.value)
        if (wanted == null || key.isFarFrom(wanted)) return showMap(null, null)
        // A map with a few gaps stays up when filling them in fails. Without any map there is a placeholder.
        if (picture != null || mapShown != key) showMap(key, picture?.bitmap)
        if (picture?.complete == true) mapFailures = 0 else retryMapLater()
    }

    private fun retryMapLater() {
        if (mapRetryJob?.isActive == true) return
        mapRetryJob = viewModelScope.launch {
            // Less often each time, up to once a minute, and never while the app is in the background.
            delay((MAP_RETRY_MS shl mapFailures.coerceAtMost(3)).coerceAtMost(MAP_RETRY_MAX_MS))
            mapFailures++
            foreground.first { it }
            mapAttempt.value += 1
        }
    }

    /** Where the stamp says the photo is: the manual location when one is set, otherwise the GPS fix. */
    private fun coordsFor(s: AppSettings, loc: Location?): Pair<Double, Double>? {
        val lat = (if (s.manualEnabled) s.manualLat else null) ?: loc?.latitude ?: return null
        val lng = (if (s.manualEnabled) s.manualLng else null) ?: loc?.longitude ?: return null
        return lat to lng
    }

    // ------------------------------------------------------------------ updates

    /** Looks for an update at most once a day, a few seconds after opening so the camera starts first. */
    private fun checkForUpdatesIfDue() {
        if (updateCheckJob?.isActive == true) return
        updateCheckJob = viewModelScope.launch {
            delay(UPDATE_CHECK_DELAY_MS)
            val now = System.currentTimeMillis()
            // After "install unknown apps" was switched on, the same offer comes back even with the daily check off.
            val reoffer = updateChecker.reofferVersion
            val forced = reoffer.isNotEmpty()
            if (_update.value != null || (!forced && (!settings.value.autoCheckUpdates || !updateChecker.dueForAutomaticCheck(now)))) return@launch
            val result = updateChecker.check()
            if (result != UpdateCheck.Offline) updateChecker.lastCheck = now
            if (result is UpdateCheck.Found &&
                ((forced && result.update.version == reoffer) || result.update.version != updateChecker.skippedVersion)
            ) {
                _update.value = result.update
            }
            if (result != UpdateCheck.Offline) updateChecker.reofferVersion = ""
        }
    }

    /**
     * Call before opening the phone's "install unknown apps" page. Android closes GeoImage when that
     * is switched on, so the update has to be offered again the next time it opens.
     */
    fun offerUpdateAgain() {
        updateChecker.lastCheck = 0L
        _update.value?.let { updateChecker.reofferVersion = it.version }
    }

    /** Checks GitHub now, from Settings. A found update is offered even if it was skipped before. */
    suspend fun checkForUpdatesNow(): UpdateCheck {
        val result = updateChecker.check()
        // Counts as today's check, so "Later" isn't followed by the same offer at the next start.
        if (result != UpdateCheck.Offline) updateChecker.lastCheck = System.currentTimeMillis()
        if (result is UpdateCheck.Found) _update.value = result.update
        return result
    }

    /** Closes the update offer. [skip] stops it being offered again for that version. */
    fun dismissUpdate(skip: Boolean) {
        val shown = _update.value ?: return
        if (skip) updateChecker.skippedVersion = shown.version
        cancelUpdateDownload()
        _update.value = null
    }

    /** Downloads the offered release's APK and checks it, ready for Android's installer. */
    fun downloadUpdate() {
        val update = _update.value ?: return
        if (installJob?.isActive == true) return
        _install.value = InstallState.Downloading(null)
        installJob = viewModelScope.launch {
            val me = coroutineContext[Job]
            val result = updateInstaller.download(update) { progress ->
                if (me?.isActive != false) _install.value = InstallState.Downloading(progress)
            }
            _install.value = result
        }
    }

    fun cancelUpdateDownload() {
        installJob?.cancel()
        installJob = null
        _install.value = InstallState.Idle
    }

    // ------------------------------------------------------------------ weather

    private fun refreshWeather(lat: Double, lng: Double, now: Long) {
        if (!foreground.value || weatherJob?.isActive == true) return
        if (!WeatherPolicy.needsRefresh(_weather.value, lat, lng, now)) return
        // Without internet, try again a few minutes later rather than every minute.
        if (now - lastWeatherTry < WEATHER_RETRY_MS) return
        lastWeatherTry = now
        weatherJob = viewModelScope.launch {
            weatherClient.current(lat, lng)?.let { _weather.value = it }
        }
    }

    /** The weather line for the stamp, or "" when it's off, not loaded yet, or from too far away. */
    private fun weatherLine(s: AppSettings, loc: Location?, w: WeatherNow?, now: Long): String {
        if (!s.showWeather || w == null) return ""
        val (lat, lng) = coordsFor(s, loc) ?: return ""
        return if (WeatherPolicy.usable(w, lat, lng, now)) WeatherFormat.line(w, s.temperatureUnit) else ""
    }

    private fun mapKey(s: AppSettings, loc: Location?): MapKey? {
        if (!s.showMap) return null
        val lat = if (s.manualEnabled && s.manualLat != null) s.manualLat else loc?.latitude
        val lng = if (s.manualEnabled && s.manualLng != null) s.manualLng else loc?.longitude
        if (lat == null || lng == null) return null
        return MapKey.of(lat, lng, s.mapZoom, s.mapTypeInUse, s.googleKeyInUse)
    }

    /** Current fix as text for the Edit Address dialog. */
    fun currentAddress(): ResolvedAddress? = _address.value

    // ------------------------------------------------------------------ settings

    fun updateSettings(transform: (AppSettings) -> AppSettings) = settingsRepo.update(transform)

    /**
     * A small map of where the phone is, drawn as [type], for the map type picker. Null without a
     * location, or when that type can't be drawn with the current map settings.
     */
    suspend fun mapPreview(type: MapType): Bitmap? {
        val s = settings.value
        if (!s.mapTypeAvailable(type)) return null
        val loc = _location.value
        val lat = (if (s.manualEnabled) s.manualLat else null) ?: loc?.latitude ?: return null
        val lng = (if (s.manualEnabled) s.manualLng else null) ?: loc?.longitude ?: return null
        // Kept, so opening the Map type list again doesn't ask Google for the same four pictures.
        val key = "${MapKey.of(lat, lng, s.mapZoom, type, s.googleKeyInUse)}"
        synchronized(mapPreviews) { mapPreviews[key] }?.takeIf { !it.isRecycled }?.let { return it }
        val bitmap = mapProvider.thumbnail(lat, lng, s.mapZoom, sizePx = 192, type = type, googleKey = s.googleKeyInUse)
        if (bitmap != null) synchronized(mapPreviews) { mapPreviews.put(key, bitmap) }
        return bitmap
    }

    private val mapPreviews = LruCache<String, Bitmap>(8)

    private val googleUsage = GoogleUsage.get(app)
    /** Requests sent to Google with the user's key this month, from this phone. */
    val googleCounts: StateFlow<GoogleCounts> = googleUsage.counts

    /** Starts a new month's count if the month has changed since the last request. */
    fun refreshGoogleCounts() = googleUsage.refresh()

    /** Null when Google accepts [key] for maps and addresses; otherwise what is wrong, in a sentence. */
    suspend fun checkGoogleKey(key: String): String? = mapProvider.checkGoogleKey(key) ?: resolver.checkGoogleKey(key)

    // ------------------------------------------------------------------ logo

    /** The logo to draw, or null when the user has none or turned it off. */
    fun activeLogo(): Bitmap? = _logo.value.takeIf { settings.value.useLogo }

    /** Copies a picked picture into app storage (at most 512 px) and turns the logo on. */
    suspend fun setLogo(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val app = getApplication<Application>()
        val scaled = try {
            val picked = ImageLoading.decodePicked(app, uri, 512) ?: return@withContext false
            val sized = ImageLoading.fitWithin(picked.bitmap, 512)
            // Phone photos are often stored on their side, with a note saying which way is up.
            val upright = if (picked.upright) sized else ImageLoading.applyExifOrientation(sized, PhotoMetadataReader.read(app, uri).orientation)
            logoFile.outputStream().use { upright.compress(Bitmap.CompressFormat.PNG, 100, it) }
            upright
        } catch (e: IOException) {
            return@withContext false
        }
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
        val frameHeight: Int,
        val data: StampData,
        val options: StampOptions,
        val map: Bitmap?,
        val logo: Bitmap?,
    )

    private var stampCache: Pair<StampCacheKey, Bitmap>? = null

    /** Stamp bitmap for the video overlay, re-rendered only when its content changes. */
    @Synchronized
    fun stampBitmapFor(width: Int, scaleReference: Int, frameHeight: Int): Bitmap {
        val key = StampCacheKey(width, scaleReference, frameHeight, stampData.value, settings.value.toStampOptions(), _mapBitmap.value, activeLogo())
        stampCache?.let { (cachedKey, bitmap) -> if (cachedKey == key) return bitmap }
        val bitmap = StampRenderer.render(width, key.data, key.options, key.map, scaleReference, key.logo, StampRenderer.maxStampHeight(frameHeight))
        stampCache = key to bitmap
        return bitmap
    }

    private fun geoTag(s: AppSettings, data: StampData, place: String, loc: Location?, heading: Float?): GeoTag {
        val manualCoords = s.manualEnabled && s.manualLat != null && s.manualLng != null
        return GeoTag(
            latitude = data.latitude,
            longitude = data.longitude,
            altitude = if (manualCoords) null else loc?.let(Altitude::metres),
            description = listOf(place, data.address).filter { it.isNotBlank() }.joinToString(", "),
            note = data.note,
            heading = heading.takeIf { s.showHeading },
            place = PlaceText(place, data.address, data.note, byHand = s.manualEnabled),
        )
    }

    // ------------------------------------------------------------------ capture

    /** The address for [loc]: the one already on the stamp, or a quick lookup if there isn't one yet. */
    private suspend fun addressFor(loc: Location?): ResolvedAddress? {
        if (loc == null) return null
        val known = _address.value
        if (known != null && !AddressPolicy.isWrong(addressFrom?.distanceTo(loc))) return known
        // Runs on its own so that a slow network can't hold the photo up for longer than the limit.
        val key = settings.value.googleKeyInUse
        val lookup = saveScope.async { resolver.resolve(loc.latitude, loc.longitude, key) }
        return withTimeoutOrNull(ADDRESS_WAIT_MS) { lookup.await() }
    }

    private val saveLock = Mutex()
    private val _photosSaving = MutableStateFlow(0)
    /** How many photos are still being stamped and saved. */
    val photosSaving: StateFlow<Int> = _photosSaving.asStateFlow()

    /**
     * Stamps and saves a photo taken just now, and logs it. Saving carries on if the caller goes
     * away, so opening another screen right after the shutter doesn't lose the photo.
     */
    suspend fun savePhoto(raw: Bitmap): CaptureRecord {
        val s = settings.value
        val now = System.currentTimeMillis()
        val loc = _location.value
        val heading = _heading.value
        val map = _mapBitmap.value
        val weather = weatherLine(s, loc, _weather.value, now)
        _photosSaving.value += 1
        return saveScope.async {
            try {
                val address = if (s.manualEnabled) null else addressFor(loc)
                // One at a time: a full-size photo needs a lot of memory.
                saveLock.withLock { writePhoto(raw, s, loc, address, now, heading, map, weather) }
            } finally {
                _photosSaving.value -= 1
            }
        }.await()
    }

    private suspend fun writePhoto(
        raw: Bitmap,
        s: AppSettings,
        loc: Location?,
        address: ResolvedAddress?,
        now: Long,
        heading: Float?,
        map: Bitmap?,
        weather: String,
    ): CaptureRecord = withContext(Dispatchers.Default) {
        val app = getApplication<Application>()
        val data = StampFormatter.build(s, loc, address, now, heading = heading, forFile = true, weather = weather)
        val place = StampFormatter.placeName(s, address)
        val geo = geoTag(s, data, place, loc, heading)
        val baseName = "GeoImage_${MediaSaver.fileStamp(now)}"
        if (s.keepOriginal) {
            MediaSaver.savePhoto(app, raw, s.folderName, "${baseName}_original.jpg", geo, now, s.photoQuality.jpegQuality)
        }
        // Its address can only be added later, and then goes on the photo as it is now.
        val unknownPlace = data.latitude == null && place.isBlank() && data.address.isBlank()
        val held = if (unknownPlace && !s.keepOriginal) unstamped.hold(raw, s.photoQuality.jpegQuality) else null
        val stamped = StampRenderer.stampOnto(raw, data, s.toStampOptions(), map, activeLogo())
        val uri = try {
            MediaSaver.savePhoto(app, stamped, s.folderName, "$baseName.jpg", geo, now, s.photoQuality.jpegQuality)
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
            title = place,
            address = data.address,
            note = data.note,
            byHand = s.manualEnabled,
        )
        logCapture(record).also { if (held != null) unstamped.keep(held, it) }
    }

    /** What happened to one photo picked for stamping. */
    sealed interface PickedStamp {
        data class Stamped(val record: CaptureRecord) : PickedStamp
        /** The photo has no location saved in it, and none was entered for it. */
        data object NoLocation : PickedStamp
        data object Unreadable : PickedStamp
    }

    /**
     * Stamps a photo picked from the gallery with the place and time it was taken (from its
     * EXIF), saves the stamped copy and logs it. What was entered and designed in [draft] is used
     * instead when there is one. Without either, a photo with no location is left alone.
     */
    suspend fun stampExistingPhoto(uri: Uri, draft: StampDraft? = null): PickedStamp = withContext(Dispatchers.Default) {
        val app = getApplication<Application>()
        val s = draft?.settings ?: settings.value
        val meta = withContext(Dispatchers.IO) { runCatching { PhotoMetadataReader.read(app, uri) }.getOrNull() }
        // Checked before decoding, so skipping a photo costs almost nothing.
        val given = draft?.place
        val lat = if (given != null) given.latitude else meta?.latitude
        val lng = if (given != null) given.longitude else meta?.longitude
        if (meta == null || (given == null && (lat == null || lng == null))) {
            // A photo that is gone or can't be opened has no readable location either.
            val opens = withContext(Dispatchers.IO) {
                runCatching { app.contentResolver.openInputStream(uri)?.use { it.read() >= 0 } }.getOrNull() == true
            }
            return@withContext if (opens) PickedStamp.NoLocation else PickedStamp.Unreadable
        }
        val upright = draft?.clean?.let { cleanPhoto(it, MAX_PICKED_SIDE) }
            ?: uprightPhoto(uri, meta, MAX_PICKED_SIDE)
            ?: return@withContext PickedStamp.Unreadable

        val position = if (lat != null && lng != null) lat to lng else null
        val address = given?.takeUnless { it.needsLookup }?.toAddress()
            ?: position?.let { (a, b) -> resolver.resolve(a, b, s.googleKeyInUse) }
        val map = if (s.showMap && position != null) mapFor(position.first, position.second, s) else null
        val byHand = draft?.byHand == true
        // The time shown on the page is the first photo's, so several photos each keep their own.
        val takenAt = draft?.chosenTime ?: meta.takenAt ?: draft?.photoTime?.takeIf { draft.uris.size == 1 }
        val data = StampFormatter.buildForPhoto(s, lat, lng, address, takenAt, meta.offsetMinutes)

        val now = System.currentTimeMillis()
        val geo = GeoTag(
            latitude = lat,
            longitude = lng,
            altitude = null,
            description = listOf(address?.title.orEmpty(), data.address).filter { it.isNotBlank() }.joinToString(", "),
            note = data.note,
            // The compass says where the phone points now, not when this photo was taken.
            heading = null,
            place = PlaceText(address?.title.orEmpty(), data.address, data.note, byHand),
        )
        val stamped = StampRenderer.stampOnto(
            upright, data, (draft?.drawn ?: s).toStampOptions(), map, _logo.value.takeIf { s.useLogo }, draft?.placement ?: StampPlacement(),
        )
        val saved = try {
            MediaSaver.savePhoto(
                app, stamped, s.folderName, "GeoImage_${MediaSaver.fileStamp(now)}.jpg", geo, takenAt,
                s.photoQuality.jpegQuality, takenHere = false,
            )
        } finally {
            stamped.recycle()
            if (!upright.isRecycled) upright.recycle()
        }
        val record = CaptureRecord(
            id = now,
            uri = saved.toString(),
            type = MediaType.PHOTO,
            // The log sorts by time, so a photo without a date goes under when it was stamped.
            timestamp = takenAt ?: now,
            latitude = lat,
            longitude = lng,
            title = address?.title.orEmpty(),
            address = data.address,
            note = data.note,
            byHand = byHand,
        )
        PickedStamp.Stamped(logCapture(record))
    }

    /** How far a batch of picked photos has got. */
    data class StampProgress(val done: Int, val total: Int, val current: Uri? = null)

    /** What came out of a batch: the last stamped photo, and how many were stamped or skipped. */
    data class StampResult(val last: CaptureRecord?, val stamped: Int, val withoutLocation: List<Uri>, val failed: Int) {
        /** The message for a batch, or null when a single photo was stamped. */
        fun summary(): String? =
            PickedPhotos.summary(stamped + withoutLocation.size + failed, stamped, withoutLocation.size, failed)
    }

    /** What happened to several picked photos, shown in the gallery until it is read. */
    val galleryMessage = MutableStateFlow<String?>(null)

    private val _stampProgress = MutableStateFlow<StampProgress?>(null)
    /** Set while picked photos are being stamped. */
    val stampProgress: StateFlow<StampProgress?> = _stampProgress.asStateFlow()

    /**
     * Stamps picked photos one by one, all with the place and design in [draft] when there is one.
     * Carries on if the gallery is closed.
     */
    suspend fun stampPickedPhotos(uris: List<Uri>, draft: StampDraft? = null): StampResult = saveScope.async {
        var last: CaptureRecord? = null
        var stamped = 0
        val withoutLocation = mutableListOf<Uri>()
        var failed = 0
        try {
            uris.forEachIndexed { done, uri ->
                _stampProgress.value = StampProgress(done, uris.size, uri)
                // One photo that can't be saved or is too large must not stop the others.
                val outcome = try {
                    stampExistingPhoto(uri, draft)
                } catch (e: IOException) {
                    PickedStamp.Unreadable
                } catch (e: CancellationException) {
                    throw e
                } catch (e: RuntimeException) {
                    PickedStamp.Unreadable
                } catch (e: OutOfMemoryError) {
                    PickedStamp.Unreadable
                }
                when (outcome) {
                    is PickedStamp.Stamped -> {
                        last = outcome.record
                        stamped++
                    }
                    PickedStamp.NoLocation -> withoutLocation += uri
                    PickedStamp.Unreadable -> failed++
                }
            }
        } finally {
            _stampProgress.value = null
        }
        StampResult(last, stamped, withoutLocation, failed)
    }.await()

    /** The photo turned the right way up, no longer than [maxSide], or null when it can't be read. */
    private suspend fun uprightPhoto(uri: Uri, meta: PhotoMetadata, maxSide: Int): Bitmap? {
        val picked = withContext(Dispatchers.IO) { ImageLoading.decodePicked(getApplication(), uri, maxSide) } ?: return null
        val sized = ImageLoading.fitWithin(picked.bitmap, maxSide)
        return if (picked.upright) sized else ImageLoading.applyExifOrientation(sized, meta.orientation)
    }

    /** A copy from before the stamp. GeoImage saves those the right way up. */
    private suspend fun cleanPhoto(uri: Uri, maxSide: Int): Bitmap? =
        withContext(Dispatchers.IO) { runCatching { ImageLoading.decodePicked(getApplication(), uri, maxSide) }.getOrNull() }
            ?.let { ImageLoading.fitWithin(it.bitmap, maxSide) }

    /** The last map drawn for a picked photo, so saving it doesn't ask for the same map again. */
    private var lastPickedMap: Pair<List<Any?>, Bitmap>? = null

    private suspend fun mapFor(latitude: Double, longitude: Double, s: AppSettings): Bitmap? {
        val key = listOf(latitude, longitude, s.mapZoom, s.mapTypeInUse, s.googleKeyInUse)
        lastPickedMap?.let { (drawn, map) -> if (drawn == key) return map }
        return mapProvider.thumbnail(latitude, longitude, s.mapZoom, type = s.mapTypeInUse, googleKey = s.googleKeyInUse)
            ?.also { lastPickedMap = key to it }
    }

    // ------------------------------------------------------- stamping one photo by hand

    private val _draft = MutableStateFlow<StampDraft?>(null)
    /** The picked photo whose stamp is being edited, until it is saved or left. */
    val draft: StateFlow<StampDraft?> = _draft.asStateFlow()

    /**
     * Opens [uris] to add an address to, showing the first. [record] is the capture being edited when
     * it was opened from the list. False when the photo can't be opened.
     */
    suspend fun openDraft(uris: List<Uri>, record: CaptureRecord? = null): Boolean {
        val first = uris.firstOrNull() ?: return false
        val opened = withContext(Dispatchers.Default) {
            try {
                val meta = withContext(Dispatchers.IO) { PhotoMetadataReader.read(getApplication(), first) }
                val clean = if (record != null) withContext(Dispatchers.IO) { unstamped.of(first) } else null
                val before = clean?.let { cleanPhoto(it, MAX_EDIT_SIDE) }
                val photo = before ?: uprightPhoto(first, meta, MAX_EDIT_SIDE) ?: return@withContext null
                val own = when {
                    // One address for all of them, so it doesn't start with where the first was taken.
                    uris.size > 1 -> null
                    record != null -> PhotoPlace(record.latitude, record.longitude, record.title, record.address)
                        .takeIf { record.latitude != null || record.title.isNotBlank() || record.address.isNotBlank() }
                    meta.latitude != null && meta.longitude != null -> PhotoPlace(meta.latitude, meta.longitude)
                    else -> null
                }
                val covered = record != null && before == null
                StampDraft(
                    uris, photo, settings.value, own, meta.takenAt ?: record?.timestamp, meta.offsetMinutes,
                    // Clear of the stamp the photo already has at the bottom, or at the top.
                    placement = if (covered) StampPlacement(y = if (settings.value.stampPosition == StampPosition.TOP) 1f else 0f) else StampPlacement(),
                    ownPlace = own,
                    ownByHand = record?.byHand == true,
                    clean = clean.takeIf { before != null },
                    stampedBefore = covered,
                )
            } catch (e: IOException) {
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: RuntimeException) {
                null
            } catch (e: OutOfMemoryError) {
                null
            }
        } ?: return false
        _draft.value = opened
        opened.place?.let(::fillAddress)
        return true
    }

    fun editDraft(change: (StampDraft) -> StampDraft) {
        _draft.update { it?.let(change) }
        _draft.value?.place?.takeIf { it.needsLookup }?.let(::fillAddress)
    }

    /** Looks up the address of a place that has none yet, for as long as it is still the one shown. */
    private fun fillAddress(place: PhotoPlace) {
        if (!place.needsLookup || place.latitude == null || place.longitude == null) return
        val key = _draft.value?.settings?.googleKeyInUse
        // Also skipped after a lookup that found nothing, so not every edit asks again.
        if (addressFillFor == place) return
        addressFillFor = place
        viewModelScope.launch {
            val answer = resolver.resolve(place.latitude, place.longitude, key)
            if (answer != null) _draft.update { d -> if (d?.place == place) d.copy(place = place.with(answer)) else d }
        }
    }
    private var addressFillFor: PhotoPlace? = null

    /** The address at a place, or null when it can't be found. */
    suspend fun lookUpAddress(latitude: Double, longitude: Double): ResolvedAddress? =
        resolver.resolve(latitude, longitude, settings.value.googleKeyInUse)

    /** Places called [text], or the place at coordinates pasted as one line. Null when nobody could be asked. */
    suspend fun searchPlaces(text: String): List<FoundPlace>? {
        val pair = splitCoordinates(text)
        val lat = pair?.first?.let(::parseCoordinate)?.takeIf { it in -90.0..90.0 }
        val lng = pair?.second?.let(::parseCoordinate)?.takeIf { it in -180.0..180.0 }
        if (lat == null || lng == null) return resolver.search(text, settings.value.googleKeyInUse)
        val address = lookUpAddress(lat, lng) ?: ResolvedAddress("", "", null)
        return listOf(FoundPlace(lat, lng, address, label = text.trim()))
    }

    private val smallMaps = LruCache<String, Bitmap>(24)

    /** A small road map of a place, for lists. Always the free one, so lists don't use up Google's allowance. */
    suspend fun smallMap(latitude: Double, longitude: Double, sizePx: Int): Bitmap? {
        val key = "%.5f,%.5f,%d".format(java.util.Locale.US, latitude, longitude, sizePx)
        synchronized(smallMaps) { smallMaps[key] }?.let { return it }
        val picture = mapProvider.picture(latitude, longitude, SMALL_MAP_ZOOM, sizePx) ?: return null
        if (picture.complete) synchronized(smallMaps) { smallMaps.put(key, picture.bitmap) }
        return picture.bitmap
    }

    /** Saves an address, over the one with the same id or, for a new one, the same name. */
    fun savePlace(place: SavedPlace) = updateSettings { s ->
        val id = when {
            place.id != 0L -> place.id
            else -> s.savedPlaces.firstOrNull { it.name.equals(place.name, ignoreCase = true) }?.id
                ?: maxOf(System.currentTimeMillis(), (s.savedPlaces.maxOfOrNull { it.id } ?: 0L) + 1)
        }
        s.copy(savedPlaces = SavedPlace.put(s.savedPlaces, place.copy(id = id)))
    }

    fun deletePlace(id: Long) = updateSettings { s -> s.copy(savedPlaces = s.savedPlaces.filterNot { it.id == id }) }

    /** The map for the photo being edited. */
    suspend fun draftMap(latitude: Double, longitude: Double, s: AppSettings): Bitmap? = mapFor(latitude, longitude, s)

    /**
     * Saves the photos being edited.
     * When none of them could be saved the edit stays open, so nothing is lost.
     */
    suspend fun saveDraft(): StampResult? {
        val d = _draft.value ?: return null
        if (d.place == null) return null
        val result = stampPickedPhotos(d.uris, d)
        if (result.stamped > 0) closeDraft()
        return result
    }

    /** Leaves the edit without saving. */
    fun closeDraft() {
        _draft.value = null
        addressFillFor = null
        lastPickedMap = null
    }

    /** Uses [uri] as the logo on the photo being edited, without turning it on for the camera. */
    suspend fun setDraftLogo(uri: Uri): Boolean {
        val onCamera = settings.value.useLogo
        if (!setLogo(uri)) return false
        settingsRepo.update { it.copy(useLogo = onCamera) }
        editDraft { it.copy(settings = it.settings.copy(useLogo = true)) }
        return true
    }

    /** What was known when a recording started. Its address may only arrive while it runs. */
    private class PendingVideo(val startedAt: Long, val settings: AppSettings, val location: Location?)

    private var pendingVideo: PendingVideo? = null

    fun createVideoOutput(): OutputOptions {
        val s = settings.value
        val data = stampData.value
        val now = System.currentTimeMillis()
        pendingVideo = PendingVideo(now, s, _location.value)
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

    /**
     * Logs a finished video. Runs on its own, so the video is still added to the list if the
     * camera screen closes while it is being saved.
     */
    fun saveVideo(outputUri: Uri): Deferred<CaptureRecord> {
        // Taken now, because the next recording can start before this one is on the list.
        val video = pendingVideo ?: PendingVideo(System.currentTimeMillis(), settings.value, _location.value)
        pendingVideo = null
        return saveScope.async { onVideoSaved(outputUri, video) }
    }

    private suspend fun onVideoSaved(outputUri: Uri, video: PendingVideo): CaptureRecord {
        val uri = MediaSaver.finalizeVideoUri(getApplication(), outputUri)
        val s = video.settings
        val address = if (s.manualEnabled) null else addressFor(video.location)
        val data = StampFormatter.build(s, video.location, address, video.startedAt, forFile = true)
        val record = CaptureRecord(
            id = video.startedAt,
            uri = uri.toString(),
            type = MediaType.VIDEO,
            timestamp = video.startedAt,
            latitude = data.latitude,
            longitude = data.longitude,
            title = StampFormatter.placeName(s, address),
            address = data.address,
            note = data.note,
            byHand = s.manualEnabled,
        )
        return withContext(Dispatchers.IO) { logCapture(record) }
    }

    // ------------------------------------------------------------------ before and after

    private val _afterFor = MutableStateFlow<CaptureRecord?>(null)
    /** The photo the camera is lining up an after photo with, or null. */
    val afterFor: StateFlow<CaptureRecord?> = _afterFor.asStateFlow()

    fun startAfter(before: CaptureRecord) {
        _afterFor.value = before
    }

    fun cancelAfter() {
        _afterFor.value = null
    }

    /** The after photo, and the picture with both photos or why it couldn't be made. */
    class AfterResult(val photo: CaptureRecord, val combined: CaptureRecord?, val problem: String?)

    /**
     * Saves the after photo, then the picture with both. Carries on if the camera screen closes, so
     * the picture isn't lost by opening Preview straight away.
     */
    suspend fun saveAfterPhoto(raw: Bitmap, before: CaptureRecord): AfterResult = saveScope.async {
        // The next photo is an ordinary one again, even while this one is still being saved.
        cancelAfter()
        val photo = try {
            savePhoto(raw)
        } catch (e: Throwable) {
            // Not saved, so stay lined up for another try.
            if (_afterFor.value == null) _afterFor.value = before
            throw e
        }
        try {
            AfterResult(photo, saveComparison(before, photo), null)
        } catch (e: Exception) {
            AfterResult(photo, null, e.message ?: "it couldn't be saved")
        } catch (e: OutOfMemoryError) {
            AfterResult(photo, null, "not enough memory")
        }
    }.await()

    /**
     * Saves one picture with the before photo and the after photo just taken, labelled with their
     * dates, and logs it. Both photos stay saved on their own as well.
     */
    private suspend fun saveComparison(before: CaptureRecord, after: CaptureRecord): CaptureRecord = withContext(Dispatchers.Default) {
        val app = getApplication<Application>()
        val s = settings.value
        val beforeImage = withContext(Dispatchers.IO) { ImageLoading.decodePicked(app, Uri.parse(before.uri), COMPARE_SIDE) }
            ?: throw IOException("The before photo could not be opened")
        val afterImage = withContext(Dispatchers.IO) { ImageLoading.decodePicked(app, Uri.parse(after.uri), COMPARE_SIDE) }
            ?: throw IOException("The after photo could not be opened")
        val upBefore = if (beforeImage.upright) beforeImage.bitmap else ImageLoading.applyExifOrientation(beforeImage.bitmap, PhotoMetadataReader.read(app, Uri.parse(before.uri)).orientation)
        val upAfter = if (afterImage.upright) afterImage.bitmap else ImageLoading.applyExifOrientation(afterImage.bitmap, PhotoMetadataReader.read(app, Uri.parse(after.uri)).orientation)
        val when_ = java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.getDefault())
        val combined = Comparison.build(
            upBefore, upAfter,
            "BEFORE · " + when_.format(java.util.Date(before.timestamp)),
            "AFTER · " + when_.format(java.util.Date(after.timestamp)),
        )
        upBefore.recycle()
        upAfter.recycle()
        val now = System.currentTimeMillis()
        val geo = GeoTag(
            latitude = after.latitude,
            longitude = after.longitude,
            altitude = null,
            description = listOf(after.title, after.address).filter { it.isNotBlank() }.joinToString(", "),
            note = "Before and after",
            place = PlaceText(after.title, after.address, "Before and after", after.byHand),
        )
        val uri = try {
            MediaSaver.savePhoto(
                app, combined, s.folderName, "GeoImage_${MediaSaver.fileStamp(now)}_compare.jpg", geo, now,
                s.photoQuality.jpegQuality, takenHere = false,
            )
        } finally {
            combined.recycle()
        }
        logCapture(
            CaptureRecord(
                id = now,
                uri = uri.toString(),
                type = MediaType.PHOTO,
                timestamp = now,
                latitude = after.latitude,
                longitude = after.longitude,
                title = after.title,
                address = after.address,
                note = "Before and after",
                byHand = after.byHand,
            )
        )
    }

    // ------------------------------------------------------------------ backup

    private val driveQueue = DriveQueue.get(app)
    /** Where uploading to Google Drive stands. */
    val driveState: StateFlow<DriveState> = driveQueue.state

    /** Adds a capture to the log, and queues it for Google Drive when uploads are on. */
    private fun logCapture(record: CaptureRecord): CaptureRecord {
        val added = recordStore.add(record)
        val s = settings.value
        if (s.autoUploadDrive) {
            driveQueue.add(listOf(added))
            DriveQueue.schedule(getApplication(), s.driveWifiOnly)
        }
        return added
    }

    /** Called once Google has let GeoImage use the user's Drive. Turns uploads on. */
    fun driveAuthorized() {
        driveQueue.setNeedsSignIn(false)
        updateSettings { it.copy(autoUploadDrive = true) }
        DriveQueue.schedule(getApplication(), settings.value.driveWifiOnly, startOver = true)
    }

    fun stopDriveUploads() {
        updateSettings { it.copy(autoUploadDrive = false) }
        DriveQueue.cancel(getApplication())
        viewModelScope.launch(Dispatchers.IO) { driveQueue.clear() }
    }

    fun setDriveWifiOnly(on: Boolean) {
        updateSettings { it.copy(driveWifiOnly = on) }
        if (settings.value.autoUploadDrive) DriveQueue.schedule(getApplication(), on, startOver = true)
    }

    /** Queues every capture in the log, for captures taken before uploads were turned on. */
    fun uploadAllToDrive() {
        viewModelScope.launch(Dispatchers.IO) {
            driveQueue.add(records.value.sortedBy { it.timestamp })
            DriveQueue.schedule(getApplication(), settings.value.driveWifiOnly, startOver = true)
        }
    }

    // ------------------------------------------------------------------ gallery & reports

    fun record(id: Long): CaptureRecord? = recordStore.find(id)

    /** Deletes the file (if this app may) and removes it from the log. */
    suspend fun delete(record: CaptureRecord): Boolean = withContext(Dispatchers.IO) {
        val deleted = runCatching {
            getApplication<Application>().contentResolver.delete(Uri.parse(record.uri), null, null) > 0
        }.getOrDefault(false)
        // Without access to all photos, Android hides files that are still there, so "can't open" proves nothing.
        val app = getApplication<Application>()
        val done = deleted || (canSeeAllPhotos(app) && isGone(Uri.parse(record.uri)))
        if (done) recordStore.remove(record.id)
        done
    }

    /** True when the file was already removed, for example in another gallery app. */
    private fun isGone(uri: Uri): Boolean = try {
        getApplication<Application>().contentResolver.openInputStream(uri)?.close()
        false
    } catch (e: FileNotFoundException) {
        true
    } catch (e: Exception) {
        false
    }

    fun forget(record: CaptureRecord) = recordStore.forget(record)

    /**
     * Android asks before an app deletes a file it didn't save itself, such as a photo from before
     * GeoImage was reinstalled. This is that request, for Android 11 and later; null where it can't be made.
     */
    fun deleteRequest(records: List<CaptureRecord>): IntentSender? {
        if (records.isEmpty()) return null
        if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
            // Android 10 asks for one file at a time: deleting it throws an error that carries the question.
            if (records.size != 1) return null
            return try {
                getApplication<Application>().contentResolver.delete(Uri.parse(records[0].uri), null, null)
                null
            } catch (e: RecoverableSecurityException) {
                e.userAction.actionIntent.intentSender
            } catch (e: Exception) {
                null
            }
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val uris = records.mapNotNull { r -> runCatching { Uri.parse(r.uri) }.getOrNull() }
        return runCatching {
            MediaStore.createDeleteRequest(getApplication<Application>().contentResolver, uris).intentSender
        }.getOrNull()
    }

    /** After the person agreed to delete, takes the captures whose files are now gone off the list. */
    suspend fun dropDeleted(records: List<CaptureRecord>): Int = withContext(Dispatchers.IO) {
        var dropped = 0
        for (r in records) {
            // Android 10 only gives permission when the person agrees; the app still has to delete.
            if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
                runCatching { getApplication<Application>().contentResolver.delete(Uri.parse(r.uri), null, null) }
            }
            if (isGone(Uri.parse(r.uri))) {
                recordStore.remove(r.id)
                dropped++
            }
        }
        dropped
    }

    /**
     * Puts photos and videos that are in GeoImage's folders but not on the list back on it, such as
     * those saved before a reinstall. Needs the photos and videos permission; does nothing without it.
     * Returns how many were added, or null when a scan was already running.
     */
    /** Looks in the GeoImage folders again without waiting, for example each time the app comes back to the front. */
    fun importFolderSoon() {
        viewModelScope.launch { importFolder() }
    }

    suspend fun importFolder(): Int? {
        val running = synchronized(this) {
            scan?.takeIf { it.isActive } ?: viewModelScope.async(Dispatchers.IO) { scanFolders() }.also { scan = it }
        }
        return running.await()
    }

    private fun scanFolders(): Int? {
        val app = getApplication<Application>()
        if (!FolderImport.hasAccess(app)) return 0
        // The list is shared with other screens of the app, which may be scanning already.
        if (!recordStore.importing.compareAndSet(false, true)) return null
        return try {
            val folders = setOf(settings.value.folderName, AppSettings().folderName)
            val known = HashSet<Long>()
            records.value.forEach { r -> mediaIdOf(r.uri)?.let(known::add) }
            known += recordStore.forgottenMedia()
            val missing = FolderImport.find(app, folders).filter { it.mediaId !in known }
            val added = recordStore.addAll(missing.map { FolderImport.toRecord(app, it) })
            dropFilesDeletedElsewhere(app)
            fillMissingPositions(app)
            added
        } finally {
            recordStore.importing.set(false)
        }
    }

    /**
     * Takes captures off the list when their file was deleted in another app. Only with access to all
     * photos, since with less Android hides files that are still there.
     */
    private fun dropFilesDeletedElsewhere(app: Application) {
        if (!canSeeAllPhotos(app)) return
        // A capture still being written is hidden until it is finished, so recent ones are left alone.
        val settled = System.currentTimeMillis() - 5 * 60_000L
        val listed = records.value.filter { it.timestamp < settled }.mapNotNull { r -> mediaIdOf(r.uri)?.let { r.id to it } }
        if (listed.isEmpty()) return
        val present = FolderImport.existingIds(app, listed.map { it.second }) ?: return
        val gone = listed.filter { it.second !in present }.map { it.first }.toSet()
        // Everything missing at once is more likely a storage glitch than deletes, so nothing is dropped then.
        if (gone.isEmpty() || (gone.size == listed.size && listed.size > 5)) return
        recordStore.removeAll(gone)
    }

    /**
     * Earlier photos added before GeoImage could read where they were taken have no position. Once it
     * can, each is read again, one time per app start.
     */
    private fun fillMissingPositions(app: Application) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !app.hasPermission(Manifest.permission.ACCESS_MEDIA_LOCATION)) return
        val todo = records.value.filter {
            it.type == MediaType.PHOTO && it.latitude == null && mediaIdOf(it.uri) != null && positionChecked.add(it.id)
        }
        for (r in todo) {
            val meta = runCatching { PhotoMetadataReader.read(app, Uri.parse(r.uri)) }.getOrNull() ?: continue
            val lat = meta.latitude
            val lng = meta.longitude
            if (lat != null && lng != null) recordStore.setPosition(r.id, lat, lng)
        }
    }

    private fun canSeeAllPhotos(app: Application) = FolderImport.hasAccess(app) && !FolderImport.hasOnlyPartAccess(app)

    suspend fun exportCsv(): File = ReportExporter.exportCsv(getApplication(), records.value)

    suspend fun exportKml(): File = ReportExporter.exportKml(getApplication(), records.value)

    // ------------------------------------------------------------------ routes

    // Opened on first use, off the main thread, since it reads every route's points from storage.
    private val routeStore by lazy { RouteStore.get(getApplication()) }

    /** Recorded routes, newest first; the one being recorded has no end time. */
    val routes: StateFlow<List<Route>> = flow { emitAll(routeStore.routes) }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** The route being recorded, if any. Changes with every new point. */
    val activeRoute: StateFlow<Route?> = routes.map { list -> list.firstOrNull { it.recording } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Whether a route is recording. Changes only when one starts or stops, so screens that just
     * need to know this aren't redrawn for every point. */
    val routeRecording: StateFlow<Boolean> = activeRoute.map { it != null }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /**
     * Starts recording a route. Only call while the app is open. Returns false without precise
     * location: Android stops a location service that starts without permission, and approximate
     * positions are kilometres off.
     */
    fun startRoute(): Boolean {
        val app = getApplication<Application>()
        if (!RouteService.hasPreciseLocation(app)) return false
        RouteService.start(app)
        return true
    }

    fun stopRoute() = RouteService.stop(getApplication())

    fun deleteRoute(route: Route) {
        viewModelScope.launch(Dispatchers.IO) { routeStore.delete(route.id) }
    }

    /** Writes the route as a GPX file to share. */
    suspend fun exportGpx(route: Route): File = withContext(Dispatchers.IO) {
        val dir = File(getApplication<Application>().cacheDir, "exports").apply { mkdirs() }
        ReportExporter.clearOldExports(dir)
        File(dir, "geoimage_route_${MediaSaver.fileStamp(route.startedAt)}.gpx")
            .apply { writeText(Gpx.build(route, RouteNames.title(route))) }
    }

    private companion object {
        /** Picked photos are stamped at up to this many pixels on the long side. */
        const val MAX_PICKED_SIDE = 4096

        /** Longest side of the photo shown while its stamp is edited. */
        const val MAX_EDIT_SIDE = 1600

        /** Close enough to see the streets around a saved address. */
        const val SMALL_MAP_ZOOM = 16

        /** Each photo in a before and after picture is at most this many pixels on its long side. */
        const val COMPARE_SIDE = 2048

        const val MAP_RETRY_MS = 10_000L
        const val MAP_RETRY_MAX_MS = 60_000L
        const val WEATHER_RETRY_MS = 3 * 60_000L
        const val UPDATE_CHECK_DELAY_MS = 5_000L

        /** How long saving a photo may wait for its address. */
        const val ADDRESS_WAIT_MS = 4_000L

        const val MIN_MOVE_M = 1f
        const val MIN_ACCURACY_CHANGE_M = 5f
    }
}
