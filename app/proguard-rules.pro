# Preserve line numbers for accurate deobfuscated stack traces in Google Play Console
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep Room database implementations and entities safe under R8
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
