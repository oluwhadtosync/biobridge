# Proguard Rules for BioBridge Release Builds

# Kotlinx Serialization Rules
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
    @kotlinx.serialization.Serializable <methods>;
}
-keepclassmembers class * {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}

# Preserve BioBridge Data Models
-keep class com.example.biobridge.data.model.** { *; }
-keepclassmembers class com.example.biobridge.data.model.** { *; }

# Firebase SDK Rules
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
