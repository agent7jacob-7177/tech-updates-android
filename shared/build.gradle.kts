plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.android.lint)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kover)
}

// ADR 0002: iOS 18 minimum.
private val iosMinVersion = "18.0"

kotlin {
    android {
        namespace = "com.code7.techupdates.shared"
        compileSdk {
            version =
                release(37) {
                    minorApiLevel = 1
                }
        }
        minSdk = 26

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
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.androidx.room.ktx)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.androidx.sqlite.bundled)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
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
                // Same scope as the app had before the move: Room's generated code, the DAOs and the UI
                // (covered by the app's Robolectric and screenshot tests) are not counted.
                annotatedBy("*Generated*")
                classes("*_Impl", "*_ImplBase", "*Constructor")
                packages("com.code7.techupdates.data.local", "com.code7.techupdates.ui")
            }
        }
        verify {
            rule {
                minBound(70)
            }
        }
    }
}
