# 保留行号，便于崩溃定位
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Shizuku API：反射 / AIDL / Provider 都不能被裁剪
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-keep class android.os.Process { *; }
