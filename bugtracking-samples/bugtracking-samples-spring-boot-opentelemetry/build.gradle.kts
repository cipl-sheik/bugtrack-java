import com.ciplnew.bugtracking.gradle.MergeSpringMetadataAction
import org.jetbrains.kotlin.gradle.plugin.getKotlinPluginVersion
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
  java
  application
  alias(libs.plugins.shadow)
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.spring)
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
}

val bugtrackingVersion = libs.versions.bugtracking.get()

// Spring scans this app's own bytecode with its repackaged ASM at startup, and the oldest version
// the Spring Boot 2.x matrix covers (2.4.13, Spring 5.3.13) fails on class files as new as the
// toolchain's: "Unsupported class file major version 65". Only the app is scanned, so its test
// code keeps following the toolchain.
tasks.named<JavaCompile>("compileJava") { options.release.set(11) }

tasks.named<KotlinCompile>("compileKotlin") {
  compilerOptions.jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11
}

application { mainClass.set("com.ciplnew.bugtracking.samples.spring.boot.BugTrackDemoApplication") }

group = "com.ciplnew.bugtracking.sample.spring-boot"

version = "0.0.1-SNAPSHOT"

tasks.withType<KotlinCompile>().configureEach {
  kotlin {
    compilerOptions.freeCompilerArgs = listOf("-Xjsr305=strict")
  }
}

dependencies {
  implementation(platform(libs.springboot2.bom))
  implementation(libs.springboot.starter)
  implementation(libs.springboot.starter.actuator)
  implementation(libs.springboot.starter.aop)
  implementation(libs.springboot.starter.graphql)
  implementation(libs.springboot.starter.jdbc)
  implementation(libs.springboot.starter.quartz)
  implementation(libs.springboot.starter.security)
  implementation(libs.springboot.starter.web)
  implementation(libs.springboot.starter.webflux)
  implementation(libs.springboot.starter.websocket)
  implementation(libs.aspectjweaver)
  implementation(libs.kotlin.reflect)
  implementation(kotlin("stdlib-jdk8", getKotlinPluginVersion()))
  implementation("io.github.cipl-sheik:bugtracking-spring-boot-starter:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-logback:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-graphql:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-quartz:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-async-profiler:$bugtrackingVersion")
  implementation(libs.otel)

  implementation(libs.spring.kafka2)
  implementation("io.github.cipl-sheik:bugtracking-kafka:$bugtrackingVersion")

  // database query tracing
  implementation("io.github.cipl-sheik:bugtracking-jdbc:$bugtrackingVersion")
  runtimeOnly(libs.hsqldb)
}

val runtimeClasspath = configurations.named("runtimeClasspath")

// Configure the Shadow JAR (executable JAR with all dependencies)
tasks.shadowJar {
  manifest { attributes["Main-Class"] = "com.ciplnew.bugtracking.samples.spring.boot.BugTrackDemoApplication" }
  archiveClassifier.set("")

  doLast(
    MergeSpringMetadataAction(
      runtimeClasspath.get(),
      MergeSpringMetadataAction.DEFAULT_SPRING_METADATA_FILES,
    ),
  )
}

tasks.jar {
  enabled = false
  dependsOn(tasks.shadowJar)
}

tasks.startScripts { dependsOn(tasks.shadowJar) }

tasks.register<JavaExec>("bootRunWithAgent").configure {
  group = "application"

  mainClass.set("com.ciplnew.bugtracking.samples.spring.boot.BugTrackDemoApplication")
  classpath = sourceSets["main"].runtimeClasspath

  val agentJarPath =
    "$rootDir/../bugtracking-opentelemetry/bugtracking-opentelemetry-agent/build/libs/bugtracking-opentelemetry-agent-$bugtrackingVersion.jar"

  val dsn =
    System.getenv("BUGTRACK_DSN")
      ?: "https://502f25099c204a2fbf4cb16edc5975d1@o447951.ingest.bugtracking.io/5428563"
  val tracesSampleRate = System.getenv("BUGTRACK_TRACES_SAMPLE_RATE") ?: "1"

  environment("BUGTRACK_DSN", dsn)
  environment("BUGTRACK_TRACES_SAMPLE_RATE", tracesSampleRate)
  environment("OTEL_TRACES_EXPORTER", "none")
  environment("OTEL_METRICS_EXPORTER", "none")
  environment("OTEL_LOGS_EXPORTER", "none")

  jvmArgs = listOf("-Dotel.javaagent.debug=true", "-javaagent:$agentJarPath")
}
