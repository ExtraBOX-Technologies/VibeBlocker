import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Written by the release workflow from the repository's secrets; absent everywhere else, so local
// and CI builds of the release type come out unsigned.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val useKeystoreProperties = keystorePropertiesFile.canRead()
val keystoreProperties = Properties()
if (useKeystoreProperties) {
    FileInputStream(keystorePropertiesFile).use { stream -> keystoreProperties.load(stream) }
}

android {
    namespace = "tech.extrabox.vibeblocker"
    compileSdk = 37

    defaultConfig {
        applicationId = "tech.extrabox.vibeblocker"
        minSdk = 29
        targetSdk = 37
        versionCode = 5
        versionName = "0.3.0"
    }

    if (useKeystoreProperties) {
        signingConfigs {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
                enableV4Signing = true
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            if (useKeystoreProperties) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        getByName("debug") {
            applicationIdSuffix = ".dev"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    // The dependency metadata block is encrypted with a Google key and readable only by Google Play;
    // this app is never distributed there.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    lint {
        warningsAsErrors = false
        abortOnError = true
    }
}

dependencies {
    testImplementation(libs.junit)
}
