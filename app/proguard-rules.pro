# for a future shrinking build (minify is off today)
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }
-keep class rikka.shizuku.** { *; }
-keep class app.capri.mobile.**Activity { *; }
