# kotlinx.serialization ships its own consumer rules; keep our @Serializable models' companions.
-keepclassmembers @kotlinx.serialization.Serializable class com.subkeeper.app.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
