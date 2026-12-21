import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
}

// Everything but the platform shells: data, domain and the Compose UI, shared by Android and desktop.
kotlin {
    android {
        namespace = "com.example.civora.shared"
        compileSdk = 37
        minSdk = 26
        // Compose resources (font, questions CSV) are packaged as Android assets.
        androidResources { enable = true }
        compilerOptions { jvmTarget.set(JvmTarget.JVM_11) }
    }

    compilerOptions { freeCompilerArgs.add("-Xexpect-actual-classes") }

    jvm("desktop") {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.ui)
            api(libs.compose.material3)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.material.icons.core)
            api(libs.navigation.compose)
            api(libs.lifecycle.runtime.compose)
            api(libs.lifecycle.viewmodel.compose)
            api(libs.androidx.room.runtime)
            api(libs.androidx.datastore.preferences.core)
            api(libs.kotlinx.coroutines.core)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
        }
        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.androidx.sqlite.bundled)
                implementation(libs.kotlinx.coroutines.swing)
                implementation(libs.pdfbox)
            }
        }
        val desktopTest by getting {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.junit)
                implementation(libs.compose.ui.test)
            }
        }
    }
}

dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspDesktop", libs.androidx.room.compiler)
}

room {
    schemaDirectory("$projectDir/schemas")
}

compose.resources {
    packageOfResClass = "com.example.civora.resources"
}

// So `./gradlew test` at the root still runs the unit tests, which now live here.
tasks.register("test") {
    group = "verification"
    description = "Runs the shared unit tests (desktop JVM)."
    dependsOn("desktopTest")
}

// `-PtestJava=<path to bin/java>` runs the desktop tests on another runtime, e.g. the trimmed one
// that ships in the installer (desktopApp/build/compose/binaries/main/app/CSCrammer/lib/runtime).
providers.gradleProperty("testJava").orNull?.let { java ->
    tasks.withType<Test>().configureEach { executable = java }
}
