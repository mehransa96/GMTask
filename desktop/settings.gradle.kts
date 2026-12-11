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
        // «تایپ با گفتار»: sherpa-onnx publishes its Java API and native libraries only as
        // GitHub release assets. Only the "k2fsa" group resolves here; build.gradle.kts checks
        // each jar's SHA-256 before compiling.
        exclusiveContent {
            forRepository {
                ivy {
                    name = "sherpaOnnxReleases"
                    url = uri("https://github.com/k2-fsa/sherpa-onnx/releases/download/")
                    patternLayout { artifact("v[revision]/[module]-[revision].[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeGroup("k2fsa") }
        }
    }
}
rootProject.name = "gmtask-desktop"
