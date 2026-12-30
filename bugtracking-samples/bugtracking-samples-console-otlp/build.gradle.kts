plugins {
  java
  application
  alias(libs.plugins.gradle.versions)
  alias(libs.plugins.shadow)
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
}

val bugtrackingVersion = libs.versions.bugtracking.get()

application { mainClass.set("com.ciplnew.bugtracking.samples.console.Main") }

dependencies {
  implementation("io.github.cipl-sheik:bugtracking-opentelemetry-otlp:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-async-profiler:$bugtrackingVersion")
  implementation(libs.otel.semconv)
  implementation(libs.otel.semconv.incubating)
  implementation(libs.otel.exporter.logging)
}

// Configure the Shadow JAR (executable JAR with all dependencies)
tasks.shadowJar {
  manifest { attributes["Main-Class"] = "com.ciplnew.bugtracking.samples.console.Main" }
  archiveClassifier.set("") // Remove the classifier so it replaces the regular JAR
  duplicatesStrategy = DuplicatesStrategy.INCLUDE
  mergeServiceFiles()
}

// Make the regular jar task depend on shadowJar
tasks.jar {
  enabled = false
  dependsOn(tasks.shadowJar)
}

// Fix the startScripts task dependency
tasks.startScripts { dependsOn(tasks.shadowJar) }
