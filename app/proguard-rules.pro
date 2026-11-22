# SQLCipher usa JNI: sus clases no se pueden renombrar
-keep class net.zetetic.database.** { *; }
# kotlinx.serialization para el respaldo
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.tuusuario.cuentasclaras.datos.respaldo.** { *** Companion; kotlinx.serialization.KSerializer serializer(...); }
# Quitar logs en release para no filtrar montos
-assumenosideeffects class android.util.Log { public static *** v(...); public static *** d(...); public static *** i(...); }
