import java.security.MessageDigest
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.0.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
    id("org.jetbrains.compose") version "1.7.3"
}

group = "com.example"
version = (findProperty("appVersion") as String?) ?: "2.0.0"

// Domain code shared with the Android app, compiled from its sources (one copy, no drift):
// calendar, entities, recurrence, sync wire format and merge rules, backups, theme palettes.
// Only files without Android dependencies are listed; the Room annotations on the entities
// resolve to compile-time stand-ins in src/main/kotlin/androidx/room.
val sharedFromAndroid = listOf(
    "com/example/calendar/**",
    "com/example/data/TaskEntity.kt",
    "com/example/data/NoteEntity.kt",
    "com/example/data/SyncTombstone.kt",
    "com/example/data/TaskPriority.kt",
    "com/example/data/TaskRecurrence.kt",
    "com/example/data/TaskIdentity.kt",
    "com/example/data/TaskSortOrder.kt",
    "com/example/data/TaskCategory.kt",
    "com/example/data/GoogleLink.kt",
    "com/example/googlesync/**",
    "com/example/ui/designsystem/**",
    "com/example/sync/SyncModels.kt",
    "com/example/sync/AccountSwitch.kt",
    "com/example/util/RecurringTaskHelper.kt",
    "com/example/util/TaskBackupManager.kt",
    "com/example/util/Tags.kt",
    "com/example/util/NoteChecklist.kt",
    "com/example/util/NoteList.kt",
    "com/example/util/PeriodReport.kt",
    "com/example/util/ProductivityInsights.kt",
    "com/example/util/TaskActions.kt",
    "com/example/util/NoteTools.kt",
    "com/example/util/ChatMarkdown.kt",
    "com/example/util/Agenda.kt",
    "com/example/util/DailyGoal.kt",
    "com/example/util/TaskTimeInput.kt",
    "com/example/util/TodayClock.kt",
    "com/example/util/BoundedRead.kt",
    "com/example/util/ReleaseCheck.kt",
    "com/example/ui/theme/Color.kt",
    "com/example/ui/theme/StatusColors.kt",
    "com/example/ui/theme/ThemePalettes.kt",
    "com/example/ui/theme/SchemeColors.kt",
    "com/example/ui/theme/Glass.kt"
)

val sherpaOnnx = "2.0.3"
/** SHA-256 of the sherpa-onnx release jars (they come from GitHub releases, not Maven Central). */
val sherpaOnnxSha256 = mapOf(
    "sherpa-onnx-jvm-2.0.3.jar" to "ad69b6a54462ba3671782617b11d35975c8d6b7c84ae11765e3a06dd0c56c0e5",
    "sherpa-onnx-native-lib-win-x64-2.0.3.jar" to "26a9072f4a47be3a73bfbbba5f25e6e8b84b24734be651de2d480ae753ae6508",
    "sherpa-onnx-native-lib-linux-x64-2.0.3.jar" to "42330fbcfe4f771386545397ebf8a8dd2176ff913a254331226c01ad87982e17"
)

sourceSets {
    main {
        resources.srcDir("../licenses")
        kotlin {
            srcDir("../app/src/main/java")
            include(sharedFromAndroid)
            include("com/example/desktop/**")
            include("androidx/room/**")
        }
    }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
    implementation("org.xerial:sqlite-jdbc:3.46.1.3")
    implementation("org.json:json:20240303")
    // Windows DPAPI (CryptProtectData) for the encrypted token store.
    implementation("net.java.dev.jna:jna-platform:5.15.0")
    // «دستیار»: QR codes and PDF tools.
    implementation("com.google.zxing:core:3.5.4")
    implementation("org.apache.pdfbox:pdfbox:3.0.8")
    // «تایپ با گفتار»: offline speech recognition (sherpa-onnx, Apache-2.0). The Java API plus
    // the Windows x64 native libraries (sherpa-onnx-jni.dll, onnxruntime.dll), which the library
    // extracts from the jar at run time. Tests on Linux CI get the Linux build as well.
    implementation("k2fsa:sherpa-onnx-jvm:$sherpaOnnx")
    runtimeOnly("k2fsa:sherpa-onnx-native-lib-win-x64:$sherpaOnnx")
    testRuntimeOnly("k2fsa:sherpa-onnx-native-lib-linux-x64:$sherpaOnnx")

    testImplementation(kotlin("test"))
    testImplementation(compose.desktop.currentOs)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}

// Bytecode for Java 17 (the runtime jpackage bundles); builds with any JDK 17+.
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        // TooltipArea and a few Material 3 components are still marked experimental.
        optIn.add("androidx.compose.foundation.ExperimentalFoundationApi")
        optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
        optIn.add("androidx.compose.foundation.layout.ExperimentalLayoutApi")
    }
}
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }

compose.desktop {
    application {
        mainClass = "com.example.desktop.MainKt"
        jvmArgs += "-Dgmtask.version=${project.version}"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "GMTask"
            // Release builds pass -PappVersion from the tag (MSI needs a plain MAJOR.MINOR.BUILD).
            packageVersion = project.version.toString()
            description = "GMTask — Persian task manager"
            vendor = "Mehran Sabzali"
            // Modules the JRE image needs (JDBC for SQLite, HTTP client for sync).
            // The whole JDK runtime: avoids a class missing at runtime on users' PCs (sqlite-jdbc,
            // TLS, AWT tray) at the cost of a larger installer.
            includeAllModules = true
            windows {
                menuGroup = "GMTask"
                shortcut = true
                dirChooser = true
                perUserInstall = true
                // Stable id so later versions upgrade the installed one.
                upgradeUuid = "6f3c2a3e-9d4b-4d8e-9d2a-1f7b0c5e8a41"
            }
        }
    }
}

// Agents/sandboxes without access to Google's Maven repository can still run the non-UI tests:
// ./gradlew -p desktop test -PnoGoogleMaven (UI and packaging need the full classpath, as in CI).
if (project.hasProperty("noGoogleMaven")) {
    tasks.withType<Test>().configureEach { systemProperty("gmtask.noGoogleMaven", "true") }
    configurations.named("testRuntimeClasspath") {
        exclude(group = "androidx.annotation")
        exclude(group = "androidx.collection")
        exclude(group = "androidx.lifecycle")
        exclude(group = "androidx.arch.core")
    }
}

// Refuses a sherpa-onnx jar whose checksum differs from the one recorded above.
val verifySherpaOnnx by tasks.registering {
    val jars = configurations.named("testRuntimeClasspath").map { c ->
        c.incoming.artifactView {
            componentFilter { it is ModuleComponentIdentifier && it.group == "k2fsa" }
        }.files
    }
    inputs.files(jars)
    doLast {
        jars.get().forEach { f ->
            val want = sherpaOnnxSha256[f.name] ?: throw GradleException("Unexpected sherpa-onnx artifact ${f.name}")
            val got = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
            if (got != want) throw GradleException("Checksum mismatch for ${f.name}: $got")
        }
    }
}
tasks.named("compileKotlin") { dependsOn(verifySherpaOnnx) }
