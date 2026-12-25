plugins { id("kmp.library"); alias(libs.plugins.kotlinSerialization) }
kotlin {
    jvm()
    androidLibrary { namespace = "com.example.apptemplate.data.home"; compileSdk = 36; minSdk = 26 }
    sourceSets {
        commonMain.dependencies {
            implementation(project(":domain:home"))
            implementation(project(":core:network"))
            implementation(libs.koin.core)
        }
        commonTest.dependencies { implementation(libs.ktor.client.mock) }
        jvmTest.dependencies {
            implementation(project(":data:account"))
            implementation(project(":domain:account"))
            implementation(libs.ktor.client.okhttp)
        }
    }
}
tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    val liveApi = providers.environmentVariable("LIVE_API_URL").orElse("")
    inputs.property("liveApiUrl", liveApi)
    inputs.property("liveMailLog", providers.environmentVariable("LIVE_MAIL_LOG").orElse(""))
    outputs.upToDateWhen { liveApi.get().isEmpty() }
    outputs.doNotCacheIf("Live API tests depend on external fixture state") { liveApi.get().isNotEmpty() }
}
