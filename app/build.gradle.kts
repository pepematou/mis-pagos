import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.kover)
}

android {
    namespace = "com.tuusuario.cuentasclaras"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.tuusuario.cuentasclaras"
        minSdk = 26
        targetSdk = 36
        versionCode = 24
        versionName = "1.14.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Teléfonos reales (64 y 32 bits). ML Kit y SQLCipher traen código nativo por arquitectura.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // Firma de release: lee keystore.properties (fuera de git). Si no existe, el release sale sin firmar.
    val firma = rootProject.file("keystore.properties").takeIf { it.exists() }?.let { f -> Properties().apply { f.inputStream().use(::load) } }
    signingConfigs {
        if (firma != null) create("release") {
            storeFile = rootProject.file(firma.getProperty("storeFile"))
            storePassword = firma.getProperty("storePassword")
            keyAlias = firma.getProperty("keyAlias")
            keyPassword = firma.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            ndk { abiFilters += "x86_64" } // emulador
            // Solo para pruebas visuales: ./gradlew assembleDebug -PpermitirCapturas
            buildConfigField("boolean", "PERMITIR_CAPTURAS", (project.findProperty("permitirCapturas") != null).toString())
        }
        release {
            buildConfigField("boolean", "PERMITIR_CAPTURAS", "false")
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    // Robolectric lee los assets de la variante debug: ahí van los esquemas para la prueba de migración (no llegan a release)
    sourceSets["debug"].assets.srcDir("$projectDir/schemas")
}

kotlin {
    jvmToolchain(17)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

kover {
    reports {
        filters {
            includes { packages("com.tuusuario.cuentasclaras.dominio", "com.tuusuario.cuentasclaras.seguridad", "com.tuusuario.cuentasclaras.datos.respaldo") }
            excludes { classes("*ModuloSeguridad*", "*LlaveBaseDatos*") }
        }
        verify { rule { minBound(80) } }
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar)

    implementation(libs.core.ktx)
    implementation(libs.haze)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.process)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.navigation.compose)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.sqlcipher)
    implementation(libs.sqlite)

    implementation(libs.work.runtime)
    implementation(libs.datastore.preferences)
    implementation(libs.biometric)
    implementation(libs.serialization.json)

    // 1.1: tickets con la cámara, leídos dentro del teléfono (modelo incluido, sin descargas)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.mlkit.texto)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.hilt.work)
    ksp(libs.hilt.work.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.room.testing)
    testImplementation(libs.work.testing)
}
