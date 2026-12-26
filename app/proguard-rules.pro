# The libraries bring their own rules. Classes of this app that are looked up by name
# at run time carry @Keep, for example the enum in a navigation route.

# Readable stack traces in crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# WorkManager, which the widget updates through, and Glance create these by name. Their own
# rules keep the classes only, and R8 in AGP 9 no longer keeps the constructors along with them.
-keep class * extends androidx.work.InputMerger { <init>(); }
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
