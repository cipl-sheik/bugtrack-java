plugins {
  id("com.android.application")
  id("com.ciplnew.bugtracking.android.gradle")
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
}

val bugtrackingVersion = libs.versions.bugtracking.get()

android {
  namespace = "com.ciplnew.bugtracking.tests.size"
  compileSdk = libs.versions.compileSdk.get().toInt()
  compileSdkMinor = libs.versions.compileSdkMinor.get().toInt()

  defaultConfig {
    applicationId = "com.ciplnew.bugtracking.tests.size"
    minSdk = libs.versions.minSdk.get().toInt()
    targetSdk = libs.versions.targetSdk.get().toInt()
    versionCode = 1
    versionName = bugtrackingVersion
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      ndk {
        abiFilters.clear()
        abiFilters.add("arm64-v8a")
      }
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  androidComponents.beforeVariants {
    it.enable = it.buildType != "debug"
  }
}

configurations.configureEach {
  exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
  exclude(group = "androidx.core")
  exclude(group = "androidx.lifecycle")
}

dependencies {
  implementation("io.github.cipl-sheik:bugtracking-android:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-android-timber:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-android-sqlite:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-okhttp:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-compose:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-android-fragment:$bugtrackingVersion")
}

bugtracking {
  org.set("bugtracking-sdks")
  projectName.set("bugtracking-android")
  authToken.set(System.getenv("BUGTRACK_AUTH_TOKEN"))
  includeProguardMapping.set(false)
  tracingInstrumentation.enabled.set(false)
  includeDependenciesReport.set(false)
  telemetry.set(false)
  autoInstallation.enabled.set(false)
  val authTokenPresent =
    providers.environmentVariable("BUGTRACK_AUTH_TOKEN").map { it.isNotBlank() }.getOrElse(false)
  distribution.enabled.set(authTokenPresent)
  sizeAnalysis.enabled.set(authTokenPresent)
}
