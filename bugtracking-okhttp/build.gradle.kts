import net.ltgt.gradle.errorprone.errorprone
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
  `java-library`
  alias(libs.plugins.kotlin.jvm)
  id("com.ciplnew.bugtracking.detekt")
  id("com.ciplnew.bugtracking.javadoc")
  alias(libs.plugins.errorprone)
  alias(libs.plugins.gradle.versions)
  alias(libs.plugins.buildconfig)
  id("com.ciplnew.bugtracking.animalsniffer.android")
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
  id("com.ciplnew.bugtracking.publish")
  id("com.ciplnew.bugtracking.api-validation")
}

tasks.named<KotlinCompile>("compileKotlin") {
  compilerOptions.jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8
  compilerOptions.languageVersion = org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_1_9
  compilerOptions.apiVersion = org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_1_9
}

kotlin { explicitApi() }

dependencies {
  api(projects.bugtracking)

  implementation(kotlin(Config.kotlinStdLib, Config.kotlinStdLibVersionAndroid))

  compileOnly(libs.jetbrains.annotations)
  compileOnly(libs.nopen.annotations)
  compileOnly(libs.okhttp)
  errorprone(libs.errorprone.core)
  errorprone(libs.nopen.checker)
  errorprone(libs.nullaway)

  // tests
  testImplementation(projects.bugtrackingTestSupport)
  testImplementation(libs.kotlin.test.junit)
  testImplementation(libs.mockito.kotlin)
  testImplementation(libs.mockito.core)
  testImplementation(libs.okhttp)
  testImplementation(libs.okhttp.mockwebserver)
  testImplementation(libs.google.truth)
}

buildConfig {
  useJavaOutput()
  packageName("com.ciplnew.bugtracking.okhttp")
  buildConfigField(
    "String",
    "BUGTRACK_OKHTTP_SDK_NAME",
    "\"${Config.BugTrack.BUGTRACK_OKHTTP_SDK_NAME}\"",
  )
  buildConfigField("String", "VERSION_NAME", "\"${project.version}\"")
}

tasks.withType<JavaCompile>().configureEach {
  dependsOn(tasks.generateBuildConfig)
  options.errorprone {
    check("NullAway", net.ltgt.gradle.errorprone.CheckSeverity.ERROR)
    option("NullAway:AnnotatedPackages", "com.ciplnew.bugtracking")
  }
}

tasks.jar {
  manifest {
    attributes(
      "BugTrack-Version-Name" to project.version,
      "BugTrack-SDK-Name" to Config.BugTrack.BUGTRACK_OKHTTP_SDK_NAME,
      "BugTrack-SDK-Package-Name" to "maven:io.github.cipl-sheik:bugtracking-okhttp",
      "Implementation-Vendor" to "CIPL",
      "Implementation-Title" to project.name,
      "Implementation-Version" to project.version,
    )
  }
}
