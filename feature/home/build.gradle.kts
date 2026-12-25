plugins { id("kmp.feature") }
kotlin {
    androidLibrary {
        namespace = "com.example.apptemplate.feature.home"; compileSdk = 36; minSdk = 26
        withHostTestBuilder { sourceSetTreeName = "test" }
    }
    sourceSets.commonMain.dependencies { implementation(project(":domain:home")) }
}
