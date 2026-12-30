// Checks the built-in BackStackEntryMappers in R8-minified release builds. See README.md.
import groovy.json.JsonSlurper

plugins {
  id("com.android.application")
  alias(libs.plugins.kotlin.android)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
}

val bugtrackingVersion = libs.versions.bugtracking.get()

// The unit tests in bugtracking-android-navigation3 run on the same versions, oldest first.
val kotlinxVersions =
  providers
    .fileContents(
      layout.settingsDirectory.file("../gradle/kotlinx-serialization-versions.json"),
    )
    .asText
    .map { json ->
      // An entry with pins is an object. The pins are for the unit tests' dependencies.
      (JsonSlurper().parseText(json) as List<*>).map { entry ->
        (if (entry is Map<*, *>) entry["version"] else entry) as String
      }
    }
    .get()

// Defaults to the oldest supported version, which has the fewest R8 rules. CI also runs the
// check with -Pnav3CheckKotlinx=latestStable.
val kotlinxVersion =
  when (val role = providers.gradleProperty("nav3CheckKotlinx").getOrElse("floor")) {
    "floor" -> kotlinxVersions.first()
    "latestStable" -> kotlinxVersions.last { '-' !in it }
    else -> error("nav3CheckKotlinx must be floor or latestStable, but was $role.")
  }

// kotlinx.serialization 1.10.0+ supplies R8 rules for named companions, so naming must succeed
// without app keep rules. Older releases may return the name or /unknown, depending on R8.
val namedCompanionAlwaysNamed =
  kotlinxVersion.split('.', '-').let { parts ->
    val major = parts[0].toInt()
    val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
    major > 1 || (major == 1 && minor >= 10)
  }

android {
  namespace = "com.ciplnew.bugtracking.tests.nav3.r8"
  compileSdk = libs.versions.compileSdk.get().toInt()
  compileSdkMinor = libs.versions.compileSdkMinor.get().toInt()

  defaultConfig {
    applicationId = "com.ciplnew.bugtracking.tests.nav3.r8"
    minSdk = libs.versions.minSdk.get().toInt()
    targetSdk = libs.versions.targetSdk.get().toInt()
    versionCode = 1
    versionName = "1.0"
    buildConfigField("boolean", "NAMED_COMPANION_ALWAYS_NAMED", "$namedCompanionAlwaysNamed")
  }

  signingConfigs {
    getByName("debug") {
      storeFile = file("../../debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro",
      )
      signingConfig = signingConfigs.getByName("debug")
    }
  }

  buildFeatures {
    buildConfig = true
    compose = true
  }

  androidComponents.beforeVariants { it.enable = it.buildType == "release" }
}

dependencies {
  implementation("io.github.cipl-sheik:bugtracking-android-navigation3:$bugtrackingVersion")
  // Lets the check initialize BugTrack with a logger that records the mapper's messages.
  implementation("io.github.cipl-sheik:bugtracking-android-core:$bugtrackingVersion")
  // compileOnly in bugtracking-android-navigation3; always available for apps that use Nav3.
  implementation(libs.androidx.compose.runtime)
  // Hosts BugTrackNavEffect, so the check reads names and reasons from what the SDK records. Compose
  // UI 1.7+ provides the LocalLifecycleOwner the effect reads, as it does in every Nav3 app.
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.ui)

  // Strict, so that no other dependency can raise the version the check runs against.
  implementation(libs.kotlinx.serialization.core) { version { strictly(kotlinxVersion) } }
}
