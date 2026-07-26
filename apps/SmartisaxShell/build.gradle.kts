import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

val keyPass = providers.environmentVariable("SMARTISAX_KEY_PASS")
    .orElse("SmartisaxApk2026")
val gradleManifestOverlay = file("src/gradle/AndroidManifest.xml")

android {
    namespace = "com.smartisax.browser"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.smartisax.browser"
        minSdk = 30
        targetSdk = 30
        versionCode = 74
        versionName = "0.7.23"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        create("release") {
            storeFile = rootProject.file("hard-rom/keys/smartisax_apk.jks")
            storePassword = keyPass.get()
            keyAlias = "smartisax-apk"
            keyPassword = keyPass.get()
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug" }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    sourceSets["main"].apply {
        manifest.srcFile("AndroidManifest.xml")
        java.srcDirs("src")
        res.srcDirs("res")
        assets.srcDirs("assets")
    }
    sourceSets["debug"].manifest.srcFile(gradleManifestOverlay)
    sourceSets["release"].manifest.srcFile(gradleManifestOverlay)
    sourceSets["test"].java.srcDirs("test")
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    buildFeatures { buildConfig = false; viewBinding = true }
    packaging { jniLibs.useLegacyPackaging = true }
    testOptions { unitTests.isIncludeAndroidResources = true }
    lint { baseline = file("lint-baseline.xml") }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_1_8)
        allWarningsAsErrors.set(true)
    }
    sourceSets["main"].kotlin.srcDir("src")
    sourceSets["test"].kotlin.srcDir("test")
}

val bun = providers.environmentVariable("BUN").orElse("/opt/homebrew/bin/bun")
val generateShellAssets by tasks.registering(Exec::class) {
    workingDir(rootProject.projectDir)
    inputs.file("assets-src/shell.ts")
    inputs.files(fileTree("assets/shell/vendor"))
    outputs.file("assets/shell/shell.js")
    commandLine(
        bun.get(),
        "build",
        "apps/SmartisaxShell/assets-src/shell.ts",
        "--outfile",
        "apps/SmartisaxShell/assets/shell/shell.js",
        "--format",
        "iife",
        "--target",
        "browser",
    )
}
tasks.named("preBuild").configure { dependsOn(generateShellAssets) }

dependencies {
    implementation(files(rootProject.file(
        "third_party/webrtc-sdk/android/125.6422.07/webrtc-sdk-android-125.6422.07.aar")))
    constraints {
        implementation("androidx.viewpager2:viewpager2:1.1.0") {
            because("the application runtime must not resolve prerelease dependencies")
        }
    }
    implementation(libs.material)
    implementation(libs.appcompat)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.viewmodel.ktx)
    implementation(libs.recyclerview)
    implementation(libs.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.coroutines.test)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.espresso.core)
}

dependencyLocking {
    lockAllConfigurations()
}
