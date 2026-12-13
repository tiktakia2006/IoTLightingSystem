-keepattributes Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, AnnotationDefault
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

-keep class ua.kpi.practical_example_10.network.dto.** { *; }
-keep class ua.kpi.practical_example_11.auth.dto.** { *; }
-keep class ua.kpi.notifications.push.dto.** { *; }

-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

-keep class com.github.mikephil.charting.** { *; }
-dontwarn io.realm.**

-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keep class * extends com.google.gson.reflect.TypeToken

-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**

-keep class ua.kpi.dataexchange.dto.** { *; }
