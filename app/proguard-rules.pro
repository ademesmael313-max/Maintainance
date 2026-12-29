# Keep the generated Hilt/Room glue that R8 would otherwise strip.
-keepnames class androidx.room.RoomDatabase

# kotlinx.serialization: the backup model reaches its serializers by name through
# `BackupFile.serializer()`, and a backup written by one build must still read in the next.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class com.upkeep.app.core.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.upkeep.app.core.backup.** {
    *** Companion;
}
