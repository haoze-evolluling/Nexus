import java.io.File
import java.util.Properties
import org.gradle.api.tasks.Copy

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// 版本号唯一真源：只需修改 appVersionName，versionCode 会自动按
// major * 10000 + minor * 100 + patch 推导（例如 1.2.0 -> 10200）。
val appVersionName = "1.3.0"
val appVersionCode = appVersionName
    .substringBefore('-')
    .split('.')
    .map { it.toIntOrNull() ?: 0 }
    .let { parts ->
        parts.getOrElse(0) { 0 } * 10000 +
            parts.getOrElse(1) { 0 } * 100 +
            parts.getOrElse(2) { 0 }
    }

val keystorePropertiesFile = listOf(
    rootProject.file("Nexus-keystore/keystore.properties"),
    rootProject.file("SyncTouch-keystore/keystore.properties"),
    rootProject.file("../Nexus-keystore/keystore.properties"),
    project.file("Nexus-keystore/keystore.properties")
).firstOrNull { it.exists() } ?: rootProject.file("Nexus-keystore/keystore.properties")

val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

val releaseStoreFilePath: String? = keystoreProperties.getProperty("storeFile")
val releaseStorePassword: String? = keystoreProperties.getProperty("storePassword")
val releaseKeyAlias: String? = keystoreProperties.getProperty("keyAlias")
val releaseKeyPassword: String? = keystoreProperties.getProperty("keyPassword")

val releaseKeystoreFile: File? = releaseStoreFilePath?.let { path ->
    listOf(
        rootProject.file(path),
        project.file(path),
        rootProject.file("../$path")
    ).firstOrNull { it.exists() } ?: rootProject.file(path)
}

val signDebugWithRelease = project.findProperty("signDebugWithRelease") in listOf("true", "1", "")

android {
    namespace = "com.haoze.nexus"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.haoze.nexus"
        minSdk = 28
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseKeystoreFile != null && releaseKeystoreFile.exists() &&
            !releaseStorePassword.isNullOrBlank() && !releaseKeyAlias.isNullOrBlank()
        ) {
            create("release") {
                storeFile = releaseKeystoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword ?: releaseStorePassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            if (signDebugWithRelease) {
                signingConfigs.findByName("release")?.let { releaseSigningConfig ->
                    signingConfig = releaseSigningConfig
                }
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfigs.findByName("release")?.let { releaseSigningConfig ->
                signingConfig = releaseSigningConfig
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    externalNativeBuild {
        cmake { path = file("src/main/cpp/CMakeLists.txt") }
    }
    ndkVersion = "27.0.12077973"
    packaging {
        resources {
            excludes += setOf(
                "META-INF/*.version",
                "DebugProbesKt.bin",
                "kotlin-tooling-metadata.json"
            )
        }
    }
}

val apkVersionName = android.defaultConfig.versionName ?: "unknown"

// 项目规则：单个代码文件不得超过 600 行
val verifyKotlinLineCount by tasks.registering {
    doLast {
        val offenders = fileTree("src/main/java") { include("**/*.kt") }
            .files
            .filter { it.readLines().size > 600 }
        if (offenders.isNotEmpty()) {
            throw GradleException(
                "以下代码文件超过 600 行：\n" +
                    offenders.joinToString("\n") { "  ${it.path} (${it.readLines().size})" }
            )
        }
    }
}

tasks.named("check") {
    dependsOn(verifyKotlinLineCount)
}

listOf("debug", "release").forEach { buildType ->
    val capitalizedBuildType = buildType.replaceFirstChar { it.uppercase() }
    val apkOutputDirectory = layout.buildDirectory.dir("outputs/apk/$buildType")
    val versionedApkOutputDirectory = layout.buildDirectory.dir("outputs/apk/versioned/$buildType")
    val rootOutputDirectory = rootProject.file("../output")

    val copyApkTask = tasks.register<Copy>("copy${capitalizedBuildType}ApkWithVersion") {
        dependsOn("assemble$capitalizedBuildType")
        from(apkOutputDirectory)
        include("app-$buildType.apk")
        rename("app-$buildType.apk", "Nexus-$buildType-v$apkVersionName.apk")
        into(versionedApkOutputDirectory)
    }

    val copyToRootOutputTask = tasks.register<Copy>("copy${capitalizedBuildType}ApkToRootOutput") {
        dependsOn(copyApkTask)
        from(apkOutputDirectory)
        include("app-$buildType.apk")
        rename("app-$buildType.apk", "Nexus-$buildType-v$apkVersionName.apk")
        into(rootOutputDirectory)
    }

    val copyGenericToRootOutputTask = tasks.register<Copy>("copy${capitalizedBuildType}GenericApkToRootOutput") {
        dependsOn(copyApkTask)
        from(apkOutputDirectory)
        include("app-$buildType.apk")
        rename("app-$buildType.apk", "Nexus-$buildType.apk")
        into(rootOutputDirectory)
    }

    tasks.configureEach {
        if (name == "assemble$capitalizedBuildType") {
            finalizedBy(copyApkTask, copyToRootOutputTask, copyGenericToRootOutputTask)
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.material.kolor)
    implementation(libs.miuix.blur)
    implementation(libs.miuix.nav)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.io.coil.kt.coil.compose)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.json)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
