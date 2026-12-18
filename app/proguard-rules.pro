# Proguard rules for Growth

# Keep Kotlinx Serialization models & generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.gagan.growth.data.backup.**$$serializer { *; }
-keep,includedescriptorclasses class com.gagan.growth.data.db.entity.**$$serializer { *; }
-keep,includedescriptorclasses class com.gagan.growth.ui.nav.Screen$*$$serializer { *; }
-keepclassmembers class com.gagan.growth.data.backup.** { *** Companion; }
-keepclassmembers class com.gagan.growth.data.db.entity.** { *** Companion; }
-keepclassmembers class com.gagan.growth.ui.nav.Screen$* { *** Companion; }
-keep class com.gagan.growth.data.backup.** { *; }
-keep class com.gagan.growth.domain.model.** { *; }
-keepnames class com.gagan.growth.ui.nav.Screen$*
-keepnames class com.gagan.growth.ui.nav.Screen

# Keep WorkManager worker constructor
-keep class com.gagan.growth.work.ReminderWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep AppWidgetProvider
-keep class com.gagan.growth.widget.HeatmapWidgetProvider { *; }
