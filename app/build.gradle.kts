import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.wyutools.app"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.wyutools.app"
        // Glasmio's liquid-glass renderer targets Android 12 (API 31) and up;
        // full AGSL refraction requires API 33 and falls back on 31/32.
        minSdk = 31
        targetSdk = 35
        versionCode = 27
        versionName = "4.1.1"
        // Only ship 64-bit libraries. Every included .so must be 16 KB aligned.
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    signingConfigs {
        getByName("debug") {
            // CI 从 Secret 恢复本机那一份 debug.keystore。显式指定路径，
            // 否则 AGP 在 runner 上可能改用镜像自带的标准 debug key。
            System.getenv("ANDROID_DEBUG_KEYSTORE")?.let { path ->
                storeFile = file(path)
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // Same certificate as the debug build so it updates in place.
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        // Debug-only diagnostics (gym request tracing) read BuildConfig.DEBUG.
        buildConfig = true
    }
    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.navigation:navigation-compose:2.10.2")
    implementation("androidx.compose.ui:ui")
    // iOS 27 visual language: theme/glass/controls/scaffold/preferences/SF Symbols.
    implementation("io.github.neoruaa.glasmio:glasmio-scaffold:0.1.7")
    implementation("io.github.neoruaa.glasmio:glasmio-preference:0.1.7")
    implementation("io.github.neoruaa.glasmio:glasmio-icons:0.1.7")
    implementation("com.materialkolor:material-color-utilities:6.0.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.dynamicanimation:dynamicanimation:1.1.0")
    implementation(files("libs/core-3.5.3.jar"))
}

// Trim SFCompose assets after each merge so every build ships only the glyphs we use.
tasks.matching { it.name == "mergeDebugAssets" || it.name == "mergeReleaseAssets" }.configureEach {
    val variant = if (name == "mergeReleaseAssets") "release" else "debug"
    val suffix = variant.replaceFirstChar { it.uppercase() }
    doLast {
        val script = rootProject.file("tools/trim_glasmio_assets.py")
        val assets = layout.buildDirectory
            .dir("intermediates/assets/${variant}/merge${suffix}Assets")
            .get().asFile
        val process = ProcessBuilder("python3", script.absolutePath, assets.absolutePath)
            .inheritIO()
            .start()
        if (process.waitFor() != 0) {
            throw org.gradle.api.GradleException("SFCompose asset trim failed")
        }
    }
}
