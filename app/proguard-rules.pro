# Froddom release (R8 full mode + resource shrinking).
# Jetpack Compose, AndroidX and kotlinx-coroutines ship their own consumer rules; these cover what is ours.

# Saves are plain text keyed by enum *names* (HeroClass, Waystone, SealKey, CraftOrb, AffixType, Rarity,
# Slot, StoryAct, HuntRegion, SideQuest, ...): keep every enum constant name and values()/valueOf() so a
# save written by a debug build loads in a release build and vice versa.
-keepclassmembers enum com.example.froddom.** {
    <fields>;
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preferences DataStore stores its file as a (shaded) protobuf-lite message, whose fields are read by
# reflection. The library's consumer rules cover this today; keep it explicit so an upgrade can't bite.
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Readable crash stack traces from testers (map them with build/outputs/mapping/release/mapping.txt).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
