# Add project specific ProGuard / R8 rules here.

# =========================================================
# DesiRide App Models, Repositories & @Keep
# =========================================================
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName *;
    @com.google.firebase.firestore.ServerTimestamp *;
    @com.google.firebase.firestore.DocumentId *;
}
-keep class com.example.data.model.** { *; }
-keep class com.example.data.repository.** { *; }
-keep class com.example.util.AppUpdateInfo { *; }

# =========================================================
# Kotlin Coroutines
# =========================================================
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}
-dontwarn kotlinx.coroutines.debug.**
-dontwarn kotlinx.atomicfu.**

# =========================================================
# Moshi & Codegen Serialization
# =========================================================
-keepclasseswithmembers class * {
    @com.squareup.moshi.* <fields>;
}
-keep class kotlin.Metadata { *; }
-keepclassmembers class * extends com.squareup.moshi.JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
    public <init>(com.squareup.moshi.Moshi, java.lang.reflect.Type[]);
}
-keepclassmembers @com.squareup.moshi.JsonClass class * {
    <fields>;
    <methods>;
}
-dontwarn com.squareup.moshi.**

# =========================================================
# Retrofit & OkHttp / Okio
# =========================================================
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepattributes AnnotationDefault
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn javax.annotation.**
-dontwarn kotlin.Unit
-dontwarn retrofit2.KotlinExtensions
-dontwarn retrofit2.KotlinExtensions$*
-if interface * { @retrofit2.http.* <methods>; }
-keep,allowobfuscation interface <1>
-if interface * { @retrofit2.http.* <methods>; }
-keep,allowobfuscation interface * extends <1>
-keepclassmembers class okhttp3.internal.publicsuffix.PublicSuffixDatabase {
    private static volatile java.util.concurrent.atomic.AtomicBoolean listRead;
}
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.net.ssl.**

# =========================================================
# Room Database
# =========================================================
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
}
-keep @androidx.room.Entity class * { *; }
-keep class androidx.room.** { *; }
-dontwarn androidx.room.paging.**

# =========================================================
# Firebase (Firestore, Auth, Messaging, Analytics, App Check, AI Logic, GeoFire)
# =========================================================
-keep class com.google.firebase.auth.** { *; }
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.messaging.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-keep class com.google.firebase.ai.** { *; }
-keep class com.firebase.geofire.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# =========================================================
# Credential Manager, Google ID & Google Identity Sign-In
# =========================================================
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class com.google.android.gms.auth.api.identity.** { *; }
-keep class com.google.android.gms.auth.api.signin.** { *; }
-keep class com.google.android.gms.location.** { *; }

# =========================================================
# OSMDroid Maps & ZXing QR
# =========================================================
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# =========================================================
# Release Diagnostics & Log Stripping
# =========================================================
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
