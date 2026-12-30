plugins {
    kotlin("multiplatform") version "2.5.0"
    id("org.jetbrains.compose") version "1.13.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0"
}
kotlin {
    jvm()
    sourceSets.jvmMain {
        kotlin.srcDir("src/main/kotlin")
        dependencies { implementation("io.github.samuolis:pill:0.1.0-SNAPSHOT") }
    }
}
