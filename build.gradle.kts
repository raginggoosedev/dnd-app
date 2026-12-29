// Plugin versions live here; modules apply what they need.
plugins {
    kotlin("jvm") version "2.5.0" apply false
    kotlin("plugin.spring") version "2.5.0" apply false
    kotlin("plugin.jpa") version "2.5.0" apply false
    id("org.springframework.boot") version "4.2.1" apply false
    id("io.spring.dependency-management") version "1.1.7" apply false
    id("com.diffplug.spotless") version "8.12.0"
}

// ktlint formatting for all Kotlin in the repo (spotlessApply fixes, spotlessCheck
// verifies). `mise run lint:server` runs the ktlint CLI on the same files for
// per-rule messages; keep the ktlint version here in sync with mise.toml.
// Style settings (ktlint_official, max line length) are in .editorconfig.
// Generated API code (dnd/server/<feature>/api) is excluded: it's checked against
// the spec by `mise run check:generated` instead.
spotless {
    kotlin {
        target("server/src/**/*.kt", "buildSrc/src/**/*.kt")
        targetExclude("server/src/main/kotlin/dnd/server/*/api/**")
        ktlint("1.8.0")
    }
    kotlinGradle {
        target("*.gradle.kts", "server/*.gradle.kts", "buildSrc/*.gradle.kts")
        ktlint("1.8.0")
    }
}

allprojects {
    group = "dnd"
    version = "0.0.1-SNAPSHOT"

    repositories {
        mavenCentral()
    }
}
