plugins {
  java
  application
  alias(libs.plugins.gradle.versions)
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
}

val bugtrackingVersion = libs.versions.bugtracking.get()

application { mainClass.set("com.ciplnew.bugtracking.samples.openfeign.Main") }

configure<JavaPluginExtension> {
  sourceCompatibility = JavaVersion.VERSION_1_8
  targetCompatibility = JavaVersion.VERSION_1_8
}

dependencies {
  implementation("io.github.cipl-sheik:bugtracking:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-openfeign:$bugtrackingVersion")
  implementation(libs.feign.core)
  implementation(libs.feign.gson)
}
