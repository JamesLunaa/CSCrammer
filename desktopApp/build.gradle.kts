import org.jetbrains.compose.desktop.application.dsl.TargetFormat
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

// Same version as the Android app (gradle.properties). MSI versions are MAJOR.MINOR.BUILD.
val appVersion = providers.gradleProperty("cscrammer.versionName").get()
val installerVersion = (appVersion.split('.') + listOf("0", "0")).take(3).joinToString(".")

compose.desktop {
    application {
        mainClass = "com.example.civora.desktop.MainKt"

        // Windows installer: ./gradlew :desktopApp:packageMsi (on Windows; CI builds it).
        // createDistributable builds the same app image with its trimmed Java runtime on any OS.
        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "CSCrammer"
            packageVersion = installerVersion
            description = "Offline reviewer for the Philippine Civil Service Exam"
            vendor = "JamesLunaa"
            licenseFile.set(rootProject.file("LICENSE"))
            // `./gradlew :desktopApp:suggestRuntimeModules`, plus java.logging, which PDFBox's
            // commons-logging reaches by reflection (jdeps can't see it). jlink leaves the rest out.
            modules("java.instrument", "java.logging", "jdk.unsupported")

            windows {
                iconFile.set(project.file("icons/icon.ico"))
                // Never change: it ties every future version to this one, so installs upgrade in place.
                upgradeUuid = "43d00de5-c4a5-487c-a150-c550d29e3aaf"
                menuGroup = "CSCrammer"
                menu = true
                shortcut = true
                // Installs for the current user only: no admin prompt. Data stays in %APPDATA%.
                perUserInstall = true
            }
            linux {
                iconFile.set(project.file("icons/icon-512.png"))
            }
        }
    }
}

// `./gradlew :desktopApp:run -PdataDir=/some/dir` keeps trial runs away from the real data folder.
tasks.withType<JavaExec>().configureEach {
    providers.gradleProperty("dataDir").orNull?.let { systemProperty("cscrammer.dataDir", it) }
}
