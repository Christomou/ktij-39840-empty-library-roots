plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "repro.app0"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "repro.app0"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":android0"))

    // The same coordinate the KMP and JVM modules resolve, so the
    // application module takes part in defining that library too.
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.server.core)
}
