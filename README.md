# Nono Launcher

Launcher para Android estilo Pixel, hecho desde cero con Kotlin + Jetpack Compose.

## Lo que trae (etapa A)
- Estilo Pixel: colores Material You, "De un vistazo" (fecha + clima), dock sin fondo y barra de búsqueda abajo
- Cajón de apps con buscador (ignora tildes) y opción de buscar en Google
- Cambiar el nombre de cualquier app (mantener presionado → Cambiar nombre)
- Se actualiza solo desde GitHub Releases
- Mantener presionado un espacio vacío → Fondo de pantalla / Ajustes de Nono

## Próximas etapas
- **B:** arrastrar íconos (escritorio, cajón, entre pantallas, dock) + carpetas
- **C:** cambiar íconos (packs, imagen de galería, íconos temáticos)
- **D:** widgets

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
| `ui/` | Escritorio, cajón, ícono, "De un vistazo", diálogo de nombre |
| `update/` | Buscar, descargar e instalar actualizaciones |
| `weather/` | Clima con Open-Meteo |
| `settings/` | Pantalla "Ajustes de Nono" |
