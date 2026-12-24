# Add project specific ProGuard rules here.
# Keep Firestore and serialization model classes annotated with @Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName *;
    @com.google.firebase.firestore.ServerTimestamp *;
    @com.google.firebase.firestore.DocumentId *;
}

# Keep DesiRide Firestore data models
-keep class com.example.data.model.** { *; }
-keep class com.example.data.repository.** { *; }

# Keep Moshi generated adapters
-keepclasseswithmembers class * {
    @com.squareup.moshi.* <fields>;
}

# Strip verbose debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Keep Credential Manager, Google ID, Google Identity Sign-In & Firebase Auth in release builds
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class com.google.android.gms.auth.api.identity.** { *; }
-keep class com.google.android.gms.auth.api.signin.** { *; }
-keep class com.google.firebase.auth.** { *; }

# Preserve line numbers for crash diagnostics while hiding source filenames
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
