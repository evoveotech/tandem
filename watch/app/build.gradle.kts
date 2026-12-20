import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.evoveo.tandem"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.evoveo.tandem"
        minSdk = 30
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"

        // MOVA cloud-upload credentials (owner build; values live in gitignored local.properties).
        val movaProps = Properties().apply {
            val f = rootProject.file("local.properties")
            if (f.exists()) f.inputStream().use { load(it) }
        }
        buildConfigField("String", "MOVA_SERVER_URL",
            "\"${movaProps.getProperty("mova.server.url", "")}\"")
        buildConfigField("String", "MOVA_EMAIL",
            "\"${movaProps.getProperty("mova.email", "")}\"")
        buildConfigField("String", "MOVA_PASSWORD",
            "\"${movaProps.getProperty("mova.password", "")}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // Debug-signed so the shipped artifact installs like the dev APK —
            // for real distribution swap in a proper release keystore.
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)

    implementation(libs.wear.compose.material)
    implementation(libs.wear.compose.foundation)
    implementation(libs.wear.compose.navigation)
    implementation(libs.material.icons.extended)

    implementation(libs.nordic.ble.ktx)
    implementation(libs.nordic.ble.common)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.guava)
    implementation(libs.wear.ongoing)
    implementation(libs.wear.tiles)
    implementation(libs.protolayout.material)
    implementation(libs.health.services)

    testImplementation(libs.junit)
}
