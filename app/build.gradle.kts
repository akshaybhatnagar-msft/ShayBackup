plugins {
    id("com.android.application")
}

// Set by GitHub Actions when signing secrets exist; otherwise the standard debug key is used.
val keystorePath = System.getenv("KEYSTORE_PATH").orEmpty()

android {
    namespace = "com.ripplehome.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ripplehome.launcher"
        minSdk = 30
        targetSdk = 35
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "1.0.$versionCode"
    }

    signingConfigs {
        if (keystorePath.isNotEmpty()) {
            create("own") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = "ripple"
                keyPassword = System.getenv("KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            if (keystorePath.isNotEmpty()) signingConfig = signingConfigs.getByName("own")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (keystorePath.isNotEmpty()) "own" else "debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        checkReleaseBuilds = false
    }
}
