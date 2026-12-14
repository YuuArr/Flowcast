plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

room {
    schemaDirectory("$projectDir/schemas")
}

fun commitMinutes(): Int = runCatching {
    providers.exec { commandLine("git", "log", "-1", "--format=%ct") }.standardOutput.asText.get().trim().toLong() / 60
}.getOrDefault(0L).toInt().coerceAtLeast(1)

android {
    namespace = "io.github.yuuarr.flowcast"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "io.github.yuuarr.flowcast"
        minSdk = 26
        targetSdk = 37
        // versionCode = minutes since 1970 of the commit being built. It grows with every commit and is
        // the same for the CI and Release builds of one commit, so any newer APK installs over an older
        // one. (Run numbers did not work: each workflow counts from 1, so a release APK was "older".)
        versionCode = commitMinutes()
        versionName = "1.1.1"
    }

    // A project-only key, committed on purpose: it is not a secret (the app is not on the
    // Play Store) and it keeps the signature identical across CI builds, so updates keep data.
    signingConfigs {
        create("flowcast") {
            storeFile = file("flowcast-debug.keystore")
            storePassword = "flowcast"
            keyAlias = "flowcast"
            keyPassword = "flowcast"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("flowcast")
        }
        getByName("release") {
            signingConfig = signingConfigs.getByName("flowcast")
            isMinifyEnabled = false
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.navigation.compose)
    implementation(libs.compose.material.icons.core)
    implementation(libs.biometric)
    implementation(libs.datastore.preferences)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.work.runtime)
    ksp(libs.room.compiler)
    testImplementation(libs.junit)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.coroutines.test)
    testImplementation(testFixtures(project(":core")))
}

// SigningConfigTest reads these files, so changing them must re-run the tests.
tasks.withType<Test>().configureEach {
    inputs.file("build.gradle.kts")
    inputs.file("flowcast-debug.keystore")
    // ScreenshotTest renders PNGs only on request: ./gradlew :app:testDebugUnitTest --tests '*ScreenshotTest' -Pscreenshots
    systemProperty("flowcast.screenshots", project.hasProperty("screenshots").toString())
}
