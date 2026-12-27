# Room 2.2.5 constructs this Glance/WorkManager database with Class.newInstance().
# Its consumer rule retains the class but not the constructor under R8 full mode.
-keep class androidx.work.impl.WorkDatabase_Impl {
    public <init>();
}

# WorkManager 2.7.1, which Glance brings along, creates its input mergers the same way. Without their constructors no
# widget session starts, and both widgets stay on their loading text in the release build only (D097).
-keepclassmembers class * extends androidx.work.InputMerger {
    public <init>();
}

# Glance remembers which widget a receiver shows by class name. A stable name survives updates of the app.
-keepnames class com.sujal.sleeptimer.surface.widget.DialWidget
-keepnames class com.sujal.sleeptimer.surface.widget.PresetsWidget
