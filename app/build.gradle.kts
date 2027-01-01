plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }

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
 namespace="com.mrm.server"; compileSdk=35
 defaultConfig {
  applicationId="com.mrm.server"; minSdk=26; targetSdk=35; versionCode=89; versionName="1.4.58"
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
 composeOptions { kotlinCompilerExtensionVersion="1.5.14" }
 packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}
dependencies {
 implementation("androidx.core:core-ktx:1.15.0")
 implementation("androidx.activity:activity-compose:1.9.3")
 // Kept at 2024.12.01 on purpose: Compose 1.8+ in newer BOMs needs the
 // Compose Compiler Gradle plugin and Kotlin 2.x, which is a toolchain
 // migration of its own, not a version bump.
 implementation(platform("androidx.compose:compose-bom:2024.12.01"))
 implementation("androidx.compose.ui:ui")
 // @Preview lives in the main source set (design-system preview), so
 // release compilation needs the annotation too, not just debug.
 implementation("androidx.compose.ui:ui-tooling-preview")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.compose.material:material-icons-extended")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
 implementation("androidx.work:work-runtime-ktx:2.10.0")
 implementation("androidx.biometric:biometric:1.1.0")
 // Maintained JSch fork: SOCKS5 + HTTP CONNECT proxy support for SSH.
 implementation("com.github.mwiede:jsch:0.2.24")
 testImplementation("junit:junit:4.13.2")
 // Phase F: test-only UI harness. Nothing here ships in the APK.
 androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
 androidTestImplementation("androidx.compose.ui:ui-test-junit4")
 // 1.3.x expects a newer compileSdk/AGP than this build uses;
 // revisit together with the targetSdk decision.
 androidTestImplementation("androidx.test.ext:junit:1.2.1")
 debugImplementation("androidx.compose.ui:ui-test-manifest")
}
