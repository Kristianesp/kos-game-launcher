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
        versionCode = 56
        versionName = "RC10"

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
        // La versión de tele se actualiza con su propio APK ([latestRelease]).
        buildConfigField("boolean", "TV_BUILD", "false")

        // Los núcleos integrados (jniLibs) solo vienen para ARM; LibretroDroid trae además x86, que sobra.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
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
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
        // Otro paquete: se instala junto al K'Os de verdad sin tocarlo.
        debug {
            applicationIdSuffix = ".dev"
        }
        // La de teles (KOs_tv_android.apk): la de siempre, con más núcleos libres dentro (cores-tv) para jugar
        // sin instalar nada más. Mismo paquete y misma firma que la de consolas.
        create("tv") {
            initWith(getByName("release"))
            versionNameSuffix = "-tv"
            buildConfigField("boolean", "TV_BUILD", "true")
            matchingFallbacks += "release"
        }
        // La de uso propio: la de teles con el paquete y la firma de la de depuración, para convivir con la
        // publicada, y además con los núcleos de licencia no comercial. No se publica.
        create("personal") {
            initWith(getByName("tv"))
            applicationIdSuffix = ".dev"
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    // Núcleos libres que solo lleva la versión de teles (Gambatte, PCSX-ReARMed, Beetle PCE Fast: GPLv2); los de consola van en jniLibs.
    for (type in listOf("debug", "tv", "personal")) sourceSets[type].jniLibs.srcDir("cores-tv")
    // Núcleos de licencia no comercial (snes9x, genesis_plus_gx, fbneo): solo en los APK propios (depuración y personal), nunca en los publicados ni en git.
    if (file("cores-personal").isDirectory) for (type in listOf("debug", "personal")) sourceSets[type].jniLibs.srcDir("cores-personal")
    // Los núcleos ya vienen preparados: sin NDK no se pueden recortar, y así no lo intenta.
    packaging { jniLibs { keepDebugSymbols += "**/*_libretro_android.so" } }
    applicationVariants.all {
        val file = when (buildType.name) { "tv" -> "KOs_tv_android.apk"; "personal" -> "KOs_tv_android_personal.apk"; else -> null }
        if (file != null) outputs.all { (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName = file }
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
    // Motor libretro dentro de K'Os (GLRetroView): LibretroDroid 0.14.0 con el parche de engine/ (contexto GLES y
    // filtros CRT), compilado a AAR solo para ARM. JitPack no está entre los repositorios: va el AAR tal cual.
    implementation(files("libs/LibretroDroid-0.14.0-kos2.aar"))
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.5.1")
    // QR del panel web: solo el codificador (Apache-2.0), sin la parte de cámara.
    implementation("com.google.zxing:core:3.5.3")
    // ROMs en .7z para los núcleos integrados (Apache-2.0); xz (dominio público) descomprime LZMA y LZMA2.
    implementation("org.apache.commons:commons-compress:1.28.0")
    implementation("org.tukaani:xz:1.10")
    testImplementation("junit:junit:4.13.2")
}
