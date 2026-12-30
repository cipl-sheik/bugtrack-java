plugins {
  `java-library`
  id("com.ciplnew.bugtracking.javadoc")
  alias(libs.plugins.buildconfig)
  id("com.ciplnew.bugtracking.animalsniffer")
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
  id("com.ciplnew.bugtracking.publish")
}

dependencies {
  api(projects.bugtracking)
  implementation(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryBootstrap)
  implementation(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgentcustomization)

  api(libs.otel)
  api(libs.otel.semconv)
  api(libs.otel.semconv.incubating)
  api(libs.otel.extension.autoconfigure)
  api(libs.springboot3.otel)
}

buildConfig {
  useJavaOutput()
  packageName("com.ciplnew.bugtracking.opentelemetry.agentless.spring")
  buildConfigField(
    "String",
    "BUGTRACK_OPENTELEMETRY_AGENTLESS_SPRING_SDK_NAME",
    "\"${Config.BugTrack.BUGTRACK_OPENTELEMETRY_AGENTLESS_SPRING_SDK_NAME}\"",
  )
  buildConfigField("String", "VERSION_NAME", "\"${project.version}\"")
}

tasks.jar {
  manifest {
    attributes(
      "BugTrack-Opentelemetry-SDK-Name" to
        Config.BugTrack.BUGTRACK_OPENTELEMETRY_AGENTLESS_SPRING_SDK_NAME,
      "BugTrack-Version-Name" to project.version,
      "BugTrack-SDK-Name" to Config.BugTrack.BUGTRACK_OPENTELEMETRY_AGENTLESS_SPRING_SDK_NAME,
      "BugTrack-SDK-Package-Name" to "maven:io.github.cipl-sheik:bugtracking-opentelemetry-agentless-spring",
      "Implementation-Vendor" to "CIPL",
      "Implementation-Title" to project.name,
      "Implementation-Version" to project.version,
    )
  }
}
