plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.benyi.subtrace"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.benyi.subtrace"
        minSdk = 26
        targetSdk = 34
        versionCode = 10
        versionName = "2.5.1"
    }

    // 稳定签名：debug 与 release 共用工程内固定密钥库，
    // 保证每次构建及本地编译签名一致，可覆盖升级（避免 debug key 不稳定导致安装失败）
    signingConfigs {
        create("subtrace") {
            storeFile = file("../keystore/subtrace.keystore")
            storePassword = "subtrace2026"
            keyAlias = "subtrace"
            keyPassword = "subtrace2026"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("subtrace")
        }
        release {
            signingConfig = signingConfigs.getByName("subtrace")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // KMP 库的非 JVM 元数据在 POM 回退解析下会重复，运行时不需要
            excludes += "nonJvmMain/**"
            excludes += "commonMain/**"
            excludes += "nativeMain/**"
            excludes += "META-INF/kotlin-project-structure-metadata.json"
        }
    }

    lint {
        // release 前的 lintVital 在本机 build-tools 37 上有版本解析问题，且对个人项目无增量价值
        checkReleaseBuilds = false
    }
}

// POM 回退解析下 KMP 变体可能混入旧版 ktx 造成重复类，统一对齐版本
configurations.configureEach {
    resolutionStrategy {
        force("androidx.collection:collection-ktx:1.4.0")
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
}
