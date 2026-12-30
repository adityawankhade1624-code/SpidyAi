plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.spidy.ai"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.spidy.ai"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "0.2.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation("net.java.dev.jna:jna:5.13.0@aar")
    implementation("com.alphacephei:vosk-android:0.3.47@aar")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
}

// Offline wake word model: downloaded at build time, not stored in git
val voskModel = tasks.register("voskModel") {
    val dir = file("src/main/assets/model-en-us")
    val zip = layout.buildDirectory.file("vosk.zip").get().asFile
    doLast {
        if (!dir.resolve("uuid").exists()) {
            zip.parentFile.mkdirs()
            uri("https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip")
                .toURL().openStream().use { input -> zip.outputStream().use { input.copyTo(it) } }
            copy {
                from(zipTree(zip))
                into(dir)
                eachFile { relativePath = RelativePath(true, *relativePath.segments.drop(1).toTypedArray()) }
                includeEmptyDirs = false
            }
            dir.resolve("uuid").writeText("vosk-en-us-0.15")
        }
    }
}
tasks.named("preBuild") { dependsOn(voskModel) }
