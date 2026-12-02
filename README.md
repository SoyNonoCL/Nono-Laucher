# Nono Launcher

Launcher para Android estilo Pixel, hecho desde cero con Kotlin + Jetpack Compose.

## Lo que trae
- Estilo Pixel: colores Material You, "De un vistazo" (fecha + clima), dock sin fondo y barra de búsqueda abajo
- Cajón de apps con buscador (ignora tildes) y opción de buscar en Google
- Cambiar el nombre de cualquier app (mantener presionado → Cambiar nombre)
- Se actualiza solo desde GitHub Releases
- Mantener presionado un espacio vacío → Fondo de pantalla / Ajustes de Nono
- Ícono de ajustes en el dock (un toque) con acceso a los ajustes del teléfono
- **Arrastrar íconos** (etapa B): en el escritorio, en el dock, desde el cajón y entre pantallas (borde)
- **Carpetas**: suelta una app sobre otra; toca el nombre para cambiarlo; arrastra hacia afuera para sacar
- Zonas "Quitar" y "Desinstalar" arriba mientras arrastras
- **Distribución configurable**: columnas (2–8), filas (2–10), pantallas (1–7), dock (3–7); reacomoda sin perder íconos
- **Apariencia** aparte para escritorio y cajón: tamaño de íconos y texto, nombres, sombra, 1 o 2 líneas
- **Perfil de trabajo**: pestañas Personal/Trabajo, pausar apps de trabajo, búsqueda en ambos perfiles
- **Cambiar íconos** (etapa C): app por app desde el menú (pack con buscador, galería u original), pack general e íconos temáticos Material You
- **Widgets** (etapa D): lista por app con vista previa, arrastrar a donde quieras, mover, cambiar tamaño con bordes, configurar
- **Globitos de notificaciones** con número
- **Cajón organizado**: filtros por categoría automáticos (editables) y carpetas propias


## Cómo se publica una versión
Cada vez que se sube un cambio a `main`, GitHub Actions:
1. Compila el APK firmado con la llave guardada en el secreto `NONO_KEYSTORE_B64`.
2. Crea un Release `vNNN` con el APK.
3. Nono Launcher en el teléfono lo detecta (revisa cada 3 h al volver al inicio) y se actualiza.

**Requisitos del repo:**
- Debe ser **público** (la app consulta los Releases sin iniciar sesión).
- Secreto `NONO_KEYSTORE_B64` en *Settings → Secrets and variables → Actions*.
- La llave **nunca** se sube al repo (`.gitignore` la bloquea).

## Estructura del código
| Archivo | Qué hace |
|---|---|
| `MainActivity.kt` | Punto de entrada; detecta el botón Inicio |
| `LauncherViewModel.kt` | Estado y acciones (añadir, quitar, renombrar, clima) |
| `LauncherConfig.kt` | Tamaño de grilla, páginas, dock |
| `LauncherIntents.kt` | Abrir Google, calendario, fondo de pantalla, etc. |
| `data/` | Apps instaladas, distribución del escritorio, preferencias |
| `ui/` | Escritorio, cajón, carpetas, íconos, "De un vistazo", diálogo de nombre |
| `ui/drag/` | Arrastrar y soltar |
| `widgets/` | Host de widgets, gestos y espacio en la grilla |
| `icons/` | Packs de íconos, galería y temáticos |
| `badges/` | Globitos de notificaciones |
| `update/` | Buscar, descargar e instalar actualizaciones |
| `weather/` | Clima con Open-Meteo |
| `settings/` | Pantalla "Ajustes de Nono" |
