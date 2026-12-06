import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import org.gradle.testing.jacoco.tasks.JacocoReport
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinxSerialization)
    alias(libs.plugins.buildconfig)
    jacoco
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }
    
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }
    
    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.activity.compose)
            implementation(libs.ktor.client.okhttp)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            
            // Ktor
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            
            // Navigation Compose Multiplatform
            implementation(libs.jetbrains.navigation.compose)

            // Iconos
            implementation(libs.compose.material.icons)
            implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")

            // Koin
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)

            // Fecha (Multiplatform Settings eliminado a petición)
            implementation(libs.kotlinx.datetime)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

android {
    namespace = "com.example.cicloud"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    signingConfigs {
        create("release") {
            storeFile = rootProject.file("key/play_store.jks")
            storePassword = "@Flehuar@21"
            keyAlias = "cicloud_ghb"
            keyPassword = "@Flehuar@21"
        }
    }

    defaultConfig {
        applicationId = "com.ghbcontrolasistencia.cicloud"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 3
        versionName = "1.1.0"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        getByName("debug") {
            isMinifyEnabled = false
            isDebuggable = true
            matchingFallbacks.add("release")
        }
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            ndk {
                debugSymbolLevel = "full"
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    applicationVariants.all {
        outputs.all {
            val output = this as? com.android.build.gradle.internal.api.ApkVariantOutputImpl
            output?.outputFileName = "cicloud-asistencia.apk"
        }
    }
}

compose {
    resources {
        packageOfResClass = "com.example.cicloud"
    }
}

buildConfig {
    className("BuildValues")
    packageName("com.example.cicloud")

    val isRelease = project.gradle.startParameter.taskNames.any { it.contains("release", ignoreCase = true) }
    val envFileName = if (isRelease) "environment.prod.properties" else "environment.dev.properties"
    val envFile = project.rootProject.file(envFileName)

    val props = Properties()
    if (envFile.exists()) {
        envFile.inputStream().use { props.load(it) }
    }

    val url = props.getProperty("BACKEND_URL") ?: "https://cicloudghb.com:8085"
    val timeout = "30"
    buildConfigField("String", "BACKEND_URL", "\"$url\"")
    buildConfigField("Long", "TIMEOUT_SECONDS", "${timeout}L")
    buildConfigField("String", "VERSION_NAME", "\"1.1.0\"")
    buildConfigField("Int", "VERSION_CODE", "3")
    println("--- DEBUG GRADLE: URL: $url ---")
}

dependencies {
    debugImplementation(libs.compose.uiTooling)
}

tasks.register<Copy>("copyReleaseOutputs") {
    from(layout.buildDirectory.dir("outputs/bundle/release"))
    from(layout.buildDirectory.dir("outputs/apk/release"))
    into(projectDir.resolve("release"))
    include("*.aab", "*.apk")
}

tasks.matching { it.name == "bundleRelease" || it.name == "assembleRelease" }.configureEach {
    finalizedBy("copyReleaseOutputs")
}

// ---------------------------------------------------------------------------
// Cobertura de pruebas unitarias (JaCoCo XML compatible con SonarQube)
// ---------------------------------------------------------------------------
jacoco {
    toolVersion = libs.versions.jacoco.get()
}

tasks.withType<Test>().configureEach {
    configure<JacocoTaskExtension> {
        isIncludeNoLocationClasses = true
        excludes = listOf("jdk.internal.*")
    }
}

val jacocoTestReport by tasks.registering(JacocoReport::class) {
    dependsOn(tasks.named("testDebugUnitTest"))
    group = "verification"
    description = "Genera el reporte XML/HTML de cobertura JaCoCo para SonarQube."

    reports {
        xml.required.set(true)
        html.required.set(true)
        csv.required.set(false)
        xml.outputLocation.set(
            layout.buildDirectory.file("reports/jacoco/testDebugUnitTest/jacocoTestReport.xml")
        )
        html.outputLocation.set(
            layout.buildDirectory.dir("reports/jacoco/testDebugUnitTest/html")
        )
    }

    // Clases compiladas del target Android (commonMain + androidMain)
    classDirectories.setFrom(
        files(layout.buildDirectory.dir("tmp/kotlin-classes/debug")).asFileTree.matching {
            exclude(
                "**/BuildValues.*",
                "**/ComposeResClass.*",
                "**/generated/**"
            )
        }
    )
    sourceDirectories.setFrom(
        files(
            "src/commonMain/kotlin",
            "src/androidMain/kotlin"
        )
    )
    executionData.setFrom(
        fileTree(layout.buildDirectory.dir("jacoco")) {
            include("testDebugUnitTest.exec")
        }
    )
}

