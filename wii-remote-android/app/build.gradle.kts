plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// One place for the version. It names the APK file as well, so a build can
// always be told apart from the one before it.
val appVersionName = "1.9"
val appVersionCode = 10

base {
    archivesName = "WiiRemoteProbe-$appVersionName"
}

android {
    namespace = "com.wiiprobe"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.wiiprobe"
        minSdk = 26
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // A debug key that lives in the repository, so every build is signed the
        // same way and installs over the previous build without a data wipe.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    // Two flavours of the same app. They differ only in targetSdkVersion,
    // because that value controls how much of the hidden (non-SDK) Bluetooth
    // interface the Android runtime lets the app touch through reflection.
    //
    //   modern - targetSdk 36. The normal, shippable build. The runtime blocks
    //            every hidden member that is on a "max-target" list.
    //   legacy - targetSdk 27. The runtime still blocks the dark grey list, but
    //            it permits members marked max-target-o, which is where the
    //            classic L2CAP socket constructor sits. Use this flavour to
    //            find out whether a phone allows the direct L2CAP route.
    //
    // Both flavours install side by side, so you can compare them on one phone.
    flavorDimensions += "api"
    productFlavors {
        create("modern") {
            dimension = "api"
            targetSdk = 36
            versionNameSuffix = "-modern"
        }
        create("legacy") {
            dimension = "api"
            targetSdk = 27
            applicationIdSuffix = ".legacy"
            versionNameSuffix = "-legacy"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    lint {
        // The app declares the old Bluetooth permissions on purpose, and it
        // calls hidden methods on purpose. Lint must report, not stop the build.
        abortOnError = false
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)

    testImplementation(libs.junit)
}
