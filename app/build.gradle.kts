plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.capri.mobile"
    compileSdk = 35

    androidResources { noCompress += "nnue" }   // the 40 MB network is already dense; skip the slow compression

    defaultConfig {
        applicationId = "app.capri.mobile"
        minSdk = 26
        targetSdk = 34
        // The version lives in the VERSION file at the project root, written MAJOR.MINOR.PATCH like other apps: a big update raises the first
        // number (15 -> 16), a small feature the second (15.1), a fix the third (15.0.1). It is shown without trailing ".0" parts (15, 15.1, 15.0.1).
        // versionCode only has to rise with it, so every build still installs over the last one.
        // Plus signs at the end ("0.8.2++") are part of the shown name only.
        val raw = file("../VERSION").readText().trim()
        val plus = raw.substring(raw.trimEnd('+').length)
        val parts = raw.trimEnd('+').split(".").map { it.toIntOrNull() ?: 0 } + listOf(0, 0, 0)
        val (major, minor, patch) = parts
        // the base went up once (2.0m to 2.1m) so a lower shown number still installs over an earlier build
        versionCode = 2_100_000 + major * 10_000 + minOf(minor, 99) * 100 + minOf(patch, 99)
        // which GitHub run built this APK: two builds can show the same version, and the app must still know which is newer
        manifestPlaceholders["capriBuild"] = System.getenv("GITHUB_RUN_NUMBER") ?: "0"
        versionName = (if (patch != 0) "$major.$minor.$patch" else if (minor != 0) "$major.$minor" else "$major") + plus
    }
    // One fixed key for every build, so a new APK installs over the old one (a fresh random key each build would say "App not installed").
    signingConfigs {
        create("capri") {
            // Your own private key (GitHub secrets, see README "Signing") if set; otherwise the key in the repo, which is PUBLIC:
            // fine for testing, but anyone could sign an app that installs over yours.
            val own = System.getenv("CAPRI_KEYSTORE_FILE")
            storeFile = if (own != null && file(own).exists()) file(own) else file("capri.keystore")
            storePassword = System.getenv("CAPRI_KEYSTORE_PASSWORD") ?: "capri-mobile"
            keyAlias = System.getenv("CAPRI_KEY_ALIAS") ?: "capri"
            keyPassword = System.getenv("CAPRI_KEY_PASSWORD") ?: System.getenv("CAPRI_KEYSTORE_PASSWORD") ?: "capri-mobile"
        }
    }
    buildTypes {
        debug { signingConfig = signingConfigs.getByName("capri") }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("capri")
        }
    }
    // One small APK per CPU type instead of one giant APK carrying four copies of the AI runtimes (arm64, 32-bit arm, x86, x86_64).
    // Nearly every phone is arm64; older or 32-bit-only phones use the arm32 file.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
        }
    }
    packaging {
        // Compress the native libraries inside the APK: a smaller download (they are unpacked on install).
        jniLibs { useLegacyPackaging = true }
        resources {
            excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/*.version", "/META-INF/*.kotlin_module", "/META-INF/LICENSE*", "/META-INF/NOTICE*", "/META-INF/DEPENDENCIES", "DebugProbesKt.bin", "kotlin-tooling-metadata.json", "META-INF/versions/9/OSGI-INF/MANIFEST.MF")
        }
    }
    // Stockfish 11 (C++), built by the NDK into libstockfish.so. Skip it with  -PwithStockfish=false  (the app then plays with its own engine).
    if (project.findProperty("withStockfish") != "false") {
        defaultConfig {
            externalNativeBuild { cmake { arguments += listOf("-DANDROID_STL=c++_static") } }
        }
        externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt") } }
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// Mihon's helper functions, which extensions call, use context parameters
kotlin { compilerOptions { freeCompilerArgs.add("-Xcontext-parameters") } }

dependencies {
    testImplementation("junit:junit:4.13.2")
    // Mihon extensions are compiled against these; they are only used by the sandbox that runs them
    // 5.3 has the compression classes today's extensions call; 5.4 and later need a newer Android build tool
    implementation("com.squareup.okhttp3:okhttp:5.3.2")
    implementation("com.squareup.okhttp3:okhttp-brotli:5.3.2")
    implementation("com.squareup.okhttp3:okhttp-zstd:5.3.2")
    // the small JavaScript engine some sources use to read their site
    implementation("app.cash.quickjs:quickjs-android:0.9.2")
    implementation("org.jsoup:jsoup:1.24.1")
    implementation("io.reactivex:rxjava:1.3.8")
    implementation("uy.kohesive.injekt:injekt-core:1.16.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json-okio:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-protobuf:1.11.0")
    implementation("androidx.preference:preference:1.2.1")
    // Optional helper: one-tap permission set-up and shell fallbacks when Shizuku is running
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    // On-device models (.litertlm files), Google's LiteRT-LM runtime
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.19.0")
    // Runs Kokoro (the Windows version's voice) on the phone
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")
    // Reads the words on a game's screen on the phone (menus: PLAY, CONTINUE, READY...). The Latin model ships inside the app.
    implementation("com.google.mlkit:text-recognition:16.0.1")
    // Reads Japanese, Korean and Chinese on the screen too (visual novels), and translates on the phone with no brain and no internet once a language pack is downloaded
    implementation("com.google.mlkit:text-recognition-japanese:16.0.1")
    implementation("com.google.mlkit:text-recognition-korean:16.0.1")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("com.google.mlkit:language-id:17.0.6")
    implementation("com.google.android.gms:play-services-tasks:18.2.0")
    // The runtime's bytecode needs a newer coroutines than its POM says
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
}
