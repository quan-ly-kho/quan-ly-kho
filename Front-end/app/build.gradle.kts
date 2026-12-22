
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    kotlin("plugin.serialization") version "2.2.10"
    id("com.google.gms.google-services")
}

android {
    namespace = "appmobile.example.quan_ly_kho"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "appmobile.example.quan_ly_kho"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
    }
}

dependencies {

    // Navigation Compose
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // Retrofit + OkHttp
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // MPAndroidChart
    implementation("com.github.PhilJay:MPAndroidChart:v3.2.0")

    // ViewModel + Lifecycle
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")

    // Coil
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Jetpack Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)

    // Android Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.rules)
    implementation(libs.androidx.uiautomator)
    implementation(libs.firebase.messaging)
    implementation(libs.play.services.games.v2)

    // Unit Test
    testImplementation(libs.junit)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation("org.mockito:mockito-core:5.12.0")
    testImplementation("io.mockk:mockk:1.13.10")
    // Android Instrumented Test
    androidTestImplementation(platform(libs.androidx.compose.bom))

    // Jetpack Compose UI Test + JUnit
    androidTestImplementation(
        libs.androidx.compose.ui.test.junit4
    )

    // UI Automator
    androidTestImplementation(
        "androidx.test.uiautomator:uiautomator:2.3.0"
    )

    // Espresso
    androidTestImplementation(libs.androidx.espresso.core)

    // AndroidX JUnit
    androidTestImplementation(libs.androidx.junit)

    // Compose UI Test Manifest
    debugImplementation(
        libs.androidx.compose.ui.test.manifest
    )

    // Compose Tooling
    debugImplementation(
        libs.androidx.compose.ui.tooling
    )

    // CameraX
    val cameraxVersion = "1.3.4"

    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")

    // Google ML Kit Barcode Scanning
    implementation("com.google.mlkit:barcode-scanning:17.3.0")

    // Material Icons
    implementation("androidx.compose.material:material-icons-extended")
}
