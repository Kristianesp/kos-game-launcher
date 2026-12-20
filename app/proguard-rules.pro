# LibretroDroid: el código nativo llama a sus clases y métodos por nombre (JNI).
-keep class com.swordfish.libretrodroid.** { *; }
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}
