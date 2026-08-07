plugins {
    `java-library`
}

val androidSdkRoot = providers.environmentVariable("ANDROID_HOME")
    .orElse(providers.environmentVariable("ANDROID_SDK_ROOT"))
    .orElse("/opt/homebrew/share/android-commandlinetools")

java {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}

sourceSets["main"].java.srcDir("src")

dependencies {
    compileOnly(files(androidSdkRoot.map { "$it/platforms/android-35/android.jar" }))
}
