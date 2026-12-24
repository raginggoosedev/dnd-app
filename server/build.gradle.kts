plugins {
    kotlin("jvm")
    kotlin("plugin.spring")
    id("org.springframework.boot")
    id("io.spring.dependency-management")
}

kotlin {
    jvmToolchain(27)
    compilerOptions {
        freeCompilerArgs.add("-Xjsr305=strict")
    }
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("tools.jackson.module:jackson-module-kotlin")
    developmentOnly("org.springframework.boot:spring-boot-devtools")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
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
