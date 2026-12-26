// Build logic shared by the projects in this build (Gradle compiles this
// before configuring them). See src/main/kotlin.
plugins {
    `kotlin-dsl`
}

repositories {
    mavenCentral()
}

dependencies {
    // Pins the OpenAPI generator used by `mise run generate:server`.
    implementation("org.openapitools:openapi-generator:7.29.0")
}
