plugins {
    kotlin("jvm")
    kotlin("plugin.spring")
    kotlin("plugin.jpa")
    id("org.springframework.boot")
    id("io.spring.dependency-management")
    id("org.openapi.generator")
}

kotlin {
    jvmToolchain(27)
    compilerOptions {
        freeCompilerArgs.add("-Xjsr305=strict")
    }
}

// Hibernate subclasses entities for lazy loading, so they must not be final.
// (plugin.jpa adds the no-arg constructors JPA needs.)
allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    runtimeOnly("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")
    developmentOnly("org.springframework.boot:spring-boot-devtools")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

tasks.jar {
    enabled = false
}

tasks.bootJar {
    archiveFileName.set("server.jar")
}

// ---------- client bundle ----------
// Gradle does not build the client; `mise run build` (or the Dockerfile's
// client-build stage) produces client/dist first. Whatever is in client/dist
// is packaged into the jar under /static and served at "/". If it is missing,
// the jar is API-only, which is what you want when the client is hosted
// elsewhere.
val clientDist = rootProject.layout.projectDirectory.dir("client/dist")

tasks.processResources {
    from(clientDist) {
        into("static")
    }
}

// ---------- API contract code generation ----------
// Generates Kotlin interfaces (dnd.api) and DTOs (dnd.api.model) from
// api/openapi.yaml into build/generated/openapi. Run on demand with
// `mise run generate:server`. Not yet wired into compilation.
openApiGenerate {
    generatorName.set("kotlin-spring")
    inputSpec.set(rootProject.file("api/openapi.yaml").path)
    outputDir.set(layout.buildDirectory.dir("generated/openapi").get().asFile.path)
    apiPackage.set("dnd.api")
    modelPackage.set("dnd.api.model")
    configOptions.set(
        mapOf(
            "useSpringBoot4" to "true",        // Jakarta EE + Jackson 3
            "interfaceOnly" to "true",         // interfaces only, no controller stubs
            "skipDefaultInterface" to "true",  // no default method bodies: implementers must override
            "useTags" to "true",               // one interface per tag (Health -> HealthApi)
            "useResponseEntity" to "false",    // return DTOs directly, e.g. getHealth(): HealthResponse
            "useBeanValidation" to "true",     // jakarta.validation annotations from spec constraints
            "documentationProvider" to "none", // no springdoc annotations
            "annotationLibrary" to "none",     // no swagger annotations
            "exceptionHandler" to "false",     // no generated global exception handler
            "gradleBuildFile" to "false",      // no standalone build file in the output
        ),
    )
}
