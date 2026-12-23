plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.thunder.launcher"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.thunder.launcher"
        minSdk = 36
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        release {
            // no shrinking: the launcher stub finds these classes and methods by name
            // debug-signed so CI always gives an installable APK; re-sign with the ROM platform key
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}
