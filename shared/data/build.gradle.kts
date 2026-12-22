plugins {
    id("com.android.library")
    kotlin("multiplatform")
    kotlin("plugin.serialization")
}

// Public service URL only. No credentials in generated mobile sources.
val endpoint = providers.gradleProperty("onlineEndpoint").orElse("")
val onlineSources = layout.buildDirectory.dir("generated/online")
val generateOnlineEndpoint by tasks.registering {
    inputs.property("endpoint", endpoint)
    outputs.dir(onlineSources)
    doLast {
        val url = endpoint.get()
        require(url.isEmpty() || url.matches(Regex("https://[a-z0-9.-]+/v1/game")))
        val file = onlineSources.get().file("OnlineEndpoint.kt").asFile
        file.parentFile.mkdirs()
        file.writeText("package com.impostor.data.online\nconst val ONLINE_ENDPOINT = \"$url\"\n")
    }
}

kotlin {
    androidTarget()
    jvm()
    iosX64()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain { kotlin.srcDir(generateOnlineEndpoint) }
        commonMain.dependencies {
            implementation(project(":shared:domain"))
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            implementation("dev.gitlive:firebase-firestore:2.1.0")
            implementation("dev.gitlive:firebase-analytics:2.1.0")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
        }
        androidMain.dependencies {
            implementation("com.google.firebase:firebase-auth:23.0.0")
            implementation("com.google.firebase:firebase-appcheck-playintegrity:18.0.0")
            implementation("com.android.billingclient:billing-ktx:8.0.0")
        }
    }
}

android {
    namespace = "com.impostor.data"
    compileSdk = 36
}

dependencies {
    debugImplementation("com.google.firebase:firebase-appcheck-debug:18.0.0")
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
    compilerOptions.freeCompilerArgs.add("-opt-in=kotlinx.serialization.ExperimentalSerializationApi")
}