plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
}

kotlin {
    sourceSets {
        androidMain.dependencies {
            implementation(project(":shared"))
            implementation(libs.ktor.client.core)
        }
    }

    android {
        namespace = "repro.android2"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
    }
}
