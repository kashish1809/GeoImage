@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.kashish1809.geoimage.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.kashish1809.geoimage.ui.theme.Muted

/** Where Google's map keys are made. Opened in the phone's browser, never inside the app. */
private const val GOOGLE_CONSOLE_URL = "https://console.cloud.google.com/google/maps-apis"

/** Help, starting with how to get a Google Maps key and use it in the app. */
@Composable
fun HelpScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    Scaffold(
        topBar = { TopAppBar(title = { Text("Help") }, navigationIcon = { BackButton(onBack) }) }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Heading("OpenStreetMap or Google Maps")
            Para(
                "The stamp's map and address can come from OpenStreetMap or from Google Maps. " +
                    "OpenStreetMap is free and needs nothing from you. Google Maps needs your own key, " +
                    "which you make once in Google Cloud and paste into GeoImage."
            )
            Para(
                "Google asks for a billing account (a card) before a key works. Each API has a free " +
                    "amount every month, and taking photos for yourself normally stays within it. " +
                    "Google's pricing page has the current numbers."
            )

            Heading("Get a Google Maps key")
            Step(1, "Open Google Cloud Console in your browser and sign in with your Google account.")
            OutlinedButton(
                onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GOOGLE_CONSOLE_URL)))
                    } catch (e: ActivityNotFoundException) {
                        Toast.makeText(context, "No browser found to open the page.", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.padding(start = 28.dp, bottom = 8.dp),
            ) { Text("Open Google Cloud Console") }
            Step(2, "Make a project: tap the project picker at the top, then New project. Any name works.")
            Step(3, "Add billing: open Billing from the menu and link a billing account to the project.")
            Step(4, "Turn on the two APIs: open APIs & Services, then Library. Search for Maps Static API and tap Enable. Do the same for Geocoding API.")
            Step(5, "Make the key: in APIs & Services, open Credentials, tap Create credentials, then API key. Copy the key it shows.")
            Step(6, "Limit the key (recommended): open the key, choose Restrict key under API restrictions, tick Maps Static API and Geocoding API, and save, so the key works only for these two.")
            Step(7, "Set a spending alert (optional): in Billing, open Budgets & alerts and make a small budget, so Google emails you if use ever goes up.")

            Heading("Use the key in GeoImage")
            Step(1, "Open Settings. Under Map, set Map and address from to Google Maps.")
            Step(2, "Tap Google Maps key and paste your key.")
            Step(3, "Tap Save and check. GeoImage asks Google once and tells you whether the key works.")
            Para(
                "The key stays on this phone and is left out of backups. To stop using Google, pick " +
                    "OpenStreetMap again or tap Remove key."
            )

            Heading("If the key doesn't work")
            Tip("\"not authorized to use this API\"", "Maps Static API or Geocoding API isn't turned on. Go back to step 4.")
            Tip("Billing message", "The project has no billing account yet. Go back to step 3.")
            Tip("Key refused right after making it", "A new key can take a few minutes to start working. Try Save and check again.")
            Tip("\"API key not valid\"", "Part of the key may be missing. Copy it again from Credentials and paste it.")
            Tip("No map on the stamp", "Google's maps need the internet each time. Without it, the stamp shows the map space empty, and the address comes from the phone's own lookup.")

            Heading("Map types")
            Para(
                "Settings, then Map, then Map type, shows a preview of each type. Road and Terrain always work. " +
                    "Satellite and Hybrid (satellite with roads and names) need Google Maps and your key."
            )

            Heading("Weather on the stamp")
            Para(
                "Turn on Weather in Settings under Stamp to add the temperature, sky, wind and humidity. " +
                    "It comes from Open-Meteo, needs the internet, and is left off when it is out of date."
            )

            Heading("Use your own address")
            Para(
                "Tap Address on the camera. Type a place and tap the search button, then tap the right result, " +
                    "or tap the red pin and drag it to the spot on the map. The address, latitude and longitude " +
                    "are filled in. The search needs the internet."
            )
            Para(
                "Tap Save to my addresses to keep an address under a name of your own, and Load my address to use it " +
                    "again. Settings, then My addresses, lists them all and lets you add, change or delete them."
            )

            Heading("Add an address to a photo")
            Para(
                "In Preview, open any photo and tap Add address, or tap the photo button at the top to pick photos " +
                    "from your phone. Search for the place, drop a pin, load a saved address or just type it, then tap " +
                    "Next. Pick a design, drag the stamp to move it, pinch to resize it, and tap Save. You get a new " +
                    "photo with the stamp. Your original photo is not changed."
            )
            Para(
                "When you pick several photos, choose one address for all of them, or let each photo use the location " +
                    "saved in it. A stamping animation plays while it works; turn it off in Settings under Saving."
            )
            Tip(
                "The photo already has a stamp",
                "GeoImage puts the new stamp on the photo from before it was stamped when it has that copy. Turn on " +
                    "Keep a copy without the stamp in Settings, Saving, to always have one. Otherwise the new stamp " +
                    "starts clear of the old one.",
            )
            Tip("Address added by hand", "Preview, Reports and the CSV file say so when a person gave the address. The stamp doesn't.")

            Heading("Photos from before a reinstall or update")
            Para(
                "Removing GeoImage leaves your photos in the GeoImage folder, but Android stops letting the " +
                    "app see them. After installing again, or updating from an older version, tap Show them on the card at the top of Preview " +
                    "and allow access to photos and videos. GeoImage puts them back in Preview with their " +
                    "place and time. Settings, then Saving, then Show earlier photos does the same. Android " +
                    "asks for your OK before GeoImage deletes one of these older photos. If they still don't " +
                    "show, open GeoImage in Android's settings, then Permissions, then Photos and videos, and " +
                    "choose Allow all. If it already says Allowed, choose Don't allow first, then Allow all."
            )

            Heading("Looking through your captures")
            Para(
                "Tap a photo in Preview to open it, then swipe left for older captures and right for newer " +
                    "ones. The line under the photo shows where you are, like 3 of 12."
            )

            Heading("Settings in sections or on one page")
            Para(
                "At the top right of Settings, two small buttons switch the layout. The squares show settings " +
                    "in short sections. The list shows every setting on one long page, the way it used to look. " +
                    "GeoImage remembers your choice."
            )

            Heading("Before and after photos")
            Para(
                "Open a photo in Preview and tap the compare button at the top. The camera shows that photo " +
                    "faintly, so you can stand in the same spot and line up the new one. Take the photo, and " +
                    "GeoImage saves it plus one picture with both side by side, labelled with their dates."
            )

            Heading("How much Google is used")
            Para(
                "With Google Maps and your own key, Settings under Map shows this month's map pictures and " +
                    "address lookups against Google's free monthly allowance. It only counts this phone; " +
                    "Google Cloud console has the full count for your key."
            )

            Heading("Locking the location")
            Para(
                "Indoors, GPS can drift by tens of metres. Open the menu at the top right and tap Lock to " +
                    "keep the current position for every photo. Tap the Location locked label to unlock."
            )

            Heading("Exporting your captures")
            Para(
                "In Reports, tap Export. Pick a spreadsheet (CSV), a map file (KML), Google Earth with your " +
                    "photos in the pins (KMZ), or all photos and videos in one zip file."
            )

            Heading("Recording a route")
            Para(
                "Open the menu at the top right and tap Route. GeoImage records where you go, even with " +
                    "the screen off, and shows a notification while it does. Tap the label on the camera, " +
                    "Route again, or Stop in the notification to finish. Routes are in Reports: tap one to " +
                    "see it on the map, or share it as a GPX file for other map apps."
            )

            Heading("Backing up to Google Drive")
            Para(
                "Settings, then Backup, then Back up now, sends all your captures to Google Drive or any cloud app on " +
                    "your phone. Pick Drive in the list, then a folder."
            )
            Para(
                "Auto upload to Google Drive sends each new photo and video to a GeoImage folder in your " +
                    "Drive by itself, on Wi-Fi unless you change that. The first time, Google asks you to " +
                    "let GeoImage add files to your Drive. GeoImage can only see the files it uploads."
            )
            Para(
                "Auto upload needs a free Google sign-in key for GeoImage, set up once by whoever builds the " +
                    "app. Without it, switching it on says that sign-in isn't set up. The steps are in the " +
                    "README on GitHub, under Google Drive uploads."
            )

            Heading("Updates")
            Para(
                "GeoImage looks for a newer release once a day. When one is out, tap Update now. It downloads " +
                    "inside the app, then tap Install. The first time, Android asks you to allow installs " +
                    "from GeoImage. Turn the check off, or check now, in Settings under Updates."
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Heading(text: String) {
    Spacer(Modifier.height(16.dp))
    Text(text, style = MaterialTheme.typography.titleMedium)
    HorizontalDivider(Modifier.padding(vertical = 6.dp))
}

@Composable
private fun Para(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
private fun Step(number: Int, text: String) {
    Row(Modifier.padding(bottom = 8.dp)) {
        Text("$number.", fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Tip(problem: String, fix: String) {
    Column(Modifier.padding(bottom = 8.dp)) {
        Text(problem, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
        Text(fix, color = Muted, style = MaterialTheme.typography.bodyMedium)
    }
}
