pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Margin"

include(":app")
include(":core:model")
include(":core:data")
include(":core:theme")
include(":core:ui")
include(":feature:notes")
include(":feature:calendar")
include(":feature:dashboard")
include(":feature:settings")
include(":extraction")
include(":extraction-mlkit")
include(":widget")
