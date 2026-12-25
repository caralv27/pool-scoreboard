plugins {
    `kotlin-dsl`
}

repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
}

dependencies {
    implementation(libs.kotlin.gradlePlugin)
    implementation(libs.android.gradlePlugin)
    implementation(libs.compose.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("kmpLibrary") {
            id = "kmp.library"
            implementationClass = "KmpLibraryPlugin"
        }
        register("kmpFeature") {
            id = "kmp.feature"
            implementationClass = "KmpFeaturePlugin"
        }
        register("kmpUiLibrary") {
            id = "kmp.ui.library"
            implementationClass = "KmpUiLibraryPlugin"
        }
    }
}
