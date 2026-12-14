# Rosary Guide release rules (R8 full mode, minify + shrinkResources).
# Most libraries ship their own consumer rules (Firebase Auth/Firestore/App Check, Hilt, WorkManager,
# Lottie, kotlinx.serialization, Compose). The rules below cover the gaps and the app's own needs.

# --- Logging: strip android.util.Log calls from release (no debug logging in release builds).
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static boolean isLoggable(java.lang.String, int);
}

# --- Crash reports: keep line numbers, hide source file names (mapping.txt de-obfuscates).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# --- Credential Manager + Sign in with Google: the Play Services provider is loaded by reflection.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# --- Firebase: Firestore is used with Map<String, Any> only (no POJO mapping), so no model keeps.
# Keep annotation/signature metadata the SDKs read reflectively.
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod
-keep class com.google.firebase.appcheck.** { *; }

# --- kotlinx.serialization: the library's bundled rules handle @Serializable classes; keep the
# generated serializers of the app's own classes as a belt-and-braces guard.
-keepclassmembers @kotlinx.serialization.Serializable class app.rosaryguide.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class app.rosaryguide.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepnames class app.rosaryguide.**$$serializer

# --- Lottie: animations load from res/raw by id; the library's own rules cover its parsers.
-dontwarn com.airbnb.lottie.**

# --- Enums looked up by name (storage wire values use explicit fields, this is a safety net).
-keepclassmembers enum app.rosaryguide.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
