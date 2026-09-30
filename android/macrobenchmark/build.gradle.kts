plugins {
    alias(libs.plugins.android.test)
}

android {
    namespace = "mx.tec.a01739511.aprendizajevial.macrobenchmark"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 28
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // The workspace has an emulator only. Keep diagnostics runnable here;
        // final decisions still require the physical device matrix.
        testInstrumentationRunnerArguments["androidx.benchmark.suppressErrors"] =
            "EMULATOR"
    }

    buildTypes {
        create("benchmark") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.test.ext.junit.macrobenchmark)
    implementation(libs.androidx.test.rules.macrobenchmark)
    implementation(libs.androidx.test.uiautomator)
}
