plugins { id("kmp.library"); alias(libs.plugins.kotlinSerialization) }
kotlin {
    jvm()
    androidLibrary { namespace = "com.example.apptemplate.core.network"; compileSdk = 36; minSdk = 26 }
    sourceSets {
        commonMain.dependencies {
            api(project(":core:common"))
            implementation(libs.koin.core)
            api(libs.ktor.client.core)
            implementation(libs.ktor.content.negotiation)
            implementation(libs.ktor.serialization.json)
            api(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies { implementation(libs.ktor.client.mock) }
    }
}
