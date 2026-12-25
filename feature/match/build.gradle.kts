plugins { id("kmp.feature") }
kotlin {
    androidLibrary {
        namespace = "com.example.apptemplate.feature.match"; compileSdk = 36; minSdk = 26
        withHostTestBuilder { sourceSetTreeName = "test" }
    }
    sourceSets.commonMain.dependencies { implementation(project(":domain:match")) }
}
