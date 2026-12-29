import java.io.StringReader
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.kotlin.serialization)
}

val hasGoogleServicesConfig = listOf(
  "google-services.json",
  "src/debug/google-services.json",
  "src/release/google-services.json"
).any { file(it).exists() }

// Firebase Messaging remains a production dependency. The Google Services plugin is
// applied whenever the real production config is present. Unit tests, lint and compile-only
// CI tasks may run without the file; every installable APK/AAB workflow validates and requires it.
val packagingTasksRequested = gradle.startParameter.taskNames.any { taskName ->
  val task = taskName.substringAfterLast(':')
  task.startsWith("assemble", ignoreCase = true) ||
    task.startsWith("bundle", ignoreCase = true) ||
    task.startsWith("install", ignoreCase = true)
}

if (hasGoogleServicesConfig) {
  apply(plugin = libs.plugins.google.services.get().pluginId)
} else {
  if (packagingTasksRequested) {
    throw GradleException(
      "Missing production Firebase Android configuration. Installable APK/AAB builds require " +
        "the real app/google-services.json for com.aistudio.madarfamily.xqrmkp. " +
        "Restore it from GOOGLE_SERVICES_JSON_BASE64; FCM must remain enabled."
    )
  }
  logger.warn(
    "Firebase config is not present: running a test/lint/compile-only task without " +
      "the Google Services plugin. No installable APK/AAB may be produced without the real config."
  )
}

fun loadPropertiesMap(content: String?): Map<String, String> {
  if (content.isNullOrBlank()) return emptyMap()
  val props = Properties()
  props.load(StringReader(content))
  return props.stringPropertyNames().associateWith { props.getProperty(it).orEmpty().trim() }
}

fun loadDotEnvMap(content: String?): Map<String, String> {
  if (content.isNullOrBlank()) return emptyMap()
  val result = mutableMapOf<String, String>()
  content.lineSequence().forEach { rawLine ->
    val line = rawLine.trim()
    if (line.isEmpty() || line.startsWith("#")) return@forEach
    val cleaned = if (line.startsWith("export ")) line.removePrefix("export ").trim() else line
    val idx = cleaned.indexOf('=')
    if (idx <= 0) return@forEach
    val key = cleaned.substring(0, idx).trim()
    var value = cleaned.substring(idx + 1).trim()
    if ((value.startsWith("\"") && value.endsWith("\"") && value.length >= 2) ||
      (value.startsWith("'") && value.endsWith("'") && value.length >= 2)
    ) {
      value = value.substring(1, value.length - 1)
    }
    if (key.isNotEmpty()) {
      result[key] = value
    }
  }
  return result
}

val localPropertiesText = providers.fileContents(
  rootProject.layout.projectDirectory.file("local.properties"),
).asText.orElse("")

val dotEnvText = providers.fileContents(
  rootProject.layout.projectDirectory.file(".env"),
).asText.orElse("")

// Strict priority order:
// 1. Gradle properties (-P)
// 2. Environment variables
// 3. local.properties (if present locally, never committed)
// 4. .env (if present locally, never committed)
// 5. Empty string (never reads .env.example or placeholder constants)
fun configValue(name: String): String {
  val fromGradle = providers.gradleProperty(name).orNull?.trim().orEmpty()
  if (fromGradle.isNotEmpty()) return fromGradle

  val fromEnv = providers.environmentVariable(name).orNull?.trim().orEmpty()
  if (fromEnv.isNotEmpty()) return fromEnv

  val fromLocalProps = loadPropertiesMap(localPropertiesText.get())[name]?.trim().orEmpty()
  if (fromLocalProps.isNotEmpty()) return fromLocalProps

  val fromDotEnv = loadDotEnvMap(dotEnvText.get())[name]?.trim().orEmpty()
  if (fromDotEnv.isNotEmpty()) return fromDotEnv

  return ""
}

fun quoteBuildConfig(value: String): String =
  "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

// MADAR FAMILY production connection. This is a Supabase publishable key (safe for Android clients);
 // it is NOT a service-role or secret key. Database access remains protected by Auth + RLS.
 // Local Gradle properties/environment/local.properties/.env can override these defaults.
