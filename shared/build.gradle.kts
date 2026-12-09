plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.android.lint)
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

        withHostTest {}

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
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.kotlinx.serialization.json)
        }
    }
}

ktlint {
    version.set(libs.versions.ktlint)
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
        verify {
            rule {
                minBound(70)
            }
        }
    }
}
