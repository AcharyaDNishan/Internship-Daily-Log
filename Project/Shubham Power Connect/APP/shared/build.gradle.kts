
import java.util.Properties
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
}

// Supabase client configuration comes from the environment or the ignored
// local.properties file. Never commit these values or use a secret key here.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun localOrEnv(name: String): String =
    System.getenv(name)?.trim()?.takeIf { it.isNotEmpty() }
        ?: localProperties.getProperty(name)?.trim().orEmpty()

val supabaseUrl = localOrEnv("SUPABASE_URL")
val supabasePublishableKey = localOrEnv("SUPABASE_PUBLISHABLE_KEY")
require(supabaseUrl.startsWith("https://")) {
    "Set SUPABASE_URL to an https:// URL in local.properties or the environment."
}
require(supabasePublishableKey.startsWith("sb_publishable_")) {
    "Set SUPABASE_PUBLISHABLE_KEY to the publishable key in local.properties or the environment. Never use a secret or service_role key in the app."
}

fun kotlinString(value: String): String =
    buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
        append('"')
    }

val generatedSupabaseConfigDir = layout.buildDirectory.dir("generated/supabaseConfig/kotlin")
val generateSupabaseConfig = tasks.register("generateSupabaseConfig") {
    val url = supabaseUrl
    val key = supabasePublishableKey
    val encodedUrl = kotlinString(url)
    val encodedKey = kotlinString(key)
    val outputDir = generatedSupabaseConfigDir
    inputs.property("url", url)
    inputs.property("publishableKey", key)
    outputs.dir(outputDir)
    doLast {
        val file = outputDir.get()
            .file("com/nishan/shubhampowerconnect/SupabaseConfig.kt")
            .asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            package com.nishan.shubhampowerconnect

            internal object SupabaseConfig {
                const val URL: String = $encodedUrl
                const val PUBLISHABLE_KEY: String = $encodedKey
            }
            """.trimIndent() + "\n"
        )
    }
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }
    jvm()
    js {
        browser()
        binaries.executable()
    }
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
    }

    android {
        namespace = "com.nishan.shubhampowerconnect.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets {
        commonMain {
            kotlin.srcDir(generateSupabaseConfig)
        }
        // Kexcel publishes no JS artifact, so shared .xlsx handling lives in this
        // intermediate source set and is compiled only into the supported targets.
        val excelMain by creating { dependsOn(commonMain.get()) }
        androidMain.get().dependsOn(excelMain)
        jvmMain.get().dependsOn(excelMain)
        iosMain.get().dependsOn(excelMain)

        excelMain.dependencies {
            implementation(libs.kexcel)
        }
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.firebase.messaging)
        }
        jvmMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.material.extended)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.androidx.navigation.compose)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.supabase.postgrest)
            implementation(libs.supabase.storage)
            implementation(libs.supabase.realtime)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        jsMain.dependencies {
            implementation(libs.wrappers.browser)
            implementation(libs.ktor.client.js)
        }
        wasmJsMain.dependencies {
            implementation(libs.wrappers.browser)
            implementation(libs.ktor.client.js)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.testRunner)
        }
    }
}