import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Podpisový (upload) klíč pro vydání se čte VÝHRADNĚ z proměnných prostředí.
// V GitHub Actions je plní tajné hodnoty repozitáře (viz .github/workflows/build.yml),
// sám klíč ani hesla nikdy nesmí být v repozitáři. Starý release.keystore byl
// i s heslem ve veřejné historii Gitu, proto se už nepoužívá.
val releaseKeystorePath: String? = System.getenv("SIGNING_KEYSTORE_PATH")
val hasReleaseSigning = releaseKeystorePath?.takeIf { it.isNotBlank() }?.let { file(it).exists() } == true

android {
    namespace = "io.github.marciano.smartreader"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.marciano.smartreader"
        minSdk = 26
        targetSdk = 36
        // Verzování: dvě desetinná místa, prosté postupné číslování
        // (2.11 -> 2.12 -> 2.13...). Celé číslo před tečkou (2.x -> 3.0) se mění
        // jen u zásadní změny, a to vždy po výslovné dohodě předem.
        versionCode = 91
        versionName = "2.72"
    }

    signingConfigs {
        getByName("debug") {
            // Pevný, do repozitáře uložený debug klíč - používá se jen pro lokální
            // vývoj v Android Studiu (debug build type).
            storeFile = file("../debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            if (hasReleaseSigning) {
                storeFile = file(releaseKeystorePath!!)
                // Klíč je ve formátu PKCS12 (vytvořený přes openssl, ne keytool).
                storeType = "pkcs12"
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
            // Bez klíče (např. lokální build bez tajných hodnot) zůstane release
            // build nepodepsaný - nikdy se nepodepíše debug klíčem omylem.
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.drawerlayout:drawerlayout:1.2.0")
    implementation("androidx.media:media:1.7.0")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")
    // Jsoup - parsování HTML pro vytažení čitelného textu z odkazů (např. novinové články)
    implementation("org.jsoup:jsoup:1.17.2")
}
