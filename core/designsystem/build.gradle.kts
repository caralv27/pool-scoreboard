plugins { id("kmp.ui.library") }
kotlin {
    androidLibrary {
        namespace = "com.example.apptemplate.core.designsystem"; compileSdk = 36; minSdk = 26
        androidResources.enable = true
    }
    sourceSets.commonMain.dependencies { api(libs.compose.components.resources) }
}
compose.resources {
    publicResClass = true
    packageOfResClass = "com.example.apptemplate.design.resources"
    generateResClass = always
}
