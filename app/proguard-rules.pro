# Release builds shrink with R8. Compose, DataStore, and coroutines ship their own
# consumer rules. The keeps below are the process entry points Android starts by name.

-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*

-keep class dev.ruka.keyline.MainActivity { <init>(); }
-keep class dev.ruka.keyline.KeylineApplication { <init>(); }
-keep class dev.ruka.keyline.update.UpdateCheckWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep class dev.ruka.keyline.telemetry.InstallPingWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep class dev.ruka.keyline.update.UpdateActionReceiver { <init>(); }
-keep class dev.ruka.keyline.update.UpdateInstallReceiver { <init>(); }
-keep class dev.ruka.keyline.gesture.KeylineAccessibilityService { <init>(); }

# WorkManager builds its database by reflecting on WorkDatabase_Impl's empty constructor.
# R8 was dropping that constructor, which crashed the process inside InitializationProvider
# before the home screen could draw.
-keep class androidx.work.impl.WorkDatabase_Impl { <init>(); }
-keep class androidx.work.impl.WorkDatabase_Impl$* { *; }
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
}

-keep class dev.ruka.keyline.widget.ClockWidgetProvider { <init>(); }
-keep class dev.ruka.keyline.widget.CalendarWidgetProvider { <init>(); }

-keepclassmembers class * extends android.content.BroadcastReceiver {
    public void onReceive(android.content.Context, android.content.Intent);
}

-keepclassmembers class * extends android.appwidget.AppWidgetProvider {
    public void onUpdate(android.content.Context, android.appwidget.AppWidgetManager, int[]);
    public void onEnabled(android.content.Context);
    public void onDisabled(android.content.Context);
    public void onDeleted(android.content.Context, int[]);
    public void onAppWidgetOptionsChanged(android.content.Context, android.appwidget.AppWidgetManager, int, android.os.Bundle);
}

# Enum names are stored in DataStore. valueOf/name must keep matching the source.
-keepclassmembers enum dev.ruka.keyline.domain.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    **[] $VALUES;
}
