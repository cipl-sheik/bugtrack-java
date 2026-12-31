import java.util.zip.ZipFile
import net.ltgt.gradle.errorprone.errorprone
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
  `java-library`
  id("com.ciplnew.bugtracking.javadoc")
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.errorprone)
  alias(libs.plugins.gradle.versions)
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
  api(projects.bugtrackingSpringBootJakarta)
  api(libs.springboot3.starter)

  annotationProcessor(platform(SpringBootPlugin.BOM_COORDINATES))
  annotationProcessor(Config.AnnotationProcessors.springBootAutoConfigure)
  annotationProcessor(Config.AnnotationProcessors.springBootConfiguration)

  compileOnly(libs.jetbrains.annotations)
  compileOnly(libs.nopen.annotations)

  errorprone(libs.errorprone.core)
  errorprone(libs.nopen.checker)
  errorprone(libs.nullaway)
}

tasks.withType<JavaCompile>().configureEach {
  options.errorprone {
    check("NullAway", net.ltgt.gradle.errorprone.CheckSeverity.ERROR)
    option("NullAway:AnnotatedPackages", "com.ciplnew.bugtracking")
  }
}

base.archivesName.set("bugtracking-spring-boot")

evaluationDependsOn(":bugtracking")

evaluationDependsOn(":bugtracking-servlet-jakarta")

evaluationDependsOn(":bugtracking-spring-jakarta")

evaluationDependsOn(":bugtracking-spring-boot-jakarta")

evaluationDependsOn(":bugtracking-reactor")

val bundledJarTasks =
  listOf(
    ":bugtracking",
    ":bugtracking-servlet-jakarta",
    ":bugtracking-spring-jakarta",
    ":bugtracking-spring-boot-jakarta",
    ":bugtracking-reactor",
  )

val bundledJars = bundledJarTasks.map { path ->
  project(path).tasks.named<Jar>("jar").flatMap { it.archiveFile }
}

val mergeBundledServiceFiles =
  tasks.register("mergeBundledServiceFiles") {
    val outputDir = layout.buildDirectory.dir("merged-bundle-services")
    outputs.dir(outputDir)
    inputs.files(bundledJars)
    doLast {
      val destRoot = outputDir.get().asFile
      destRoot.deleteRecursively()
      destRoot.mkdirs()
      val merged = linkedMapOf<String, LinkedHashSet<String>>()
      inputs.files.forEach { jarFile ->
        ZipFile(jarFile).use { zip ->
          zip
            .entries()
            .asSequence()
            .filter { !it.isDirectory && it.name.startsWith("META-INF/services/") }
            .forEach { entry ->
              val lines = merged.getOrPut(entry.name) { linkedSetOf() }
              zip.getInputStream(entry).bufferedReader().useLines { fileLines ->
                fileLines
                  .map { it.trim() }
                  .filter { it.isNotEmpty() && !it.startsWith("#") }
                  .forEach { lines.add(it) }
              }
            }
        }
      }
      merged.forEach { (relative, lines) ->
        val out = destRoot.resolve(relative)
        out.parentFile.mkdirs()
        out.writeText(lines.joinToString(separator = "\n", postfix = "\n"))
      }
    }
  }

tasks.jar {
  manifest {
    attributes(
      "BugTrack-Version-Name" to project.version,
      "BugTrack-SDK-Name" to "bugtrack-spring-boot",
      "BugTrack-SDK-Package-Name" to "maven:io.github.cipl-sheik:bugtracking-spring-boot",
      "Implementation-Vendor" to "CIPL",
      "Implementation-Title" to "bugtracking-spring-boot",
      "Implementation-Version" to project.version,
    )
  }
  duplicatesStrategy = DuplicatesStrategy.EXCLUDE
  dependsOn(mergeBundledServiceFiles)
  bundledJarTasks.forEach { path ->
    dependsOn("$path:jar")
    from(zipTree(project(path).tasks.named<Jar>("jar").map { it.archiveFile })) {
      exclude("META-INF/MANIFEST.MF")
      exclude("META-INF/services/**")
    }
  }
  from(mergeBundledServiceFiles)
}

afterEvaluate {
  extensions
    .findByType(org.gradle.api.publish.PublishingExtension::class.java)
    ?.publications
    ?.withType(org.gradle.api.publish.maven.MavenPublication::class.java)
    ?.configureEach { artifactId = "bugtracking-spring-boot" }
}
