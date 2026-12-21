pluginManagement {
    includeBuild("build-logic")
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
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "chalkmate"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

// Module list and allowed dependencies: docs/architecture.md#modules
include(":app")

include(":core:model")
include(":core:domain")
include(":core:data")
include(":core:network")
include(":core:ink")
include(":core:recognition")
include(":core:ai")
include(":core:designsystem")
include(":core:ui")
include(":core:testing")

include(":feature:home")
include(":feature:board")
include(":feature:autopilot")
include(":feature:present")
include(":feature:share")
include(":feature:settings")

// Checks, not app code
include(":architecture-tests")
include(":baselineprofile")
include(":contracts")
include(":benchmarks")
include(":e2e")

check(JavaVersion.current().isCompatibleWith(JavaVersion.VERSION_17)) {
    """
    Chalkmate requires JDK 17+ but it is currently using JDK ${JavaVersion.current()}.
    Java Home: [${System.getProperty("java.home")}]
    https://developer.android.com/build/jdks#jdk-config-in-studio
    """.trimIndent()
}
