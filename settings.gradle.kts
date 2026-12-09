@file:Suppress("UnstableApiUsage")

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "kids-multiplication"

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.PREFER_SETTINGS

    repositories {
        maven("https://repo.arial.su/releases")
        maven("https://repo.arial.su/snapshots")
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

pluginManagement {
    includeBuild("build-logic")

    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}

project("core")
project("app")

/**
 * Function for including main subprojects.
 *
 * @param moduleName Name of subproject without project prefix.
 *
 * @return The final name of the subproject includes the project prefix.
 */
fun project(moduleName: String): String {
    return "${rootProject.name}-$moduleName".also { name -> include(name) }
}
