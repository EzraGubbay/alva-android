import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val version = Properties().apply { rootProject.file("version.properties").reader().use(::load) }

// Release signing: four values from the environment (CI) or an untracked keystore.properties (local).
// Without them the release build is left unsigned; debug builds are unaffected.
val keystoreProperties =
    Properties().apply {
        val file = rootProject.file("keystore.properties")
        if (file.isFile) file.reader().use(::load)
    }

fun signingValue(name: String): String? = System.getenv(name) ?: keystoreProperties.getProperty(name)

val signingNames = listOf("ALVA_KEYSTORE_FILE", "ALVA_KEYSTORE_PASSWORD", "ALVA_KEY_ALIAS", "ALVA_KEY_PASSWORD")
val signingReady = signingNames.all { !signingValue(it).isNullOrBlank() }

android {
    namespace = "com.ezragubbay.alva"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ezragubbay.alva"
        minSdk = 26
        targetSdk = 36
        versionCode = version.getProperty("VERSION_CODE").toInt()
        versionName = version.getProperty("VERSION_NAME")
    }

    signingConfigs {
        if (signingReady) {
            create("release") {
                storeFile = file(signingValue("ALVA_KEYSTORE_FILE")!!)
                storePassword = signingValue("ALVA_KEYSTORE_PASSWORD")
                keyAlias = signingValue("ALVA_KEY_ALIAS")
                keyPassword = signingValue("ALVA_KEY_PASSWORD")
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (signingReady) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // Reproducible, store-independent APKs: no dependency metadata blob signed by Google's key.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.commonmark)
    implementation(libs.commonmark.tables)
    implementation(libs.commonmark.strikethrough)
    implementation(libs.commonmark.tasks)
    implementation(libs.jlatexmath)

    testImplementation(libs.junit)
}
