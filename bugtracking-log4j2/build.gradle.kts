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
}

dependencies {
  api(projects.bugtracking)
  compileOnly(libs.log4j.api)
  compileOnly(libs.log4j.core)
  annotationProcessor(libs.log4j.core)

  compileOnly(libs.jetbrains.annotations)
  compileOnly(libs.nopen.annotations)
  errorprone(libs.errorprone.core)
  errorprone(libs.nopen.checker)
  errorprone(libs.nullaway)

  // tests
  testImplementation(projects.bugtrackingTestSupport)
  testImplementation(kotlin(Config.kotlinStdLib))
  testImplementation(libs.google.truth)
  testImplementation(libs.kotlin.test.junit)
  testImplementation(libs.log4j.api)
  testImplementation(libs.log4j.core)
  testImplementation(libs.mockito.kotlin)
}

buildConfig {
  useJavaOutput()
  packageName("com.ciplnew.bugtracking.log4j2")
  buildConfigField(
    "String",
    "BUGTRACK_LOG4J2_SDK_NAME",
    "\"${Config.BugTrack.BUGTRACK_LOG4J2_SDK_NAME}\"",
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

// log4j's GraalVmProcessor warns (and fails the build under -Werror) without these options
tasks.named<JavaCompile>("compileJava") {
  options.compilerArgs.addAll(
    listOf(
      "-Alog4j.graalvm.groupId=${project.group}",
      "-Alog4j.graalvm.artifactId=${project.name}",
    ),
  )
}

tasks.jar {
  manifest {
    attributes(
      "BugTrack-Version-Name" to project.version,
      "BugTrack-SDK-Name" to Config.BugTrack.BUGTRACK_LOG4J2_SDK_NAME,
      "BugTrack-SDK-Package-Name" to "maven:io.github.cipl-sheik:bugtracking-log4j2",
      "Implementation-Vendor" to "CIPL",
      "Implementation-Title" to project.name,
      "Implementation-Version" to project.version,
    )
  }
}
