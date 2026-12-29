# GeoImage features

Every feature that is in the code today, grouped by where you find it in the app.

**Status:** version 1.3.1. The app builds and its unit tests pass on GitHub, and it is tested on emulators with Android 8 to 15. Items marked ⚠️ depend most on the phone and have had the least testing on real devices, so they are the ones most likely to need fixes.

## Camera

| Feature | Details |
|---|---|
| ⚠️ Options menu | The arrow at the top right drops down a grid of evenly sized cells: Lock, Timer, Exposure, Level, Grid, Note, Flip (switch camera), Sound, Share, Map, Route, Flag and Settings, with a ratio picker strip (4:3, 16:9) underneath. Options that are on show in red (or in the theme's colour). A tap outside the menu, or Back, closes it. Flash isn't in the menu because it has its own button at the top left |
| ⚠️ Location lock | Lock in the menu keeps the current position for every photo until you unlock it, for indoor or close-up work where GPS wanders. A "Location locked" label shows on the viewfinder; tap it to unlock. Lasts until you unlock or close the app |
| ⚠️ Share after capture | The Share button at the top (and the Share cell in the menu) turns on sharing: each photo or video opens the phone's share menu as soon as it's saved. Shows in red while on |
| Modes | Video, Photo, then Reports |
| Live viewfinder | CameraX preview, fills the frame at the chosen aspect ratio |
| Photo mode | Takes a photo, stamps it and saves it |
| Video mode | Records video with sound (if microphone access is allowed); timer shows while recording |
| Zoom buttons | 1x and 2x, plus 0.5x on phones with an ultra-wide camera and 5x / 10x when the camera reaches them. The selected button shows the exact zoom, e.g. `3.4x` |
| ⚠️ Pinch to zoom | Pinch on the viewfinder, limited to what the camera supports |
| Tap to focus | Tap anywhere on the viewfinder to focus and meter there (a pinch doesn't trigger focus). A ring shows where |
| ⚠️ Exposure | The `±` button next to the zoom chips, or Exposure in the menu, opens a slider for brighter or darker shots, in the steps the camera allows. Either button closes it again, as do its ✕ button and Back, and it hides by itself 4 seconds after the last change. Tap Reset to go back to 0 EV. Hidden on cameras without exposure control |
| ⚠️ Self-timer | Top-bar button cycles Off → 3 s → 10 s. A big countdown shows on the viewfinder; press the shutter again to cancel. Photos only |
| ⚠️ Volume-button shutter | Either volume button takes a photo or starts/stops a video while the camera screen is open, but not while the menu or a dialog is open. Can be turned off in Settings → Camera |
| ⚠️ Capture feedback | A quick white flash on the viewfinder and a short vibration when a photo is taken |
| ⚠️ Shutter sound | The phone's own camera sounds for photos and for starting and stopping a video. Can be turned off in Settings → Camera (some countries' phones always play it) |
| ⚠️ Level line | Optional line in the middle of the viewfinder that turns bold white when the phone is level, upright or sideways. Turn it on in Settings → Camera |
| Flash | Off → On → Auto for photos; On turns the torch on for video. Greyed out on cameras without a flash |
| Front / back camera | Switch button; falls back to the back camera if the front one is missing |
| ⚠️ Aspect ratio | 4:3 or 16:9, picked in the strip under the options menu and used for both the preview and the saved file. At 16:9 the picture fills the screen from the very top, behind the status bar, and the buttons sit over it with nothing behind them (labels get a soft shadow). Held upright at 16:9, the zoom buttons stand in a column on the right edge, biggest zoom on top, so they stay off the stamp |
| Grid | Rule-of-thirds grid on the viewfinder (not saved into photos) |
| ⚠️ Rotation | Photos are saved upright whichever way the phone is held; the screen stays portrait. Held sideways, the live stamp moves to the side that is at the bottom, as it will be on the photo, and the button icons turn upright |
| Saving in the background | The next photo can be taken while the last one is saved, and leaving the screen doesn't cancel the save |
| Back button | Stops a recording or a running self-timer before it closes the app |
| Controls locked while recording | Mode, camera switch, aspect ratio and settings are disabled during a recording |

## Location stamp

| Feature | Details |
|---|---|
| Live stamp preview | Shown on the viewfinder, drawn by the same code that writes it into the file |
| Map thumbnail | OpenStreetMap tiles around your position, in grey, with a red pin and map credit; tiles are cached for 7 days |
| ⚠️ Google Maps option | Settings → Map and address: pick OpenStreetMap (free, the default) or Google Maps. Google needs your own API key, pasted in Settings and checked with Google when you save it. With Google, the map comes from the Maps Static API with Google's red pin and the address from the Geocoding API (falling back to the phone's lookup if Google can't answer). The key stays on the phone and is left out of backups |
| ⚠️ Map type | Settings → Map → Map type opens a picker with a small preview of each: Road (grey street map), Satellite, Terrain (OpenTopoMap contours and hills) and Hybrid (satellite with roads and names). Road and Terrain always work. Satellite works with Google Maps, or with OpenStreetMap once a satellite provider is set in `gradle.properties`. Hybrid needs Google Maps and your key. Types that can't be used say why |
| Help page | Settings → Help and guides, or "How do I get a key?" under the key field. Step-by-step guide to making a Google Maps key, using it in the app, and fixing common key errors, with a button that opens Google Cloud Console in the browser |
| Place name | City, state and country from the phone's geocoder, or from Google when Google Maps is picked |
| Country flag | Flag emoji after the country name, e.g. `India 🇮🇳` (on by default) |
| Full address | Street address from the phone's geocoder, or from Google when Google Maps is picked |
| Plus code | Open Location Code (e.g. `WR8H+3MW`), calculated on the phone, no network needed |
| Coordinates | Latitude and longitude, decimal (`18.92198°`) or degrees/minutes/seconds (`18°55'19.1"N`), or grid references: UTM (`UTM 43P 472616 E 1477479 N`) or MGRS (`MGRS 43P DQ 72616 77479`), to the metre. Near the poles, where there's no grid, decimal is shown |
| Date and time | Day name, date, time and GMT offset, e.g. `Thursday, 17/12/2026 03:19 PM GMT +05:30` |
| Note | Your own text line, set from the note button in the top bar (up to 120 characters) |
| GeoImage watermark | Small label with the GeoImage logo (the app icon: a white camera with a black map pin as its lens, on a black tile) beside the name. Every design shows it. Turn it off with GeoImage watermark in Settings under Stamp, or GeoImage tag in the Design screen |
| ⚠️ Custom fields | Up to 5 lines of your own, such as `Project: Ring road` or `Employee ID: 4471`. Settings → Stamp → Custom fields. Each has a label (with quick picks: Project, Site, Employee ID, Client, Job no.), a value of up to 60 characters and its own on/off switch. Leave the label empty to show the value alone |
| ⚠️ Weather | Off by default; turn on in Settings → Stamp → Weather. Adds a line like `28°C Partly cloudy • Wind 13 km/h • Humidity 61%` from Open-Meteo (free, no key, for non-commercial use). Units: Celsius with km/h or Fahrenheit with mph. Refreshed every 15 minutes or after moving 2 km, only while the app is open. Weather older than 2 hours or more than 10 km away is left off the stamp. The line is fixed at the moment you press the shutter |
| ⚠️ Stamp width | In landscape the stamp is no wider than 1.1× the photo's short side and sits at the left, so it no longer runs under the camera buttons. Portrait photos are unchanged |
| Waiting state | Shows "Waiting for GPS…" until the first location fix |
| Location problems | A message on the viewfinder says when location is off, not allowed, only approximate or weak, with a button to fix it |
| Updates | Time updates every minute; the address is looked up again after you move about 30 m, and removed if it can't be found after 200 m |

### Extra stamp lines (off by default)

| Line | Details |
|---|---|
| Altitude | Height above sea level, e.g. `Altitude 34 m`. On Android 14 and newer the phone turns the GPS height into height above sea level, which in India is often 50 to 100 m different; older phones show the GPS height. Also used for the photo's EXIF and route GPX files |
| GPS accuracy | How sure the fix is, e.g. `Accuracy ±5 m` |
| ⚠️ Compass direction | Where the camera in use points (turned around for the front camera), e.g. `Facing 245° SW`, from magnetic north with the phone held upright. Also saved in the photo's EXIF (GPSImgDirection). The compass only runs while this is on and the app is open |

Turn them on in Design. They're left out when a manual location is used.

### Designs

| Design | Layout |
|---|---|
| Classic | Map thumbnail on the left, details card on the right (like the reference screenshot) |
| ⚠️ Scan Location | Like Classic, with a QR code at the right end of the card. Scanning it opens the place in Google Maps (a phone's maps app or any browser). Shows "No GPS yet" until there is a fix |
| ⚠️ Reporting | Like Classic, with a coloured label such as `Check In` above the map. Pick Check In, Check Out, Site Visit, Delivered or Inspection, or type your own (up to 24 characters), in green, red, blue or orange |
| Banner | Full-width strip along the bottom, with an optional small map |
| Minimal | Text only with a shadow, bottom right, no background |

The Design screen (full screen, from Design on the camera) shows a large live preview of the stamp at the top and the five designs as cards under it. Below are three tabs: Details (what the stamp shows, as on/off chips: map, address, plus code, coordinates, date and time, note, flag, altitude, accuracy, compass and the GeoImage tag, plus the Reporting label), Style (position, side, text size, colour and background) and Logo.

### Stamp style

Set from the Design button, and used for the preview, photos and videos alike.

| Option | Choices |
|---|---|
| Position | Bottom or top of the photo |
| ⚠️ Side | Left, center or right. On sideways photos (and the live stamp when the phone is turned) the stamp is shorter than the photo, and this picks where it sits. Applies to the live stamp, photos and videos. Upright photos have a full-width stamp, so it makes no difference there |
| Text size | Small, Medium or Large |
| Text colour | White on black, or black on white |
| Background | None, Light, Medium or Dark panel behind the text (text gets a shadow when the panel is faint) |
| ⚠️ Your sign | Any picture from your phone, such as a road sign or company logo, shown in the stamp. Settings → Stamp → Your sign: choose, change or remove it, switch it on or off, pick Small, Medium or Large, and place it top right or bottom right of the card. Stored inside the app at up to 512 px |

## Saving and metadata

| Feature | Details |
|---|---|
| Stamp burned into photos | Drawn along the bottom of the full-resolution photo before saving |
| ⚠️ Stamp burned into videos | Drawn on every video frame with CameraX's overlay effect. If a phone doesn't support it, the video is saved without the stamp and the app says so. The rotation of the stamp in the video needs checking on a device |
| ⚠️ Front-camera video stamp | May appear mirrored on some phones |
| Photo GPS (EXIF) | Latitude, longitude and altitude |
| Photo date (EXIF) | Date taken with time-zone offset |
| Photo text (EXIF) | Address as the image description, note as the user comment, "GeoImage" as the software |
| Video GPS | Location written into the MP4 file |
| Save folder | Photos in `Pictures/<folder>`, videos in `Movies/<folder>` (default folder `GeoImage`) |
| Photo quality | High (default), Standard or Smaller files, in Settings → Saving |
| ⚠️ Video quality | 720p, 1080p (default) or 4K in Settings → Saving. Falls back to the nearest size the camera supports |
| Compass direction (EXIF) | Saved as GPSImgDirection when the compass line is turned on |
| Keep unstamped copy | Optional second photo without the stamp, saved with `_original` in the name |
| File names | `GeoImage_yyyyMMdd_HHmmss_SSS.jpg` / `.mp4` |
| Android 8–9 support | Saves through the public folders and media scanner on older Android versions |

## Quick settings

| Feature | Details |
|---|---|
| ⚠️ Camera tile | Add "GeoImage camera" to the phone's quick settings panel (pull down twice, then edit). Tapping it opens the camera straight away |

## Bottom bar

| Button | What it does |
|---|---|
| Preview | Shows your last capture as a thumbnail; opens the gallery |
| ⚠️ Address page | Tap Address to use your own address instead of GPS: a place name, full address, latitude and longitude, with a small map. "Fill from current location" copies the live values in. Changing anything turns "Use my own address" on. Leaving latitude and longitude empty keeps GPS coordinates. Both numbers can be pasted together from a map app, and new coordinates look up their address without replacing words you typed |
| ⚠️ Search for a place | Type a place and tap the search button; tapping a result fills in everything. Uses the phone's own geocoder, or Google with your key. It asks only when you tap search, and needs the internet. Matching saved addresses show under the results |
| ⚠️ Pin on a map | The red pin opens a full map. Drag the pin, or tap the map to move it there. The address follows when you let go. It has its own search and a button for where you are |
| ⚠️ My addresses | Save an address under your own name, and load it again from a list with a small map of each. Settings → My addresses adds, edits, renames and deletes them. They are part of Android's backup |
| Shutter | Takes a photo, or starts/stops a video recording |
| Storage | Change the save folder name and turn the unstamped copy on or off |
| Design | Pick a stamp design and which parts of the stamp to show (this button was called Template before) |

## Gallery and viewer

| Feature | Details |
|---|---|
| Gallery grid | Every photo and video taken in the app, newest first, with a play icon on videos |
| Full-screen viewer | Shows the photo, date, address and coordinates |
| ⚠️ Swipe between captures | In the viewer, swipe left for older captures and right for newer ones, in the gallery's order. A small "3 of 12" shows where you are, and share, map, compare and delete act on the capture shown |
| Play video | Opens the video in your phone's video player |
| Share | Shares the photo or video to any app |
| Show on map | Opens the capture's location in your maps app |
| Delete | Deletes the file from the phone after you confirm, or removes it from the list only |
| ⚠️ Earlier photos after a reinstall | Photos and videos saved by GeoImage stay in Pictures/GeoImage and Movies/GeoImage when the app is removed. After a reinstall, or an update from a version without this feature, a card at the top of the gallery offers to show them; tap Show them and allow access to photos and videos. GeoImage asks for photos first and for where they were taken second. If Android still holds back, for example because an older version had already allowed media location, or because only some photos were picked on Android 14 and later, GeoImage explains how to choose Allow all in Android's settings and offers to open them. Access changed in Android's settings is noticed as soon as you come back. GeoImage then adds every file in its folders that isn't listed, with the place, address, note, coordinates and time read from the file. It checks again each time the app or gallery opens. Settings → Saving → Show earlier photos does the same. Files taken off the list with "Remove from list only" stay off |
| ⚠️ Deleting earlier photos | Android asks for your OK before GeoImage deletes a file it saved before a reinstall (Android 11 and later) |
| ⚠️ Select several | Long-press a capture to start picking, tap others to add them. Select all, share them together or delete them after you confirm. Back clears the picks |
| ⚠️ Add an address to a photo | Open any photo in the gallery and tap Add address, or use the button at the top of the gallery to pick photos from the phone. Every photo starts the same way, whether or not it has a location. Give the address on the Address page (search, pin, saved address, or typed; coordinates are optional), then the stamp editor opens. A new photo is saved; the original is left as it is |
| ⚠️ Several photos at once | After picking several, choose one address for all of them, or each photo's own location. With the second, photos without one are left alone |
| ⚠️ No double stamp | A new address goes on the photo from before it was stamped when that copy exists: the one Keep a copy without the stamp saves, or one the app keeps privately for photos taken with no location (the last 60, deleted with the photo and never backed up). Otherwise the new stamp starts clear of the old one |
| ⚠️ Address added by hand | Preview, Reports and the CSV file mark captures whose address a person gave, including photos taken with your own address on. The stamp itself doesn't say so. It is also kept in the photo's XMP, so it survives a reinstall |
| ⚠️ Stamp editor | After the address, the photo shows with its stamp: drag to move it, pinch or use the slider to resize it (40% to 100%), and change the design, what it shows, its style and the logo. The date, time and note are on the Address page. These changes are for this photo only. Save is at the top; Back asks whether to save or discard |
| ⚠️ Stamping animation | While gallery photos are stamped, each photo shows with a rubber stamp coming down on it and leaving a GeoImage mark, with "Stamping 2 of 5" and a progress bar. On by default; turn it off in Settings under Saving to see a plain progress circle |
| Reading a photo's location | Reading a photo's own GPS needs the "media location" permission, which the app asks for first. Some gallery apps may still strip the GPS |

## Before and after

| Feature | Details |
|---|---|
| ⚠️ Take an after photo | Open a photo in Preview and tap the compare button at the top. The camera opens with that photo shown faintly over the viewfinder, so the new photo can be lined up with it. A slider sets how faint it is; ✕ or Back stops |
| ⚠️ Before and after picture | The after photo is saved and stamped as usual, and GeoImage also saves one picture with both photos, labelled BEFORE and AFTER with their dates, then opens it. Upright photos sit side by side; sideways ones are stacked |


## Reports

| Feature | Details |
|---|---|
| Totals | Number of photos, videos and different places |
| Capture log | Every capture with type, place, date and time, coordinates and address |
| Export | One Export button with four choices, shared through the share sheet: Spreadsheet (CSV), Map file (KML) for Google Earth or My Maps, Google Earth with photos (KMZ: each located photo shown in its pin), and All photos and videos (zip, with captures.csv). Progress shows while a zip or KMZ is made |
| ⚠️ Captures map | Map button at the top of Reports. Shows a pin for every capture with a place on a map you can pan and pinch-zoom; it zooms to fit all pins. Tap a pin to open that capture. Pins use the app's highlight colour and the map darkens with dark themes. OpenStreetMap tiles, cached in the app, no key needed |
| ⚠️ Routes | Recorded routes are listed above the captures with their date, distance, time and number of points. Tap one to see it alone on the map, share it as a GPX file, or delete it (with a confirm). The map also draws every route as a line next to the capture pins |

## Route tracking

| Feature | Details |
|---|---|
| ⚠️ Start and stop | Route in the top-right menu starts recording where you go. A small label over the viewfinder shows the distance and time; tap it, or Route again, to stop. You can also stop from the notification. Needs precise location, because approximate positions are kilometres off |
| ⚠️ Keeps going in the background | Recording runs as a foreground service with a "Recording your route" notification, so it continues with the screen off or another app open. The notification shows the distance and time and has a Stop button |
| Clean points | Fixes come every 5 seconds or so. Fixes less accurate than 35 m, and moves under 5 m, are skipped so the line doesn't wobble while you stand still |
| Saved as you go | Each point is written to the phone straight away. If the app is closed while recording, the route is kept and ends at its last point |
| GPX export | Shares the route as a GPX 1.1 file with time and height for each point, which Google Earth, Strava, OsmAnd and most map apps open |
| Notification permission | On Android 13 and newer the app asks once to show notifications when you start a route. The route records either way |

## Settings

The main Settings page is a short list of sections, each with a line saying how it's set now.
Each section opens its own page, where settings are grouped into one or two small cards. Choices
open a short list instead of filling the page. Back goes to the page you came from.

⚠️ Two small buttons at the top right of the main Settings page switch the layout: sections (the
short list above) or everything on one long page under headings, the way Settings looked before.
The choice is remembered.

| Group | Settings |
|---|---|
| Stamp | On the stamp: Your sign (with an on/off switch), Custom fields, GeoImage watermark, Weather and its units. Format: date format (31/12/2026, 12/31/2026 or 2026-12-31), 24-hour clock, coordinates (decimal, degrees/minutes/seconds, UTM or MGRS) |
| Map | Provider (OpenStreetMap or Google Maps), Google key, Map type with previews, zoom from 12 (town) to 19 (building), or 17 for the free Terrain map |
| Camera | Volume buttons take the picture, shutter sound, level line |
| Saving | Photo quality, video quality, keep an unstamped copy, stamp animation, folder |
| Backup | Back up now, Google Drive auto upload, Wi-Fi only, upload earlier captures |
| Look | ⚠️ Theme: font (Phone default, Clean, Classic, Typewriter or Handwritten), colour (Classic black and white with red, eight colours, or Custom), and background (Black, Charcoal, Midnight blue or Deep green) |
| Updates | ⚠️ Check for updates automatically (once a day, on by default) and a Check now button. See Updates below |
| Help and about | Help and guides, app version, map and weather credits |

All settings are remembered between launches.

## Google usage

| Feature | Details |
|---|---|
| ⚠️ Requests this month | With Google Maps and a key, Settings → Map shows how many map pictures and address lookups GeoImage has asked Google for this month, as bars against Google's free monthly allowance, and roughly what anything over it costs. Counts start again on the 1st (Pacific time, as Google bills). Only requests from this phone are counted |
| Free allowance | India: 70,000 a month each for maps and addresses. Other countries: 10,000 each. Picked from the phone's country at first, and can be changed. From Google Maps Platform's price lists, December 2026 |

## Updates

| Feature | Details |
|---|---|
| ⚠️ Update check | Looks at the newest GitHub release of GeoImage (not drafts or pre-releases) once a day, a few seconds after the app opens, and when you tap Check now. If it's newer than the installed version, a dialog shows its notes with Update now, Skip this version and Later |
| ⚠️ Install in the app | Update now downloads the release's APK inside the app with a progress bar and a Cancel button, then shows Install, which opens Android's installer. The first time, Android asks you to allow installs from GeoImage. If the release has no APK, the button opens the release page instead |
| Safety checks | Only https downloads up to 200 MB. Before offering Install, the app checks that the file is GeoImage, is newer than the installed version and is signed with the same key. If not, it says why (for example, a test build needs GeoImage uninstalled first) |
| Retry | If the download fails, the dialog offers Try again or the release page. Old downloads are cleared the next time the app opens |
| Release repo | Set by `geoimage.updateRepo` in `gradle.properties` (default `kashish1809/GeoImage`). The check reads GitHub's public API, so releases must be in a public repo |
| Signing | An update only installs over the app if both were signed with the same key, so every release is signed with one fixed key by the release workflow (see "Signing key" in README.md) |

## Backup

| Feature | Details |
|---|---|
| Back up now | Settings → Backup. Sends every capture through the share menu, so they can be saved to Google Drive or any other cloud app in one go. No setup |
| ⚠️ Auto upload to Google Drive | Each new photo and video uploads by itself to a GeoImage folder in your Drive, in the background, and keeps trying until it's sent. Google asks once for permission to add files; GeoImage can only see the files it uploads. Needs a one-time Google setup (see "Google Drive uploads" in README.md) |
| Wi-Fi only | On by default, so videos don't use mobile data. Changing it counts straight away, for captures already waiting too |
| Large videos | An upload that Android interrupts carries on from where it stopped |
| Problems | Settings says when your Google storage is full or the Google setup isn't done. A GeoImage folder in Drive's trash isn't used; a new one is made |
| Upload earlier captures | Sends the captures already in GeoImage too |
| Sign in again | If Google asks for it, Settings says so and a tap signs in again. Waiting captures stay queued |

## Permissions

| Permission | Why |
|---|---|
| Camera | Taking photos and videos (required) |
| Location | Address, map, coordinates and GPS metadata |
| Microphone | Sound in videos (optional; videos record silently without it) |
| Internet | Map tiles, address lookup, weather, update checks and downloads |
| Notifications (Android 13+) | The notification while a route records (asked when you start one) |
| Foreground service (location) | Keeps a route recording with the screen off |
| Install apps | Installing an update you downloaded in the app (Android asks once) |
| Media location (Android 10+) | Reading the GPS saved in photos you pick to stamp (asked only when you use that button) |
| Storage (Android 9 and older only) | Saving to the public Pictures and Movies folders |

If camera access is refused, the app shows a screen explaining why it's needed, with a button to open the app's settings.

## Configuration

| Item | Details |
|---|---|
| Map tile source | Set `geoimage.tileUrl` and `geoimage.tileAttribution` in `gradle.properties` to use another map provider (needed for heavy or published use, per OpenStreetMap's tile policy) |
| Satellite tile source | Set `geoimage.satelliteTileUrl` and `geoimage.satelliteAttribution` in `gradle.properties` to turn on the Satellite map type with OpenStreetMap. Use a provider whose terms you accept |
| Terrain tile source | `geoimage.terrainTileUrl` and `geoimage.terrainAttribution` (default OpenTopoMap) |
| Update repo | `geoimage.updateRepo`, the GitHub repo whose releases the app checks |
| No paid API keys | Addresses come from the phone's built-in geocoder, maps from OpenStreetMap |

## Speed and battery

| Change | Details |
|---|---|
| Stamp drawn off the main thread | The live stamp and the template previews are drawn in the background, so the viewfinder doesn't stutter when the location or settings change |
| Fewer redraws | GPS moves under a metre are ignored, and the stamp clock updates once a minute, right as the minute changes |
| GPS and compass pause in the background | Location (and the compass, when used) stop when the app is hidden and restart when it's opened |
| Route recording kept light | While a route records, only the small distance label on the camera is redrawn for each new point, not the whole screen. Points are saved on a background thread, and routes are read from storage in the background when the app opens |
| Addresses remembered | The last 32 addresses are kept, so stamping many photos taken at one place, or coming back to a spot, doesn't look the same address up again |
| No garbage while filming | The video stamp reuses its drawing objects for every frame instead of making new ones 30 times a second |
| Release build optimised | Release builds are shrunk and optimised with R8 and ship Compose's baseline profiles through profileinstaller. Debug builds are much slower, so judge smoothness on a release build |

⚠️ marks features that need checking on more phones.

## Not in the app yet

Everything from the reference screenshot is now in the code. Still open:

- A free satellite map by default (needs a provider; see Configuration)
- Testing on a range of phones

## Tests and builds

Unit tests (JUnit, in `app/src/test`) cover the plus code encoder, coordinate formatting, the
stamp's title and extra line, compass and level angle maths, address and GPS rules, the map key and
map types, picked-photo metadata, the time zone in KML exports, custom fields, weather wording and
refresh rules, version comparison and release parsing for updates, the update install checks, and
route distance, point filtering, saved route lines and GPX output, and the message after stamping
picked photos. Run them with
`./gradlew testDebugUnitTest`.

GitHub Actions (`.github/workflows/android.yml`) runs the tests, builds a debug APK and a
release build on every push to `main` or `fixes`. The debug APK is attached to each run as
`geoimage-debug-apk`.

`.github/workflows/release.yml` makes the releases: it tests, builds, signs and checks the APK, then
publishes it with the notes from `docs/releases/`. README.md explains the version numbers, the
signing key and how to make a release.

`.github/workflows/device-tests.yml` runs the app itself on emulators with Android 8, 9, 10, 11, 13, 14
and 15. It takes photos and videos, turns the phone while filming, leaves in the middle of saving, goes
offline, records a route, opens every settings page, exports, reinstalls the app and looks for the
earlier photos, then taps at random in the debug and release builds to look for crashes. It also puts the
last release on the phone, takes photos and changes settings in it, updates it from inside the app, and
checks that nothing is lost. Start it from the Actions tab before a release, or push to the
`device-tests` branch. It takes about 40 minutes, or less for only some of its parts.
