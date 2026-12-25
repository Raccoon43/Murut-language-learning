plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Windows paths over 260 characters break the build; -PoutDir=C:/short/path moves the output.
providers.gradleProperty("outDir").orNull?.let { layout.buildDirectory = file(it) }

android {
    namespace = "bn.murut"
    compileSdk = 36
    defaultConfig {
        applicationId = "bn.murut.learn"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "0.3-test"
    }
    buildFeatures { compose = true }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.01.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.12.4")
    testImplementation("junit:junit:4.13.2")
}
