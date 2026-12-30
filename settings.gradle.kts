enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
  repositories {
    mavenCentral()
    gradlePluginPortal()
    google()
  }

  // Every build in a composite must use the same AGP, so each build's settings applies the AGP
  // matrix job's override.
  System.getenv("VERSION_AGP")?.let { agpVersion ->
    resolutionStrategy {
      eachPlugin {
        if (requested.id.id.startsWith("com.android")) {
          useVersion(agpVersion)
        }
      }
    }
  }
}

plugins {
  id("com.gradle.develocity") version "4.6.1"
  id("com.gradle.common-custom-user-data-gradle-plugin") version "2.8.0"
}

develocity {
  buildScan {
    termsOfUseUrl.set("https://gradle.com/help/legal-terms-of-use")
    termsOfUseAgree.set("yes")
  }
}

dependencyResolutionManagement {
  repositories {
    google()
    mavenCentral()
    mavenLocal()
  }
}

rootProject.name = "bugtracking-root"

rootProject.buildFileName = "build.gradle.kts"

includeBuild("build-logic")

include(
  "bugtracking",
  "bugtracking-spotlight",
  "bugtracking-kotlin-extensions",
  "bugtracking-android-distribution",
  "bugtracking-android-core",
  "bugtracking-android-ndk",
  "bugtracking-android-ndk-outproc",
  "bugtracking-android",
  "bugtracking-android-timber",
  "bugtracking-android-fragment",
  "bugtracking-android-navigation",
  "bugtracking-android-navigation3",
  "bugtracking-android-sqlite",
  "bugtracking-android-replay",
  "bugtracking-compose",
  "bugtracking-apollo",
  "bugtracking-apollo-3",
  "bugtracking-apollo-4",
  "bugtracking-apollo-5",
  "bugtracking-test-support",
  "bugtracking-log4j2",
  "bugtracking-logback",
  "bugtracking-jul",
  "bugtracking-servlet",
  "bugtracking-servlet-jakarta",
  "bugtracking-apache-http-client-5",
  "bugtracking-spring",
  "bugtracking-spring-jakarta",
  "bugtracking-spring-7",
  "bugtracking-spring-boot-javax",
  "bugtracking-spring-boot-jakarta",
  "bugtracking-spring-boot-starter",
  "bugtracking-spring-boot",
  "bugtracking-spring-boot-4",
  "bugtracking-spring-boot-4-starter",
  "bugtracking-bom",
  "bugtracking-openfeign",
  "bugtracking-graphql",
  "bugtracking-graphql-22",
  "bugtracking-graphql-core",
  "bugtracking-jdbc",
  "bugtracking-kafka",
  "bugtracking-opentelemetry:bugtracking-opentelemetry-bootstrap",
  "bugtracking-opentelemetry:bugtracking-opentelemetry-core",
  "bugtracking-opentelemetry:bugtracking-opentelemetry-agentcustomization",
  "bugtracking-opentelemetry:bugtracking-opentelemetry-agent",
  "bugtracking-opentelemetry:bugtracking-opentelemetry-bom",
  "bugtracking-opentelemetry:bugtracking-opentelemetry-agentless",
  "bugtracking-opentelemetry:bugtracking-opentelemetry-agentless-spring",
  "bugtracking-opentelemetry:bugtracking-opentelemetry-otlp",
  "bugtracking-opentelemetry:bugtracking-opentelemetry-otlp-spring",
  "bugtracking-jcache",
  "bugtracking-quartz",
  "bugtracking-okhttp",
  "bugtracking-openfeature",
  "bugtracking-launchdarkly-server",
  "bugtracking-launchdarkly-android",
  "bugtracking-reactor",
  "bugtracking-async-profiler",
  "bugtracking-ktor-client",
)
