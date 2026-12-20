# Keep Kotlin metadata and reflection info needed by Moshi, Room, and Firestore
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class kotlin.Metadata { *; }

# Keep Sanctuary domain, data, AI, and sync models serialized via JSON / Firestore / Room
-keep class com.example.data.** { *; }
-keep class com.example.ai.** { *; }
-keep class com.example.sync.** { *; }

# Keep Room generated database & DAO implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *

# Moshi reflection / generated adapters
-keepclasseswithmembers class * {
    @com.squareup.moshi.* <methods>;
}
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class **JsonAdapter { *; }

# Keep AndroidX Credentials & Google Sign-In classes
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Keep Jetpack Glance ActionCallback zero-arg constructors for release builds
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}

# Suppress harmless optional warnings from OkHttp / Coroutines / Conscrypt
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
