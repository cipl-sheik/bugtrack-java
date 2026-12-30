import com.ciplnew.bugtracking.gradle.otelAgentTests
import net.ltgt.gradle.errorprone.errorprone
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
  `java-library`
  id("com.ciplnew.bugtracking.javadoc")
  id("com.ciplnew.bugtracking.dependency-matrix")
  id("com.ciplnew.bugtracking.otel-agent-tests")
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.spring)
  alias(libs.plugins.errorprone)
  alias(libs.plugins.gradle.versions)
  alias(libs.plugins.buildconfig)
  alias(libs.plugins.springboot4) apply false
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
  id("com.ciplnew.bugtracking.publish")
  id("com.ciplnew.bugtracking.api-validation")
}

// Published code targets Java 17. Test code is not published and follows the toolchain.
tasks.named<JavaCompile>("compileJava") { options.release.set(17) }

tasks.named<KotlinCompile>("compileKotlin") {
  compilerOptions {
    jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    languageVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_1_9)
    freeCompilerArgs.add("-Xjsr305=strict")
  }
}

dependencies {
  api(projects.bugtracking)
  api(projects.bugtrackingSpring7)
  compileOnly(projects.bugtrackingLogback)
  compileOnly(projects.bugtrackingLog4j2)
  compileOnly(projects.bugtrackingApacheHttpClient5)
  compileOnly(platform(SpringBootPlugin.BOM_COORDINATES))
  compileOnly(projects.bugtrackingGraphql)
  compileOnly(projects.bugtrackingGraphql22)
  compileOnly(projects.bugtrackingQuartz)
  compileOnly(libs.spring.kafka4)
  compileOnly(Config.Libs.springWeb)
  compileOnly(Config.Libs.springWebflux)
  compileOnly(libs.context.propagation)
  compileOnly(libs.jetbrains.annotations)
  compileOnly(libs.nopen.annotations)
  compileOnly(libs.log4j.api)
  compileOnly(libs.log4j.core)
  compileOnly(projects.bugtrackingOkhttp)
  compileOnly(libs.okhttp)
  compileOnly(libs.otel)
  compileOnly(libs.reactor.core)
  compileOnly(libs.servlet.jakarta.api)
  compileOnly(libs.springboot4.starter)
  compileOnly(libs.springboot4.starter.aspectj)
  compileOnly(libs.springboot4.starter.graphql)
  compileOnly(libs.springboot4.starter.quartz)
  compileOnly(libs.springboot4.starter.security)
  compileOnly(libs.springboot4.starter.restclient)
  compileOnly(libs.springboot4.starter.webclient)
  compileOnly(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryCore)
  compileOnly(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgentcustomization)
  api(projects.bugtrackingReactor)

  annotationProcessor(platform(SpringBootPlugin.BOM_COORDINATES))
  annotationProcessor(Config.AnnotationProcessors.springBootAutoConfigure)
  annotationProcessor(Config.AnnotationProcessors.springBootConfiguration)

  errorprone(libs.errorprone.core)
  errorprone(libs.nopen.checker)
  errorprone(libs.nullaway)

  // tests
  testImplementation(projects.bugtrackingLogback)
  testImplementation(projects.bugtrackingLog4j2)
  testImplementation(projects.bugtrackingOkhttp)
  testImplementation(projects.bugtrackingApacheHttpClient5)
  testImplementation(projects.bugtrackingGraphql)
  testImplementation(projects.bugtrackingGraphql22)
  testImplementation(projects.bugtrackingKafka)
  testImplementation(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryCore)
  testImplementation(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgent)
  testImplementation(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgentcustomization)
  testImplementation(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryBootstrap)
  testImplementation(projects.bugtrackingQuartz)
  testImplementation(projects.bugtrackingReactor)
  testImplementation(projects.bugtrackingTestSupport)
  testImplementation(kotlin(Config.kotlinStdLib))
  testImplementation(libs.kotlin.reflect)
  testImplementation(platform(SpringBootPlugin.BOM_COORDINATES))
  testImplementation(libs.context.propagation)
  testImplementation(libs.kotlin.test.junit)
  testImplementation(libs.google.truth)
  testImplementation(libs.mockito.kotlin)
  testImplementation(libs.okhttp)
  testImplementation(libs.log4j.api)
  testImplementation(libs.log4j.core)
  testImplementation(libs.okhttp.mockwebserver)
  testImplementation(libs.otel)
  testImplementation(libs.otel.extension.autoconfigure.spi)
  testImplementation(projects.bugtrackingAsyncProfiler)
  /**
   * Adding a version of opentelemetry-spring-boot-starter that doesn't support Spring Boot 4 causes
   * java.lang.IllegalArgumentException: Could not find class
   * [org.springframework.boot.autoconfigure.web.client.RestClientAutoConfiguration]
   * https://github.com/open-telemetry/opentelemetry-java-instrumentation/issues/14363
   */
  //  testImplementation(libs.springboot4.otel)
  testImplementation(libs.springboot4.starter)
  testImplementation(libs.springboot4.starter.aspectj)
  testImplementation(libs.springboot4.starter.graphql)
  testImplementation(libs.spring.kafka4)
  testImplementation(libs.springboot4.starter.quartz)
  testImplementation(libs.springboot4.starter.security)
  testImplementation(libs.springboot4.starter.test)
  testImplementation(libs.springboot4.starter.web)
  testImplementation(libs.springboot4.starter.webflux)
  testImplementation(libs.springboot4.starter.restclient)
  testImplementation(libs.springboot4.starter.webclient)
  testImplementation(libs.springboot4.resttestclient)
}

buildConfig {
  useJavaOutput()
  packageName("com.ciplnew.bugtracking.spring.boot4")
  buildConfigField(
    "String",
    "BUGTRACK_SPRING_BOOT_4_SDK_NAME",
    "\"${Config.BugTrack.BUGTRACK_SPRING_BOOT_4_SDK_NAME}\"",
  )
  buildConfigField("String", "VERSION_NAME", "\"${project.version}\"")
}

tasks.withType<JavaCompile>().configureEach {
  dependsOn(tasks.generateBuildConfig)
  options.errorprone {
    check("NullAway", net.ltgt.gradle.errorprone.CheckSeverity.ERROR)
    option("NullAway:AnnotatedPackages", "com.ciplnew.bugtracking")
  }
}

tasks.jar {
  manifest {
    attributes(
      "BugTrack-Version-Name" to project.version,
      "BugTrack-SDK-Name" to Config.BugTrack.BUGTRACK_SPRING_BOOT_4_SDK_NAME,
      "BugTrack-SDK-Package-Name" to "maven:io.github.cipl-sheik:bugtracking-spring-boot-4",
      "Implementation-Vendor" to "CIPL",
      "Implementation-Title" to project.name,
      "Implementation-Version" to project.version,
    )
  }
}

kotlin {
  explicitApi()
  compilerOptions {
    // skip metadata version check, as Spring 7 / Spring Boot 4 is
    // compiled against a newer version of Kotlin
    freeCompilerArgs.add("-Xskip-metadata-version-check")
  }
}

// The app the OpenTelemetry agent tests run in a child JVM.
dependencies {
  "agentFixtureImplementation"(platform(SpringBootPlugin.BOM_COORDINATES))
  "agentFixtureImplementation"(projects.bugtrackingSpringBoot4Starter)
  "agentFixtureImplementation"(projects.bugtrackingAsyncProfiler)
  "agentFixtureImplementation"(projects.bugtrackingGraphql22)
  "agentFixtureImplementation"(projects.bugtrackingJdbc)
  "agentFixtureImplementation"(projects.bugtrackingKafka)
  "agentFixtureImplementation"(projects.bugtrackingLogback)
  "agentFixtureImplementation"(kotlin(Config.kotlinStdLib))
  // Reactor's automatic context propagation needs it to carry the BugTrack scope across threads.
  "agentFixtureImplementation"(libs.context.propagation)
  "agentFixtureImplementation"(libs.caffeine)
  "agentFixtureImplementation"(libs.otel)
  "agentFixtureImplementation"(libs.springboot4.starter.cache)
  "agentFixtureImplementation"(libs.springboot4.starter.graphql)
  "agentFixtureImplementation"(libs.springboot4.starter.jdbc)
  "agentFixtureImplementation"(libs.springboot4.starter.kafka)
  "agentFixtureImplementation"(libs.springboot4.starter.restclient)
  "agentFixtureImplementation"(libs.springboot4.starter.web)
  "agentFixtureImplementation"(libs.springboot4.starter.webclient)
  "agentFixtureImplementation"(libs.springboot4.starter.webflux)
  "agentFixtureRuntimeOnly"(libs.hsqldb)
}

