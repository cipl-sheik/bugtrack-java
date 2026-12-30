plugins {
  `java-platform`
  `maven-publish`
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
  id("com.ciplnew.bugtracking.publish")
}

javaPlatform.allowDependencies()

dependencies {
  api(platform(libs.otel.bom))
  api(platform(libs.otel.alpha.bom))
  api(platform(libs.otel.instrumentation.bom))
  api(platform(libs.otel.instrumentation.alpha.bom))

  constraints {
    api(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgent)
    api(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgentcustomization)
    api(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgentless)
    api(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgentlessSpring)
    api(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryBootstrap)
    api(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryCore)
    api(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryOtlp)
    api(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryOtlpSpring)
  }
}
