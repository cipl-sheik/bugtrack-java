import com.ciplnew.bugtracking.gradle.otelAgentTests
import net.ltgt.gradle.errorprone.errorprone
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
  `java-library`
  id("com.ciplnew.bugtracking.javadoc")
  id("com.ciplnew.bugtracking.dependency-matrix")
  id("com.ciplnew.bugtracking.otel-agent-tests")
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.errorprone)
  alias(libs.plugins.gradle.versions)
  alias(libs.plugins.buildconfig)
  id("com.ciplnew.bugtracking.animalsniffer")
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
  id("com.ciplnew.bugtracking.publish")
  id("com.ciplnew.bugtracking.api-validation")
}

tasks.named<KotlinCompile>("compileKotlin") {
  compilerOptions.jvmTarget = JvmTarget.JVM_1_8
  compilerOptions.languageVersion = org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_1_9
  compilerOptions.apiVersion = org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_1_9
}

// Spring scans the integration test apps' own bytecode with its repackaged ASM at startup, and
// the ASM in Spring before 5.3.26 fails on class files as new as the toolchain's: "Unsupported
// class file major version 65". The Spring Boot 2.x matrix's 2.7.0 (Spring 5.3.20) reads up to
// Java 19, so the suites target 17. Remove this once the matrix moves 2.7.0 to 2.7.10 or later.
// The suites are Kotlin only. Their Java tasks keep the toolchain's level, because it decides
// which Java version their classpaths ask for, and bugtracking-test-support needs the toolchain's.
tasks
  .withType<KotlinCompile>()
  .matching { it.name !in setOf("compileKotlin", "compileTestKotlin") }
  .configureEach {
    compilerOptions.jvmTarget = JvmTarget.JVM_17
    jvmTargetValidationMode = org.jetbrains.kotlin.gradle.dsl.jvm.JvmTargetValidationMode.IGNORE
  }

dependencies {
  constraints {
    testImplementation(libs.okhttp) { version { strictly(libs.versions.okhttp.get()) } }
    testImplementation(libs.okhttp.mockwebserver) {
      version { strictly(libs.versions.okhttp.get()) }
    }
  }

  api(projects.bugtracking)
  api(projects.bugtrackingSpring)
  compileOnly(projects.bugtrackingLogback)
  compileOnly(projects.bugtrackingOkhttp)
  compileOnly(libs.okhttp)
  compileOnly(projects.bugtrackingApacheHttpClient5)
  compileOnly(libs.jetbrains.annotations)
  compileOnly(libs.nopen.annotations)
  compileOnly(libs.reactor.core)
  compileOnly(libs.servlet.api)
  compileOnly(libs.springboot.starter)
  compileOnly(libs.springboot.starter.aop)
  compileOnly(libs.spring.graphql)
  compileOnly(libs.springboot.starter.quartz)
  compileOnly(libs.springboot.starter.security)
  compileOnly(libs.spring.kafka2)
  compileOnly(platform(libs.springboot2.bom))
  compileOnly(Config.Libs.springWeb)
  compileOnly(Config.Libs.springWebflux)
  compileOnly(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryCore)
  compileOnly(projects.bugtrackingGraphql)
  compileOnly(projects.bugtrackingKafka)
  compileOnly(projects.bugtrackingQuartz)

  annotationProcessor(platform(libs.springboot2.bom))
  annotationProcessor(Config.AnnotationProcessors.springBootAutoConfigure)
  annotationProcessor(Config.AnnotationProcessors.springBootConfiguration)

  errorprone(libs.errorprone.core)
  errorprone(libs.nopen.checker)
  errorprone(libs.nullaway)

  // tests
  testImplementation(projects.bugtrackingLogback)
  testImplementation(projects.bugtrackingOkhttp)
  testImplementation(projects.bugtrackingQuartz)
  testImplementation(projects.bugtrackingApacheHttpClient5)
  testImplementation(projects.bugtrackingKafka)
  testImplementation(projects.bugtrackingTestSupport)
  testImplementation(kotlin(Config.kotlinStdLib))
  testImplementation(libs.kotlin.test.junit)
  testImplementation(libs.google.truth)
  testImplementation(libs.mockito.kotlin)
  testImplementation(libs.okhttp)
  testImplementation(libs.okhttp.mockwebserver)
  testImplementation(libs.otel)
  testImplementation(libs.otel.extension.autoconfigure.spi)
  testImplementation(libs.springboot.starter)
  testImplementation(libs.springboot.starter.aop)
  testImplementation(libs.springboot.starter.quartz)
  testImplementation(libs.springboot.starter.security)
  testImplementation(libs.spring.kafka2)
  testImplementation(libs.springboot.starter.test)
  testImplementation(libs.springboot.starter.web)
  testImplementation(libs.springboot.starter.webflux)
  testImplementation(libs.springboot3.otel)
  testImplementation(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryCore)
  testImplementation(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgent)
  testImplementation(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgentcustomization)
  testImplementation(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryBootstrap)
  testImplementation(projects.bugtrackingAsyncProfiler)
}

buildConfig {
  useJavaOutput()
  packageName("com.ciplnew.bugtracking.spring.boot")
  buildConfigField(
    "String",
    "BUGTRACK_SPRING_BOOT_SDK_NAME",
    "\"${Config.BugTrack.BUGTRACK_SPRING_BOOT_SDK_NAME}\"",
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
      "BugTrack-SDK-Name" to Config.BugTrack.BUGTRACK_SPRING_BOOT_SDK_NAME,
      "BugTrack-SDK-Package-Name" to "maven:io.github.cipl-sheik:bugtracking-spring-boot-javax",
      "Implementation-Vendor" to "CIPL",
      "Implementation-Title" to project.name,
      "Implementation-Version" to project.version,
    )
  }
}

