import net.ltgt.gradle.errorprone.errorprone
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
  `java-library`
  id("com.ciplnew.bugtracking.javadoc")
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.errorprone)
  alias(libs.plugins.gradle.versions)
  alias(libs.plugins.buildconfig)
  id("com.ciplnew.bugtracking.animalsniffer")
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

dependencies {
  api(projects.bugtracking)
  api(projects.bugtrackingGraphqlCore)
  compileOnly(libs.graphql.java22)

  compileOnly(libs.jetbrains.annotations)
  compileOnly(libs.nopen.annotations)
  errorprone(libs.errorprone.core)
  errorprone(libs.nopen.checker)
  errorprone(libs.nullaway)

  // tests
  testImplementation(projects.bugtracking)
  testImplementation(projects.bugtrackingTestSupport)
  testImplementation(kotlin(Config.kotlinStdLib))
  testImplementation(libs.graphql.java22)
  testImplementation(libs.kotlin.test.junit)
  testImplementation(libs.google.truth)
  testImplementation(libs.mockito.kotlin)
  testImplementation(libs.mockito.core)
  testImplementation(libs.okhttp)
  testImplementation(libs.okhttp.mockwebserver)
  testImplementation(libs.springboot.starter.graphql)
  testImplementation("com.netflix.graphql.dgs:graphql-error-types:4.9.2")
}

tasks.withType<JavaCompile>().configureEach {
  options.errorprone {
    check("NullAway", net.ltgt.gradle.errorprone.CheckSeverity.ERROR)
    option("NullAway:AnnotatedPackages", "com.ciplnew.bugtracking")
  }
}

buildConfig {
  useJavaOutput()
  packageName("com.ciplnew.bugtracking.graphql22")
  buildConfigField(
    "String",
    "BUGTRACK_GRAPHQL22_SDK_NAME",
    "\"${Config.BugTrack.BUGTRACK_GRAPHQL22_SDK_NAME}\"",
  )
  buildConfigField("String", "VERSION_NAME", "\"${project.version}\"")
}

tasks.jar {
  manifest {
    attributes(
      "BugTrack-Version-Name" to project.version,
      "BugTrack-SDK-Name" to Config.BugTrack.BUGTRACK_GRAPHQL22_SDK_NAME,
      "BugTrack-SDK-Package-Name" to "maven:io.github.cipl-sheik:bugtracking-graphql-22",
      "Implementation-Vendor" to "CIPL",
      "Implementation-Title" to project.name,
      "Implementation-Version" to project.version,
    )
  }
}
