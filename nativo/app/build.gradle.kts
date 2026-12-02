plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// A mesma chave do app atual. Fica só neste computador (android/chave, fora do repositório).
val pastaChave = rootDir.resolve("../android/chave")
val temChave = pastaChave.resolve("ark365.p12").isFile

android {
    namespace = "app.ark365"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    buildToolsVersion = "36.0.0"

    defaultConfig {
        // ".nativo" enquanto o app novo é construído: instala ao lado do app atual, sem substituir
        applicationId = "app.ark365.nativo"
        minSdk = 30
        targetSdk = 36
        versionCode = 6
        versionName = "0.6 (etapa 6)"
    }

    signingConfigs {
        if (temChave) create("ark365") {
            storeFile = pastaChave.resolve("ark365.p12")
            storeType = "pkcs12"
            storePassword = pastaChave.resolve("ark365-senha.txt").readText().trim()
            keyAlias = "ark365"
            keyPassword = storePassword
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (temChave) signingConfig = signingConfigs.getByName("ark365")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
