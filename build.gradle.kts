// Copyright (C) 2026 Lucas Antonio Ferreira de Oliveira
// SPDX-License-Identifier: GPL-3.0-or-later
// Lançador — versões das ferramentas.
plugins {
    id("com.android.application") version "9.5.3" apply false
    // O Android Gradle Plugin 9 já traz o Kotlin embutido; esta linha só fixa a versão.
    id("org.jetbrains.kotlin.android") version "2.4.21" apply false
}
