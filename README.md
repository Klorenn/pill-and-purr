# Pill & Purr

App y widgets de Android para recordar medicamentos, con rachas, cafecitos y cuatro gatos: Tiger, Padme, Jazz y Luke.

- **Instalar:** descarga [Pill-and-Purr.apk](https://github.com/Klorenn/pill-and-purr/releases/latest/download/Pill-and-Purr.apk) en el teléfono, ábrelo y permite instalar desde esa app. Requiere Android 8 o superior. Se instala encima de la 1.x sin perder datos.
- **Volver atrás:** las versiones anteriores están en `versiones/`.
- **Compilar:** `./gradlew assembleRelease testDebugUnitTest lintDebug` (con el Java de Android Studio como `JAVA_HOME`).
- **Firma:** el APK usa la llave de depuración de esta Mac (`~/.android/debug.keystore`). Con otra llave habría que desinstalar; guarda antes una copia desde Configuración.

## Código (`app/src/main/java/app/gatito/pastillas`)
| Archivo | Qué hace |
|---|---|
| `Model`, `Schedule`, `Stats` | datos, calendario de tomas, rachas, cafés, niveles e informes |
| `Codec`, `Store` | guardar, copias de seguridad y paso de datos desde la 1.x |
| `Pet`, `Look`, `Cat`, `CatActivity`, `Pixel`, `Palette`, `Art` | gatos, gatos propios, accesorios, iconos y colores |
| `PillWidget` | widgets chico, mediano y grande |
| `Reminders`, `Texts` | avisos y mensajes |
| `MainActivity`, `Screens`, `MedActivity`, `Ui`, `Celebration` | pantallas |
| `Share`, `CardActivity`, `Report` | WhatsApp, foto personalizable, PDF y CSV |

## Animaciones
Los GIF originales están en `arte/<gato>/`. Para cambiar los de Tiger, Jazz o Luke, reemplaza el GIF (8 cuadros, 440×440, fondo transparente), ejecuta `python herramientas/gatos.py` y copia en `Pet.kt` las posiciones que imprime.
