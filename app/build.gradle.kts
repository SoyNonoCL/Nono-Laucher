plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// GitHub Actions entrega un número que sube en cada compilación.
// Así cada versión nueva es "mayor" que la anterior y la app sabe que debe actualizarse.
val nonoVersionCode = System.getenv("NONO_VERSION_CODE")?.toIntOrNull() ?: 100

android {
    namespace = "cl.nono.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "cl.nono.launcher"
        minSdk = 26          // Android 8.0 o superior
        targetSdk = 35
        versionCode = nonoVersionCode
        versionName = "1.0.$nonoVersionCode"

        // Repositorio donde la app busca actualizaciones
        buildConfigField("String", "UPDATE_REPO", "\"SoyNonoCL/Nono-Laucher\"")
    }

    // La llave de firma NO va en el código: GitHub la saca de un "secreto"
    // y la deja en keystore/nono.jks justo antes de compilar.
    val keystoreFile = rootProject.file("keystore/nono.jks")
    signingConfigs {
        if (keystoreFile.exists()) {
            create("nono") {
                storeFile = keystoreFile
                storePassword = "nonolauncher"
                keyAlias = "nono"
                keyPassword = "nonolauncher"
            }
        }
    }

    buildTypes {
        val nono = signingConfigs.findByName("nono")
        debug {
            if (nono != null) signingConfig = nono
        }
        release {
            // R8: quita el código que no se usa (APK más chico, menos RAM, abre más rápido)
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = nono ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        checkReleaseBuilds = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    implementation("androidx.documentfile:documentfile:1.0.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
