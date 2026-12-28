import java.util.Properties

// Desde AGP 9, Kotlin viene integrado: no se aplica el plugin "kotlin-android".
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room3)
}

// Datos de la firma. El fichero no se incluye en el proyecto porque contiene contraseñas.
val ficheroFirma = rootProject.file("keystore.properties")
val firma = Properties().apply { if (ficheroFirma.exists()) ficheroFirma.inputStream().use { load(it) } }

android {
    namespace = "es.recetario"
    // Compose 1.13 exige compilar con la revisión 37.1 o posterior del SDK.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "es.recetario"
        minSdk = 26 // Android 8.0
        targetSdk = 37
        versionCode = 3 // súbelo en cada versión que instales
        versionName = "2.1"
    }

    signingConfigs {
        if (ficheroFirma.exists()) {
            create("propia") {
                storeFile = rootProject.file(firma.getProperty("storeFile"))
                storePassword = firma.getProperty("storePassword")
                keyAlias = firma.getProperty("keyAlias")
                keyPassword = firma.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Nombre distinto: probar cambios no toca las recetas de la app instalada.
            applicationIdSuffix = ".pruebas"
        }
        release {
            isMinifyEnabled = false // en una app personal, reducir el tamaño no compensa el riesgo
            signingConfig = signingConfigs.findByName("propia") // null = APK sin firmar
        }
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

room3 {
    // Guarda la estructura de cada versión de la base de datos; hace falta para las migraciones futuras.
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(project(":dominio"))

    implementation(libs.activity.compose)
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.viewmodel.savedstate)
    implementation(libs.navigation.compose)
    implementation(libs.coroutines.android)

    implementation(libs.room3.runtime)
    implementation(libs.sqlite.bundled)
    ksp(libs.room3.compiler)
}
