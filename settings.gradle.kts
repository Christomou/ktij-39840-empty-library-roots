rootProject.name = "ktij-39840-repro"

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

// Kotlin Multiplatform with an AGP-KMP android target.
include(":shared")
include(":android0", ":android1", ":android2", ":android3")

// Plain Kotlin JVM.
include(":server0", ":server1", ":server2", ":server3", ":server4", ":server5")

// The com.android.application modules. Whether this one line is present is the
// entire difference between the `main` and `repro` branches; the app0/ and
// app1/ directories themselves are identical on both. See README.md.
include(":app0", ":app1")
