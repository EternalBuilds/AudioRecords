import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  // Lists the libraries this app uses, for the Licenses page.
  alias(libs.plugins.aboutLibraries)
}

android {
  namespace = "io.github.eternalbuilds.audiorecords"
  compileSdk { version = release(37) }

  defaultConfig {
    applicationId = "io.github.eternalbuilds.audiorecords"
    // Android 10: scoped storage and MediaStore.Audio's RELATIVE_PATH.
    minSdk = 29
    targetSdk = 37
    versionCode = 1
    versionName = "1.0.0"
    base.archivesName = "Audio-Records-v$versionName"
  }

  buildTypes {
    release {
      // For trying a shrunk build on a device: ./gradlew assembleRelease -PdebugSigned
      if (providers.gradleProperty("debugSigned").isPresent) signingConfig = signingConfigs.getByName("debug")
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  kotlin { compilerOptions { jvmTarget = JvmTarget.JVM_11 } }
  buildFeatures { compose = true }

  packaging { dex { useLegacyPackaging = true } }

  dependenciesInfo {
    includeInApk = false
    includeInBundle = false
  }
}

dependencies {
  implementation(project(":kit"))
  implementation(libs.androidx.work.runtime)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.kotlinx.serialization.json)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
}
