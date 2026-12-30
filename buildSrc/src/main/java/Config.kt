object Config {
  val kotlinStdLib = "stdlib-jdk8"
  val kotlinStdLibVersionAndroid = "1.9.24"
  val kotlinTestJunit = "test-junit"

  object Android {
    val abiFilters = listOf("x86", "armeabi-v7a", "x86_64", "arm64-v8a")

    // Debug variants are disabled everywhere. Unit tests run against the release
    // variant, so building the debug variant would only add overhead.
    fun shouldSkipDebugVariant(name: String?): Boolean {
      return name == "debug"
    }
  }

  object Libs {
    val springWeb = "org.springframework:spring-webmvc"
    val springWebflux = "org.springframework:spring-webflux"
    val springSecurityWeb = "org.springframework.security:spring-security-web"
    val springSecurityConfig = "org.springframework.security:spring-security-config"
    val springAop = "org.springframework:spring-aop"

    val kotlinStdLib = "org.jetbrains.kotlin:kotlin-stdlib"
  }

  object AnnotationProcessors {
    val springBootAutoConfigure = "org.springframework.boot:spring-boot-autoconfigure-processor"
    val springBootConfiguration = "org.springframework.boot:spring-boot-configuration-processor"
  }

  object BugTrack {
    val BUGTRACK_JAVA_SDK_NAME = "bugtrack-java"
    val BUGTRACK_ANDROID_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.android"
    val BUGTRACK_TIMBER_SDK_NAME = "$BUGTRACK_ANDROID_SDK_NAME.timber"
    val BUGTRACK_LOGBACK_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.logback"
    val BUGTRACK_JUL_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.jul"
    val BUGTRACK_LOG4J2_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.log4j2"
    val BUGTRACK_SPRING_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.spring"
    val BUGTRACK_SPRING_JAKARTA_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.spring.jakarta"
    val BUGTRACK_SPRING_7_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.spring-7"
    val BUGTRACK_SPRING_BOOT_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.spring-boot"
    val BUGTRACK_SPRING_BOOT_STARTER_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.spring-boot-starter"
    val BUGTRACK_SPRING_BOOT_JAKARTA_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.spring-boot.jakarta"
    val BUGTRACK_SPRING_BOOT_STARTER_JAKARTA_SDK_NAME =
      "$BUGTRACK_JAVA_SDK_NAME.spring-boot-starter.jakarta"
    val BUGTRACK_SPRING_BOOT_4_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.spring-boot-4"
    val BUGTRACK_SPRING_BOOT_4_STARTER_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.spring-boot-4-starter"
    val BUGTRACK_OPENTELEMETRY_BOOTSTRAP_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.opentelemetry.bootstrap"
    val BUGTRACK_OPENTELEMETRY_CORE_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.opentelemetry.core"
    val BUGTRACK_OPENTELEMETRY_OTLP_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.opentelemetry.otlp"
    val BUGTRACK_OPENTELEMETRY_OTLP_SPRING_SDK_NAME =
      "$BUGTRACK_JAVA_SDK_NAME.opentelemetry.otlp-spring"
    val BUGTRACK_OPENTELEMETRY_AGENT_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.opentelemetry.agent"
    val BUGTRACK_OPENTELEMETRY_AGENTLESS_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.opentelemetry.agentless"
    val BUGTRACK_OPENTELEMETRY_AGENTLESS_SPRING_SDK_NAME =
      "$BUGTRACK_JAVA_SDK_NAME.opentelemetry.agentless-spring"
    val BUGTRACK_OPENTELEMETRY_AGENTCUSTOMIZATION_SDK_NAME =
      "$BUGTRACK_JAVA_SDK_NAME.opentelemetry.agentcustomization"
    val BUGTRACK_OPENFEIGN_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.openfeign"
    val BUGTRACK_APOLLO3_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.apollo3"
    val BUGTRACK_APOLLO4_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.apollo4"
    val BUGTRACK_APOLLO5_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.apollo5"
    val BUGTRACK_APOLLO_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.apollo"
    val BUGTRACK_GRAPHQL_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.graphql"
    val BUGTRACK_GRAPHQL_CORE_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.graphql-core"
    val BUGTRACK_GRAPHQL22_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.graphql22"
    val BUGTRACK_JCACHE_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.jcache"
    val BUGTRACK_QUARTZ_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.quartz"
    val BUGTRACK_JDBC_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.jdbc"
    val BUGTRACK_KAFKA_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.kafka"
    val BUGTRACK_OPENFEATURE_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.openfeature"
    val BUGTRACK_LAUNCHDARKLY_SERVER_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.launchdarkly-server"
    val BUGTRACK_LAUNCHDARKLY_ANDROID_SDK_NAME = "$BUGTRACK_ANDROID_SDK_NAME.launchdarkly"
    val BUGTRACK_SERVLET_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.servlet"
    val BUGTRACK_SERVLET_JAKARTA_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.servlet.jakarta"
    val BUGTRACK_COMPOSE_HELPER_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.compose.helper"
    val BUGTRACK_OKHTTP_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.okhttp"
    val BUGTRACK_REACTOR_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.reactor"
    val BUGTRACK_KOTLIN_EXTENSIONS_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.kotlin-extensions"
    val BUGTRACK_ASYNC_PROFILER_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.async-profiler"
    val BUGTRACK_KTOR_CLIENT_SDK_NAME = "$BUGTRACK_JAVA_SDK_NAME.ktor-client"
    val group = "io.github.cipl-sheik"
    val description = "AppRadar Java SDK for error reporting"
    val versionNameProp = "versionName"
  }
}
