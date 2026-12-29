# GeoImage

GeoImage is an Android camera app that stamps every photo and video with where and when it was taken: a small map with a pin, the place name, the full street address with its plus code, latitude and longitude, the date and time with the GMT offset, and your own note.

![A photo of a green valley with the GeoImage stamp](docs/images/geotagged-photo.jpg)

<img src="docs/images/camera-screen.jpg" width="280" alt="The camera screen with the live stamp">

![The five stamp designs](docs/images/stamp-designs.jpg)

*A real photo, stamped by the app's own stamp code with the place typed in and a sample map. The camera screen is a drawn preview.*

## Install

Download the APK from the newest [release](https://github.com/kashish1809/GeoImage/releases) and open it on your phone (Android 8.0 or newer). Allow installs from your browser or file manager if Android asks. If you have a test build, uninstall it first: it was signed with a different key.

## Features

**Camera**
- Video, Photo and Reports modes, and a Share switch that opens the share menu as soon as a photo or video is saved
- Options menu at the top right with flash, timer, exposure, level, grid, note, camera flip, sound, share, map and flag
- Pinch to zoom and zoom buttons (0.5x on ultra-wide phones, 1x, 2x, 5x, 10x as the camera allows), tap to focus, front/back camera switch
- Flash off / on / auto (torch while recording video)
- 4:3 or 16:9 frame (16:9 fills the screen with the buttons over the picture), optional rule-of-thirds grid
- Photos are saved upright whichever way you hold the phone
- Exposure slider, self-timer (3 s or 10 s), volume buttons as the shutter, shutter sound, a level line, and a flash and vibration when a photo is taken

**Location stamp**
- Live preview of the stamp on the viewfinder, drawn by the same code that writes it into the file
- Map thumbnail with a pin (OpenStreetMap tiles, cached for a week)
- City, state, country and flag; full address and plus code (Open Location Code); coordinates in decimal or degrees/minutes/seconds; date and time in your chosen format with GMT offset; custom note
- Five designs: **Classic** (map beside a details card), **Scan Location** (with a QR code to the place), **Reporting** (with a label such as Check In), **Banner** (full-width strip) and **Minimal** (text only); every part can be switched on or off
- Style: top or bottom of the frame, small / medium / large text, white or black text and four background strengths
- Your sign: a road sign, logo or any picture in the stamp, small, medium or large, top right or bottom right, switched on or off in Settings
- Up to five custom fields such as Project, Site or Employee ID
- Optional weather line (temperature, sky, wind and humidity from Open-Meteo), off by default
- Map types: Road, Satellite, Terrain and Hybrid, picked with previews (Hybrid needs Google Maps)
- Optional extra line with altitude, GPS accuracy and compass direction (all off by default)
- GeoImage mark and name above the stamp; in landscape the stamp keeps to about the width of a portrait shot
- Burned into the saved photo, and into every video frame through a CameraX overlay effect

**Metadata**
- Photos: EXIF GPS latitude/longitude/altitude, date taken with time-zone offset, address as image description, note as user comment. The place, address and note are also saved as XMP, which holds any language
- Videos: GPS location written into the MP4

**Bottom bar**
- **Preview**: your captures in a grid; open one to share it, see it on a map, delete it or add an address to it. The gallery's photo button adds an address to photos from your phone, even ones that say nothing about where they were taken: give the address, pick a design, move and resize the stamp, then save it as a new photo
- **Address**: use your own address instead of GPS. Search for a place, drag a pin on a map, type it, or fill it from the current fix. Save addresses under your own names and load them again; Settings → My addresses lists them
- **Storage**: choose the folder (Pictures/&lt;folder&gt; and Movies/&lt;folder&gt;), and optionally keep an unstamped copy
- **Design**: pick a layout and which parts to show

**Reports**
- Log of every capture with place, time and coordinates
- Export as CSV (spreadsheets) or KML (Google Earth, Google My Maps)
- Map of all captures with a pin for each; tap a pin to open it

**Settings**
- Grouped into Stamp, Map, Camera, Saving, Look, Updates, and Help and about, one line per setting
- Theme: font, colour palette (including a custom colour) and background
- Automatic update check against GitHub releases; updates download and install inside the app, with Skip this version and Later
- Route tracking in the background with a notification, routes on the Reports map, and GPX export

## Tech

Kotlin, Jetpack Compose (Material 3), CameraX 1.4 (camera-core, camera-video, camera-effects), Google Play services fused location, Android `Geocoder`, AndroidX ExifInterface, Coil, ZXing (QR codes) and osmdroid (the captures map). Min SDK 26 (Android 8.0), target SDK 35.

No paid API key is needed. Addresses come from the phone's built-in geocoder, map tiles come from OpenStreetMap (terrain from OpenTopoMap), and weather comes from [Open-Meteo](https://open-meteo.com/), which is free without a key for non-commercial use.

### Google Maps instead

In Settings → Map and address you can switch to **Google Maps**. Paste a key from Google Cloud Console with the **Maps Static API** and **Geocoding API** turned on, then tap **Save and check**. Google asks for a billing account, but each of these APIs has a free amount every month that personal use stays within. The key is stored only on the phone and is left out of backups. Restrict it to these two APIs in Google Cloud Console. The app's Help page (Settings → Help and guides) walks through the same steps.

## Build and run

**Test build of the newest code:** every push to `main` is built on GitHub Actions. Open the
repo's **Actions** tab, pick the latest green **Android build** run, and download
`geoimage-debug-apk` at the bottom. Unzip it and install the APK on your phone (you may need to
allow installs from your browser or file manager). Test builds are debug builds, so they run
slower than a release, and GitHub deletes them after 14 days.

Requirements: Android Studio Ladybug (2024.2) or newer, or JDK 17 plus the Android SDK with platform 35.

1. Clone the repo and open the folder in Android Studio, or from a terminal:

   ```bash
   git clone https://github.com/kashish1809/GeoImage.git
   cd GeoImage
   ```

2. Let Gradle sync (it downloads Gradle 8.9 through the wrapper and the Android Gradle Plugin).
3. Plug in a phone with USB debugging on and press **Run**, or build an APK:

   ```bash
   ./gradlew assembleDebug
   # APK: app/build/outputs/apk/debug/app-debug.apk
   ./gradlew installDebug   # installs on a connected phone
   ```

If Gradle can't find the SDK, create `local.properties` with `sdk.dir=/path/to/Android/sdk`.

On first launch the app asks for camera, location and microphone access. Location is needed for the address, map and coordinates; the microphone is only used for video sound.

## Map tiles

The thumbnail uses `https://tile.openstreetmap.org` by default. OpenStreetMap's tile servers are fine for personal use, but their [tile usage policy](https://operations.osmfoundation.org/policies/tiles/) asks heavy or published apps to use another provider. To switch, set these in `gradle.properties` (for example with a provider that gives you a key):

```properties
geoimage.tileUrl=https://tiles.example.com/{z}/{x}/{y}.png?key=YOUR_KEY
geoimage.tileAttribution=© Your provider
```

### Satellite map

There is no free satellite imagery that can be used by default, so the **Satellite** map style stays greyed out in Settings until you set a provider you have an account with and whose terms you accept:

```properties
geoimage.satelliteTileUrl=https://satellite.example.com/tiles/{z}/{y}/{x}.jpg?key=YOUR_KEY
geoimage.satelliteAttribution=© Your imagery provider
```

`{z}`, `{x}` and `{y}` can be in any order the provider uses.

The **Terrain** type uses OpenTopoMap by default; change it with `geoimage.terrainTileUrl` and `geoimage.terrainAttribution`.

## Updates

GeoImage checks the newest release of `kashish1809/GeoImage` on GitHub once a day (Settings → Updates). Set `geoimage.updateRepo` in `gradle.properties` to check another repo. Two things are needed before it works:

- The releases must be readable without signing in, so the repo (or a separate releases repo) must be public.
- Each release APK must be signed with the same key as the installed app, or Android won't install it over the old one. The release workflow takes care of this.

Versions 1.1 to 1.3 can't update themselves on Android 9 and 10, and wrongly tell people to uninstall. On those phones, 1.3.1 or a newer version has to be downloaded and opened by hand once. It installs over the old one.

## Google Drive uploads

Settings → Backup has two ways to keep captures in the cloud:

- **Back up now** sends every capture through Android's share menu, so you can save them to Google Drive or any other cloud app. It needs no setup.
- **Auto upload to Google Drive** uploads each new photo and video to a `GeoImage` folder in the user's Drive, in the background. It only asks for the `drive.file` permission, so GeoImage can see only the files it uploads.

Auto upload needs a free Google OAuth client for this app, set up once in Google Cloud:

1. Open [Google Cloud console](https://console.cloud.google.com/), create a project (for example "GeoImage"), and turn on the **Google Drive API** for it.
2. Under **Google Auth Platform → Branding** (the OAuth consent screen), pick **External** and fill in the app name and your email. Under **Audience**, add the Google accounts that will use it as test users, or publish the app.
3. Under **Clients**, create a client of type **Android** with package name `io.github.kashish1809.geoimage` and the release key's SHA-1:
   `D7:15:F0:C9:40:4A:00:15:35:EE:7D:6C:41:CE:5D:78:78:B9:32:DE`
4. Create a second Android client with the same package name and the test builds' SHA-1:
   `76:B0:B1:E3:99:62:A3:F8:CC:43:FA:01:82:AD:AF:5F:C4:71:82:3F`

Nothing needs to go into the code: Google recognises the app by its package name and key. The release workflow prints the release key's SHA-1 in its "Check the signature" step. Test builds are signed with `app/debug.keystore`, which is in the repo on purpose so their fingerprint stays the same.

## Version numbers

| Change | Example | When |
|---|---|---|
| Major | `v2.0` | Big changes |
| Minor | `v1.1` | New features |
| Small | `v1.0.1` | Fixes and small updates |

`versionCode` in `app/build.gradle.kts` follows the version, with two digits for each later part: 1.0 is `10000`, 1.0.1 is `10001`, 1.1 is `10100` and 2.0 is `20000`. It has to go up with every release.

## Signing key

Android only installs an update if it is signed with the same key as the app on the phone. GeoImage's key is kept in two secrets in this repo, `SIGNING_KEYSTORE` and `SIGNING_PASSWORD`, and never in the code.

To create it, once, on your own computer:

```bash
gh auth login                        # if you haven't already
bash scripts/create-signing-key.sh
```

The script needs a JDK and the [GitHub CLI](https://cli.github.com/). It asks you for a password, saves the key in `~/geoimage-signing/`, and adds both secrets. Back up that folder and the password: if you lose either one, people have to uninstall the app before they can install a newer version.

## Making a release

1. Set `versionName` and `versionCode` in `app/build.gradle.kts`.
2. Write the notes in `docs/releases/<version>.md`, such as `docs/releases/v1.0.1.md`. `{{BUILDS}}`, `{{PASSED}}`, `{{FAILED}}`, `{{REPLACED}}` and `{{COMMITS}}` are filled in for you.
   Versions 1.1 to 1.3 show only the first 600 characters in their update window, as plain text, so start with a few plain sentences.
3. Push to `main` and wait for the Android build to pass.
4. Open Actions → **Device tests** → **Run workflow**. It runs the app on emulators, and also updates the last release to the new version to check that nothing is lost. It takes about 40 minutes.
5. Open Actions → **Release** → **Run workflow** and type the version, such as `v1.0.1`.
6. When it is published, run **Device tests** once more with `published` as the only part. The release before it then updates itself with Update now, using the real files.

The workflow runs the tests, builds and signs the APK, checks the signature, and publishes the release with the APK attached. It stops without publishing if the key, the notes or the version number is missing, if `versionCode` doesn't match the version, or if the APK isn't signed with GeoImage's own key.

## Project layout

```
app/src/main/java/io/github/kashish1809/geoimage/
├── MainActivity.kt, GeoImageApp.kt, MainViewModel.kt, AppScope.kt
├── camera/   CameraController.kt     CameraX binding, capture, recording, video overlay
├── data/     Settings.kt, CaptureRecord.kt, CustomField.kt, SavedPlace.kt   settings, capture log, custom fields, saved addresses
├── location/ LocationTracker.kt, AddressResolver.kt, PlusCode.kt
├── map/      MapThumbnailProvider.kt, MapKey.kt   map tiles to a pinned thumbnail
├── media/    MediaSaver.kt, ReportExporter.kt, ImageLoading.kt, PhotoMetadata.kt, PlaceText.kt, FolderImport.kt,
│            UnstampedCopies.kt
│                                      saving, EXIF and XMP, exports, picked photos, photos from before a reinstall
├── stamp/    StampRenderer.kt, StampFormatter.kt, StampModel.kt
├── backup/   DriveBackup.kt                  Google Drive upload queue and worker
├── route/    Route.kt, RouteStore.kt, RouteService.kt   route recording, storage and GPX
├── update/   Updates.kt, UpdateChecker.kt, UpdateInstaller.kt   GitHub release check and in-app install
├── weather/  Weather.kt, WeatherClient.kt     Open-Meteo weather line
└── ui/       CameraScreen.kt, QuickMenu.kt, Dialogs.kt, GalleryScreens.kt, ReportsScreen.kt,
              AddressPage.kt, PinMap.kt, PlaceSearch.kt, SavedAddresses.kt, EditStampScreen.kt,
              CapturesMap.kt, SettingsScreen.kt, SettingsParts.kt, MapTypeDialog.kt, UpdateDialog.kt, ...

app/src/test/                    unit tests
app/src/androidTest/             tests that run the app on an emulator or phone
docs/images/                     pictures for this page and the releases
docs/releases/                   release notes, one file per version
scripts/create-signing-key.sh    creates the release signing key
scripts/device-tests.sh          runs the tests in app/src/androidTest
.github/workflows/               android.yml (test builds), device-tests.yml (emulators), release.yml (releases)
```

## Known limits

- Debug builds run much slower than release builds. To judge how smooth the app is, install a release. `./gradlew installRelease` builds one on your computer, signed with your debug key, so uninstall it before installing a published release.
- The compass direction assumes the phone is held upright and uses magnetic north. Metal or magnets nearby can throw it off.
- The video stamp relies on CameraX's overlay effect. If a phone doesn't support it, the video is still saved (with GPS in the file) but without the burned-in stamp, and the app says so.
- Front-camera videos may show the stamp mirrored on some phones; this needs checking on a device.
- Stamping a gallery photo uses the GPS saved in that photo, or the address you give it. Android hides the saved GPS unless the app has the "media location" permission, which GeoImage asks for; some gallery apps may still strip it.
- The address needs a network connection the first time a place is looked up. Without one, the stamp still shows coordinates, plus code, date and time.
