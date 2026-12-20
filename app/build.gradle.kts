plugins { id("com.android.application") }

android {
    namespace = "app.nulvox"
    compileSdk { version = release(37) }

    defaultConfig {
        applicationId = "app.nulvox"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
    }

    val releaseStore = System.getenv("NULVOX_STORE_FILE")
    signingConfigs {
        if (!releaseStore.isNullOrBlank()) {
            create("release") {
                storeFile = file(releaseStore)
                storePassword = System.getenv("NULVOX_STORE_PASSWORD")
                keyAlias = System.getenv("NULVOX_KEY_ALIAS")
                keyPassword = System.getenv("NULVOX_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
