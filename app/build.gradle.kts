import com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension
import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
  alias(libs.plugins.firebase.crashlytics)
}

val appVersionCode = providers.gradleProperty("appVersionCode").orNull?.toIntOrNull() ?: 55
val appVersionName = providers.gradleProperty("appVersionName").orNull ?: "1.39.0"
require(appVersionCode in 1..2_100_000_000) { "Invalid appVersionCode: $appVersionCode" }
require(Regex("[0-9]+[.][0-9]+[.][0-9]+").matches(appVersionName)) { "Invalid appVersionName: $appVersionName" }

android {
  namespace = "com.example"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "com.wawasan.hub"
    minSdk = 24
    targetSdk = 37
    versionCode = appVersionCode
    versionName = appVersionName

    buildConfigField("String", "BACKEND_BASE_URL", "\"https://restoran-wawasan-bio.onrender.com\"")
    buildConfigField("String", "FIREBASE_PROJECT_ID", "\"restoran-wawasan\"")

    // Every phone and the emulator; the map brings its own part for each.
    ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      // Leaves out the code and pictures that the app never uses. This is the APK people install.
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
      // Lets Crashlytics turn the shortened names in a crash back into the code's own.
      configure<CrashlyticsExtension> { mappingFileUploadEnabled = file("google-services.json").exists() }
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
    // The release build with the debug key, to try on a phone or the emulator without the release key.
    // Closed to debugging tools and much smoother, because Android does not optimise debuggable Compose apps.
    create("daily") {
      initWith(getByName("release"))
      signingConfig = signingConfigs.getByName("debugConfig")
      matchingFallbacks += "release"
      configure<CrashlyticsExtension> { mappingFileUploadEnabled = false }
    }
  }
  // The app speaks English and Malay. Without this the libraries bring every language, and Android
  // answered "en" with Google's test language, full of invisible marks that TalkBack stumbles on.
  androidResources { localeFilters += listOf("en", "ms") }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  // Packed into the APK: a third of the size to download.
  packaging { jniLibs { useLegacyPackaging = true } }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      // -Pscreens=approve keeps the pictures of the screens as they are now. See Looks.kt.
      all { test ->
        // The log then says which screen looks different, not only that a test failed.
        test.testLogging {
          exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
          showStackTraces = false
        }
        providers.gradleProperty("screens").orNull?.let {
          check(System.getenv("CI") == null) { "Pictures are approved by a person, never by the build." }
          test.systemProperty("screens", it)
        }
      }
    }
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  implementation(libs.firebase.crashlytics)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.coil.compose)
  implementation(libs.converter.moshi)
  // Phase 2: Existing Firestore (default) read-only real-time listeners
  implementation(libs.firebase.firestore)

  // Phase 1: Firebase Auth + Google Sign-In via Jetpack Credential Manager
  implementation(libs.firebase.auth)
  implementation(libs.firebase.messaging)
  implementation(libs.androidx.glance.appwidget)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.maplibre)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.logging.interceptor)
  implementation(libs.moshi)
  implementation(libs.okhttp)
  implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.moshi.kotlin.codegen)
}
