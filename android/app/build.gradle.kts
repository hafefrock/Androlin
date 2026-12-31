plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "id.androlin.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "id.androlin.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 12
        versionName = "0.7.3"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging {
        jniLibs {
            // PRoot harus berupa berkas nyata di disk agar bisa dieksekusi.
            useLegacyPackaging = true
            keepDebugSymbols += "**/libproot*.so"
        }
    }
}

val fetchProot by tasks.registering(Exec::class) {
    commandLine("python3", "$rootDir/../scripts/fetch_proot.py", "$projectDir/src/main/jniLibs")
}
tasks.named("preBuild") { dependsOn(fetchProot) }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
}
