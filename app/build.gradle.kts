// Copyright (C) 2026 Lucas Antonio Ferreira de Oliveira
// SPDX-License-Identifier: GPL-3.0-or-later
// Lançador — aplicativo.
import java.util.Properties

plugins {
    id("com.android.application")
}

val chave = Properties().apply {
    val f = rootProject.file("chaves/chave.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "br.lancador"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "io.github.lucasantoniocwb.lancador"
        minSdk = 36
        targetSdk = 37
        versionCode = 2
        versionName = "2.0"
    }

    signingConfigs {
        create("lancador") {
            if (chave.isNotEmpty()) {
                storeFile = rootProject.file(chave.getProperty("arquivo"))
                storePassword = chave.getProperty("senha")
                keyAlias = chave.getProperty("apelido")
                keyPassword = chave.getProperty("senha")
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            vcsInfo.include = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (chave.isNotEmpty()) signingConfig = signingConfigs.getByName("lancador")
        }
    }

    packaging {
        resources {
            excludes += setOf("kotlin/**", "META-INF/**", "**/*.kotlin_builtins", "DebugProbesKt.bin")
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    buildFeatures {
        buildConfig = false
        resValues = false
    }
}

// Sem as verificações de nulo que o Kotlin insere em cada chamada.
kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xno-param-assertions", "-Xno-call-assertions", "-Xno-receiver-assertions")
    }
}
