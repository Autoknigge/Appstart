plugins { id("com.android.application") }

// Test-APK (nicht für den Store): -PtestApk setzt minSdk 29 (Android 10), eigene Paketkennung und eigenen Namen.
val testApk = project.hasProperty("testApk")

android {
    namespace = "de.autoknigge.appstart"
    compileSdk = 36
    defaultConfig {
        applicationId = "de.autoknigge.appstart" + (if (testApk) ".test" else "")
        minSdk = if (testApk) 29 else 30
        targetSdk = 36
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = System.getenv("VERSION_NAME") ?: "1.0"
        manifestPlaceholders["appLabel"] = if (testApk) "AppStart Test" else "AppStart"
    }
    val ks = System.getenv("KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (ks != null) create("fest") {
            storeFile = ks
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")?.ifEmpty { null } ?: "appstart"
            keyPassword = System.getenv("KEYSTORE_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (ks != null) "fest" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.core:core:1.15.0")
    implementation("com.google.android.gms:play-services-ads:23.6.0") // AdMob inkl. Einwilligung (UMP)
}
