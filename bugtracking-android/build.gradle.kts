plugins {
  id("com.android.library")
  alias(libs.plugins.kotlin.android)
  alias(libs.plugins.gradle.versions)
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
  id("com.ciplnew.bugtracking.publish")
}

android {
  compileSdk = libs.versions.compileSdk.get().toInt()
  compileSdkMinor = libs.versions.compileSdkMinor.get().toInt()
  namespace = "com.ciplnew.bugtracking.android"

  defaultConfig { minSdk = libs.versions.minSdk.get().toInt() }

  buildFeatures {
    // Determines whether to generate a BuildConfig class.
    buildConfig = false
  }

  buildTypes {
    getByName("debug") { consumerProguardFiles("proguard-rules.pro") }
    getByName("release") { consumerProguardFiles("proguard-rules.pro") }
  }

  androidComponents.beforeVariants {
    it.enable = !Config.Android.shouldSkipDebugVariant(it.buildType)
  }
}

base.archivesName.set("bugtracking-android")

dependencies {
  api(projects.bugtrackingAndroidCore)
  api(projects.bugtrackingAndroidNdk)
}

afterEvaluate {
  extensions.findByType(org.gradle.api.publish.PublishingExtension::class.java)
    ?.publications
    ?.withType(org.gradle.api.publish.maven.MavenPublication::class.java)
    ?.configureEach { artifactId = "bugtracking-android" }
}
