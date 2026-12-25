import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

class KmpLibraryPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.multiplatform")
            pluginManager.apply("com.android.kotlin.multiplatform.library")

            val libs = extensions
                .getByType(VersionCatalogsExtension::class.java)
                .named("libs")

            val kotlin = extensions.getByType(KotlinMultiplatformExtension::class.java)
            kotlin.apply {
                iosArm64()
                iosSimulatorArm64()

                sourceSets.apply {
                    commonMain.dependencies {
                        implementation(libs.findLibrary("coroutines-core").get())
                    }
                    commonTest.dependencies {
                        implementation(libs.findLibrary("kotlin.test").get())
                        implementation(libs.findLibrary("coroutines.test").get())
                    }
                }
            }
        }
    }
}
