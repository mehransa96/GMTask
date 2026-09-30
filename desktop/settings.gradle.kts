// Standalone build for the Windows/desktop app, so it never affects the Android build.
// Build with the repository's wrapper: ./gradlew -p desktop run | test | packageMsi
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
}
rootProject.name = "gmtask-desktop"
