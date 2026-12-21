pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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

rootProject.name = "TIMEFLOW"

include(":app")
include(":domain")
include(":data")

include(":core:common")
include(":core:database")
include(":core:datastore")
include(":core:notifications")
include(":core:alarm")
include(":core:sync")
include(":core:design")
include(":core:navigation")

include(":feature:dashboard")
include(":feature:timetable")
include(":feature:alarms")
include(":feature:reminders")
include(":feature:tasks")
include(":feature:focus")
include(":feature:habits")
include(":feature:analytics")
include(":feature:notes")
include(":feature:search")
include(":feature:templates")
include(":feature:settings")
