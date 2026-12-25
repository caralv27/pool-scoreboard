rootProject.name = "AppTemplate"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    includeBuild("build-logic")
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositories { google(); mavenCentral() }
}

include(":composeApp", ":shared")
include(":core:network", ":core:navigation", ":core:designsystem")
include(":feature:auth", ":feature:settings")
include(":core:common", ":domain:home", ":data:home", ":feature:home")
include(":domain:account", ":data:account", ":feature:account", ":domain:settings", ":data:settings")
include(":core:database", ":domain:match")
include(":data:match", ":feature:match")
