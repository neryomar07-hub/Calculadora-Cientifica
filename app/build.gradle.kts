import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Llave fija de firma: keystore.properties y la carpeta keystore/ NO se suben a GitHub (.gitignore).
// Cada PC necesita una copia de esos archivos en la raíz del proyecto. Si faltan, se usa la llave de
// depuración de esa PC (compila igual, pero no podrá instalarse encima de una app firmada con la llave fija).
val firma = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.isFile) f.inputStream().use { load(it) }
}

android {
    namespace = "com.calculadora.cientifica"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.calculadora.cientifica"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
    signingConfigs {
        if (firma.getProperty("storeFile") != null) {
            create("fija") {
                storeFile = rootProject.file(firma.getProperty("storeFile"))
                storePassword = firma.getProperty("storePassword")
                keyAlias = firma.getProperty("keyAlias")
                keyPassword = firma.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        debug {
            // ▶ Run desde cualquier PC firma con la misma llave, así la app se instala encima sin borrar datos
            signingConfigs.findByName("fija")?.let { signingConfig = it }
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("fija") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("androidx.work:work-runtime:2.9.1")   // revisión de actualizaciones en segundo plano
}
