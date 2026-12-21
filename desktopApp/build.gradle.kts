import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

// Desktop shell (Windows, also runs on Linux/macOS): window, data folder, single instance.
// Everything else comes from :shared.
kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(libs.androidx.sqlite.bundled)
    implementation(libs.kotlinx.coroutines.swing)
}

compose.desktop {
    application {
        mainClass = "com.example.civora.desktop.MainKt"
    }
}

// `./gradlew :desktopApp:run -PdataDir=/some/dir` keeps trial runs away from the real data folder.
tasks.withType<JavaExec>().configureEach {
    providers.gradleProperty("dataDir").orNull?.let { systemProperty("cscrammer.dataDir", it) }
}
