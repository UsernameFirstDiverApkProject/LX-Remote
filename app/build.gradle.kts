plugins { id("com.android.application") }

android {
    namespace = "com.qianshui.lxremote"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.qianshui.lxremote"
        minSdk = 24
        targetSdk = 31
        versionCode = 1
        versionName = "1.0.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }
    lint { abortOnError = false }
}
