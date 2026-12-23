# ==============================================================================
# ReturnVault (com.returnvault.offline) — ProGuard / R8 Rules
# ==============================================================================

# Preserve source file & line numbers for readable crash diagnostics
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes *Annotation*
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# ------------------------------------------------------------------------------
# Room Database & FTS4
# ------------------------------------------------------------------------------
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Fts4 class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.returnvault.offline.data.local.entity.** { *; }
-keep class com.returnvault.offline.data.local.**_Impl { *; }
-dontwarn androidx.room.paging.**

# ------------------------------------------------------------------------------
# Hilt / Dagger DI
# ------------------------------------------------------------------------------
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.internal.GeneratedComponent { *; }
-keep class * implements dagger.hilt.internal.GeneratedComponentManager { *; }
-keep @dagger.hilt.android.HiltAndroidApp class * { *; }
-keep @dagger.hilt.android.AndroidEntryPoint class * { *; }
-keep @androidx.hilt.work.HiltWorker class * { *; }
-dontwarn dagger.hilt.**

# ------------------------------------------------------------------------------
# Kotlinx Serialization (us_retailer_rules.json & Navigation/Data models)
# ------------------------------------------------------------------------------
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.returnvault.offline.domain.rules.**$$serializer { *; }
-keepclassmembers class com.returnvault.offline.domain.rules.** {
    *** Companion;
}
-keepclasseswithmembers class com.returnvault.offline.domain.rules.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.returnvault.offline.** { *; }

# ------------------------------------------------------------------------------
# ML Kit On-Device Text Recognition
# ------------------------------------------------------------------------------
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_common.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.internal.mlkit_vision_text_common.**

# ------------------------------------------------------------------------------
# Firebase Analytics & Cloud Messaging (FCM)
# ------------------------------------------------------------------------------
-keep class com.google.firebase.** { *; }
-keep class com.returnvault.offline.platform.fcm.ReturnVaultMessagingService { *; }
-dontwarn com.google.firebase.**

# ------------------------------------------------------------------------------
# Google AdMob (play-services-ads)
# ------------------------------------------------------------------------------
-keep public class com.google.android.gms.ads.** {
    public *;
}
-keep public class com.google.ads.** {
    public *;
}
-dontwarn com.google.android.gms.ads.**

# ------------------------------------------------------------------------------
# Google Play In-App Updates & Play Billing
# ------------------------------------------------------------------------------
-keep class com.google.android.play.core.appupdate.** { *; }
-keep class com.google.android.play.core.install.** { *; }
-keep class com.android.billingclient.** { *; }
-dontwarn com.google.android.play.core.**
-dontwarn com.android.billingclient.**

# ------------------------------------------------------------------------------
# Jetpack Glance & WorkManager
# ------------------------------------------------------------------------------
-keep class androidx.glance.** { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class * extends androidx.work.CoroutineWorker { *; }
-keep class * extends androidx.work.Worker { *; }

# ------------------------------------------------------------------------------
# CameraX & Biometric
# ------------------------------------------------------------------------------
-keep class androidx.camera.** { *; }
-keep class androidx.biometric.** { *; }

# ------------------------------------------------------------------------------
# Zip4j (AES-256 Encrypted Local Backup)
# ------------------------------------------------------------------------------
-keep class net.lingala.zip4j.** { *; }
-dontwarn net.lingala.zip4j.**

# Strip verbose debug logs from release builds
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
