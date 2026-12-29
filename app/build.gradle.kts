import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.presionlab.bosque"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "com.presionlab.bosque"
        minSdk = 34
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }
    buildFeatures { compose = true; buildConfig = true }
    androidResources { noCompress += listOf("ogg", "webp") }
    packaging { resources.excludes += listOf("META-INF/versions/9/OSGI-INF/MANIFEST.MF", "org/bouncycastle/pqc/**", "org/bouncycastle/x509/*.properties") }
    // La llave de PresionLAB vive solo en esta computadora (~/Llaves), nunca en el repositorio.
    val llave = file(System.getProperty("user.home") + "/Llaves/presionlab-apps.properties")
    if (llave.exists()) {
        val k = Properties().apply { llave.inputStream().use { load(it) } }
        signingConfigs.create("presionlab") {
            storeFile = llave.resolveSibling(k.getProperty("archivo")); storePassword = k.getProperty("clave")
            keyAlias = k.getProperty("alias"); keyPassword = k.getProperty("clave")
        }
    }
    buildTypes { release { signingConfig = signingConfigs.findByName("presionlab"); isMinifyEnabled = true; isShrinkResources = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "reglas.pro") } }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.13.0")
    // Hablar con el propio teléfono por «Depuración inalámbrica», para darse los permisos sin computadora
    implementation("com.github.MuntashirAkon:libadb-android:3.1.0")
    implementation("org.bouncycastle:bcpkix-jdk15to18:1.81")
    implementation("org.conscrypt:conscrypt-android:2.5.3")
}
