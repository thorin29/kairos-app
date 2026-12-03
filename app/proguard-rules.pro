# kotlinx.serialization: keep @Serializable metadata and generated serializers.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class com.kairos.app.data.remote.dto.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.kairos.app.data.remote.dto.**$$serializer { *; }
-keep @kotlinx.serialization.Serializable class com.kairos.app.data.remote.dto.** { *; }

# Retrofit
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keepclasseswithmembers class * { @retrofit2.http.* <methods>; }
-dontwarn okhttp3.**
-dontwarn okio.**

# --- Added when R8 was turned on (0.603.0) ---

# Readable crash reports: keep line numbers. The release also carries
# mapping.txt, which turns the shortened names back into real ones.
-keepattributes SourceFile,LineNumberTable,Signature,Exceptions
-renamesourcefileattribute SourceFile

# Every @Serializable class in the app, not only the DTOs: zones, SOS state,
# saved screens and the offline queue are stored as JSON, and navigation
# routes are @Serializable too.
-keep @kotlinx.serialization.Serializable class com.kairos.app.** { *; }
-keepclassmembers class com.kairos.app.**$$serializer { *; }
-keepclasseswithmembers class com.kairos.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Navigation compares the current route with Route.X::class.qualifiedName,
# which is the class's runtime name: it must not be shortened.
-keepnames class com.kairos.app.ui.nav.Route
-keepnames class com.kairos.app.ui.nav.Route$*

# Methods the Family map page calls (KairosPlaces.find, mapBand, ...).
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Home-screen widget buttons: Glance makes these from the class name.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }

# Room makes each database from its generated <Name>_Impl class by name:
# WorkManager's own WorkDatabase (Room 2) and the app's KairosDatabase
# (room3). 0.603.0 crashed at launch without this.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * extends androidx.room3.RoomDatabase { <init>(); }

# Readable Diagnostics (0.603.2): the log names the session state and any
# error by class name, so keep those names (R8 had them as "os4", "ym0").
-keepnames class com.kairos.app.data.session.SessionState$*
-keepnames class * extends java.lang.Throwable

# WorkManager (0.605.3): it makes its input merger and each worker by class
# name. Without these, every background job failed with "Could not create
# Input Merger androidx.work.OverwritingInputMerger": the home-screen widgets
# (Glance draws them through WorkManager) stuck on a spinner, and the
# notification check and "Done" from a reminder didn't run.
-keep class * extends androidx.work.InputMerger { <init>(); }
-keep class * extends androidx.work.ListenableWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}
