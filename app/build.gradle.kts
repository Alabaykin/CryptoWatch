import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val localApiKey = providers.fileContents(rootProject.layout.projectDirectory.file("local.properties"))
    .asText.map { text ->
        Properties().apply { load(text.reader()) }.getProperty("COINDESK_API_KEY", "")
    }.orElse("")
val coinDeskApiKey = providers.environmentVariable("COINDESK_API_KEY").orElse(localApiKey)

android {
    namespace = "com.example.cryptowatch"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.cryptowatch"
        minSdk = 28
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        val apiKey = coinDeskApiKey.get().trim().replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "COINDESK_API_KEY", "\"$apiKey\"")
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
