plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// The one place to change the app version. It is used for versionName and in the APK file name.
val appVersionName = "1.0"

android {
    namespace = "com.tvguide.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.tvguide.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = appVersionName
    }

    buildTypes {
        release {
            // Personal app, the owner sideloads it and there is no store: signing with the debug keystore
            // is enough to make the release APK installable (an unsigned release APK cannot be installed).
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = false
            isDebuggable = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        // Lets plain JVM unit tests touch tiny Android classes (e.g. SavedStateHandle) without crashing.
        unitTests.isReturnDefaultValues = true
        // Robolectric (Room tests) needs the merged resources and manifest.
        unitTests.isIncludeAndroidResources = true
    }
    sourceSets {
        // Room migration tests read the exported schema JSON files (debug builds only, not shipped in release).
        getByName("debug").assets.srcDir("$projectDir/schemas")
    }
}

// Owner rule: the APK is always named Tv-guide.apk (no version, no build type suffix); the version stays in appVersionName.
// AGP always appends "-debug"/"-release" by default, so the output file name is set explicitly here.
val apkFileName = "Tv-guide.apk"
androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            (output as com.android.build.api.variant.impl.VariantOutputImpl).outputFileName.set(apkFileName)
        }
    }
}

ksp {
    // Room writes its database schema here so changes are visible in code review.
    arg("room.schemaLocation", "$projectDir/schemas")
}

// release/ is only a convenience copy of the debug APK (git-ignored); the real output stays in app/build/outputs.
val copyDebugApk = tasks.register<Copy>("copyDebugApk") {
    from(layout.buildDirectory.dir("outputs/apk/debug")) { include(apkFileName) }
    into(rootProject.layout.projectDirectory.dir("release"))
}
tasks.matching { it.name == "assembleDebug" }.configureEach { finalizedBy(copyDebugApk) }

// Release APK copy for installing on a phone. Own sub folder so it can never overwrite the debug copy.
val copyReleaseApk = tasks.register<Copy>("copyReleaseApk") {
    from(layout.buildDirectory.dir("outputs/apk/release")) { include(apkFileName) }
    into(rootProject.layout.projectDirectory.dir("release/release-build"))
}
tasks.matching { it.name == "assembleRelease" }.configureEach { finalizedBy(copyReleaseApk) }

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.windowsize)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.glance.appwidget)

    implementation(libs.retrofit)
    implementation(libs.retrofit.scalars)
    implementation(libs.okhttp)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.mockk)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.okhttp.mockwebserver)
    // Compose UI tests run on the JVM with Robolectric (no emulator needed).
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
