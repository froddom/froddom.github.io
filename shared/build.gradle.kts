import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/**
 * Session 24: the whole game (domain rules, real-time engine, persistence front end and every Compose screen) as one
 * Kotlin Multiplatform module. `android` is consumed by the `:app` module (MainActivity only); `wasmJs` builds the
 * browser edition (`./gradlew :shared:wasmJsBrowserDistribution`, copied into `docs/` by `:shared:publishWebToDocs`).
 */
plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.android.kotlin.multiplatform.library)
  alias(libs.plugins.compose.multiplatform)
  alias(libs.plugins.compose.compiler)
}

kotlin {
  jvmToolchain(17)

  android {
    namespace = "com.example.froddom.shared"
    compileSdk = 37
    minSdk = 26
    // Compose resources (the sprites) are packaged as Android assets.
    androidResources { enable = true }
    withHostTest {}
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
  }

  @OptIn(ExperimentalWasmDsl::class)
  wasmJs {
    outputModuleName.set("froddom")
    browser {
      commonWebpackConfig { outputFileName = "froddom.js" }
    }
    binaries.executable()
  }

  sourceSets {
    commonMain.dependencies {
      implementation(compose.runtime)
      implementation(compose.foundation)
      implementation(compose.material3)
      implementation(compose.ui)
      implementation(compose.components.resources)
      implementation(libs.jetbrains.lifecycle.viewmodel.compose)
      implementation(libs.jetbrains.lifecycle.runtime.compose)
      implementation(libs.kotlinx.coroutines.core)
    }
    androidMain.dependencies {
      implementation(libs.androidx.activity.compose)
      implementation(libs.androidx.datastore.preferences)
      implementation(libs.kotlinx.coroutines.android)
    }
    wasmJsMain.dependencies {
      implementation(libs.kotlinx.browser)
    }
    getByName("androidHostTest").dependencies {
      implementation(libs.junit)
      implementation(libs.kotlinx.coroutines.test)
    }
  }
}

compose.resources {
  packageOfResClass = "com.example.froddom.resources"
  publicResClass = false
  generateResClass = always
}

// `./gradlew testDebugUnitTest` (the command CLAUDE.md and CI use) also runs the 357+ game tests, which live here now.
tasks.register("testDebugUnitTest") {
  group = "verification"
  description = "Runs the shared module's JVM host tests (alias of testAndroidHostTest)."
  dependsOn("testAndroidHostTest")
}

/** Builds the production Wasm bundle and replaces `docs/` (GitHub Pages) with it (no source map), keeping `docs/CNAME` if present. */
tasks.register<Sync>("publishWebToDocs") {
  group = "distribution"
  description = "Copies the wasmJs production distribution into docs/ for GitHub Pages."
  dependsOn("wasmJsBrowserDistribution")
  from(layout.buildDirectory.dir("dist/wasmJs/productionExecutable")) { exclude("*.map") }
  // GitHub Pages: serve the files as they are (no Jekyll pass).
  from(layout.projectDirectory.file("src/wasmJsMain/pages/.nojekyll"))
  into(rootProject.layout.projectDirectory.dir("docs"))
  preserve { include("CNAME") }
}

// Kotlin 2.3.20 bug: compiling the wasmJs klib over the previous one in its output directory crashes the klib checker
// (ArrayIndexOutOfBoundsException in WasmIrFileMetadata.fromByteArray, no source location). Start every Wasm compile from
// an empty directory and no working caches; gradle.properties also keeps it non-incremental.
tasks.named("compileKotlinWasmJs") {
  // Local Files (configuration-cache safe): the previous klib and the compile's working caches.
  val klibDir = layout.buildDirectory.dir("classes/kotlin/wasmJs/main").get().asFile
  val workDir = layout.buildDirectory.dir("kotlin/compileKotlinWasmJs").get().asFile
  doFirst { klibDir.deleteRecursively(); workDir.deleteRecursively() }
}
