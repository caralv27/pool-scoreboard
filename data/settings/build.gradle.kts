plugins { id("kmp.library") }
kotlin {
    jvm()
    androidLibrary { namespace = "com.example.apptemplate.data.settings"; compileSdk = 36; minSdk = 26 }
    sourceSets.commonMain.dependencies {
        implementation(project(":domain:settings"))
        implementation(libs.koin.core)
    }
}
