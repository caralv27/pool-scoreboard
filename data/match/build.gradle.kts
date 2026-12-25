plugins { id("kmp.library"); alias(libs.plugins.kotlinSerialization) }
kotlin {
    jvm()
    androidLibrary {
        namespace = "com.example.apptemplate.data.match"; compileSdk = 36; minSdk = 26
        withDeviceTestBuilder { sourceSetTreeName = "test" }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets.commonMain.dependencies {
        api(project(":domain:match"))
        implementation(project(":core:database"))
        implementation(libs.kotlinx.serialization.json)
        implementation(libs.koin.core)
    }
    sourceSets.getByName("androidDeviceTest").dependencies { implementation(libs.androidx.test.runner) }
}
