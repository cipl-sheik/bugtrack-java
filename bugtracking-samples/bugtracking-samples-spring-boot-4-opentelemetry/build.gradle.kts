import org.jetbrains.kotlin.gradle.plugin.getKotlinPluginVersion
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.springframework.boot.gradle.tasks.run.BootRun

plugins {
  alias(libs.plugins.springboot4)
  alias(libs.plugins.spring.dependency.management)
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.spring)
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
}

val bugtrackingVersion = libs.versions.bugtracking.get()

group = "com.ciplnew.bugtracking.sample.spring-boot-4"

version = "0.0.1-SNAPSHOT"

tasks.withType<KotlinCompile>().configureEach {
  kotlin {
    explicitApi()
    // skip metadata version check, as Spring 7 / Spring Boot 4 is
    // compiled against a newer version of Kotlin
    compilerOptions.freeCompilerArgs = listOf("-Xjsr305=strict", "-Xskip-metadata-version-check")
    compilerOptions.languageVersion = org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_1_9
    compilerOptions.apiVersion = org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_1_9
  }
}

dependencies {
  implementation(libs.springboot4.starter)
  implementation(libs.springboot4.starter.actuator)
  implementation(libs.springboot4.starter.aspectj)
  implementation(libs.springboot4.starter.graphql)
  implementation(libs.springboot4.starter.jdbc)
  implementation(libs.springboot4.starter.quartz)
  implementation(libs.springboot4.starter.security)
  implementation(libs.springboot4.starter.web)
  implementation(libs.springboot4.starter.webflux)
  implementation(libs.springboot4.starter.websocket)
  implementation(libs.springboot4.starter.webclient)
  implementation(libs.springboot4.starter.restclient)
  implementation(libs.aspectjweaver)
  implementation(libs.kotlin.reflect)
  implementation(kotlin("stdlib-jdk8", getKotlinPluginVersion()))
  implementation("io.github.cipl-sheik:bugtracking-spring-boot-4-starter:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-logback:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-graphql-22:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-quartz:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-async-profiler:$bugtrackingVersion")
  implementation(libs.otel)

  // kafka
  implementation(libs.springboot4.starter.kafka)
  implementation("io.github.cipl-sheik:bugtracking-kafka:$bugtrackingVersion")

  // cache tracing
  implementation(libs.springboot4.starter.cache)
  implementation(libs.caffeine)

  // database query tracing
  implementation("io.github.cipl-sheik:bugtracking-jdbc:$bugtrackingVersion")
  runtimeOnly(libs.hsqldb)
}

tasks.register<BootRun>("bootRunWithAgent").configure {
  group = "application"

  val mainBootRunTask = tasks.getByName<BootRun>("bootRun")
  mainClass = mainBootRunTask.mainClass
  classpath = mainBootRunTask.classpath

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
