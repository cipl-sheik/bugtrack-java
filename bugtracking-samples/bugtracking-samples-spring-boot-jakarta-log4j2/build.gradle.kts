import org.jetbrains.kotlin.gradle.plugin.getKotlinPluginVersion
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
  alias(libs.plugins.springboot3)
  alias(libs.plugins.spring.dependency.management)
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.spring)
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
}

val bugtrackingVersion = libs.versions.bugtracking.get()

group = "com.ciplnew.bugtracking.sample.spring-boot-jakarta-log4j2"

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
  implementation("io.github.cipl-sheik:bugtracking-log4j2:$bugtrackingVersion")
  implementation("org.springframework.boot:spring-boot-starter-log4j2")
  modules {
    module("org.springframework.boot:spring-boot-starter-logging") {
      replacedBy(
        "org.springframework.boot:spring-boot-starter-log4j2",
        "Use Log4j2 instead of Logback",
      )
    }
  }
  implementation("io.github.cipl-sheik:bugtracking-graphql-22:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-quartz:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-async-profiler:$bugtrackingVersion")
  implementation("io.github.cipl-sheik:bugtracking-openfeature:$bugtrackingVersion")

  // cache tracing
  implementation(libs.springboot3.starter.cache)
  implementation(libs.caffeine)

  // kafka
  implementation(libs.spring.kafka3)
  implementation("io.github.cipl-sheik:bugtracking-kafka:$bugtrackingVersion")

  // OpenFeature SDK
  implementation(libs.openfeature)

  // database query tracing
  implementation("io.github.cipl-sheik:bugtracking-jdbc:$bugtrackingVersion")
  runtimeOnly(libs.hsqldb)
}
