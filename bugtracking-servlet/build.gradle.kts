import net.ltgt.gradle.errorprone.errorprone
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
  `java-library`
  id("com.ciplnew.bugtracking.javadoc")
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
  compilerOptions.jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8
  compilerOptions.languageVersion = org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_1_9
  compilerOptions.apiVersion = org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_1_9
}

dependencies {
  api(projects.bugtracking)

  compileOnly(libs.jetbrains.annotations)
  compileOnly(libs.nopen.annotations)
  compileOnly(libs.servlet.api)
  errorprone(libs.errorprone.core)
  errorprone(libs.nopen.checker)
  errorprone(libs.nullaway)

  // tests
  testImplementation(projects.bugtrackingTestSupport)
  testImplementation(kotlin(Config.kotlinStdLib))
  testImplementation(libs.awaitility.kotlin)
  testImplementation(libs.kotlin.test.junit)
  testImplementation(libs.mockito.kotlin)
  testImplementation(libs.springboot.starter.test)
  testImplementation(libs.springboot.starter.web)
}

val integrationTest =
  testing.suites.register<JvmTestSuite>("integrationTest") {
    useJUnit()
    dependencies {
      implementation(project())
      implementation(projects.bugtrackingTestSupport)
      implementation(libs.google.truth)
      implementation(libs.kotlin.test.junit)
      compileOnly(libs.tomcat85.embed.core)
      runtimeOnly(libs.tomcat85.embed.core)
    }
    targets.named("integrationTest") {
      testTask.configure {
        description = "Runs the servlet integration test on Tomcat 8.5 and Servlet 3.1"
        systemProperty("com.ciplnew.bugtracking.test.tomcat-version-prefix", "8.5.")
        systemProperty("com.ciplnew.bugtracking.test.servlet-major-version", "3")
        systemProperty("com.ciplnew.bugtracking.test.servlet-minor-version", "1")
      }
    }
  }

val integrationTestSourceSet = sourceSets["integrationTest"]
val integrationTestTomcat9RuntimeClasspath =
  configurations.resolvable("integrationTestTomcat9RuntimeClasspath") {
    extendsFrom(configurations[integrationTestSourceSet.implementationConfigurationName])
    attributes.addAllLater(
      configurations[integrationTestSourceSet.runtimeClasspathConfigurationName].attributes,
    )
  }

dependencies {
  add(integrationTestTomcat9RuntimeClasspath.name, libs.tomcat9.embed.core)
}

integrationTest {
  targets.register("integrationTestTomcat9") {
    testTask.configure {
      description = "Runs the servlet integration test on Tomcat 9 and Servlet 4"
      classpath = integrationTestSourceSet.output + integrationTestTomcat9RuntimeClasspath.get()
      systemProperty("com.ciplnew.bugtracking.test.tomcat-version-prefix", "9.0.")
      systemProperty("com.ciplnew.bugtracking.test.servlet-major-version", "4")
      systemProperty("com.ciplnew.bugtracking.test.servlet-minor-version", "0")
    }
  }
}

tasks.withType<JavaCompile>().configureEach {
  options.errorprone {
    check("NullAway", net.ltgt.gradle.errorprone.CheckSeverity.ERROR)
    option("NullAway:AnnotatedPackages", "com.ciplnew.bugtracking")
  }
}

buildConfig {
  useJavaOutput()
  packageName("com.ciplnew.bugtracking.servlet")
  buildConfigField(
    "String",
    "BUGTRACK_SERVLET_SDK_NAME",
    "\"${Config.BugTrack.BUGTRACK_SERVLET_SDK_NAME}\"",
  )
  buildConfigField("String", "VERSION_NAME", "\"${project.version}\"")
}

tasks.jar {
  manifest {
    attributes(
      "BugTrack-Version-Name" to project.version,
      "BugTrack-SDK-Name" to Config.BugTrack.BUGTRACK_SERVLET_SDK_NAME,
      "BugTrack-SDK-Package-Name" to "maven:io.github.cipl-sheik:bugtracking-servlet",
      "Implementation-Vendor" to "CIPL",
      "Implementation-Title" to project.name,
      "Implementation-Version" to project.version,
    )
  }
}
