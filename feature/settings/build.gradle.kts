plugins { id("kmp.feature") }
kotlin {
    androidLibrary {
        namespace = "com.example.apptemplate.feature.settings"; compileSdk = 36; minSdk = 26
    }
    sourceSets.commonMain.dependencies {
        implementation(project(":domain:account"))
        implementation(project(":domain:settings"))
    }
}
