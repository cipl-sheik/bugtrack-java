import net.ltgt.gradle.errorprone.errorprone
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
  `java-library`
  alias(libs.plugins.kotlin.jvm)
  id("com.ciplnew.bugtracking.detekt")
  id("com.ciplnew.bugtracking.javadoc")
  alias(libs.plugins.errorprone)
  alias(libs.plugins.gradle.versions)
  alias(libs.plugins.buildconfig)
  id("com.ciplnew.bugtracking.animalsniffer.android")
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
  id("com.ciplnew.bugtracking.publish")
  id("com.ciplnew.bugtracking.api-validation")
}

tasks.named<KotlinCompile>("compileKotlin") {
  compilerOptions.jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8
  compilerOptions.languageVersion = org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_1_9
  compilerOptions.apiVersion = org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_1_9
}

kotlin { explicitApi() }

dependencies {
  api(projects.bugtracking)

  implementation(kotlin(Config.kotlinStdLib, Config.kotlinStdLibVersionAndroid))
  api(projects.bugtrackingKotlinExtensions)

  compileOnly(libs.jetbrains.annotations)
  compileOnly(libs.nopen.annotations)
  compileOnly(libs.ktor.client.core)
  errorprone(libs.errorprone.core)
  errorprone(libs.nopen.checker)
  errorprone(libs.nullaway)

  testImplementation(projects.bugtrackingTestSupport)
  testImplementation(libs.kotlin.test.junit)
  testImplementation(libs.google.truth)
  testImplementation(libs.mockito.kotlin)
  testImplementation(libs.mockito.core)
  testImplementation(libs.ktor.client.core)
  testImplementation(libs.ktor.client.java)
  testImplementation(libs.okhttp.mockwebserver)
}

testing {
  suites {
    register<JvmTestSuite>("testKtor300") {
      useJUnit()
      dependencies {
        implementation(enforcedPlatform("io.ktor:ktor-bom:3.0.0"))
      }
      sources {
        java.setSrcDirs(sourceSets.test.get().java.srcDirs)
        resources.setSrcDirs(sourceSets.test.get().resources.srcDirs)
      }
    }
  }
}

configurations.named("testKtor300Implementation") {
  extendsFrom(configurations.testImplementation.get())
}

kotlin.target.compilations.named("testKtor300") {
  associateWith(kotlin.target.compilations.getByName("main"))
}

tasks.check { dependsOn(testing.suites.named("testKtor300")) }

buildConfig {
  useJavaOutput()
  packageName("com.ciplnew.bugtracking.ktorClient")
  buildConfigField(
    "String",
    "BUGTRACK_KTOR_CLIENT_SDK_NAME",
    "\"${Config.BugTrack.BUGTRACK_KTOR_CLIENT_SDK_NAME}\"",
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
      "BugTrack-SDK-Name" to Config.BugTrack.BUGTRACK_KTOR_CLIENT_SDK_NAME,
      "BugTrack-SDK-Package-Name" to "maven:io.github.cipl-sheik:bugtracking-ktor-client",
      "Implementation-Vendor" to "CIPL",
      "Implementation-Title" to project.name,
      "Implementation-Version" to project.version,
    )
  }
}
