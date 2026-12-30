plugins {
  java
  id("org.springframework.boot") version "3.5.0"
  id("io.spring.dependency-management") version "1.1.7"
}

repositories {
  mavenCentral()
}

java {
  toolchain {
    languageVersion.set(JavaLanguageVersion.of(21))
  }
}

tasks.named<org.springframework.boot.gradle.tasks.run.BootRun>("bootRun") {
  systemProperty("server.port", "8081")
}

dependencies {
  implementation("org.springframework.boot:spring-boot-starter-web")
  implementation(files("../../bugtracking-spring-boot/build/libs/bugtracking-spring-boot-1.0.0.jar"))
}
