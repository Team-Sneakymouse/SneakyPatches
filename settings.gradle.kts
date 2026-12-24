pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}

rootProject.name = "SneakyPatches"

// Each included project is an independent patch bundled into the root JAR.
include(":early-item-merge-cancellation")
project(":early-item-merge-cancellation").projectDir = file("patches/early-item-merge-cancellation")
include(":resource-pack-reconciliation")
project(":resource-pack-reconciliation").projectDir = file("patches/resource-pack-reconciliation")
include(":tracking-range-categories")
project(":tracking-range-categories").projectDir = file("patches/tracking-range-categories")
include(":tracker-pair-recheck")
project(":tracker-pair-recheck").projectDir = file("patches/tracker-pair-recheck")
include(":idle-send-skip")
project(":idle-send-skip").projectDir = file("patches/idle-send-skip")
include(":range-sized-lookup")
project(":range-sized-lookup").projectDir = file("patches/range-sized-lookup")
include(":world-change-riders")
project(":world-change-riders").projectDir = file("patches/world-change-riders")
