plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.android.lint)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kover)
}

// ADR 0002: iOS 18 minimum.
private val iosMinVersion = "18.0"

kotlin {
    compilerOptions {
        // expect object/class (Room's database constructor, DynamicColor) is Beta.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "com.code7.techupdates.shared"
        compileSdk {
            version =
                release(37) {
                    minorApiLevel = 1
                }
        }
        minSdk = 26

        // Packages the Compose resources (strings, drawables, fonts) as Android assets.
        androidResources {
            enable = true
        }

        withHostTest {
            // Room and DataStore tests run on Robolectric.
            isIncludeAndroidResources = true
        }

        lint {
            abortOnError = true
            warningsAsErrors = false
        }
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.compilerOptions {
            freeCompilerArgs.add("-Xoverride-konan-properties=osVersionMin.${target.konanTarget.name}=$iosMinVersion")
        }
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            api(libs.androidx.room.runtime)
            api(libs.androidx.datastore.preferences)

            api(libs.compose.mp.runtime)
            api(libs.compose.mp.foundation)
            api(libs.compose.mp.material3)
            api(libs.compose.mp.ui)
            api(libs.compose.mp.resources)
            implementation(libs.compose.mp.ui.tooling.preview)
            api(libs.jetbrains.lifecycle.viewmodel.compose)
            implementation(libs.jetbrains.lifecycle.runtime.compose)
            implementation(libs.jetbrains.navigation.compose)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
            implementation(libs.multiplatform.markdown.renderer.m3)
            implementation(libs.multiplatform.markdown.renderer.coil3)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.androidx.room.ktx)
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.browser)
            implementation(libs.androidx.core.ktx)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.androidx.sqlite.bundled)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        iosTest.dependencies {
            implementation("com.prof18.rssparser:rssparser:6.2.0")
        }
        getByName("androidHostTest") {
            // Fakes and fixtures the app's UI and worker tests compile too (see app/build.gradle.kts).
            kotlin.srcDir("src/androidHostTest/fixtures")
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
            implementation(libs.robolectric)
            implementation(libs.androidx.test.core)
            implementation(libs.androidx.test.ext.junit)
        }
    }
}

dependencies {
    // Room's generated DAOs and database constructor, per target.
    listOf("kspAndroid", "kspIosArm64", "kspIosSimulatorArm64").forEach { add(it, libs.androidx.room.compiler) }
}

compose.resources {
    // Public so the app's UI tests can look up the same strings and drawables.
    publicResClass = true
    packageOfResClass = "com.code7.techupdates.resources"
    // One copy of the fonts: Android loads them as resources (R.font, as before the port), iOS as
    // Compose resources from the same folder.
    customDirectory(
        sourceSetName = "iosMain",
        directoryProvider = provider { layout.projectDirectory.dir("src/androidMain/res") },
    )
}

room {
    // Moved from app/schemas: same files, same identity hashes (MigrationTest reads them from here).
    schemaDirectory("$projectDir/schemas")
}

ktlint {
    version.set(libs.versions.ktlint)
    filter {
        // Room's KSP output (per target) is generated code.
        exclude { it.file.path.contains("${File.separator}build${File.separator}generated${File.separator}") }
    }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.files("config/detekt/detekt.yml"))
    source.setFrom(
        "src/commonMain/kotlin",
        "src/commonTest/kotlin",
        "src/androidMain/kotlin",
        "src/androidHostTest/kotlin",
        "src/iosMain/kotlin",
        "src/iosTest/kotlin",
    )
}

kover {
    currentProject {
        // Root-level `koverVerifyDebug` / `kover*ReportDebug` (ci-coverage.yml) then cover this module
        // too. Kover cannot merge a KMP Android target into the app's Android debug variant.
        createVariant("debug") { add("android") }
    }
    reports {
        filters {
            excludes {
                // Same scope as the app had before the move: generated code (Room, the Compose resource
                // accessors), the DAOs, the DI wiring and the UI (covered by the app's Robolectric and
                // screenshot tests) are not counted.
                annotatedBy("*Generated*")
                classes("*_Impl", "*_ImplBase", "*Constructor")
                classes("com.code7.techupdates.AppContainer*", "com.code7.techupdates.AppGraph")
                packages(
                    "com.code7.techupdates.data.local",
                    "com.code7.techupdates.resources",
                    "com.code7.techupdates.ui",
                )
            }
        }
        verify {
            rule {
                minBound(70)
            }
        }
    }
}
