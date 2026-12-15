-keepattributes *Annotation*,Signature,InnerClasses
-dontwarn androidx.webkit.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.mozilla.geckoview.**

# Keep WebView JS bridge methods and WebViewAssetLoader
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class androidx.webkit.WebViewAssetLoader** { *; }

# Keep AndroidX Biometric classes
-keep class androidx.biometric.** { *; }

# Room entities, DAOs, and database constructors
-keep class com.akash.desktopbrowser.data.*Entity { *; }
-keep class com.akash.desktopbrowser.data.*Dao { *; }
-keep class com.akash.desktopbrowser.data.BrowserDatabase* { *; }

# WorkManager workers
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Strip verbose and debug logging in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
