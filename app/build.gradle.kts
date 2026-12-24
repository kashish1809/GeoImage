plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val tileUrl: String = (project.findProperty("geoimage.tileUrl") as String?)
    ?: "https://tile.openstreetmap.org/{z}/{x}/{y}.png"
val tileAttribution: String = (project.findProperty("geoimage.tileAttribution") as String?)
    ?: "© OpenStreetMap contributors"
// Satellite tiles have no free default; leave empty to hide the option.
val satelliteTileUrl: String = (project.findProperty("geoimage.satelliteTileUrl") as String?) ?: ""
val satelliteAttribution: String = (project.findProperty("geoimage.satelliteAttribution") as String?) ?: ""
// The GitHub repository whose releases the app checks for updates.
val updateRepo: String = (project.findProperty("geoimage.updateRepo") as String?) ?: "kashish1809/GeoImage"
// Terrain maps come from OpenTopoMap, which is free and needs no key.
val terrainTileUrl: String = (project.findProperty("geoimage.terrainTileUrl") as String?)
    ?: "https://tile.opentopomap.org/{z}/{x}/{y}.png"
val terrainAttribution: String = (project.findProperty("geoimage.terrainAttribution") as String?)
    ?: "© OpenStreetMap contributors, SRTM, © OpenTopoMap (CC-BY-SA)"

android {
    namespace = "io.github.kashish1809.geoimage"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.kashish1809.geoimage"
        minSdk = 26
        targetSdk = 35
        // 1.2.3 is 10203. See "Version numbers" in README.md.
        versionCode = 10301
        versionName = "1.3.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "TILE_URL_TEMPLATE", "\"$tileUrl\"")
        buildConfigField("String", "TILE_ATTRIBUTION", "\"$tileAttribution\"")
        buildConfigField("String", "SATELLITE_TILE_URL_TEMPLATE", "\"$satelliteTileUrl\"")
        buildConfigField("String", "SATELLITE_ATTRIBUTION", "\"$satelliteAttribution\"")
        buildConfigField("String", "TERRAIN_TILE_URL_TEMPLATE", "\"$terrainTileUrl\"")
        buildConfigField("String", "TERRAIN_ATTRIBUTION", "\"$terrainAttribution\"")
        buildConfigField("String", "UPDATE_REPO", "\"$updateRepo\"")
    }

    signingConfigs {
        // A fixed debug key, kept in the repo, so every test build has the same fingerprint.
        // Google sign-in (for Drive uploads) is tied to that fingerprint.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // Set by the release workflow from the repo's secrets. See "Signing key" in README.md.
        System.getenv("SIGNING_KEYSTORE_FILE")?.let { path ->
            create("release") {
                storeFile = file(path)
                storePassword = System.getenv("SIGNING_PASSWORD")
                keyAlias = "geoimage"
                keyPassword = System.getenv("SIGNING_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8 shrinks and optimises the code; release builds run much smoother than debug ones.
            isMinifyEnabled = true
            isShrinkResources = true
            // Without the release key, the debug key is used so `./gradlew installRelease` works for testing.
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.concurrent:concurrent-futures-ktx:1.2.0")

    val cameraX = "1.4.1"
    implementation("androidx.camera:camera-core:$cameraX")
    implementation("androidx.camera:camera-camera2:$cameraX")
    implementation("androidx.camera:camera-lifecycle:$cameraX")
    implementation("androidx.camera:camera-video:$cameraX")
    implementation("androidx.camera:camera-view:$cameraX")
    implementation("androidx.camera:camera-effects:$cameraX")

    implementation("com.google.android.gms:play-services-location:21.3.0")
    // Google sign-in for uploading to the user's Drive, and background uploads.
    implementation("com.google.android.gms:play-services-auth:21.3.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    // Builds the QR code on the Scan Location stamp. Only the encoder, no camera scanning.
    implementation("com.google.zxing:core:3.5.3")

    // Pannable map of all captures on the Reports screen (OpenStreetMap, no key)
    implementation("org.osmdroid:osmdroid-android:6.1.20")

    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-video:2.7.0")

    // Applies the Compose libraries' baseline profiles at install time, so screens start faster.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")

    testImplementation("junit:junit:4.13.2")
    // Android's own org.json is only a stub in unit tests; this is the real one.
    testImplementation("org.json:json:20240303")

    // Tests that run the app on an Android device or emulator. See .github/workflows/device-tests.yml.
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}
