plugins { id("kmp.feature"); alias(libs.plugins.kotlinSerialization) }

val apiBaseUrl = providers.gradleProperty("API_BASE_URL").get()
val appUrlScheme = providers.gradleProperty("APP_URL_SCHEME").get()
require(apiBaseUrl.matches(Regex("https?://[A-Za-z0-9.\\-\\[\\]:]+"))) { "API_BASE_URL must be an HTTP(S) origin without a trailing slash or path" }
require(appUrlScheme.matches(Regex("[a-z][a-z0-9+.-]*"))) { "APP_URL_SCHEME must be a URL scheme" }
val generateConfig by tasks.registering {
    inputs.property("apiBaseUrl", apiBaseUrl)
    inputs.property("appUrlScheme", appUrlScheme)
    val output = layout.buildDirectory.dir("generated/config/commonMain")
    outputs.dir(output)
    doLast {
        output.get().file("com/example/apptemplate/TemplateConfig.kt").asFile.apply {
            parentFile.mkdirs()
            writeText("package com.example.apptemplate\nobject TemplateConfig { const val apiBaseUrl = \"$apiBaseUrl\"; const val appUrlScheme = \"$appUrlScheme\" }\n")
        }
    }
}
tasks.matching { it.name.contains("Release") }.configureEach {
    doFirst { require(apiBaseUrl.startsWith("https://")) { "Release builds require HTTPS" } }
}
kotlin {
    androidLibrary {
        namespace = "com.example.apptemplate.shared"; compileSdk = 36; minSdk = 26
        withHostTestBuilder { sourceSetTreeName = "test" }
    }
    targets.withType<org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget>().configureEach {
        binaries.framework { baseName = "AppTemplate"; isStatic = true; binaryOption("bundleId", "com.example.apptemplate.shared") }
    }
    sourceSets {
        commonMain {
            kotlin.srcDir(generateConfig)
            dependencies {
                implementation(project(":domain:account"))
                implementation(project(":core:database"))
                implementation(project(":data:account"))
                implementation(project(":domain:settings"))
                implementation(project(":data:settings"))
                implementation(project(":feature:account"))
                implementation(project(":core:network"))
                implementation(project(":core:navigation"))
                implementation(project(":feature:auth"))
                implementation(project(":feature:settings"))
                implementation(project(":domain:home"))
                implementation(project(":data:home"))
                implementation(project(":feature:home"))
                implementation(libs.navigation.compose)
                implementation(libs.androidx.lifecycle.runtimeCompose)
            }
        }
        androidMain.dependencies { implementation(libs.koin.android); implementation(libs.ktor.client.okhttp) }
        iosMain.dependencies { implementation(libs.ktor.client.darwin) }
    }
}
