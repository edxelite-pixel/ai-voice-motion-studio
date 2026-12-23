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

rootProject.name = "AI-Voice-Motion-Studio"
include(":app", ":android-onnx-smoke")
project(":android-onnx-smoke").projectDir = file("research/android-onnx-smoke-app")
