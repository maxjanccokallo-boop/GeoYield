// Archivo: build.gradle.kts (Módulo :app)

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    // 1. 🟢 CRÍTICO: Aplica el plugin de Google Services aquí para que reconozca google-services.json
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.geoyield"
    compileSdk = 36 // Usando el valor directamente, asumiendo que release(36) es 36

    defaultConfig {
        applicationId = "com.example.geoyield"
        minSdk = 25
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    // --- DEPENDENCIAS BASE ---
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    // El libs.firebase.firestore original fue eliminado o está en desuso; usaremos el BOM
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // --- DEPENDENCIAS GEOYIELD Y FIREBASE (Optimizado) ---

    // 2. 🟢 CRÍTICO: El BOM DEBE IR PRIMERO para proporcionar la versión a las librerías
    implementation(platform("com.google.firebase:firebase-bom:34.5.0")) // Versión reciente

    // 3. Firebase Auth y Firestore (sin el sufijo -ktx, usa el BOM para la versión)
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")


    // 4. Google Sign-In 
    implementation("com.google.android.gms:play-services-auth:21.0.0")

    // 5. Navigation Compose 
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // 6. Compose Material Icons Extended 
    implementation(libs.androidx.compose.material.icons.extended)

    // 7. Facebook SDK (Usando rango para la última versión estable)
    implementation("com.facebook.android:facebook-login:[17.0, 18.0)")
}