val supabaseUrl = configValue("SUPABASE_URL").ifBlank {
  "https://oknpfsvmopdsgsfbbdcs.supabase.co"
}
val supabaseAnonKey = configValue("SUPABASE_ANON_KEY").ifBlank {
  "sb_publishable_A2v_-bSRxq1K0KDKXUjnCw_BiivScUp"
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.madarfamily.xqrmkp"
    minSdk = 24
    targetSdk = 36
    // Play upload codes are supplied by the release workflow; local builds keep a safe fallback.
    versionCode = providers.gradleProperty("VERSION_CODE").orNull?.toIntOrNull()
      ?: providers.environmentVariable("VERSION_CODE").orNull?.toIntOrNull()
      ?: 1
    versionName = providers.gradleProperty("VERSION_NAME").orNull
      ?: providers.environmentVariable("VERSION_NAME").orNull
      ?: "1.0"

    // BuildConfig carries only the public Supabase URL and publishable client key.
    // Local overrides are resolved first; safe TeacherHub production defaults are used otherwise.
    // Never put a service-role key or any server-side secret in these fields.
    buildConfigField("String", "SUPABASE_URL", quoteBuildConfig(supabaseUrl))
    buildConfigField("String", "SUPABASE_ANON_KEY", quoteBuildConfig(supabaseAnonKey))

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  val debugKeystoreFile = rootProject.file("debug.keystore")

  signingConfigs {
    if (debugKeystoreFile.exists()) {
      create("debugConfig") {
        storeFile = debugKeystoreFile
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
      }
    }
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = System.getenv("KEY_ALIAS") ?: "upload"
      keyPassword = System.getenv("KEY_PASSWORD")?.takeIf { it.isNotBlank() } ?: System.getenv("STORE_PASSWORD")
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      if (debugKeystoreFile.exists()) {
        signingConfig = signingConfigs.getByName("debugConfig")
      }
    }
  }
  compileOptions {
    // Provide java.time and other supported Java APIs on Android API 24+.
    isCoreLibraryDesugaringEnabled = true
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all {
        // Keep Robolectric UI tests isolated: Compose semantics state must not leak across classes.
        it.maxHeapSize = "2g"
        it.forkEvery = 1
        it.maxParallelForks = 1
        // Compose + Robolectric retain framework trace/message state between test classes.
        // Fork each test class into a fresh worker to prevent that state from accumulating
        // until the test JVM runs out of heap. Keep workers serial on hosted CI.
        it.forkEvery = 1
        it.maxHeapSize = "1g"
        it.maxParallelForks = 1

        // Keep local development offline when the pre-cached Android SDK jar exists.
        // GitHub-hosted runners do not have that local Maven cache, so use Maven
        // Central's canonical hostname for Robolectric's runtime SDK downloads.
        it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2/")

        val localRoboDir = file("/home/appuser/.m2/repository/org/robolectric/android-all-instrumented/16-robolectric-13921718-i7")
        if (localRoboDir.exists()) {
          it.systemProperty("robolectric.offline", "true")
          it.systemProperty("robolectric.dependency.dir", localRoboDir.absolutePath)
        }
      }
    }
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configuration values are resolved explicitly above without the Secrets Gradle Plugin
// so .env.example never overwrites BuildConfig fields.

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  // Required because the app uses java.time while supporting Android API 24.
  coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  implementation(libs.firebase.messaging)
  // Local QR rendering keeps student attendance codes available without internet.
  implementation("com.google.zxing:core:3.5.3")
  implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
  // Full document capture, automatic perspective crop and optional gallery import.
  implementation(libs.play.services.mlkit.document.scanner)
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.work.runtime)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(platform(libs.supabase.bom))
  implementation(libs.supabase.postgrest)
  implementation(libs.supabase.auth)
  implementation(libs.supabase.storage)
  implementation(libs.supabase.realtime)
  implementation(libs.supabase.functions)
  implementation(libs.ktor.client.android)
  implementation(libs.kotlinx.serialization.json)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  // Keep Robolectric's compile and runtime Compose APIs on the same BOM as the app.
  testImplementation(platform(libs.androidx.compose.bom))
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
  // Align debug-only Compose tooling and test manifest with the app runtime.
  debugImplementation(platform(libs.androidx.compose.bom))
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  ksp(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
