import net.ltgt.gradle.errorprone.errorprone
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
  `java-library`
  id("com.ciplnew.bugtracking.javadoc")
  id("com.ciplnew.bugtracking.dependency-matrix")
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

dependencies {
  api(projects.bugtracking)

  compileOnly(platform(libs.springboot2.bom))
  compileOnly(Config.Libs.springWeb)
  compileOnly(Config.Libs.springAop)
  compileOnly(Config.Libs.springSecurityWeb)
  compileOnly(libs.aspectjweaver)
  compileOnly(Config.Libs.springWebflux)
  compileOnly(projects.bugtrackingGraphql)
  compileOnly(projects.bugtrackingKafka)
  compileOnly(projects.bugtrackingQuartz)
  compileOnly(libs.jetbrains.annotations)
  compileOnly(libs.nopen.annotations)
  compileOnly(libs.otel)
  compileOnly(libs.servlet.api)
  compileOnly(libs.slf4j.api)
  compileOnly(libs.spring.graphql)
  compileOnly(libs.springboot.starter.quartz)
  compileOnly(libs.spring.kafka2)
  compileOnly(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryAgentcustomization)
  compileOnly(projects.bugtrackingOpentelemetry.bugtrackingOpentelemetryBootstrap)

  errorprone(libs.errorprone.core)
  errorprone(libs.nopen.checker)
  errorprone(libs.nullaway)

  // tests
  testImplementation(projects.bugtrackingTestSupport)
  testImplementation(projects.bugtrackingGraphql)
  testImplementation(projects.bugtrackingKafka)
  testImplementation(kotlin(Config.kotlinStdLib))
  testImplementation(libs.awaitility.kotlin)
  testImplementation(libs.graphql.java17)
  testImplementation(libs.kotlin.test.junit)
  testImplementation(libs.mockito.kotlin)
  testImplementation(libs.mockito.core)
  testImplementation(libs.springboot.starter.aop)
  testImplementation(libs.springboot.starter.graphql)
  testImplementation(libs.springboot.starter.security)
  testImplementation(libs.spring.kafka2)
  testImplementation(libs.springboot.starter.test)
  testImplementation(libs.springboot.starter.web)
  testImplementation(libs.springboot.starter.webflux)
}

buildConfig {
  useJavaOutput()
  packageName("com.ciplnew.bugtracking.spring")
  buildConfigField(
    "String",
    "BUGTRACK_SPRING_SDK_NAME",
    "\"${Config.BugTrack.BUGTRACK_SPRING_SDK_NAME}\"",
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
      "BugTrack-SDK-Name" to Config.BugTrack.BUGTRACK_SPRING_SDK_NAME,
      "BugTrack-SDK-Package-Name" to "maven:io.github.cipl-sheik:bugtracking-spring",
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
        implementation(platform(libs.springboot2.bom))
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

// The suites on each Spring Boot 2 version the CI matrix tests.
dependencyMatrix {
  jvmTestSuites(
    name = "springBoot",
    groups = listOf("org.springframework.boot"),
    versionsFile = "spring-boot-2-versions.json",
  ) {
    test("integrationTest")
  }
}
