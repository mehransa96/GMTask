# GMTask R8 rules.
#
# Most libraries used here (Room, WorkManager, Firebase, Compose, Lottie, coroutines) ship
# consumer rules. The rules below cover what they cannot know about.

# Keep line numbers for readable crash reports, but hide original source file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# WorkManager instantiates workers reflectively by class name (stored in its database), so
# renaming them would break work scheduled by a previous app version.
-keep class * extends androidx.work.ListenableWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Google AI client SDK (Ktor + kotlinx.serialization); keep its models intact.
-keep class com.google.ai.client.generativeai.** { *; }
-dontwarn com.google.ai.client.generativeai.**
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-dontwarn org.slf4j.**
-dontwarn io.ktor.**

# Enum names are persisted (Room converters, sync documents, backups) via Enum.name/valueOf.
-keepclassmembers enum com.example.data.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Strip verbose/debug logging from release builds.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
