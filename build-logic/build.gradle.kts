plugins {
  `kotlin-dsl`
}

dependencies {
  implementation(libs.animalsniffer.gradle.plugin)
  implementation(libs.spotlessLib)
  implementation(libs.detektLib)
  implementation(libs.vanniktechMavenPublishLib)
  implementation(libs.asm)
  compileOnly(libs.kotlin.gradle.plugin)
  compileOnly(libs.kotlin.abi.tools.api)
  compileOnly(libs.android.gradle.plugin)
}

gradlePlugin {
  plugins {
    register("bugtrackingJdkTarget") {
      id = "com.ciplnew.bugtracking.jdk-target"
      implementationClass = "com.ciplnew.bugtracking.gradle.JdkTargetConvention"
    }
    register("bugtrackingDetekt") {
      id = "com.ciplnew.bugtracking.detekt"
      implementationClass = "com.ciplnew.bugtracking.gradle.BugTrackDetektPlugin"
    }
    register("bugtrackingPublish") {
      id = "com.ciplnew.bugtracking.publish"
      implementationClass = "com.ciplnew.bugtracking.gradle.BugTrackPublishPlugin"
    }
    register("bugtrackingMultiplatformPublish") {
      id = "com.ciplnew.bugtracking.publish.multiplatform"
      implementationClass = "com.ciplnew.bugtracking.gradle.BugTrackMultiplatformPublishPlugin"
    }
    register("bugtrackingApiValidation") {
      id = "com.ciplnew.bugtracking.api-validation"
      implementationClass = "com.ciplnew.bugtracking.gradle.BugTrackApiValidationPlugin"
    }
    register("bugtrackingAnimalSniffer") {
      id = "com.ciplnew.bugtracking.animalsniffer"
      implementationClass = "com.ciplnew.bugtracking.gradle.BugTrackAnimalSnifferPlugin"
    }
    register("bugtrackingAnimalSnifferAndroid") {
      id = "com.ciplnew.bugtracking.animalsniffer.android"
      implementationClass = "com.ciplnew.bugtracking.gradle.BugTrackAnimalSnifferAndroidPlugin"
    }
    register("bugtrackingRobolectric") {
      id = "com.ciplnew.bugtracking.robolectric"
      implementationClass = "com.ciplnew.bugtracking.gradle.BugTrackRobolectricPlugin"
    }
    register("bugtrackingDependencyMatrix") {
      id = "com.ciplnew.bugtracking.dependency-matrix"
      implementationClass = "com.ciplnew.bugtracking.gradle.DependencyMatrixPlugin"
    }
    register("bugtrackingOtelAgentTests") {
      id = "com.ciplnew.bugtracking.otel-agent-tests"
      implementationClass = "com.ciplnew.bugtracking.gradle.OtelAgentTestsPlugin"
    }
  }
}
