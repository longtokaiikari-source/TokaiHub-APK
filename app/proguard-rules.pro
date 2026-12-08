-optimizationpasses 5
-dontusemixedcaseclassnames
-dontskipnonpubliclibraryclasses
-verbose

# keep OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# keep Gson
-keep class com.google.gson.** { *; }
-keepattributes Signature
-keepattributes *Annotation*

# keep coroutines
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# keep Android SQLite
-keep class android.database.sqlite.** { *; }

# obfuscate app classes aggressively
-keep class com.longtokaiikari.tokaihub.MainActivity {
    public *;
}
-renamesourcefileattribute SourceFile
-keepattributes SourceFile,LineNumberTable
