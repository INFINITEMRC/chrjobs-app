# CHR Jobs — R8 / ProGuard (release)

# Keep JS bridge methods used from WebView
-keepclassmembers class com.chrjobs.jobs.AdBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.chrjobs.jobs.AdBridge { *; }
-keep class com.chrjobs.jobs.MainActivity { *; }
-keep class com.chrjobs.jobs.AdConfig { *; }

# WebView / Chromium glue
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# AdMob / GMA
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.ads.** { *; }
-dontwarn com.google.android.gms.**

# AndroidX / Kotlin
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile
