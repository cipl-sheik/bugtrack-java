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
  alias(libs.plugins.errorprone)
  alias(libs.plugins.gradle.versions)
  alias(libs.plugins.buildconfig)
  alias(libs.plugins.springboot3) apply false
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
  id("com.ciplnew.bugtracking.publish")
  id("com.ciplnew.bugtracking.api-validation")
}

// Published code targets Java 17. Test code is not published and follows the toolchain.
tasks.named<JavaCompile>("compileJava") { options.release.set(17) }

tasks.named<KotlinCompile>("compileKotlin") {
  compilerOptions.jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
  compilerOptions.languageVersion = org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_1_9
  compilerOptions.apiVersion = org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_1_9
}

dependencies {
  constraints {
    testImplementation(libs.okhttp) { version { strictly(libs.versions.okhttp.get()) } }
    testImplementation(libs.okhttp.mockwebserver) {
      version { strictly(libs.versions.okhttp.get()) }
    }
  }

  api(projects.bugtracking)
  api(projects.bugtrackingSpringJakarta)
  compileOnly(projects.bugtrackingLogback)
  compileOnly(projects.bugtrackingLog4j2)
  compileOnly(projects.bugtrackingOkhttp)
  compileOnly(libs.okhttp)
  compileOnly(projects.bugtrackingApacheHttpClient5)
  compileOnly(libs.log4j.api)
  compileOnly(libs.log4j.core)
  compileOnly(platform(SpringBootPlugin.BOM_COORDINATES))
  compileOnly(libs.spring.kafka3)
  compileOnly(Config.Libs.springWeb)
  compileOnly(Config.Libs.springWebflux)
  compileOnly(libs.context.propagation)
  compileOnly(libs.jetbrains.annotations)
  compileOnly(libs.nopen.annotations)
  compileOnly(libs.otel)
  compileOnly(libs.reactor.core)
  compileOnly(libs.servlet.jakarta.api)
  compileOnly(libs.springboot3.starter)
  compileOnly(libs.springboot3.starter.aop)
  compileOnly(libs.springboot3.starter.graphql)
  compileOnly(projects.bugtrackingGraphql)
  compileOnly(projects.bugtrackingGraphql22)
  compileOnly(libs.springboot3.starter.quartz)
  compileOnly(projects.bugtrackingQuartz)
  compileOnly(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryCore)
  compileOnly(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgentcustomization)
  compileOnly(libs.springboot3.starter.security)
  api(projects.bugtrackingReactor)

  annotationProcessor(platform(SpringBootPlugin.BOM_COORDINATES))
  annotationProcessor(Config.AnnotationProcessors.springBootAutoConfigure)
  annotationProcessor(Config.AnnotationProcessors.springBootConfiguration)

  errorprone(libs.errorprone.core)
  errorprone(libs.nopen.checker)
  errorprone(libs.nullaway)

  // tests
  testImplementation(projects.bugtrackingLogback)
  testImplementation(projects.bugtrackingOkhttp)
  testImplementation(projects.bugtrackingLog4j2)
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
  testImplementation(libs.springboot3.otel)
  testImplementation(libs.springboot3.starter)
  testImplementation(libs.springboot3.starter.aop)
  testImplementation(libs.springboot3.starter.graphql)
  testImplementation(libs.spring.kafka3)
  testImplementation(libs.springboot3.starter.quartz)
  testImplementation(libs.springboot3.starter.security)
  testImplementation(libs.springboot3.starter.test)
  testImplementation(libs.springboot3.starter.web)
  testImplementation(libs.springboot3.starter.webflux)
  testImplementation(projects.bugtrackingAsyncProfiler)
}

buildConfig {
  useJavaOutput()
  packageName("com.ciplnew.bugtracking.spring.boot.jakarta")
  buildConfigField(
    "String",
    "BUGTRACK_SPRING_BOOT_JAKARTA_SDK_NAME",
    "\"bugtrack-spring-boot\"",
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
      "BugTrack-SDK-Name" to Config.BugTrack.BUGTRACK_SPRING_BOOT_JAKARTA_SDK_NAME,
      "BugTrack-SDK-Package-Name" to "maven:io.github.cipl-sheik:bugtracking-spring-boot-jakarta",
      "Implementation-Vendor" to "CIPL",
      "Implementation-Title" to project.name,
      "Implementation-Version" to project.version,
    )
  }
}

// The app the OpenTelemetry agent tests run in a child JVM.
dependencies {
  "agentFixtureImplementation"(platform(SpringBootPlugin.BOM_COORDINATES))
  "agentFixtureImplementation"(projects.bugtrackingSpringBoot)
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
  "agentFixtureImplementation"(libs.springboot3.starter.cache)
  "agentFixtureImplementation"(libs.springboot3.starter.graphql)
  "agentFixtureImplementation"(libs.springboot3.starter.jdbc)
  "agentFixtureImplementation"(libs.springboot3.starter.web)
  "agentFixtureImplementation"(libs.springboot3.starter.webflux)
  "agentFixtureImplementation"(libs.spring.kafka3)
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
        implementation(projects.bugtrackingSpringBoot)
        implementation(projects.bugtrackingAsyncProfiler)
        implementation(projects.bugtrackingGraphql22)
        implementation(projects.bugtrackingJdbc)
        implementation(projects.bugtrackingKafka)
        implementation(projects.bugtrackingLogback)
        implementation(projects.bugtrackingOkhttp)
        implementation(projects.bugtrackingOpenfeature)
        implementation(projects.bugtrackingTestSupport)
        // Reactor's automatic context propagation needs it to carry the BugTrack scope across
        // threads.
        // The sample only had it because Spring GraphQL pulls it in.
        implementation(libs.context.propagation)
        implementation(libs.kotlin.test.junit)
        implementation(libs.google.truth)
        implementation(libs.caffeine)
        implementation(libs.okhttp)
        implementation(libs.openfeature)
        implementation(libs.springboot3.starter.aop)
        implementation(libs.springboot3.starter.cache)
        implementation(libs.springboot3.starter.graphql)
        implementation(libs.springboot3.starter.jdbc)
        implementation(libs.springboot3.starter.test)
        implementation(libs.springboot3.starter.web)
        implementation(libs.springboot3.starter.webflux)
        implementation(libs.spring.kafka3)
        implementation(libs.spring.kafka3.test)
        runtimeOnly(libs.hsqldb)
      }
    }

    // The servlet app with Log4j2 instead of Logback, so BugTrack's auto-configuration attaches its
    // Log4j2 appender.
    register<JvmTestSuite>("integrationTestLog4j2") {
      useJUnit()
      dependencies {
        implementation(platform(SpringBootPlugin.BOM_COORDINATES))
        implementation(projects.bugtrackingSpringBoot)
        implementation(projects.bugtrackingLog4j2)
        implementation(projects.bugtrackingTestSupport)
        implementation(libs.kotlin.test.junit)
        implementation(libs.google.truth)
        implementation("org.springframework.boot:spring-boot-starter-log4j2")
        implementation(libs.springboot3.starter.test)
        implementation(libs.springboot3.starter.web)
      }
    }

    // The same for a reactive app: without the servlet stack, Spring Boot starts a WebFlux server.
    register<JvmTestSuite>("integrationTestWebflux") {
      useJUnit()
      dependencies {
        implementation(platform(SpringBootPlugin.BOM_COORDINATES))
        implementation(projects.bugtrackingSpringBoot)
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
        implementation(libs.springboot3.starter.cache)
        implementation(libs.springboot3.starter.graphql)
        implementation(libs.springboot3.starter.test)
        implementation(libs.springboot3.starter.webflux)
      }
    }

    // The same with BugTrack tracing through the OpenTelemetry SDK in the app's JVM instead of the
    // agent.
    register<JvmTestSuite>("integrationTestOtelNoAgent") {
      useJUnit()
      dependencies {
        implementation(platform(SpringBootPlugin.BOM_COORDINATES))
        implementation(projects.bugtrackingSpringBoot)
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
        implementation(libs.caffeine)
        implementation(libs.springboot3.starter.aop)
        implementation(libs.springboot3.starter.cache)
        implementation(libs.springboot3.starter.graphql)
        implementation(libs.springboot3.starter.jdbc)
        implementation(libs.springboot3.starter.test)
        implementation(libs.springboot3.starter.web)
        implementation(libs.springboot3.starter.webflux)
        implementation(libs.spring.kafka3)
        implementation(libs.spring.kafka3.test)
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
        implementation(libs.springboot3.starter.test)
        implementation(libs.springboot3.starter.web)
        implementation(libs.spring.kafka3.test)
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
  )
  .forEach {
    tasks.named<KotlinCompile>(it) { compilerOptions.javaParameters = true }
  }

// The suites on each Spring Boot 3 version the CI matrix tests.
dependencyMatrix {
  jvmTestSuites(
    name = "springBoot",
    groups = listOf("org.springframework.boot"),
    versionsFile = "spring-boot-3-versions.json",
  ) {
    test("integrationTest")
    test("integrationTestLog4j2")
    test("integrationTestWebflux")
    test("integrationTestOtelNoAgent")
    otelAgentTests()
  }
}
