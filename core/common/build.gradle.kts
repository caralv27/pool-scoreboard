plugins { id("kmp.library") }
kotlin {
    jvm()
    androidLibrary { namespace = "com.example.apptemplate.core.common"; compileSdk = 36; minSdk = 26 }
}
