# La lanza app_process por su nombre, fuera de la app
-keep class com.presionlab.bosque.Poner { *; }
-keep class org.conscrypt.** { *; }
-keep class io.github.muntashirakon.** { *; }
-dontwarn org.conscrypt.**
-dontwarn com.android.org.conscrypt.**
-dontwarn org.apache.harmony.**
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**
