import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.smartisanos.sidebar"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.smartisanos.sidebar"
        minSdk = 24
        targetSdk = 25
        versionCode = 30
        versionName = "9.1.0-kotlin-rewrite"
    }

    sourceSets["main"].apply {
        manifest.srcFile("AndroidManifest.xml")
        java.srcDirs("src")
    }
    sourceSets["test"].java.srcDirs("test")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    buildFeatures {
        buildConfig = false
    }

    lint {
        disable += "ExpiredTargetSdkVersion"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_1_8)
        allWarningsAsErrors.set(true)
    }
    sourceSets["main"].kotlin.srcDir("src")
    sourceSets["test"].kotlin.srcDir("test")
}

dependencies {
    compileOnly(project(":apps:SidebarRewriteStubs"))
    testImplementation(libs.junit)
}

dependencyLocking {
    lockAllConfigurations()
}
