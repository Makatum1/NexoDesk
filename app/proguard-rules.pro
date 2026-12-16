# NexoDesk Release R8 / ProGuard rules
-keepattributes SourceFile,LineNumberTable,Signature,*Annotation*,EnclosingMethod,InnerClasses

# Kotlin & Coroutines
-keep class kotlin.Metadata { *; }
-dontwarn kotlin.**
-dontwarn kotlinx.coroutines.**

# Room & DataStore
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class com.example.data.** { *; }
-keep @androidx.room.Dao interface com.example.data.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase { <init>(); }
-keep class com.example.data.** { *; }

# PDFBox-Android (fonts, streams, reflection codecs, BouncyCastle)
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-keep class com.tom_roush.harmony.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn com.tom_roush.fontbox.**
-dontwarn com.tom_roush.harmony.**
-dontwarn org.bouncycastle.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**

# ML Kit Text Recognition
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_common.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# App components
-keep class com.example.BuildConfig { *; }
-keep class com.example.NexoDeskApplication { *; }
-keep class com.example.MainActivity { *; }
