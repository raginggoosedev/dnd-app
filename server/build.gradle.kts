plugins {
    kotlin("jvm")
    kotlin("plugin.spring")
    kotlin("plugin.jpa")
    id("org.springframework.boot")
    id("io.spring.dependency-management")
}

kotlin {
    jvmToolchain(27)
    compilerOptions {
        freeCompilerArgs.add("-Xjsr305=strict")
        // Warnings fail the build only when asked (-PwarningsAsErrors, used by
        // `mise run lint:server` and CI), so a stray warning doesn't break dev reloads.
        allWarningsAsErrors.set(providers.gradleProperty("warningsAsErrors").isPresent)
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
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.webjars:swagger-ui:5.36.0") // Swagger UI for /docs (DEBUG=true only)
    implementation("org.webjars:webjars-locator-lite") // version-less /webjars/... paths
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    runtimeOnly("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")
    developmentOnly("org.springframework.boot:spring-boot-devtools")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("tools.jackson.dataformat:jackson-dataformat-yaml") // reads api/openapi.yaml in ApiContractTest
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    // ApiContractTest checks the app against the contract; rerun tests when it changes.
    val apiSpec = rootProject.layout.projectDirectory.file("api/openapi.yaml")
    inputs.file(apiSpec).withPathSensitivity(PathSensitivity.NONE).withPropertyName("apiSpec")
    systemProperty("api.spec", apiSpec.asFile.absolutePath)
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
    // The API contract, for Swagger UI at /docs (served only when DEBUG=true; see
    // dnd.server.docs.DocsConfig). Not under static/, so it isn't public otherwise.
    from(rootProject.layout.projectDirectory.file("api/openapi.yaml")) {
        into("docs")
    }
}

// ---------- API contract code generation ----------
// `mise run generate:server` generates Spring interfaces and DTOs from
// api/openapi.yaml into each feature's api package (operations tagged `Health`
// -> dnd.server.health.api). The output is committed; files in api/ folders are
// never edited by hand. Task implementation: buildSrc/src/main/kotlin.
val apiSourceRoot = layout.projectDirectory.dir("src/main/kotlin")

tasks.register<GenerateServerApi>("generateServerApi") {
    group = "api contract"
    description = "Generates interfaces and DTOs from api/openapi.yaml into <feature>/api packages"
    spec.set(rootProject.layout.projectDirectory.file("api/openapi.yaml"))
    sourceRoot.set(apiSourceRoot)
    basePackage.set("dnd.server")
    workDir.set(layout.buildDirectory.dir("openapi"))
    generatorOptions.set(
        mapOf(
            "useSpringBoot4" to "true", // Jakarta EE + Jackson 3
            "interfaceOnly" to "true", // interfaces only, no controller stubs
            "skipDefaultInterface" to "true", // no default method bodies: implementers must override
            "useTags" to "true", // one interface per tag (Health -> HealthApi)
            "useResponseEntity" to "false", // return DTOs directly, e.g. getHealth(): HealthResponse
            "useBeanValidation" to "true", // jakarta.validation annotations from spec constraints
            "documentationProvider" to "none", // no springdoc annotations
            "annotationLibrary" to "none", // no swagger annotations
            "exceptionHandler" to "false", // no generated global exception handler
            "enumPropertyNaming" to "UPPERCASE", // enum constants like OK, not ok
            // Serialize/deserialize optional fields exactly as the spec says (omit, not null).
            "generateJsonIncludeAnnotations" to "true",
            "generateJsonSetterNullsAnnotations" to "true",
        ),
    )
}

tasks.register<CheckServerApiFolders>("checkServerApiFolders") {
    group = "api contract"
    description = "Fails if an api/ folder contains hand-written files"
    sourceRoot.set(apiSourceRoot)
    basePackage.set("dnd.server")
}
