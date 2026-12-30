pluginManagement {
  repositories {
    mavenCentral()
    gradlePluginPortal()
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
    mavenCentral()
    mavenLocal()
  }
  versionCatalogs {
    create("libs") {
      from(files("../gradle/libs.versions.toml"))
      // gradle.properties links to the SDK build's, so versionName is the SDK version.
      version("bugtracking", providers.gradleProperty("versionName").get())
    }
  }
}

rootProject.name = "bugtracking-samples"

includeBuild("..")

// For the com.ciplnew.bugtracking.spotless and com.ciplnew.bugtracking.jdk-target convention plugins.
includeBuild("../build-logic")

include("bugtracking-samples-console")

include("bugtracking-samples-console-opentelemetry-noagent")

include("bugtracking-samples-console-otlp")

include("bugtracking-samples-jul")

include("bugtracking-samples-ktor-client")

include("bugtracking-samples-log4j2")

include("bugtracking-samples-logback")

include("bugtracking-samples-netflix-dgs")

include("bugtracking-samples-openfeign")

include("bugtracking-samples-servlet")

include("bugtracking-samples-spring")

include("bugtracking-samples-spring-7")

include("bugtracking-samples-spring-boot")

include("bugtracking-samples-spring-boot-4")

include("bugtracking-samples-spring-boot-4-log4j2")

include("bugtracking-samples-spring-boot-4-opentelemetry")

include("bugtracking-samples-spring-boot-4-opentelemetry-noagent")

include("bugtracking-samples-spring-boot-4-otlp")

include("bugtracking-samples-spring-boot-4-webflux")

include("bugtracking-samples-spring-boot-jakarta")

include("bugtracking-samples-spring-boot-jakarta-log4j2")

include("bugtracking-samples-spring-boot-jakarta-opentelemetry")

include("bugtracking-samples-spring-boot-jakarta-opentelemetry-noagent")

include("bugtracking-samples-spring-boot-opentelemetry")

include("bugtracking-samples-spring-boot-opentelemetry-noagent")

include("bugtracking-samples-spring-boot-webflux")

include("bugtracking-samples-spring-boot-webflux-jakarta")

include("bugtracking-samples-spring-jakarta")
