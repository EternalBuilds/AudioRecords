import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Code shared by EternalBuilds apps: the settings look (grouped cards), the fast scroller, and
// helpers for automatic backups. Kept free of any app's names so it can move to its own repo.

plugins {
  alias(libs.plugins.android.library)
  alias(libs.plugins.kotlin.compose)
}

android {
  namespace = "io.github.eternalbuilds.kit"
  compileSdk { version = release(37) }

  defaultConfig { minSdk = 29 }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  kotlin { compilerOptions { jvmTarget = JvmTarget.JVM_11 } }
  buildFeatures { compose = true }
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  testImplementation(libs.junit)
}
