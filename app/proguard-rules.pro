# Jembatan JavaScript harus tetap utuh agar game bisa memanggil fungsi native.
-keepclassmembers class com.feynjf.daxia.GameBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.feynjf.daxia.GameBridge { *; }
