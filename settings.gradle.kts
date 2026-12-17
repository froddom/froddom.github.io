pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("androidx.*")
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google {
      content {
        includeGroupByRegex("androidx.*")
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
      }
    }
    mavenCentral()
    // Session 24: the Kotlin/Wasm browser build fetches Node.js, Yarn and Binaryen (wasm-opt) as Ivy artifacts. Declared
    // here, each limited to its own group, so the FAIL_ON_PROJECT_REPOS policy above can stay.
    exclusiveContent {
      forRepository {
        ivy("https://nodejs.org/dist") {
          name = "Node.js distributions"
          patternLayout { artifact("v[revision]/[artifact](-v[revision]-[classifier]).[ext]") }
          metadataSources { artifact() }
        }
      }
      filter { includeModule("org.nodejs", "node") }
    }
    exclusiveContent {
      forRepository {
        ivy("https://github.com/yarnpkg/yarn/releases/download") {
          name = "Yarn distributions"
          patternLayout { artifact("v[revision]/[artifact](-v[revision]).[ext]") }
          metadataSources { artifact() }
        }
      }
      filter { includeModule("com.yarnpkg", "yarn") }
    }
    exclusiveContent {
      forRepository {
        ivy("https://github.com/WebAssembly/binaryen/releases/download") {
          name = "Binaryen distributions"
          patternLayout { artifact("version_[revision]/[module]-version_[revision]-[classifier].[ext]") }
          metadataSources { artifact() }
        }
      }
      filter { includeModule("com.github.webassembly", "binaryen") }
    }
  }
}

plugins {
  id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "Froddom"

include(":shared")
include(":app")
