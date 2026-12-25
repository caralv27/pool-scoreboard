plugins { id("kmp.library"); alias(libs.plugins.kotlinSerialization) }
kotlin {
    androidLibrary { namespace = "com.example.apptemplate.core.navigation"; compileSdk = 36; minSdk = 26 }
    sourceSets.commonMain.dependencies { implementation(libs.kotlinx.serialization.json) }
}
