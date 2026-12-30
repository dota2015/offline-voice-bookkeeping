plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

val fetchLlamaCpp = tasks.register<Exec>("fetchLlamaCpp") {
    group = "build"
    description = "Clone pinned llama.cpp v1.2.0 for on-device MiniCPM5 inference"
    workingDir = rootProject.projectDir
    commandLine("bash", rootProject.file("scripts/fetch_llama_cpp.sh").absolutePath)
    outputs.file(file("src/main/cpp/llama.cpp/CMakeLists.txt"))
    onlyIf { !file("src/main/cpp/llama.cpp/src/llama-vocab.cpp").exists() }
}
val sdkDir = System.getenv("ANDROID_HOME")
    ?: System.getenv("ANDROID_SDK_ROOT")
    ?: rootProject.file("local.properties").takeIf { it.exists() }?.readLines()
        ?.firstOrNull { it.startsWith("sdk.dir=") }
        ?.substringAfter("=")
        ?.replace("\\:", ":")
val ndkAvailable = sdkDir?.let { dir ->
    file("$dir/ndk").exists() || file("$dir/ndk-bundle").exists()
} ?: false

android {
    namespace = "com.yimi.ledger"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.yimi.ledger"
        minSdk = 26
        targetSdk = 35
        versionCode = 28
        versionName = "1.0.27"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
        externalNativeBuild {
            cmake {
                cFlags += listOf("-O3", "-DNDEBUG")
                cppFlags += listOf("-std=c++17", "-O3", "-DNDEBUG")
                arguments += listOf(
                    "-DANDROID_STL=c++_shared",
                    "-DCMAKE_BUILD_TYPE=Release",
                )
            }
        }
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("signing/xiajie-dev.jks")
            storePassword = "xiajie-dev"
            keyAlias = "xiajie"
            keyPassword = "xiajie-dev"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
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
        buildConfig = true
    }
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    androidResources {
        noCompress += listOf("onnx", "gguf", "bin")
    }
    if (ndkAvailable) {
        ndkVersion = "27.0.12077973"
        externalNativeBuild {
            cmake {
                path = file("src/main/cpp/CMakeLists.txt")
                version = "3.22.1"
            }
        }
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty(
                "robolectric.dependency.repo.url",
                "https://maven-central.storage-download.googleapis.com/maven2/",
            )
            it.systemProperty("roborazzi.test.record", "true")
            it.maxHeapSize = "4g"
        }
    }
}

if (ndkAvailable) {
    tasks.configureEach {
        if (name.startsWith("configureCMake") || name.startsWith("buildCMake") || name == "preBuild") {
            dependsOn(fetchLlamaCpp)
        }
    }
}

val fetchBundledModels = tasks.register<Exec>("fetchBundledModels") {
    group = "build"
    description = "Download SenseVoice INT8 and MiniCPM5-2B Q4_K_M into assets/models"
    workingDir = rootProject.projectDir
    commandLine("bash", rootProject.file("scripts/fetch_models.sh").absolutePath)
    val asrOnnx = file("src/main/assets/models/asr/model.int8.onnx")
    val asrTokens = file("src/main/assets/models/asr/tokens.txt")
    val llm = file("src/main/assets/models/llm/MiniCPM5-2B-Q4_K_M.gguf")
    val oldQwen = file("src/main/assets/models/llm/qwen2.5-1.5b-instruct-q4_k_m.gguf")
    outputs.files(asrOnnx, asrTokens, llm)
    onlyIf { !asrOnnx.exists() || !asrTokens.exists() || !llm.exists() || oldQwen.exists() }
}

// Slim APK is the default: do not fetch 1.8GB weights during assemble.
// Run `./gradlew fetchBundledModels` or `bash scripts/fetch_models.sh` only when
// packaging a fully offline bundle.

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-service:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.glance:glance-material3:1.1.1")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.apache.commons:commons-compress:1.27.1")

    // Sherpa-ONNX Android AAR (JNI + Kotlin API). Models stay on device under filesDir.
    implementation(files("libs/sherpa-onnx-1.12.15.aar"))
    // Bundled offline Chinese/Latin OCR (no Google Play Services required).
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation("com.google.truth:truth:1.4.4")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.32.2")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.32.2")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
