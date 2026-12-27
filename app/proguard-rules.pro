-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, SourceFile, LineNumberTable
-keep class com.valutami.app.data.local.entities.** { *; }
-keepclassmembers class com.valutami.app.data.local.entities.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.valutami.app.data.local.ValutaMiDatabase_Impl { *; }
-keep class com.valutami.app.data.local.ValutaMiDao_Impl { *; }
-keep class * extends androidx.work.CoroutineWorker { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class * extends android.content.BroadcastReceiver { *; }
-keep class * extends android.app.Service { *; }
-keep class com.valutami.app.data.sync.** { *; }
-keep class com.valutami.app.data.ai.** { *; }
-keep class com.google.mlkit.vision.text.** { *; }
-keepattributes RuntimeVisibleAnnotations, AnnotationDefault
-keepclassmembers class **$Companion {
    *** serializer(...);
}
-keepclasseswithmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-dontwarn com.google.firebase.**
-dontwarn com.google.mlkit.**
-dontwarn kotlinx.serialization.**

-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
