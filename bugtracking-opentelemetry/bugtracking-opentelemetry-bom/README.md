# bugtracking-opentelemetry-bom

This BOM aligns BugTrack OpenTelemetry modules with the OpenTelemetry artifacts tested by BugTrack.

Use this BOM only when you want BugTrack to manage OpenTelemetry dependency versions for BugTrack's OpenTelemetry integrations. Do not import it for regular BugTrack usage unless you also want this OpenTelemetry version alignment.

The BOM intentionally manages stable and `-alpha` OpenTelemetry artifacts, including incubator artifacts used by the OpenTelemetry instrumentation stack. It makes BugTrack's tested OpenTelemetry versions authoritative, so verify dependency resolution before importing it if your application already uses newer OpenTelemetry versions.

This BOM is primarily for classpath-based OpenTelemetry integrations such as `bugtracking-opentelemetry-agentless`, `bugtracking-opentelemetry-agentless-spring`, `bugtracking-opentelemetry-otlp`, and `bugtracking-opentelemetry-otlp-spring`. It does not change the OpenTelemetry dependencies shaded into the `bugtracking-opentelemetry-agent` Java agent JAR.

## Dependency management ordering

Ordering matters when another BOM, such as Spring Boot's dependency management, also manages OpenTelemetry versions.

### Gradle

With Gradle's native dependency management, import the BOM as a platform and omit versions from BugTrack OpenTelemetry and OpenTelemetry dependencies:

```kotlin
dependencies {
  implementation(platform("io.github.cipl-sheik:bugtracking-opentelemetry-bom:<bugtracking-version>"))

  implementation("io.github.cipl-sheik:bugtracking-opentelemetry-agentless")
  implementation("io.opentelemetry:opentelemetry-sdk-extension-autoconfigure")
}
```

If another imported platform also manages OpenTelemetry versions, Gradle's normal version conflict resolution applies. Use `enforcedPlatform(...)` only when you need BugTrack's tested OpenTelemetry versions to override other platforms.

When using Gradle with the Spring dependency management plugin, the last imported BOM wins. Import this BOM after Spring Boot's dependency management so its OpenTelemetry versions take precedence:

```kotlin
dependencyManagement {
  imports {
    mavenBom("org.springframework.boot:spring-boot-dependencies:<spring-boot-version>")
    mavenBom("io.github.cipl-sheik:bugtracking-opentelemetry-bom:<bugtracking-version>")
  }
}
```

If the Spring Boot Gradle plugin imports Spring Boot dependency management implicitly, add the BugTrack BOM in your `dependencyManagement` block; explicit imports are applied after the implicit Spring Boot import.

### Maven

Maven uses different precedence rules: when multiple BOMs are imported in the same `<dependencyManagement>` block, the first declaration wins.

When using `spring-boot-starter-parent`, declare `bugtracking-opentelemetry-bom` in the child POM's `<dependencyManagement>` block. Dependency management in the child POM takes precedence over the parent:

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>io.github.cipl-sheik</groupId>
      <artifactId>bugtracking-opentelemetry-bom</artifactId>
      <version>${bugtracking.version}</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>
```

When importing `spring-boot-dependencies` manually in the same POM, import `bugtracking-opentelemetry-bom` first so BugTrack's OpenTelemetry versions win:

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>io.github.cipl-sheik</groupId>
      <artifactId>bugtracking-opentelemetry-bom</artifactId>
      <version>${bugtracking.version}</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-dependencies</artifactId>
      <version>${spring-boot.version}</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>
```
