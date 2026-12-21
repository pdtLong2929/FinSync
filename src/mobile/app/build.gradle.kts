plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val authBaseUrl = providers.gradleProperty("finsync.authBaseUrl").orNull
val releaseQa = providers.gradleProperty("finsync.releaseQa").orNull == "true"
val releaseQaTlsRes = providers.gradleProperty("finsync.releaseQaTlsRes").orNull
require(releaseQaTlsRes == null || releaseQa) { "Local CA resources are only allowed for release QA." }
fun quoted(value: String) = "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

android {
    // The opt-in JVM HTTP test uses android.util.Log without an Android runtime.
    testOptions.unitTests.isReturnDefaultValues = providers.environmentVariable("FINSYNC_TEST_PORT").isPresent
    namespace = "com.finsync"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.finsync"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildFeatures { compose = true; buildConfig = true }
    if (releaseQaTlsRes != null) {
        sourceSets.getByName("release").apply {
            res.srcDir(file("$releaseQaTlsRes/res"))
            manifest.srcFile(file("$releaseQaTlsRes/AndroidManifest.xml"))
        }
    }
    buildTypes {
        // Match the demo Docker API when launched directly from Android Studio.
        debug { buildConfigField("String", "AUTH_BASE_URL", quoted(authBaseUrl ?: "http://10.0.2.2:8080")) }
        release {
            val releaseUrl = providers.gradleProperty("finsync.releaseAuthBaseUrl").orNull ?: authBaseUrl
            require(releaseUrl.isNullOrBlank() || releaseUrl.startsWith("https://")) {
                "Release authentication requires an HTTPS backend URL."
            }
            buildConfigField("String", "AUTH_BASE_URL", quoted(releaseUrl ?: ""))
            if (releaseQa) {
                applicationIdSuffix = ".releaseqa"
                signingConfig = signingConfigs.getByName("debug")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.retrofit)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(libs.junit)
    testImplementation("org.json:json:20250517")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
