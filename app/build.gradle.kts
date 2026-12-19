import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.kos.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.kos.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 39
        versionName = "Beta 27"

        // ID de programa de ScreenScraper (devid y devpassword): vive fuera del repositorio, en
        // screenscraper.properties (ignorado por git), en la variable KOS_SCREENSCRAPER_PROPERTIES o en
        // ~/.kos-signing/screenscraper.properties.
        // Sin ella, cada usuario tendría que poner también la suya.
        val ss = listOfNotNull(
            System.getenv("KOS_SCREENSCRAPER_PROPERTIES")?.let(::File), rootProject.file("screenscraper.properties"),
            File(System.getProperty("user.home"), ".kos-signing/screenscraper.properties"),
        )
            .firstOrNull { it.isFile }
            ?.let { file -> Properties().apply { file.inputStream().use { load(it) } } }
        fun quoted(key: String) = "\"" + (ss?.getProperty(key)?.trim().orEmpty()).replace("\\", "\\\\").replace("\"", "\\\"") + "\""
        buildConfigField("String", "SS_DEV_ID", quoted("devid"))
        buildConfigField("String", "SS_DEV_PASSWORD", quoted("devpassword"))
    }
    // Clave de publicación: vive fuera del repositorio y se indica en keystore.properties (ignorado
    // por git) o en la variable KOS_KEYSTORE_PROPERTIES. Sin ella se firma con la de depuración.
    val signing = listOfNotNull(System.getenv("KOS_KEYSTORE_PROPERTIES")?.let(::File), rootProject.file("keystore.properties"))
        .firstOrNull { it.isFile }
        ?.let { file -> Properties().apply { file.inputStream().use { load(it) } } }
    signingConfigs {
        if (signing != null) create("release") {
            storeFile = File(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("storePassword")
            keyAlias = signing.getProperty("keyAlias")
            keyPassword = signing.getProperty("keyPassword")
        }
    }
    buildTypes {
        // Compose va mucho más fluido optimizado y sin depuración. Las actualizaciones solo se
        // instalan si van firmadas con la misma clave que la versión instalada.
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-svg:2.7.0")
    testImplementation("junit:junit:4.13.2")
}
