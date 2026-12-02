plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// A mesma chave do app atual. Fica só neste computador (android/chave, fora do repositório).
val pastaChave = rootDir.resolve("../android/chave")
val temChave = pastaChave.resolve("ark365.p12").isFile

// ./gradlew assembleRelease -Pteste monta o "Ark 365 novo", que instala ao lado do app em uso, pra testar.
// Sem -Pteste sai o app final, que substitui o app atual (mesmo pacote e mesma chave).
val teste = providers.gradleProperty("teste").isPresent

android {
    namespace = "app.ark365"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = if (teste) "app.ark365.nativo" else "app.ark365"
        manifestPlaceholders["nomeApp"] = if (teste) "Ark 365 novo" else "Ark 365"
        minSdk = 30
        targetSdk = 36
        // acima de qualquer código do app antigo (minutos desde 2026, uns 525 mil por ano):
        // assim o Android aceita instalar por cima dele
        versionCode = 10_000_010
        versionName = "1.1.0"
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
