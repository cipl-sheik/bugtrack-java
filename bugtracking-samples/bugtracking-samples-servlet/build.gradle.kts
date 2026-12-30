plugins {
  war
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
}

val bugtrackingVersion = libs.versions.bugtracking.get()

group = "com.ciplnew.bugtracking.sample.servlet"

version = "0.0.1-SNAPSHOT"

java.sourceCompatibility = JavaVersion.VERSION_1_8

java.targetCompatibility = JavaVersion.VERSION_1_8

dependencies {
  implementation("io.github.cipl-sheik:bugtracking-servlet:$bugtrackingVersion")
  implementation(libs.servlet4.api)
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }
