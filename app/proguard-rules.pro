# Keep line numbers for clearer crash stack traces
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,JavascriptInterface

# WebView JavaScript bridge used by FrameByFrameVideoExporter (window.PerisaiVideo)
-keep class com.example.engine.PerisaiVideoJsBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Room entities and database generated implementations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }

# Keep enum values used for DataStore/UI serialization
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Suppress harmless warnings from optional OkHttp / Conscrypt / OpenJSSE dependencies
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**
