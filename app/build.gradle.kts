import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.serialization)
}

val localProperties = Properties()
val localPropertiesFile: File = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(localPropertiesFile.inputStream())
}

fun readSecret(name: String): String? =
    localProperties.getProperty(name)?.takeIf { it.isNotBlank() }
        ?: System.getenv(name)?.takeIf { it.isNotBlank() }

val uploadStoreFilePath = readSecret("UPLOAD_STORE_FILE")
val uploadStorePassword = readSecret("UPLOAD_STORE_PASSWORD")
val uploadKeyAlias = readSecret("UPLOAD_KEY_ALIAS")
val uploadKeyPassword = readSecret("UPLOAD_KEY_PASSWORD")
/**
 * `-PpreviewBuild`: installable test build of the release variant (R8 on) for GitHub
 * pre-releases. Signed with the debug key and installed as a separate app
 * (`com.noxvision.app.preview`, "NoxVision Preview"), so it never replaces the Play version.
 */
val previewBuild = project.hasProperty("previewBuild")

val hasUploadSigning = listOf(
    uploadStoreFilePath,
    uploadStorePassword,
    uploadKeyAlias,
    uploadKeyPassword
).all { !it.isNullOrBlank() }

android {
    namespace = "com.noxvision.app"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    androidResources {
        noCompress += "tflite"
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
        resources {
            // Post-quantum parameter tables from BouncyCastle (pulled in by PDFBox); unused, ~7 MB.
            excludes += "org/bouncycastle/pqc/**"
        }
    }

    defaultConfig {
        applicationId = "com.noxvision.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 7
        versionName = "2.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["appLabel"] = "@string/app_name"

        ndk {
            abiFilters.clear()
            abiFilters.add("arm64-v8a")
        }

        // Set APK name
        base.archivesName.set("NoxVision-v${versionName}")
    }

    signingConfigs {
        if (hasUploadSigning) {
            create("release") {
                storeFile = rootProject.file(uploadStoreFilePath!!)
                storePassword = uploadStorePassword
                keyAlias = uploadKeyAlias
                keyPassword = uploadKeyPassword
                // minSdk 24 verifies APK Signature Scheme v2; v1 (JAR signing) is not needed.
                enableV1Signing = false
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        debug {
            // x86_64 so debug builds also install on emulators; release stays arm64-only.
            ndk {
                abiFilters.add("x86_64")
            }
        }
        release {
            if (previewBuild) {
                signingConfig = signingConfigs.getByName("debug")
                applicationIdSuffix = ".preview"
                versionNameSuffix = "-preview"
                manifestPlaceholders["appLabel"] = "NoxVision Preview"
            } else if (hasUploadSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    testOptions {
        unitTests {
            // Robolectric screenshot tests need merged resources (fonts, strings).
            isIncludeAndroidResources = true
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    // Export the Room schema so migrations can be reviewed and tested against earlier versions.
    // Commit app/schemas/ after every schema change.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.activity.compose)
    
    implementation(platform(libs.androidx.compose.bom))

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    testImplementation(libs.json)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // AppCompat for per-app language preferences
    implementation(libs.androidx.appcompat)

    // LibVLC und andere
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.libvlc)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)

    implementation(libs.tensorflow.lite)
    implementation(libs.billing.ktx)

    // Room Database
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // OSMDroid (Offline Maps)
    implementation(libs.osmdroid)

    // PDF Export
    implementation(libs.pdfbox.android)

    // Location Services
    implementation(libs.play.services.location)
}
