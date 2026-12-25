import java.util.zip.ZipFile

plugins { alias(libs.plugins.androidApplication); alias(libs.plugins.composeCompiler) }
android {
    namespace = "com.example.apptemplate"
    compileSdk = 36
    defaultConfig {
        applicationId = providers.gradleProperty("APPLICATION_ID").get()
        minSdk = 26
        targetSdk = 36
        versionCode = providers.gradleProperty("APP_VERSION_CODE").get().toInt()
        versionName = providers.gradleProperty("APP_VERSION_NAME").get()
        manifestPlaceholders["appLinkHost"] = providers.gradleProperty("APP_LINK_HOST").get()
        manifestPlaceholders["appUrlScheme"] = providers.gradleProperty("APP_URL_SCHEME").get()
        manifestPlaceholders["appName"] = providers.gradleProperty("APP_NAME").get()
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_11; targetCompatibility = JavaVersion.VERSION_11 }
    buildFeatures { compose = true }
}
tasks.matching { it.name.contains("Release") }.configureEach {
    doFirst { require(providers.gradleProperty("API_BASE_URL").get().startsWith("https://")) { "Release builds require HTTPS" } }
}
dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.android)
}

// Compilation alone does not verify Compose resources are included in the Android artifact.
val verifyDebugComposeResources by tasks.registering {
    group = "verification"
    description = "Verifies default and Spanish Compose strings are packaged in the debug APK."
    dependsOn("assembleDebug")
    val apkDirectory = layout.buildDirectory.dir("outputs/apk/debug")
    inputs.dir(apkDirectory)
    doLast {
        val apk = apkDirectory.get().asFile.listFiles().orEmpty().single { it.extension == "apk" }
        ZipFile(apk).use { archive ->
            listOf("values", "values-es").forEach { qualifier ->
                listOf("strings", "match_strings").forEach { resource ->
                    val path = "assets/composeResources/com.example.apptemplate.design.resources/$qualifier/$resource.commonMain.cvr"
                    check(archive.getEntry(path)?.size?.let { it > 0 } == true) {
                        "Missing Compose string resources in ${apk.name}: $path"
                    }
                }
            }
        }
    }
}
tasks.named("check") { dependsOn(verifyDebugComposeResources) }
