plugins { id("kmp.library") }
kotlin {
    jvm()
    androidLibrary { namespace = "com.example.apptemplate.domain.settings"; compileSdk = 36; minSdk = 26 }
    sourceSets.commonMain.dependencies { implementation(libs.koin.core) }
}
