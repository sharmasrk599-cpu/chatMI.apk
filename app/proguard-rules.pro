# ChatMI Production ProGuard / R8 Rules
# Keep Firestore data models & serialization metadata intact if R8 minification is enabled
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,SourceFile,LineNumberTable

# Keep ChatMI data model classes used with Cloud Firestore
-keep class com.example.data.** { *; }
-keep class com.example.auth.** { *; }

# Keep ZXing QR encoder/decoder classes
-keep class com.google.zxing.** { *; }

# Keep Jetpack Credential Manager & Google Identity classes
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
