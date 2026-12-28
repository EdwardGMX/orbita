plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// Cada compilación de GitHub sube el número, así el APK nuevo se instala sobre el anterior.
val compilacion = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

// Llave privada, si el repositorio la tiene en sus secretos. Si no, se usa la de pruebas.
val llavePrivada = System.getenv("LLAVE_ARCHIVO")?.let(::file)?.takeIf { it.exists() }

android {
    namespace = "com.edwardgmx.orbita"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.edwardgmx.orbita"
        minSdk = 26
        targetSdk = 35
        versionCode = compilacion
        versionName = "1.0.$compilacion"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // Llave de pruebas, pública a propósito. El README explica cuándo conviene cambiarla.
        create("pruebas") {
            storeFile = rootProject.file("firma/pruebas.keystore")
            storePassword = "android"
            keyAlias = "orbita"
            keyPassword = "android"
        }
        if (llavePrivada != null) create("privada") {
            storeFile = llavePrivada
            storePassword = System.getenv("LLAVE_CLAVE")
            keyAlias = System.getenv("LLAVE_ALIAS")
            keyPassword = System.getenv("LLAVE_ALIAS_CLAVE")
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("pruebas")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName(if (llavePrivada != null) "privada" else "pruebas")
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
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.kotlin.test)

    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
