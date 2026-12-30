plugins {
  `java-library`
  id("com.ciplnew.bugtracking.animalsniffer")
  id("com.ciplnew.bugtracking.javadoc")
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
  id("com.ciplnew.bugtracking.publish")
}

dependencies {
  api(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryOtlp)
  implementation(libs.springboot3.otel)
}

tasks.jar {
  manifest {
    attributes(
      "BugTrack-Version-Name" to project.version,
      "BugTrack-SDK-Name" to Config.BugTrack.BUGTRACK_OPENTELEMETRY_OTLP_SPRING_SDK_NAME,
      "BugTrack-SDK-Package-Name" to "maven:io.github.cipl-sheik:bugtracking-opentelemetry-otlp-spring",
      "Implementation-Vendor" to "CIPL",
      "Implementation-Title" to project.name,
      "Implementation-Version" to project.version,
    )
  }
}
