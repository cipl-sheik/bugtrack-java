pluginManagement {
  repositories {
    // Prefer local SAGP artifact if one exists; otherwise fall back to libs.versions.toml.
    if (providers.gradleProperty("useSagp").isPresent) {
      mavenLocal {
        content {
          includeGroup("com.ciplnew.bugtracking")
          includeGroup("com.ciplnew.bugtracking.android.gradle")
        }
      }
    }
    mavenCentral()
    gradlePluginPortal()
    google()
  }

  // Every build in a composite must use the same AGP, so each build's settings applies the AGP
  // matrix job's override.
  System.getenv("VERSION_AGP")?.let { agpVersion ->
    resolutionStrategy {
      eachPlugin {
        if (requested.id.id.startsWith("com.android")) {
          useVersion(agpVersion)
        }
      }
    }
  }
}

plugins {
  id("com.gradle.develocity") version "4.6.1"
  id("com.gradle.common-custom-user-data-gradle-plugin") version "2.8.0"
}

develocity {
  buildScan {
    termsOfUseUrl.set("https://gradle.com/help/legal-terms-of-use")
    termsOfUseAgree.set("yes")
  }
}

dependencyResolutionManagement {
  repositories {
    google()
    mavenCentral()
    mavenLocal()
  }
  versionCatalogs {
    create("libs") {
      from(files("../gradle/libs.versions.toml"))
      // gradle.properties links to the SDK build's, so versionName is the SDK version.
      version("bugtracking", providers.gradleProperty("versionName").get())
    }
  }
}

rootProject.name = "bugtracking-android-integration-tests"

includeBuild("..")

// For the com.ciplnew.bugtracking.spotless and com.ciplnew.bugtracking.jdk-target convention plugins.
includeBuild("../build-logic")

include("bugtracking-samples-android")

include("bugtracking-uitest-android")

include("bugtracking-uitest-android-critical")

include("bugtracking-uitest-android-macrobenchmark")

include("test-app-size")

include("nav3-built-in-mappers-r8-app")

include("nav3-built-in-mappers-r8-tests")
