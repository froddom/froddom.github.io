import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
}

/**
 * Release signing (Session 9): `keystore/keystore.properties` (git-ignored, next to the git-ignored
 * `froddom-release.jks`) holds storeFile / storePassword / keyAlias / keyPassword. Without it, release
 * builds still assemble, just unsigned.
 */
val releaseKeys = rootProject.file("keystore/keystore.properties").takeIf { it.isFile }?.let { f ->
  Properties().apply { f.inputStream().use { load(it) } }
}

android {
  namespace = "com.example.froddom"
  compileSdk = 37
  defaultConfig {
    applicationId = "com.example.froddom"
    minSdk = 26
    targetSdk = 37
    // Session 25: one version for the APK and the title-screen label (gradle.properties `froddom.version`, e.g. 0.25 → 25; Session 100: 1.00 → 100, 1.07 → 107).
    val froddomVersion = providers.gradleProperty("froddom.version").get()
    versionCode = froddomVersion.split('.').let { (it[0].toIntOrNull() ?: 0) * 100 + (it.getOrNull(1)?.toIntOrNull() ?: 0) }.coerceAtLeast(1)
    versionName = froddomVersion
  }
  signingConfigs {
    if (releaseKeys != null) {
      create("release") {
        storeFile = rootProject.file(releaseKeys.getProperty("storeFile"))
        storePassword = releaseKeys.getProperty("storePassword")
        keyAlias = releaseKeys.getProperty("keyAlias")
        keyPassword = releaseKeys.getProperty("keyPassword")
      }
    }
  }
  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      // Session 11: crunch the remaining PNGs (launcher mipmaps); sprites are already lossless WebP.
      isCrunchPngs = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      if (releaseKeys != null) signingConfig = signingConfigs.getByName("release")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = false
    shaders = false
  }
  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

/** Session 54: the release APK carries its version: `froddom-v0.54-release.apk`. Debug builds stay `app-debug.apk`. */
androidComponents {
  onVariants(selector().withBuildType("release")) { variant ->
    // AGP 9.0 keeps outputFileName on the implementation class only.
    variant.outputs.filterIsInstance<com.android.build.api.variant.impl.VariantOutputImpl>()
      .forEach { it.outputFileName.set(it.versionName.map { v -> "froddom-v$v-release.apk" }) }
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  // Session 24: the game itself (domain, engine, persistence, every Compose screen) lives in the multiplatform :shared module.
  implementation(project(":shared"))

  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.kotlinx.coroutines.android)

  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  debugImplementation(libs.androidx.compose.ui.tooling)

}
