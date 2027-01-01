import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// The private release key settings (see signingConfigs). Null when absent or incomplete.
// Nothing here is ever printed: only the names of missing settings and the file's path.
val releaseKeyPropsPath: String = System.getenv("RGF_KEYSTORE_PROPERTIES")
    ?: (System.getProperty("user.home") + "/.rgfsetup/keystore.properties")
val releaseKeyValues: Map<String, String> = run {
    val m = mutableMapOf<String, String>()
    val f = File(releaseKeyPropsPath)
    if (f.isFile) {
        val p = Properties()
        f.inputStream().use { p.load(it) }
        for (k in listOf("storeFile", "storePassword", "keyAlias", "keyPassword"))
            p.getProperty(k)?.trim()?.takeIf { it.isNotEmpty() }?.let { m[k] = it }
    }
    mapOf("storeFile" to "RGF_KEYSTORE_FILE", "storePassword" to "RGF_KEYSTORE_PASSWORD",
        "keyAlias" to "RGF_KEY_ALIAS", "keyPassword" to "RGF_KEY_PASSWORD").forEach { (k, env) ->
        if (m[k] == null) System.getenv(env)?.takeIf { it.isNotEmpty() }?.let { m[k] = it }
    }
    m
}
val releaseKeyProblem: String = run {
    val missing = listOf("storeFile", "storePassword", "keyAlias", "keyPassword").filter { releaseKeyValues[it] == null }
    val store = releaseKeyValues["storeFile"]?.let { File(it) }
    when {
        missing.isNotEmpty() -> "RGF Setup release build: no signing key settings. Put storeFile, storePassword, keyAlias " +
            "and keyPassword in $releaseKeyPropsPath (outside the project), or set RGF_KEYSTORE_FILE, RGF_KEYSTORE_PASSWORD, " +
            "RGF_KEY_ALIAS and RGF_KEY_PASSWORD. Missing: " + missing.joinToString()
        store != null && !store.isFile -> "RGF Setup release build: the keystore (storeFile) isn't there: ${store.path}"
        else -> ""
    }
}
val haveReleaseKey: Boolean = releaseKeyProblem.isEmpty()

android {
    namespace = "com.example.sdcardautoloadforandroidsetup"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        // Owner, 27 Nov: the installed package. The Kotlin namespace (source packages, R, BuildConfig, ShellTapMain) stays
        // com.example.sdcardautoloadforandroidsetup: only the applicationId is what Android and the shell see.
        applicationId = "com.retrogodfox.rgfsetup"
        minSdk = 28 // 76u: Retroid Pocket 2+ (Android 9). Android 10+ calls are guarded.
        // 31 Dec 2026: 36, not 37. On Android 17 an app built for 37 gets a "Choose a device to connect" box instead of the Wireless debugging port (pairing stuck).
        targetSdk = 36
        versionCode = 96
        versionName = "test 76y99zzzq"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") } // handhelds are ARM: no x86 libraries (owner, 27 Nov)
        // Developer test hooks (adb test commands, tap test broadcasts, script files). Off in
        // tester and release builds: build testers with -PtesterBuild.
        buildConfigField("boolean", "TEST_HOOKS", (project.findProperty("testerBuild") == null).toString())
    }

    // Release signing (review finding 1). The key is NEVER in the project: its path, alias and
    // passwords come from a private file outside it (default <home>/.rgfsetup/keystore.properties,
    // or the file named by RGF_KEYSTORE_PROPERTIES) with storeFile=, storePassword=, keyAlias=,
    // keyPassword=, or from RGF_KEYSTORE_FILE, RGF_KEYSTORE_PASSWORD, RGF_KEY_ALIAS, RGF_KEY_PASSWORD.
    // Without them a release build stops with a clear message (checkReleaseKey below).
    signingConfigs {
        if (haveReleaseKey) create("release") {
            storeFile = file(releaseKeyValues.getValue("storeFile"))
            storePassword = releaseKeyValues.getValue("storePassword")
            keyAlias = releaseKeyValues.getValue("keyAlias")
            keyPassword = releaseKeyValues.getValue("keyPassword")
        }
    }

    buildTypes {
        release {
            // Production: no developer hooks (adb test intent, tap test broadcast, Download/tap
            // script files, crawler, "Tidy the card" page) and not debuggable.
            buildConfigField("boolean", "TEST_HOOKS", "false")
            isDebuggable = false
            // Owner, 27 Nov 15:0x: no code shrinking for the first release (R8 off; the app relies on
            // reflection and app_process). src/main/keepRules/rules.keep stays for later.
            isMinifyEnabled = false
            isShrinkResources = false
            if (haveReleaseKey) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core) // 23 Dec: was icons-extended (thousands of icons, most of the code size); 3 drawn in ui/RgfIcons.kt
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    // Wireless debugging: pair with this handheld's own adbd, so Shizuku isn't needed.
    implementation(libs.libadb.android)
    implementation(libs.conscrypt.android)
    implementation(libs.bouncycastle.pkix)
    // 23 Dec (OCR for apps that draw their own screens): ML Kit text recognition from Play services (~260 KB, model not bundled).
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")
    testImplementation(libs.junit)
    testImplementation("org.json:json:20250517") // build 72c: real org.json for the Obtainium import-file tests (Android's is a stub on the PC)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// A release build without the private key settings stops here with a clear message (never unsigned).
val checkReleaseKey = tasks.register("checkReleaseKey") {
    val msg: String = releaseKeyProblem // a plain local: the task keeps no script reference (configuration cache)
    inputs.property("problem", msg)
    doLast { if (msg.isNotEmpty()) throw GradleException(msg) }
}
tasks.configureEach { if (name == "preReleaseBuild") dependsOn(checkReleaseKey) }

// Build 72 (release candidate base, owner 28 Nov): the release build is "1.0.0", versionCode 100 (above every test build).
// Debug/tester builds keep versionName "test NN" from defaultConfig. Release = TEST_HOOKS false, not debuggable, signed
// only with the private key above (checkReleaseKey stops it otherwise). Build it with: gradlew app:assembleRelease
val releaseVersionName = "1.0.5"
// Owner, 12 Dec (1.0.3): the versionCode follows the name, so the two never drift apart again. "a.b.c" or "a.b.c.d" ->
// a*10000 + b*1000 + c*10 + d: 1.0.3 = 10030, a hotfix 1.0.3.1 = 10031, 1.0.4 = 10040, 1.1.0 = 11000. Every one is above the
// old codes (1.0.0 = 100, 1.0.1 = 102, 1.0.2 = 103), so each release still installs over the one before.
val releaseVersionCode: Int = run {
    val p = releaseVersionName.split('.').map { it.toInt() }
    require(p.size in 3..4 && p[1] < 10 && p[2] < 100 && p.getOrElse(3) { 0 } < 10) { "releaseVersionName must be a.b.c or a.b.c.d (b < 10, c < 100, d < 10)" }
    p[0] * 10000 + p[1] * 1000 + p[2] * 10 + p.getOrElse(3) { 0 }
}
androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.outputs.forEach { out ->
            out.versionName.set(releaseVersionName)
            out.versionCode.set(releaseVersionCode)
        }
    }
}
