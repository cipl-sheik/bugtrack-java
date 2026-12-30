plugins {
  `java-platform` // used to build Maven BOM
  `maven-publish`
  id("com.ciplnew.bugtracking.spotless")
  id("com.ciplnew.bugtracking.jdk-target")
  id("com.ciplnew.bugtracking.publish")
}

dependencies {
  constraints {
    project.rootProject.subprojects
      .filter {
        !it.name.startsWith("bugtracking-samples") &&
          it.name != project.name &&
          !it.name.endsWith("-bom") &&
          !it.name.contains("test", ignoreCase = true)
      }
      .forEach { project ->
        evaluationDependsOn(project.path)
        // container projects such as bugtracking-opentelemetry have no build file and publish nothing
        val publishing = project.extensions.findByType<PublishingExtension>() ?: return@forEach
        publishing.publications
          .mapNotNull { it as? MavenPublication }
          .filter {
            !it.artifactId.endsWith("-kotlinMultiplatform") && !it.artifactId.endsWith("-metadata")
          }
          .forEach {
            val dependency = "${it.groupId}:${it.artifactId}:${it.version}"
            api(dependency)
          }
      }
  }
}
