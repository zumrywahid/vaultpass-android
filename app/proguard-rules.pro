# VaultPass ProGuard/R8 Rules
# Security-focused obfuscation for a password manager

# Keep line numbers for crash reporting but hide source file names
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# --- Kotlin Serialization ---
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep serializable DTOs
-keep,includedescriptorclasses class com.vaultpass.android.data.remote.dto.**$$serializer { *; }
-keepclassmembers class com.vaultpass.android.data.remote.dto.** {
    *** Companion;
}
-keepclasseswithmembers class com.vaultpass.android.data.remote.dto.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep sync payloads
-keep,includedescriptorclasses class com.vaultpass.android.data.remote.sync.**$$serializer { *; }
-keepclassmembers class com.vaultpass.android.data.remote.sync.** {
    *** Companion;
}
-keepclasseswithmembers class com.vaultpass.android.data.remote.sync.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# --- Room ---
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# --- Retrofit ---
-keepattributes Signature, Exceptions
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn javax.annotation.**
-dontwarn kotlin.Unit
-dontwarn retrofit2.KotlinExtensions
-dontwarn retrofit2.KotlinExtensions$*

# --- OkHttp ---
-dontwarn okhttp3.**
-dontwarn okio.**

# --- Bouncy Castle (Argon2id) ---
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**

# --- Navigation (type-safe routes) ---
-keep class com.vaultpass.android.ui.navigation.* { *; }

# --- Security: Strip logging in release ---
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
}

# --- Android Autofill Service (referenced from AndroidManifest.xml) ---
-keep class com.vaultpass.android.data.autofill.VaultPassAutofillService { *; }

# --- Security: Prevent decompilation of crypto classes ---
# These classes contain security-critical logic
-repackageclasses ''
-allowaccessmodification
-optimizationpasses 5
-optimizations !code/simplification/arithmetic,!code/simplification/cast,!field/*,!class/merging/*
