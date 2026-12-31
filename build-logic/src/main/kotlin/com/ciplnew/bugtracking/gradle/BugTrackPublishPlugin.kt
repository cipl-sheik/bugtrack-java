package com.ciplnew.bugtracking.gradle

import com.vanniktech.maven.publish.JavaLibrary
import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.MavenPublishBaseExtension
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import groovy.util.Node
import java.io.File
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.distribution.DistributionContainer
import org.gradle.api.distribution.plugins.DistributionPlugin
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.tasks.GenerateModuleMetadata
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType

/**
 * Artifacts a customer may resolve from Maven. Spring internals are bundled into
 * `bugtracking-spring-boot`. Android internals stay separate because a fat AAR cannot regenerate
 * each library's `R` class with the app's resource IDs.
 */
internal val CUSTOMER_PUBLISHED_ARTIFACTS =
  setOf(
    "bugtracking",
    "bugtracking-spring-boot",
    "bugtracking-android",
    "bugtracking-android-core",
    "bugtracking-android-ndk",
  )

private const val PUBLIC_GROUP = "io.github.cipl-sheik"

/** Publishes a JVM or Android module and packages it as the zip distribution craft consumes. */
class BugTrackPublishPlugin : Plugin<Project> {
  override fun apply(project: Project) {
    project.configurePublishing(DistributionContainer::configureForJvm)
    // the BOMs are java-platform projects, so they do not depend on themselves
    project.plugins.withId("java-library") { project.alignWithBom("api") }
    project.plugins.withId("com.android.library") { project.alignWithBom("api") }
  }
}

/**
 * Publishes a Kotlin Multiplatform module. Separate from [BugTrackPublishPlugin] because the
 * per-target distributions it lays out have no counterpart in a single-target module.
 */
class BugTrackMultiplatformPublishPlugin : Plugin<Project> {
  override fun apply(project: Project) {
    project.configurePublishing(DistributionContainer::configureForMultiplatform)
    project.plugins.withId("org.jetbrains.kotlin.multiplatform") {
      project.alignWithBom("commonMainApi")
    }
  }
}

/**
 * With bugtracking-bom as a platform, Gradle resolves all SDK modules of a consumer to one version,
 * the highest one present.
 */
private fun Project.alignWithBom(configuration: String) {
  if (name in CUSTOMER_PUBLISHED_ARTIFACTS) {
    return
  }
  val bom = dependencies.project(mapOf("path" to ":bugtracking-bom"))
  dependencies.add(configuration, dependencies.platform(bom))
}

private fun Project.configurePublishing(
  configureDistributions: DistributionContainer.(Project) -> Unit,
) {
  pluginManager.apply(DistributionPlugin::class.java)
  pluginManager.apply("com.vanniktech.maven.publish")

  extensions.configure<DistributionContainer> {
    configureDistributions(project)
    // craft only uses zip archives
    forEach { dist ->
      if (dist.name == DistributionPlugin.MAIN_DISTRIBUTION_NAME) {
        tasks.named("distTar").configure { enabled = false }
      } else {
        tasks.named(dist.name + "DistTar").configure { enabled = false }
      }
    }
  }

  val sep = File.separator
  val distributionFile =
    layout.buildDirectory.file("distributions$sep$name-$version.zip").get().asFile

  tasks.named("distZip").configure {
    dependsOn("publishToMavenLocal")
    dependsOn(
      "publishAllPublicationsTo${DIST_MAVEN_REPO.replaceFirstChar { it.uppercase() }}Repository",
    )
    val file = distributionFile
    doLast {
      if (!file.exists()) {
        throw IllegalStateException("Distribution file: ${file.absolutePath} does not exist")
      }
      if (file.length() == 0L) {
        throw IllegalStateException("Distribution file: ${file.absolutePath} is empty")
      }
    }
  }

  extensions.configure<MavenPublishBaseExtension> { assignAarTypes() }

  plugins.withId("java-library") {
    extensions.configure<MavenPublishBaseExtension> {
      // we have to disable javadoc publication in maven-publish plugin as it's not
      // including it in the .module file
      // https://github.com/vanniktech/gradle-maven-publish-plugin/issues/861
      // and do it ourselves
      configure(JavaLibrary(JavadocJar.None(), sourcesJar = true))
    }

    extensions.configure<JavaPluginExtension> { withJavadocJar() }
  }

  extensions.configure<PublishingExtension> {
    // the dist zips craft publishes are assembled from this, see Publication.kt
    repositories.maven {
      name = DIST_MAVEN_REPO
      url = distMavenDir.get().asFile.toURI()
    }
    // this is needed for bugtracking-unity to consume our artifacts locally as proper maven
    // publication
    repositories.maven {
      name = "unityMaven"
      url = isolated.rootProject.projectDirectory.dir("build${sep}unityMaven").asFile.toURI()
    }
  }

  if (name in CUSTOMER_PUBLISHED_ARTIFACTS) {
    extensions.configure<MavenPublishBaseExtension> {
      publishToMavenCentral()
      signAllPublications()
    }
    stripUnpublishedSdkDependencies()
  }
}

