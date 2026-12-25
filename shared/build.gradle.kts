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

// Framework linking does not prove that Compose resources reached the app bundle.
// Run even when Android Studio has already built the Kotlin framework.
val iosComposeResourcesDirectory = providers.environmentVariable("BUILT_PRODUCTS_DIR")
    .zip(providers.environmentVariable("UNLOCALIZED_RESOURCES_FOLDER_PATH")) { products, bundle ->
        file("$products/$bundle/compose-resources")
    }
tasks.register("verifyIosComposeResources") {
    group = "verification"
    description = "Copies and verifies Compose strings in the Xcode app bundle, including IDE-managed builds."
    dependsOn("syncComposeResourcesForIos")
    inputs.dir(iosComposeResourcesDirectory)
    doLast {
        val resources = iosComposeResourcesDirectory.get()
            .resolve("composeResources/com.example.apptemplate.design.resources")
        listOf("values", "values-es").forEach { qualifier ->
            listOf("strings", "match_strings").forEach { resource ->
                val path = resources.resolve("$qualifier/$resource.commonMain.cvr")
                check(path.isFile && path.length() > 0) { "Missing iOS Compose strings in app bundle: $path" }
            }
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
                implementation(project(":data:match"))
                implementation(project(":feature:match"))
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
