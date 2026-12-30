import io.gitlab.arturbosch.detekt.Detekt
import org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
  id("com.android.library")
  alias(libs.plugins.kotlin.android)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.gradle.versions)
  alias(libs.plugins.kotlin.serialization)
  id("com.ciplnew.bugtracking.detekt")
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
  id("com.ciplnew.bugtracking.publish")
  id("com.ciplnew.bugtracking.api-validation")
  id("com.ciplnew.bugtracking.robolectric")
  id("com.ciplnew.bugtracking.dependency-matrix")
}

val kotlinxSerializationFloor =
  dependencyMatrix.oldestVersion("kotlinx-serialization-versions.json")

android {
  compileSdk = libs.versions.compileSdk.get().toInt()
  namespace = "com.ciplnew.bugtracking.compose.navigation3"

  defaultConfig {
    minSdk = libs.versions.minSdk.get().toInt()

    buildConfigField("String", "VERSION_NAME", "\"${project.version}\"")
  }

  buildTypes {
    getByName("release") { consumerProguardFiles("proguard-rules.pro") }
  }

  // AGP 9 only generates unit tests for the testBuildType. The debug variant is
  // disabled, so unit tests must target release to run at all.
  testBuildType = "release"

  kotlin {
    compilerOptions.jvmTarget = JVM_1_8
    compilerOptions.languageVersion = KotlinVersion.KOTLIN_1_9
    compilerOptions.apiVersion = KotlinVersion.KOTLIN_1_9
  }

  testOptions {
    unitTests.apply {
      isReturnDefaultValues = true
      // AGP 9.5 can't create the Compose Preview task without it, which breaks any
      // build that creates every task, such as an LSP's Gradle import.
      isIncludeAndroidResources = true
      // Lets tests check that MIN_KOTLINX_SERIALIZATION_VERSION matches the oldest tested version.
      all { it.systemProperty("nav3.kotlinxSerializationFloor", kotlinxSerializationFloor) }
    }
  }

  lint {
    warningsAsErrors = true
    checkDependencies = true

    // Lifecycle 2.8.3's lint checks are incompatible with AGP 9.5. Lifecycle 2.10.0 fixes them,
    // but raises minSdk to 23 while this SDK still supports 21.
    disable += "ObsoleteLintCustomCheck"

    // We run a full lint analysis as build part in CI, so skip vital checks for assemble tasks.
    checkReleaseBuilds = false
  }

  buildFeatures {
    buildConfig = true
    compose = true
  }

  androidComponents.beforeVariants {
    it.enable = !Config.Android.shouldSkipDebugVariant(it.buildType)
  }
}

kotlin { explicitApi() }

dependencies {
  implementation(projects.bugtracking)

  compileOnly(libs.androidx.compose.runtime)
  compileOnly(libs.androidx.compose.ui)
  compileOnly(libs.androidx.lifecycle.runtime.compose)
  compileOnly(libs.kotlinx.serialization.core) {
    version { strictly(kotlinxSerializationFloor) }
  }

  testImplementation(projects.bugtrackingAndroidCore)
  testImplementation(projects.bugtrackingTestSupport)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.fragment.ktx)
  testImplementation(libs.androidx.test.core)
  testImplementation(libs.androidx.test.ext.junit)
  testImplementation(libs.androidx.viewpager2)
  testImplementation(libs.google.truth)
  testImplementation(libs.kotlin.test.junit)
  testImplementation(libs.mockito.core)
  testImplementation(libs.mockito.kotlin)
  testImplementation(libs.roboelectric)
  testImplementation(libs.kotlinx.serialization.core) {
    version { strictly(kotlinxSerializationFloor) }
  }
}

// Apps may ship a newer kotlinx.serialization than the one this module compiles against.
// .github/workflows/android-integration-matrix.yml runs the unit tests on each version: the floor,
// the latest stable release, and the latest release candidate, if there's a newer one.
dependencyMatrix {
  androidUnitTests(
    name = "kotlinxSerialization",
    // The whole group would also force kotlinx-coroutines.
    groups = listOf("org.jetbrains.kotlinx:kotlinx-serialization-*"),
    versionsFile = "kotlinx-serialization-versions.json",
  )
}

tasks.withType<Detekt>().configureEach {
  // Target version of the generated JVM bytecode. It is used for type resolution.
  jvmTarget = JavaVersion.VERSION_1_8.toString()
}