private fun Project.stripUnpublishedSdkDependencies() {
  pluginManager.withPlugin("maven-publish") {
    extensions.configure<PublishingExtension> {
      publications.withType<MavenPublication>().configureEach {
        pom.withXml { stripUnpublishedSdkDependencies(asNode()) }
      }
    }
  }

  tasks.withType<GenerateModuleMetadata>().configureEach {
    doLast {
      val metadataFile = outputFile.get().asFile
      if (metadataFile.exists()) {
        stripUnpublishedSdkDependencies(metadataFile)
      }
    }
  }
}

private fun stripUnpublishedSdkDependencies(root: Node) {
  root.childNodes("dependencyManagement").forEach { management ->
    management.childNodes("dependencies").forEach { dependencies ->
      dependencies.childNodes("dependency").toList().forEach { dependency ->
        if (
          isUnpublishedSdkDependency(
            dependency.childText("groupId"),
            dependency.childText("artifactId"),
          )
        ) {
          dependencies.remove(dependency)
        }
      }
      if (dependencies.childNodes("dependency").isEmpty()) {
        management.remove(dependencies)
      }
    }
    if (management.childNodes("dependencies").isEmpty()) {
      root.remove(management)
    }
  }

  root.childNodes("dependencies").forEach { dependencies ->
    dependencies.childNodes("dependency").toList().forEach { dependency ->
      if (
        isUnpublishedSdkDependency(
          dependency.childText("groupId"),
          dependency.childText("artifactId"),
        )
      ) {
        dependencies.remove(dependency)
      }
    }
    if (dependencies.childNodes("dependency").isEmpty()) {
      root.remove(dependencies)
    }
  }
}

@Suppress("UNCHECKED_CAST")
private fun stripUnpublishedSdkDependencies(metadataFile: File) {
  val parsed = JsonSlurper().parse(metadataFile) as MutableMap<String, Any?>
  val variants = parsed["variants"] as? MutableList<MutableMap<String, Any?>> ?: return
  for (variant in variants) {
    val dependencies = variant["dependencies"] as? MutableList<MutableMap<String, Any?>> ?: continue
    dependencies.removeAll { dependency ->
      isUnpublishedSdkDependency(dependency["group"] as? String, dependency["module"] as? String)
    }
    if (dependencies.isEmpty()) {
      variant.remove("dependencies")
    }
    val constraints =
      variant["dependencyConstraints"] as? MutableList<MutableMap<String, Any?>> ?: continue
    constraints.removeAll { constraint ->
      isUnpublishedSdkDependency(constraint["group"] as? String, constraint["module"] as? String)
    }
    if (constraints.isEmpty()) {
      variant.remove("dependencyConstraints")
    }
  }
  metadataFile.writeText(JsonOutput.prettyPrint(JsonOutput.toJson(parsed)) + "\n")
}

private fun isUnpublishedSdkDependency(group: String?, artifact: String?): Boolean {
  return group == PUBLIC_GROUP && artifact != null && artifact !in CUSTOMER_PUBLISHED_ARTIFACTS
}

private fun Node.childNodes(name: String): List<Node> =
  children().filterIsInstance<Node>().filter { child ->
    val childName = child.name().toString()
    childName == name || childName.endsWith("}$name")
  }

private fun Node.childText(name: String): String? =
  childNodes(name).firstOrNull()?.text()?.trim()?.takeIf { it.isNotEmpty() }
