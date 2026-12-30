plugins {
  alias(libs.plugins.kotlin.jvm)
  application
  alias(libs.plugins.gradle.versions)
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
}

val bugtrackingVersion = libs.versions.bugtracking.get()

application { mainClass.set("com.ciplnew.bugtracking.samples.ktorClient.Main") }

configure<JavaPluginExtension> {
  sourceCompatibility = JavaVersion.VERSION_1_8
  targetCompatibility = JavaVersion.VERSION_1_8
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
  compilerOptions.jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8
}

dependencies {
  implementation(libs.ktor.client.core)
  implementation(libs.ktor.client.java)
  implementation(libs.kotlinx.coroutines)
  implementation("io.github.cipl-sheik:bugtracking:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-ktor-client:$bugtrackingVersion")
}

tasks.test { useJUnitPlatform() }
