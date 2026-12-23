import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.kover)
}

android {
    namespace = "com.code7.techupdates"
    compileSdk {
        version =
            release(37) {
                minorApiLevel = 1
            }
    }

    defaultConfig {
        applicationId = "com.code7.techupdates"
        minSdk = 26
        targetSdk = 37
        versionCode = System.getenv("ANDROID_VERSION_CODE")?.toInt() ?: 1
        versionName = System.getenv("ANDROID_VERSION_NAME") ?: "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Play upload key: CI (android-release.yml) exports ANDROID_UPLOAD_KEYSTORE and the passwords
    // from GitHub secrets. Without them, release builds keep the fallback below (task 907).
    val uploadKeystore = System.getenv("ANDROID_UPLOAD_KEYSTORE")
    signingConfigs {
        if (uploadKeystore != null) {
            create("upload") {
                storeFile = file(uploadKeystore)
                storeType = "pkcs12"
                storePassword = System.getenv("ANDROID_UPLOAD_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_UPLOAD_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_UPLOAD_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Debug-key fallback for local release testing only; CI signs with the upload key.
            signingConfig = if (uploadKeystore != null) signingConfigs["upload"] else signingConfigs["debug"]
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Same locale and time zone on every machine, so rendered text matches the screenshot goldens.
                it.systemProperty("user.language", "en")
                it.systemProperty("user.country", "US")
                it.systemProperty("user.timezone", "UTC")
                // Draw captures like a device does (shadows, elevation) with Robolectric native graphics.
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                it.maxHeapSize = "2g"
            }
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
    }

    // HTTP/reader fixtures and fakes live with the data tests in :shared; the UI and worker tests use them too.
    sourceSets["test"].resources.directories += "../shared/src/androidHostTest/resources"
    sourceSets["test"].kotlin.directories += "../shared/src/androidHostTest/fixtures"
    // The invented stories, pictures, article and comments of the store screenshots (task 2110): read by
    // the androidTest class StoreScreenshots straight from docs/play/demo, never packaged in the app.
    sourceSets["androidTest"].assets.directories += "../docs/play/demo"
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// The UI moved to :shared but its Robolectric and screenshot tests stay here (with the goldens): let them
// see :shared's internal declarations, as they did when the UI lived in this module.
tasks.withType<KotlinJvmCompile>().configureEach {
    if (name.contains("UnitTest") || name.contains("AndroidTest")) {
        friendPaths.from(
            libraries.filter {
                it.path.contains("${File.separator}shared${File.separator}build${File.separator}")
            },
        )
    }
}

ktlint {
    version.set(libs.versions.ktlint)
    android.set(true)
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.files("config/detekt/detekt.yml"))
    source.setFrom("src/main/java", "src/test/java")
}

roborazzi {
    // Goldens are committed; verify failures write actual/diff images under build/.
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
    compare {
        outputDir.set(layout.buildDirectory.dir("outputs/roborazzi"))
    }
}

kover {
    reports {
        filters {
            // The data layer moved to :shared (covered there); what stays here is the WorkManager glue.
            includes {
                packages("com.code7.techupdates.work")
            }
        }
        verify {
            rule {
                minBound(70)
            }
        }
    }
}

dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.datetime)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.ktor3)
    implementation(libs.multiplatform.markdown.renderer.m3)
    implementation(libs.multiplatform.markdown.renderer.coil3)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(libs.coil.test)
    testImplementation(libs.roborazzi)
    testImplementation(libs.androidx.work.testing)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.compose.ui.test)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4.accessibility)
    androidTestImplementation(libs.androidx.annotation)
    androidTestImplementation(libs.ktor.client.mock)

    // Resolve version conflict: ui-test-junit4-accessibility pulls guava:32 which requires
    // concurrent-futures:1.2.0, but the app pinned 1.1.0.
    constraints {
        implementation(libs.concurrent.futures)
    }
}

// guava:32 (androidTest only, via ui-test-junit4-accessibility) already contains
// ListenableFuture, so drop the standalone listenablefuture artifact from the test APK.
// Do NOT force listenablefuture:9999.0-empty on the app itself: that removes
// ListenableFuture from the app APK and ProfileInstaller crashes ~5s after launch.
configurations.matching { it.name.startsWith("androidTest") || it.name.contains("AndroidTest") }.configureEach {
    exclude(group = "com.google.guava", module = "listenablefuture")
}
