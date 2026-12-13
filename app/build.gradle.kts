import java.util.Properties

plugins {
    id("com.android.application")
}

android {
    namespace = "io.github.wxxsfxyzm.tetherncm"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.wxxsfxyzm.tetherncm"
        minSdk = 35
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    val signingFile = rootProject.file("keystore.properties")
    signingConfigs {
        create("release") {
            if (signingFile.isFile) {
                val keys = Properties().apply { signingFile.inputStream().use { load(it) } }
                storeFile = rootProject.file(keys.getProperty("storeFile"))
                storePassword = keys.getProperty("storePassword")
                keyAlias = keys.getProperty("keyAlias")
                keyPassword = keys.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    packaging {
        dex.useLegacyPackaging = true
        resources.excludes += setOf("kotlin/**", "META-INF/*.kotlin_module")
    }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    compileOnly("io.github.libxposed:api:102.0.0")
}
