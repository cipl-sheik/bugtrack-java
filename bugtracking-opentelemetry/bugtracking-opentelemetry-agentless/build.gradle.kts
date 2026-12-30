import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
  `java-library`
  id("com.ciplnew.bugtracking.javadoc")
  alias(libs.plugins.kotlin.jvm)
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
  implementation(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryBootstrap)
  implementation(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgentcustomization)
  api(libs.otel)
  api(libs.otel.semconv)
  api(libs.otel.semconv.incubating)
  api(libs.otel.extension.autoconfigure)

  testImplementation(projects.bugtrackingAsyncProfiler)
  testImplementation(projects.bugtrackingTestSupport)
  testImplementation(kotlin(Config.kotlinStdLib))
  testImplementation(libs.kotlin.test.junit)
  testImplementation(libs.google.truth)
}

// BugTrack's OpenTelemetry customizer only initializes BugTrack when the environment asks it to.
tasks.test { environment("BUGTRACK_AUTO_INIT", "true") }

buildConfig {
  useJavaOutput()
  packageName("com.ciplnew.bugtracking.opentelemetry.agentless")
  buildConfigField(
    "String",
    "BUGTRACK_OPENTELEMETRY_AGENTLESS_SDK_NAME",
    "\"${Config.BugTrack.BUGTRACK_OPENTELEMETRY_AGENTLESS_SDK_NAME}\"",
  )
  buildConfigField("String", "VERSION_NAME", "\"${project.version}\"")
}

tasks.jar {
  manifest {
    attributes(
      "BugTrack-Opentelemetry-SDK-Name" to Config.BugTrack.BUGTRACK_OPENTELEMETRY_AGENTLESS_SDK_NAME,
      "BugTrack-Version-Name" to project.version,
      "BugTrack-SDK-Name" to Config.BugTrack.BUGTRACK_OPENTELEMETRY_AGENTLESS_SDK_NAME,
      "BugTrack-SDK-Package-Name" to "maven:io.github.cipl-sheik:bugtracking-opentelemetry-agentless",
      "Implementation-Vendor" to "CIPL",
      "Implementation-Title" to project.name,
      "Implementation-Version" to project.version,
    )
  }
}
