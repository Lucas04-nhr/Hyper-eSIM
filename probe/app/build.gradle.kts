// Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
// Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.

import java.util.Properties
import javax.inject.Inject

plugins {
    alias(libs.plugins.android.application)
    // The About page (AboutScreen.kt) is written in Compose
    alias(libs.plugins.compose.compiler)
    // Open source licenses page: writes res/raw/aboutlibraries.json during the build
    alias(libs.plugins.aboutlibraries.android)
}

// Signing comes from the SIGNING_* environment variables (CI) or from signing.* in
// probe/local.properties. Without either, the build falls back to the debug key.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun signingValue(key: String, env: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() }
        ?: localProps.getProperty("signing.$key")?.takeIf { it.isNotBlank() }
val signingStoreFile = signingValue("storeFile", "SIGNING_STORE_FILE")
    ?.replaceFirst(Regex("^~(?=/|$)"), System.getProperty("user.home"))

/** Copies the license texts from the repository root into the assets, for the licenses page. */
abstract class CopyLicenseTexts : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val texts: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    abstract val fileSystem: FileSystemOperations

    @TaskAction
    fun copyTexts() {
        fileSystem.sync {
            from(texts)
            into(outputDir.dir("licenses"))
        }
    }
}

androidComponents {
    onVariants { variant ->
        val copyTexts = tasks.register<CopyLicenseTexts>("copy${variant.name.replaceFirstChar { it.uppercase() }}LicenseTexts") {
            val repository = rootProject.layout.projectDirectory.dir("..")
            texts.from(repository.file("LICENSE"), repository.file("LICENSE-APACHE"), repository.file("NOTICE"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(copyTexts, CopyLicenseTexts::outputDir)
    }
}

android {
    namespace = "io.github.local.esimh4probe"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }
    defaultConfig {
        applicationId = "top.lucas04.hyperesim"
        minSdk = 35
        targetSdk = 37
        versionCode = providers.environmentVariable("BUILD_VERSION_CODE").orNull?.toInt() ?: 1000
        // The next stable version, without a suffix. Raise it right after a release: every CI build that is
        // not stable is a nightly of this version (1.2.0-stable < 1.2.1-nightly < 1.2.1-stable).
        // CI sets RELEASE_BUILD for version tags. Local builds end in "-debug".
        versionName = "1.2.3"
        val ci = providers.environmentVariable("GITHUB_ACTIONS").orNull == "true"
        val stable = providers.environmentVariable("RELEASE_BUILD").orNull == "true"
        versionNameSuffix = if (!ci) "-debug" else if (stable) "-stable" else "-nightly"
    }
    signingConfigs {
        if (signingStoreFile != null) {
            create("local") {
                storeFile = file(signingStoreFile)
                storePassword = signingValue("storePassword", "SIGNING_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "SIGNING_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "SIGNING_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        getByName("release") {
            // R8: the mapping file is build/outputs/mapping/release/mapping.txt
            isMinifyEnabled = true
            isShrinkResources = true
            vcsInfo.include = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        if (signingStoreFile != null) {
            getByName("debug") { signingConfig = signingConfigs.getByName("local") }
            getByName("release") { signingConfig = signingConfigs.getByName("local") }
        }
    }
    splits {
        // One APK per ABI plus the universal one: <module>-universal-, -arm64-v8a- and
        // -armeabi-v7a-<buildType>.apk. The module zip ships the arm64-v8a APK.
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = true
        }
    }
    // No x86 support: keeps x86 / x86_64 native libraries out of the universal APK too
    packaging {
        jniLibs.excludes += listOf("lib/x86/**", "lib/x86_64/**")
    }
    buildFeatures {
        compose = true
        // The app and the probe show versionName and versionCode from here
        buildConfig = true
    }
    compileOptions {
        // Keep Java and AGP's Kotlin target aligned with :ui and Miuix.
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
        disable += "BlockedPrivateApi"
    }
}
dependencies {
    implementation(project(":ui"))
    compileOnly(libs.libxposed.api)
    implementation(libs.aboutlibraries.core)
    testImplementation(libs.junit)
}
