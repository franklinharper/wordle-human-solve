pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}
dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}
rootProject.name = "wordle"

// The house detekt rules (vps-kotlin-template standard): a plugin
// module every adopting project carries, wired via detektPlugins.
include("detekt-rules")
