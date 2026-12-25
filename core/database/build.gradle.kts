plugins { id("kmp.library") }
kotlin {
    jvm()
    androidLibrary {
        namespace = "com.example.apptemplate.core.database"; compileSdk = 36; minSdk = 26
        withDeviceTestBuilder { sourceSetTreeName = "test" }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets.commonMain.dependencies {
        api(libs.powersync.core)
        implementation(libs.koin.core)
    }
    sourceSets.commonTest.dependencies { implementation(libs.koin.core) }
    sourceSets.getByName("androidDeviceTest").dependencies { implementation(libs.androidx.test.runner) }
}
