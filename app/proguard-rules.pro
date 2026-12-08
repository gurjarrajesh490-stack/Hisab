# Truck Hisab — Play Store Release ProGuard / R8 Rules
# Preserve Firestore POJO data models, Firebase annotations, and AI structured output models

-keepattributes Signature
-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable

# Keep @androidx.annotation.Keep classes & members
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Keep Firestore document models and enum/constant helpers used in reflection serialization
-keep class com.example.model.** { *; }
-keepclassmembers class com.example.model.** { *; }

# Keep AI scanner models used for JSON parsing
-keep class com.example.ai.** { *; }

# Keep Firebase Firestore PropertyName / IgnoreExtraProperties annotations and annotated fields
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName *;
    @com.google.firebase.firestore.Exclude *;
}

# Keep Kotlin Metadata for reflection / serialization
-keep class kotlin.Metadata { *; }
