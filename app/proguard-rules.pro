# Nono Launcher — reglas de R8
# Se mantiene el nombre de las clases para que los errores se puedan leer.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable,*Annotation*

# Servicios y receptores declarados en el manifiesto (R8 ya los conserva; se deja explícito)
-keep class cl.nono.launcher.gestures.NonoAccessibilityService { *; }
-keep class cl.nono.launcher.badges.BadgeService { *; }

# Enums que se guardan por nombre en las preferencias
-keepclassmembers enum cl.nono.launcher.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
