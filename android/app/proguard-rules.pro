# Keep generic signatures & annotations required by Gson and Retrofit
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes InnerClasses, EnclosingMethod

# Keep Gson TypeToken subclasses
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# Keep all Gson-serialized DTOs, local persistence records, backup envelopes, and domain models
-keep class com.mizan.app.data.remote.** { *; }
-keep class com.mizan.app.data.local.** { *; }
-keep class com.mizan.app.domain.model.** { *; }

# Keep fields annotated with @SerializedName
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Retrofit / OkHttp safety
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
