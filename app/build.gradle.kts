import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.serialization)
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.acp.snakemath"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.acp.snakemath"
        minSdk = 23
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("int", "START_COINS", "0")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        create("pacing") {
            initWith(getByName("release"))
            applicationIdSuffix = ".pacing"
            signingConfig = signingConfigs.getByName("debug")
            isDebuggable = false
            matchingFallbacks += "release"
            // Only a test APK can start with coins, and only when asked: -PsmTestCoins=3000.
            buildConfigField("int", "START_COINS", providers.gradleProperty("smTestCoins").getOrElse("0"))
        }
    }
    sourceSets.getByName("pacing").kotlin.directories += "src/debug/java/com/acp/snakemath/core/ui/drawing"
    if (providers.gradleProperty("smPacing").orNull == "true") {
        testBuildType = "pacing"
    }
}

dependencies {
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.coroutines.android)
    testImplementation(libs.coroutines.test)
    implementation(libs.lifecycle.runtime.compose)
    testImplementation(libs.junit)
    implementation(libs.datastore.preferences)
    implementation(libs.navigation.compose)
    implementation(libs.serialization.json)
    androidTestImplementation(libs.navigation.testing)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.tooling.preview)
    implementation(libs.activity.compose)
    debugImplementation(libs.compose.tooling)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}
