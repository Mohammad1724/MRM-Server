plugins {
 id("com.android.application")
 id("org.jetbrains.kotlin.android")
 id("org.jetbrains.kotlin.plugin.compose")
}

// Stable signing: CI decrypts signing/keystore.enc (or generates and
// commits it on first run) into a runner temp file and passes its path
// plus ANDROID_KEYSTORE_PASSWORD. Alias defaults to mrm-server and the
// key password defaults to the store password. Without them (local dev
// or a fork PR, where the secret is withheld) debug builds fall back to
// the ephemeral debug key and release builds are unsigned; neither
// installs over the stable-signed CI release.
val stableKeystorePath = System.getenv("ANDROID_KEYSTORE_PATH")
val hasStableSigning = !stableKeystorePath.isNullOrBlank() && file(stableKeystorePath).exists()
val stableStorePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")

android {
 namespace="com.mrm.server"; compileSdk=36
 defaultConfig {
  applicationId="com.mrm.server"; minSdk=26; targetSdk=36; versionCode=89; versionName="1.4.58"
  // Phase F: on-device UI tests (androidTest). Compilation is verified in CI;
  // running them needs a device because this project has no emulator job.
  testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
 }
 signingConfigs {
  if (hasStableSigning) {
   create("stable") {
    storeFile = file(stableKeystorePath!!)
    storePassword = stableStorePassword
    keyAlias = System.getenv("ANDROID_KEY_ALIAS")?.takeIf { it.isNotBlank() } ?: "mrm-server"
    keyPassword = System.getenv("ANDROID_KEY_PASSWORD")?.takeIf { it.isNotBlank() } ?: stableStorePassword
   }
  }
 }
 buildTypes {
  debug { if (hasStableSigning) signingConfig = signingConfigs.getByName("stable") }
  release {
   // 1.0 ships a real release build: never debuggable.
   isDebuggable = false
   // Minify/shrink stay OFF for 1.0 on purpose: JSch and WorkManager
   // rely on reflection and R8 keep rules for them are untested here;
   // a shrunken build that breaks SSH or background checks on the
   // phone is worse than a larger APK. Revisit with on-phone testing.
   isMinifyEnabled = false
   isShrinkResources = false
   if (hasStableSigning) signingConfig = signingConfigs.getByName("stable")
  }
 }
 compileOptions { sourceCompatibility=JavaVersion.VERSION_17; targetCompatibility=JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget="17" }
 // Phase H: lint runs on every push and the CI summary prints how many findings of
 // each severity exist, plus a sample location for every id.
 // checkReleaseBuilds=false keeps assembleRelease from running lint a second time.
 lint {
  // Errors fail the build; warnings never do. The first full run found six errors,
  // all of which are now resolved, so this can bite from here on.
  abortOnError = true
  checkReleaseBuilds = false
  xmlReport = true
  textReport = true
  checkDependencies = false
 }
 buildFeatures { compose=true }
 packaging {
  resources {
   excludes += "/META-INF/{AL2.0,LGPL2.1}"
   // jspecify (pulled in by core-ktx) and jsch both ship a JPMS
   // OSGI-INF/MANIFEST.MF under META-INF/versions/9, which merge rejects as
   // duplicate. That file is irrelevant on Android (it describes Java modules),
   // so one copy is dropped rather than the dependency removed.
   pickFirsts += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
  }
 }
}
dependencies {
// Lint's GradleDependency nag wants the newest version of these four, and the
// newest is not usable here: androidx.core 1.20.0, compose-ui 1.13.1 (BOM
// 2026.12.00), activity-compose 1.13.1 and work 2.12.0 all declare "requires
// Android Gradle plugin 9.1.0 or higher" and compileSdk 37 (verified in run
// 53178424763, see PHASE-H-REPORT §2.14). That is a toolchain migration of its
// own, so these lines are pinned one step below it, on purpose.
//noinspection GradleDependency
 implementation("androidx.core:core-ktx:1.17.0")
//noinspection GradleDependency
 implementation("androidx.activity:activity-compose:1.10.1")
//noinspection GradleDependency
 implementation(platform("androidx.compose:compose-bom:2025.04.01"))
 implementation("androidx.compose.ui:ui")
 // @Preview lives in the main source set (design-system preview), so
 // release compilation needs the annotation too, not just debug.
 implementation("androidx.compose.ui:ui-tooling-preview")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.compose.material:material-icons-extended")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
//noinspection GradleDependency
 implementation("androidx.work:work-runtime-ktx:2.11.0")
 implementation("androidx.biometric:biometric:1.4.0")
 // Maintained JSch fork: SOCKS5 + HTTP CONNECT proxy support for SSH.
 implementation("com.github.mwiede:jsch:0.2.24")
 testImplementation("junit:junit:4.13.2")
 // Phase F: test-only UI harness. Nothing here ships in the APK.
//noinspection GradleDependency
 androidTestImplementation(platform("androidx.compose:compose-bom:2025.04.01"))
 androidTestImplementation("androidx.compose.ui:ui-test-junit4")
 androidTestImplementation("androidx.test.ext:junit:1.3.0")
 debugImplementation("androidx.compose.ui:ui-test-manifest")
}
