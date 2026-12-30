import net.ltgt.gradle.errorprone.errorprone
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
  `java-library`
  id("com.ciplnew.bugtracking.javadoc")
  alias(libs.plugins.kotlin.jvm)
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
}

dependencies {
  errorprone(libs.errorprone.core)
  errorprone(libs.nopen.checker)
  errorprone(libs.nullaway)
  compileOnly(libs.jetbrains.annotations)
  compileOnly(libs.nopen.annotations)
  // tests
  testImplementation(kotlin(Config.kotlinStdLib))
  testImplementation(libs.awaitility.kotlin)
  testImplementation(libs.google.truth)
  testImplementation(libs.javafaker)
  testImplementation(libs.kotlin.test.junit)
  testImplementation(libs.mockito.kotlin)
  testImplementation(libs.mockito.core)
  testImplementation(libs.msgpack)
  testImplementation(libs.okhttp.mockwebserver)
  testImplementation(libs.okhttp.tls)
  testImplementation(libs.okio)
  testImplementation(projects.bugtrackingTestSupport)
}

bugtrackingAnimalSniffer {
  // We manually check on Android if it's available (API 26+).
  ignoreClasses("java.time.Instant")
  // Uses java.util.function.Supplier, but must be manually invoked.
  mainExcludes("**/com/ciplnew/bugtracking/BugTrackWrapper.class")
}

tasks {
  test {
    // java.lang open is needed by tests that reflectively rewrite Class names; it was previously
    // provided implicitly by the jacoco test agent, which has been removed.
    jvmArgs(
      "--add-opens",
      "java.base/java.util.concurrent=ALL-UNNAMED",
      "--add-opens",
      "java.base/java.lang=ALL-UNNAMED",
    )
    // BugTrackEnvelopeItemTest."fromAttachment with file SecurityManager denies read access" installs
    // a SecurityManager to simulate unreadable attachments; JDK 18+ refuses that without opt-in.
    systemProperty("java.security.manager", "allow")
    environment["BUGTRACK_TEST_PROPERTY"] = "\"some-value\""
    environment["BUGTRACK_TEST_MAP_KEY1"] = "\"value1\""
    environment["BUGTRACK_TEST_MAP_KEY2"] = "value2"
  }
}

buildConfig {
  useJavaOutput()
  packageName("com.ciplnew.bugtracking")
  buildConfigField("String", "BUGTRACK_JAVA_SDK_NAME", "\"bugtrack-java\"")
  buildConfigField("String", "VERSION_NAME", "\"${project.version}\"")
}

tasks.withType<JavaCompile>().configureEach {
  dependsOn(tasks.generateBuildConfig)
  options.errorprone {
    check("NullAway", net.ltgt.gradle.errorprone.CheckSeverity.ERROR)
    option("NullAway:AnnotatedPackages", "com.ciplnew.bugtracking")
  }
  options.errorprone.errorproneArgs.add("-XepExcludedPaths:.*/com/ciplnew/bugtracking/vendor/.*")
}

base.archivesName.set("bugtracking")

tasks.jar {
  from(rootProject.file("THIRD_PARTY_NOTICES.md")) {
    into("META-INF")
    rename { "BUGTRACK_THIRD_PARTY_NOTICES.md" }
  }
  manifest {
    attributes(
      "BugTrack-Version-Name" to project.version,
      "BugTrack-SDK-Name" to "bugtrack-java",
      "BugTrack-SDK-Package-Name" to "maven:io.github.cipl-sheik:bugtracking",
      "Implementation-Vendor" to "CIPL",
      "Implementation-Title" to "bugtracking",
      "Implementation-Version" to project.version,
    )
  }
}

bugtrackingApiValidation { ignoredPackages.add("com.ciplnew.bugtracking.internal") }

afterEvaluate {
  extensions.findByType(org.gradle.api.publish.PublishingExtension::class.java)
    ?.publications
    ?.withType(org.gradle.api.publish.maven.MavenPublication::class.java)
    ?.configureEach { artifactId = "bugtracking" }
}
