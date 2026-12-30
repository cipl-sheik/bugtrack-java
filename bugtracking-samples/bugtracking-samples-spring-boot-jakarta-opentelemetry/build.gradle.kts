import org.jetbrains.kotlin.gradle.plugin.getKotlinPluginVersion
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.springframework.boot.gradle.tasks.run.BootRun

plugins {
  alias(libs.plugins.springboot3)
  alias(libs.plugins.spring.dependency.management)
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.spring)
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
}

val bugtrackingVersion = libs.versions.bugtracking.get()

group = "com.ciplnew.bugtracking.sample.spring-boot-jakarta"

version = "0.0.1-SNAPSHOT"

dependencyManagement {
  imports {
    mavenBom("org.springframework.boot:spring-boot-dependencies:${libs.versions.springboot3.get()}")
  }
}

// Apollo 4.x requires coroutines 1.9.0+, override Spring Boot's managed version
extra["kotlin-coroutines.version"] = "1.9.0"

tasks.withType<KotlinCompile>().configureEach {
  kotlin {
    compilerOptions.freeCompilerArgs = listOf("-Xjsr305=strict")
  }
}

dependencies {
  implementation(libs.springboot3.starter)
  implementation(libs.springboot3.starter.actuator)
  implementation(libs.springboot3.starter.aop)
  implementation(libs.springboot3.starter.graphql)
  implementation(libs.springboot3.starter.jdbc)
  implementation(libs.springboot3.starter.quartz)
  implementation(libs.springboot3.starter.security)
  implementation(libs.springboot3.starter.web)
  implementation(libs.springboot3.starter.webflux)
  implementation(libs.springboot3.starter.websocket)
  implementation(libs.aspectjweaver)
  implementation(libs.kotlin.reflect)
  implementation(kotlin("stdlib-jdk8", getKotlinPluginVersion()))
  implementation("io.github.cipl-sheik:bugtracking-spring-boot:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-logback:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-graphql-22:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-quartz:$bugtrackingVersion")
  implementation(libs.otel)
  implementation("io.github.cipl-sheik:bugtracking-async-profiler:$bugtrackingVersion")

  // kafka
  implementation(libs.spring.kafka3)
  implementation("io.github.cipl-sheik:bugtracking-kafka:$bugtrackingVersion")

  // cache tracing
  implementation(libs.springboot3.starter.cache)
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
  environment("BUGTRACK_DEBUG", "true")
  environment("BUGTRACK_PROFILE_SESSION_SAMPLE_RATE", "1.0")
  environment("BUGTRACK_PROFILING_TRACES_DIR_PATH", "tmp/bugtracking/profiling-traces")
  environment("BUGTRACK_PROFILE_LIFECYCLE", "TRACE")

  environment("BUGTRACK_TRACES_SAMPLE_RATE", tracesSampleRate)
  environment("OTEL_TRACES_EXPORTER", "none")
  environment("OTEL_METRICS_EXPORTER", "none")
  environment("OTEL_LOGS_EXPORTER", "none")
  environment("BUGTRACK_IN_APP_INCLUDES", "com.ciplnew.bugtracking.samples")
  environment("BUGTRACK_ENABLE_PRETTY_SERIALIZATION_OUTPUT", "false")

  jvmArgs = listOf("-Dotel.javaagent.debug=true", "-javaagent:$agentJarPath")
}
