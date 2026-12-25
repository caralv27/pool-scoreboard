plugins { id("kmp.library") }
kotlin {
    jvm()
    androidLibrary { namespace = "com.example.apptemplate.domain.match"; compileSdk = 36; minSdk = 26 }
}
