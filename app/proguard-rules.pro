# ProGuard / R8 rules for Dulos PDF

# Keep pdfbox-android internal classes and bouncycastle if referenced
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-keep class com.tom_roush.harmony.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn org.bouncycastle.**
-dontwarn javax.xml.**
-dontwarn java.awt.**