// Swaps Logback for Log4j2 where a classpath has both starters, which only
// integrationTestLog4j2's has.
dependencies {
  modules {
    module("org.springframework.boot:spring-boot-starter-logging") {
      replacedBy(
        "org.springframework.boot:spring-boot-starter-log4j2",
        "Use Log4j2 instead of Logback",
      )
    }
  }
}

testing {
  suites {
    // Runs a Spring Boot app in the test's JVM against MockBugTrackServer. It is a suite of its own
    // because the unit tests' classpath carries the agent, which switches BugTrack into agent mode.
    register<JvmTestSuite>("integrationTest") {
      useJUnit()
      dependencies {
        implementation(platform(SpringBootPlugin.BOM_COORDINATES))
        implementation(projects.bugtrackingSpringBoot4Starter)
        implementation(projects.bugtrackingAsyncProfiler)
        implementation(projects.bugtrackingGraphql22)
        implementation(projects.bugtrackingJdbc)
        implementation(projects.bugtrackingKafka)
        implementation(projects.bugtrackingLogback)
        implementation(projects.bugtrackingOkhttp)
        implementation(projects.bugtrackingTestSupport)
        // Reactor's automatic context propagation needs it to carry the BugTrack scope across
        // threads.
        implementation(libs.context.propagation)
        implementation(libs.kotlin.test.junit)
        implementation(libs.google.truth)
        implementation(libs.caffeine)
        implementation(libs.okhttp)
        implementation(libs.springboot4.resttestclient)
        implementation(libs.springboot4.starter.aspectj)
        implementation(libs.springboot4.starter.cache)
        implementation(libs.springboot4.starter.graphql)
        implementation(libs.springboot4.starter.jdbc)
        implementation(libs.springboot4.starter.kafka)
        implementation(libs.springboot4.starter.restclient)
        implementation(libs.springboot4.starter.test)
        implementation(libs.springboot4.starter.web)
        implementation(libs.springboot4.starter.webclient)
        implementation(libs.springboot4.starter.webflux)
        implementation(libs.spring.kafka4.test)
        runtimeOnly(libs.hsqldb)
      }
    }

    // The servlet app with Log4j2 instead of Logback, so BugTrack's auto-configuration attaches its
    // Log4j2 appender.
    register<JvmTestSuite>("integrationTestLog4j2") {
      useJUnit()
      dependencies {
        implementation(platform(SpringBootPlugin.BOM_COORDINATES))
        implementation(projects.bugtrackingSpringBoot4Starter)
        implementation(projects.bugtrackingLog4j2)
        implementation(projects.bugtrackingTestSupport)
        implementation(libs.kotlin.test.junit)
        implementation(libs.google.truth)
        implementation("org.springframework.boot:spring-boot-starter-log4j2")
        implementation(libs.springboot4.resttestclient)
        implementation(libs.springboot4.starter.restclient)
        implementation(libs.springboot4.starter.test)
        implementation(libs.springboot4.starter.web)
      }
    }

    // The same for a reactive app: without the servlet stack, Spring Boot starts a WebFlux server.
    register<JvmTestSuite>("integrationTestWebflux") {
      useJUnit()
      dependencies {
        implementation(platform(SpringBootPlugin.BOM_COORDINATES))
        implementation(projects.bugtrackingSpringBoot4Starter)
        implementation(projects.bugtrackingAsyncProfiler)
        implementation(projects.bugtrackingGraphql22)
        implementation(projects.bugtrackingLogback)
        implementation(projects.bugtrackingTestSupport)
        // Reactor's automatic context propagation needs it to carry the BugTrack scope across
        // threads.
        implementation(libs.context.propagation)
        implementation(libs.kotlin.test.junit)
        implementation(libs.google.truth)
        implementation(libs.caffeine)
        implementation(libs.springboot4.resttestclient)
        // For TestRestTemplate; it doesn't add the servlet stack.
        implementation(libs.springboot4.starter.restclient)
        implementation(libs.springboot4.starter.cache)
        implementation(libs.springboot4.starter.graphql)
        implementation(libs.springboot4.starter.test)
        implementation(libs.springboot4.starter.webclient)
        implementation(libs.springboot4.starter.webflux)
      }
    }

    // The same with BugTrack tracing through the OpenTelemetry SDK in the app's JVM instead of the
    // agent.
    register<JvmTestSuite>("integrationTestOtelNoAgent") {
      useJUnit()
      dependencies {
        implementation(platform(SpringBootPlugin.BOM_COORDINATES))
        implementation(projects.bugtrackingSpringBoot4Starter)
        implementation(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgentlessSpring)
        implementation(projects.bugtrackingAsyncProfiler)
        implementation(projects.bugtrackingGraphql22)
        implementation(projects.bugtrackingJdbc)
        implementation(projects.bugtrackingKafka)
        implementation(projects.bugtrackingLogback)
        implementation(projects.bugtrackingTestSupport)
        // Reactor's automatic context propagation needs it to carry the BugTrack scope across
        // threads.
        implementation(libs.context.propagation)
        implementation(libs.kotlin.test.junit)
        implementation(libs.google.truth)
        implementation(libs.springboot4.resttestclient)
        implementation(libs.springboot4.starter.aspectj)
        implementation(libs.springboot4.starter.graphql)
        implementation(libs.springboot4.starter.jdbc)
        implementation(libs.springboot4.starter.kafka)
        implementation(libs.springboot4.starter.restclient)
        implementation(libs.springboot4.starter.test)
        implementation(libs.springboot4.starter.web)
        implementation(libs.springboot4.starter.webclient)
        implementation(libs.springboot4.starter.webflux)
        implementation(libs.spring.kafka4.test)
        runtimeOnly(libs.hsqldb)
      }
    }

    // The OpenTelemetry agent tests, against agentFixture's app.
    named<JvmTestSuite>("integrationTestOtelAgent") {
      dependencies {
        implementation(platform(SpringBootPlugin.BOM_COORDINATES))
        implementation(projects.bugtrackingTestSupport)
        implementation(libs.kotlin.test.junit)
        implementation(libs.google.truth)
        // For TestRestTemplate. Only the app's JVM runs the agent, so it doesn't trace the tests.
        implementation(libs.springboot4.resttestclient)
        implementation(libs.springboot4.starter.restclient)
        implementation(libs.springboot4.starter.test)
        implementation(libs.spring.kafka4.test)
      }
    }

    // The servlet app with the OpenTelemetry Spring Boot starter, set up by
    // bugtracking-opentelemetry-otlp-spring to export traces over OTLP while BugTrack handles the rest.
    register<JvmTestSuite>("integrationTestOtlp") {
      useJUnit()
      dependencies {
        implementation(platform(SpringBootPlugin.BOM_COORDINATES))
        implementation(projects.bugtrackingSpringBoot4Starter)
        implementation(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryOtlpSpring)
        implementation(projects.bugtrackingAsyncProfiler)
        implementation(projects.bugtrackingGraphql22)
        implementation(projects.bugtrackingJdbc)
        implementation(projects.bugtrackingLogback)
        implementation(projects.bugtrackingTestSupport)
        // Reactor's automatic context propagation needs it to carry the BugTrack scope across
        // threads.
        implementation(libs.context.propagation)
        implementation(libs.kotlin.test.junit)
        implementation(libs.google.truth)
        implementation(libs.caffeine)
        implementation(libs.springboot4.resttestclient)
        implementation(libs.springboot4.starter.aspectj)
        implementation(libs.springboot4.starter.cache)
        implementation(libs.springboot4.starter.graphql)
        implementation(libs.springboot4.starter.jdbc)
        implementation(libs.springboot4.starter.restclient)
        implementation(libs.springboot4.starter.test)
        implementation(libs.springboot4.starter.web)
        implementation(libs.springboot4.starter.webclient)
        implementation(libs.springboot4.starter.webflux)
        runtimeOnly(libs.hsqldb)
      }
    }
  }
}

// The Spring Boot Gradle plugin compiles apps with parameter names, which Spring reads, for example
// to resolve `#id` in a cache key.
listOf(
    "compileIntegrationTestKotlin",
    "compileIntegrationTestWebfluxKotlin",
    "compileIntegrationTestOtelNoAgentKotlin",
    "compileAgentFixtureKotlin",
    "compileIntegrationTestOtlpKotlin",
  )
  .forEach {
    tasks.named<KotlinCompile>(it) { compilerOptions.javaParameters = true }
  }

// The suites on each Spring Boot 4 version the CI matrix tests.
dependencyMatrix {
  jvmTestSuites(
    name = "springBoot",
    groups = listOf("org.springframework.boot"),
    versionsFile = "spring-boot-4-versions.json",
  ) {
    test("integrationTest")
    test("integrationTestLog4j2")
    test("integrationTestWebflux")
    test("integrationTestOtelNoAgent")
    test("integrationTestOtlp")
    otelAgentTests()
  }
}
