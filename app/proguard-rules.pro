# R8 rules for the release build.
# The libraries (kotlinx.serialization, Room, Hilt, ML Kit, Glance) ship their own consumer rules.
# This file holds only the rules that the app needs in addition.

# Keep the line numbers, so that a crash report from a friend points to a line.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# The navigation routes and the settings are @Serializable classes. Keep their serializers.
-keepclassmembers @kotlinx.serialization.Serializable class io.github.stivengjekaj.margin.** {
    static ** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class io.github.stivengjekaj.margin.**$$serializer { *; }
