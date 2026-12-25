import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

class KmpUiLibraryPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("kmp.library")
            pluginManager.apply("org.jetbrains.compose")
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

            val libs = extensions
                .getByType(VersionCatalogsExtension::class.java)
                .named("libs")

            val kotlin = extensions.getByType(KotlinMultiplatformExtension::class.java)
            kotlin.apply {
                sourceSets.apply {
                    commonMain.dependencies {
                        implementation(libs.findLibrary("compose.runtime").get())
                        implementation(libs.findLibrary("compose.foundation").get())
                        implementation(libs.findLibrary("compose.material3").get())
                        implementation(libs.findLibrary("compose.uiToolingPreview").get())
                        implementation(libs.findLibrary("koin.core").get())
                    }
                    androidMain.dependencies {
                        implementation(libs.findLibrary("compose.uiTooling").get())
                    }
                }
            }
        }
    }
}
