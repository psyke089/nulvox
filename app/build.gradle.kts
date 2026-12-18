plugins { id("com.android.application") }

android {
    namespace = "app.nulvox"
    compileSdk { version = release(37) }

    defaultConfig {
        applicationId = "app.nulvox"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}
