plugins { id("kmp.feature") }
kotlin {
    androidLibrary {
        namespace = "com.example.apptemplate.feature.account"; compileSdk = 36; minSdk = 26
    }
    sourceSets.commonMain.dependencies { implementation(project(":domain:account")) }
}