// The app the OpenTelemetry agent tests run in a child JVM.
dependencies {
  "agentFixtureImplementation"(platform(libs.springboot2.bom))
  "agentFixtureImplementation"(projects.bugtrackingSpringBootStarter)
  "agentFixtureImplementation"(projects.bugtrackingAsyncProfiler)
  "agentFixtureImplementation"(projects.bugtrackingGraphql)
  "agentFixtureImplementation"(projects.bugtrackingJdbc)
  "agentFixtureImplementation"(projects.bugtrackingKafka)
  "agentFixtureImplementation"(projects.bugtrackingLogback)
  "agentFixtureImplementation"(kotlin(Config.kotlinStdLib))
  "agentFixtureImplementation"(libs.otel)
  "agentFixtureImplementation"(libs.springboot.starter.graphql)
  "agentFixtureImplementation"(libs.springboot.starter.jdbc)
  "agentFixtureImplementation"(libs.springboot.starter.web)
  "agentFixtureImplementation"(libs.springboot.starter.webflux)
  "agentFixtureImplementation"(libs.spring.kafka2)
  "agentFixtureRuntimeOnly"(libs.hsqldb)
}

testing {
  suites {
    // Runs a Spring Boot app in the test's JVM against MockBugTrackServer. It is a suite of its own
    // because the unit tests' classpath carries the agent, which switches BugTrack into agent mode.
    register<JvmTestSuite>("integrationTest") {
      useJUnit()
      dependencies {
        implementation(platform(libs.springboot2.bom))
        implementation(projects.bugtrackingSpringBootStarter)
        implementation(projects.bugtrackingAsyncProfiler)
        implementation(projects.bugtrackingGraphql)
        implementation(projects.bugtrackingJdbc)
        implementation(projects.bugtrackingKafka)
        implementation(projects.bugtrackingLogback)
        implementation(projects.bugtrackingOkhttp)
        implementation(projects.bugtrackingTestSupport)
        implementation(libs.kotlin.test.junit)
        implementation(libs.google.truth)
        implementation(libs.caffeine)
        implementation(libs.okhttp)
        implementation(libs.springboot.starter.aop)
        implementation(libs.springboot.starter.cache)
        implementation(libs.springboot.starter.graphql)
        implementation(libs.springboot.starter.jdbc)
        implementation(libs.springboot.starter.test)
        implementation(libs.springboot.starter.web)
        implementation(libs.springboot.starter.webflux)
        implementation(libs.spring.kafka2)
        implementation(libs.spring.kafka2.test)
        runtimeOnly(libs.hsqldb)
      }
    }

    // The same for a reactive app: without the servlet stack, Spring Boot starts a WebFlux server.
    register<JvmTestSuite>("integrationTestWebflux") {
      useJUnit()
      dependencies {
        implementation(platform(libs.springboot2.bom))
        implementation(projects.bugtrackingSpringBootStarter)
        implementation(projects.bugtrackingAsyncProfiler)
        implementation(projects.bugtrackingGraphql)
        implementation(projects.bugtrackingLogback)
        implementation(projects.bugtrackingTestSupport)
        implementation(libs.kotlin.test.junit)
        implementation(libs.google.truth)
        implementation(libs.springboot.starter.graphql)
        implementation(libs.springboot.starter.test)
        implementation(libs.springboot.starter.webflux)
      }
    }

    // The same with BugTrack tracing through the OpenTelemetry SDK in the app's JVM instead of the
    // agent.
    register<JvmTestSuite>("integrationTestOtelNoAgent") {
      useJUnit()
      dependencies {
        implementation(platform(libs.springboot2.bom))
        implementation(projects.bugtrackingSpringBootStarter)
        implementation(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgentlessSpring)
        implementation(projects.bugtrackingAsyncProfiler)
        implementation(projects.bugtrackingGraphql)
        implementation(projects.bugtrackingJdbc)
        implementation(projects.bugtrackingKafka)
        implementation(projects.bugtrackingLogback)
        implementation(projects.bugtrackingTestSupport)
        implementation(libs.kotlin.test.junit)
        implementation(libs.google.truth)
        implementation(libs.springboot.starter.aop)
        implementation(libs.springboot.starter.graphql)
        implementation(libs.springboot.starter.jdbc)
        implementation(libs.springboot.starter.test)
        implementation(libs.springboot.starter.web)
        implementation(libs.springboot.starter.webflux)
        implementation(libs.spring.kafka2)
        implementation(libs.spring.kafka2.test)
        runtimeOnly(libs.hsqldb)
      }
    }

    // The OpenTelemetry agent tests, against agentFixture's app.
    named<JvmTestSuite>("integrationTestOtelAgent") {
      dependencies {
        implementation(platform(libs.springboot2.bom))
        implementation(projects.bugtrackingTestSupport)
        implementation(libs.kotlin.test.junit)
        implementation(libs.google.truth)
        // For TestRestTemplate. Only the app's JVM runs the agent, so it doesn't trace the tests.
        implementation(libs.springboot.starter.test)
        implementation(libs.springboot.starter.web)
        implementation(libs.spring.kafka2.test)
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
    "compileIntegrationTestOtelAgentKotlin",
  )
  .forEach {
    tasks.named<KotlinCompile>(it) { compilerOptions.javaParameters = true }
  }

// The suites on each Spring Boot 2 version the CI matrix tests.
dependencyMatrix {
  jvmTestSuites(
    name = "springBoot",
    groups = listOf("org.springframework.boot"),
    versionsFile = "spring-boot-2-versions.json",
  ) {
    test("integrationTest")
    test("integrationTestWebflux")
    test("integrationTestOtelNoAgent")
    otelAgentTests()
  }
}
