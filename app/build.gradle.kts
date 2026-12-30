plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

/** Offizielle Version aus RELEASE: JJJJ.MM[.X][.Y][-beta], X zählt Funktionen, Y Fehlerbehebungen. */
val releaseName = rootProject.file("RELEASE").readText().trim()
/** Aus der Version abgeleitet: JJMMXXXYY; eine Vorabversion liegt eins darunter. */
val code = Regex("""(\d{4})\.(\d{2})(?:\.(\d+))?(?:\.(\d+))?(-beta)?""").matchEntire(releaseName)!!.destructured.let { (y, m, x, f, beta) ->
    val feature = x.ifEmpty { "0" }.toInt()
    val fix = f.ifEmpty { "0" }.toInt()
    require(feature < 1000 && fix < 50) { "Version $releaseName passt nicht in den Versionscode" }
    ((y.toInt() - 2000) * 100 + m.toInt()) * 100_000 + feature * 100 + fix * 2 + if (beta.isEmpty()) 1 else 0
}

android {
    namespace = "de.weyer_eifel.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "de.weyer_eifel.app"
        minSdk = 31
        targetSdk = 36
        versionCode = code
        versionName = releaseName
    }
    androidResources {
        localeFilters += "de"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    buildTypes {
        release {
            // Unsigniert: signiert wird im Forgejo-Runner (tools/release.sh), der Schlüssel liegt nie im Repository
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    dependenciesInfo {
        includeInApk = false                                             // verschlüsselter Block nur für Google Play
        includeInBundle = false
    }
    packaging {
        resources.excludes += setOf("META-INF/*.kotlin_module", "META-INF/{AL2.0,LGPL2.1}", "META-INF/README.md", "META-INF/CHANGES", "DebugProbesKt.bin", "kotlin-tooling-metadata.json")
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true                       // Bildschirmfotos (Robolectric) brauchen Ressourcen und assets
        unitTests.all {
            it.systemProperty("roborazzi.test.record", "true")           // ScreensTest schreibt die Bilder nach app/build/bilder
            it.maxHeapSize = "1536m"
        }
    }
    lint {
        abortOnError = true
        checkReleaseBuilds = false
        disable += setOf("GradleDependency", "AndroidGradlePluginVersion", "NewerVersionAvailable", "OldTargetApi")
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.work:work-runtime:2.12.0")                  // Erinnerung an Termine
    implementation("androidx.camera:camera-camera2:1.7.0")
    implementation("androidx.camera:camera-lifecycle:1.7.0")
    implementation("androidx.camera:camera-view:1.7.0")
    implementation("com.google.zxing:core:3.5.4")                        // QR-Code lesen, rein auf dem Gerät
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    implementation("org.jsoup:jsoup:1.24.1")                             // Seiten von weyer-eifel.de für die Anzeige in der App aufbereiten
    implementation("io.coil-kt.coil3:coil-compose:3.7.0")                // Bilder laden
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("org.unifiedpush.android:connector:3.3.6")                  // Mitteilungen über eine Push-App
    implementation("org.unifiedpush.android:embedded-fcm-distributor:3.1.0")   // Google-Push auf Wunsch, ohne Firebase-Projekt

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
    // Bildschirmfotos der Oberfläche ohne Gerät
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.85.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.85.0")
    testImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
