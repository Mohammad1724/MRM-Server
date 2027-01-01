plugins {
 id("com.android.application") version "8.9.1" apply false
 id("org.jetbrains.kotlin.android") version "2.0.21" apply false
 // Kotlin 2.x compiles Compose through its own plugin; without it the old
 // composeOptions.kotlinCompilerExtensionVersion is ignored and the build fails.
 id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}
