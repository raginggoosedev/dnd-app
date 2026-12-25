// Plugin versions live here; modules apply what they need.
plugins {
    kotlin("jvm") version "2.5.0" apply false
    kotlin("plugin.spring") version "2.5.0" apply false
    kotlin("plugin.jpa") version "2.5.0" apply false
    id("org.springframework.boot") version "4.2.1" apply false
    id("io.spring.dependency-management") version "1.1.7" apply false
    // Pins the OpenAPI generator version used for server code generation.
    id("org.openapi.generator") version "7.28.0" apply false
}

allprojects {
    group = "dnd"
    version = "0.0.1-SNAPSHOT"

    repositories {
        mavenCentral()
    }
}
