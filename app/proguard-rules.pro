# Keep ViewModel constructors instantiated via reflection by viewModel()
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}

# Retrofit & OkHttp
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn javax.annotation.**
-dontwarn kotlin.Unit
-dontwarn retrofit2.KotlinExtensions
-dontwarn retrofit2.KotlinExtensions$*
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.rainclass.pro.**$$serializer { *; }
-keepclassmembers class com.rainclass.pro.** {
    *** Companion;
}
-keepclasseswithmembers class com.rainclass.pro.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room & EncryptedSharedPreferences (Tink ships its own consumer ProGuard rules)
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn com.google.api.client.**
-dontwarn org.joda.time.**

# Preserve WebView @JavascriptInterface methods used by HeadlessHistorySlideCollector
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface

# Preserve Compose source metadata minimal & safe
-dontwarn kotlinx.coroutines.**
