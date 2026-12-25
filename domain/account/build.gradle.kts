plugins { id("kmp.library") }
kotlin {
    jvm()
    androidLibrary { namespace = "com.example.apptemplate.domain.account"; compileSdk = 36; minSdk = 26 }
    sourceSets.commonMain.dependencies {
        api(project(":core:common"))
        implementation(libs.koin.core)
    }
}
