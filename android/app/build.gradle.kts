import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val defaultGeminiKey = localProps.getProperty("MIZAN_DEFAULT_GEMINI_KEY", "").trim()
val keystoreFileProp = localProps.getProperty("MIZAN_KEYSTORE_FILE", "").trim()
val keystorePasswordProp = localProps.getProperty("MIZAN_KEYSTORE_PASSWORD", "").trim()
val keyAliasProp = localProps.getProperty("MIZAN_KEY_ALIAS", "").trim()
val keyPasswordProp = localProps.getProperty("MIZAN_KEY_PASSWORD", "").trim()
val releaseKeystoreFile = if (keystoreFileProp.isNotEmpty()) rootProject.file(keystoreFileProp) else null
val hasReleaseKeystore = releaseKeystoreFile?.exists() == true &&
    keystorePasswordProp.isNotEmpty() &&
    keyAliasProp.isNotEmpty() &&
    keyPasswordProp.isNotEmpty()

android {
    namespace = "com.mizan.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.mizan.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 15
        versionName = "1.12.0"

        buildConfigField("String", "GITHUB_REPO", "\"kadircanak-collab/Mizan\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = releaseKeystoreFile
                storePassword = keystorePasswordProp
                keyAlias = keyAliasProp
                keyPassword = keyPasswordProp
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "DEFAULT_GEMINI_API_KEY", "\"$defaultGeminiKey\"")
        }
        release {
            // Never bake a personal API key into distributable release builds
            buildConfigField("String", "DEFAULT_GEMINI_API_KEY", "\"\"")
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.animation)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)

    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
