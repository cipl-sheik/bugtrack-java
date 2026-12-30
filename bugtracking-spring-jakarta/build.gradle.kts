import net.ltgt.gradle.errorprone.errorprone
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
  `java-library`
  id("com.ciplnew.bugtracking.javadoc")
  id("com.ciplnew.bugtracking.dependency-matrix")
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

kotlin {
  compilerOptions.languageVersion = org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_1_9
  compilerOptions.apiVersion = org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_1_9
  compilerOptions.freeCompilerArgs = listOf("-Xjsr305=strict")
}

tasks.named<KotlinCompile>("compileKotlin") {
  compilerOptions.jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
}

dependencies {
  api(projects.bugtracking)
  compileOnly(projects.bugtrackingKafka)
  compileOnly(platform(SpringBootPlugin.BOM_COORDINATES))
  compileOnly(Config.Libs.springWeb)
  compileOnly(Config.Libs.springAop)
  compileOnly(Config.Libs.springSecurityWeb)
  compileOnly(libs.aspectjweaver)
  compileOnly(libs.context.propagation)
  compileOnly(libs.jetbrains.annotations)
  compileOnly(libs.nopen.annotations)
  compileOnly(libs.otel)
  compileOnly(libs.servlet.jakarta.api)
  compileOnly(libs.slf4j.api)
  compileOnly(libs.springboot3.starter.graphql)
  compileOnly(libs.spring.kafka3)
  compileOnly(libs.springboot3.starter.quartz)

  compileOnly(Config.Libs.springWebflux)
  compileOnly(projects.bugtrackingGraphql)
  compileOnly(projects.bugtrackingGraphql22)
  compileOnly(projects.bugtrackingQuartz)
  compileOnly(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgentcustomization)
  compileOnly(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryBootstrap)
  api(projects.bugtrackingReactor)

  errorprone(libs.errorprone.core)
  errorprone(libs.nopen.checker)
  errorprone(libs.nullaway)

  // tests
  testImplementation(projects.bugtrackingTestSupport)
  testImplementation(projects.bugtrackingGraphql)
  testImplementation(projects.bugtrackingKafka)
  testImplementation(kotlin(Config.kotlinStdLib))
  testImplementation(libs.awaitility.kotlin)
  testImplementation(libs.context.propagation)
  testImplementation(libs.graphql.java24)
  testImplementation(libs.kotlin.test.junit)
  testImplementation(libs.mockito.kotlin)
  testImplementation(libs.mockito.core)
  testImplementation(libs.springboot3.starter.aop)
  testImplementation(libs.springboot3.starter.graphql)
  testImplementation(libs.springboot3.starter.security)
  testImplementation(libs.spring.kafka3)
  testImplementation(libs.springboot3.starter.test)
  testImplementation(libs.springboot3.starter.web)
  testImplementation(libs.springboot3.starter.webflux)
  testImplementation(projects.bugtrackingReactor)
}

buildConfig {
  useJavaOutput()
  packageName("com.ciplnew.bugtracking.spring.jakarta")
  buildConfigField(
    "String",
    "BUGTRACK_SPRING_JAKARTA_SDK_NAME",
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
      "BugTrack-SDK-Name" to Config.BugTrack.BUGTRACK_SPRING_JAKARTA_SDK_NAME,
      "BugTrack-SDK-Package-Name" to "maven:io.github.cipl-sheik:bugtracking-spring-jakarta",
      "Implementation-Vendor" to "CIPL",
      "Implementation-Title" to project.name,
      "Implementation-Version" to project.version,
    )
  }
}

testing {
  suites {
    // Runs a plain Spring MVC app in an embedded Tomcat against MockBugTrackServer, the way a servlet
    // container runs a WAR. Spring Boot isn't on its classpath, because BugTrack behaves differently
    // with it.
    register<JvmTestSuite>("integrationTest") {
      useJUnit()
      dependencies {
        implementation(platform(SpringBootPlugin.BOM_COORDINATES))
        implementation(project())
        implementation(projects.bugtrackingAsyncProfiler)
        implementation(projects.bugtrackingTestSupport)
        implementation(Config.Libs.springWeb)
        implementation(libs.jackson.databind)
        implementation(libs.kotlin.test.junit)
        implementation(libs.google.truth)
        implementation(libs.tomcat.embed.core)
      }
    }
  }
}

// The suites on each Spring Boot 3 version the CI matrix tests.
dependencyMatrix {
  jvmTestSuites(
    name = "springBoot",
    groups = listOf("org.springframework.boot"),
    versionsFile = "spring-boot-3-versions.json",
  ) {
    test("integrationTest")
  }
}
