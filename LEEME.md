# ChepeBeat 0.1.0 — Concepto B

Primera entrega de código fuente (alfa), para Android y Windows x64. Estética negra y naranja, inspirada en reproductores portátiles clásicos, sin copiar marcas de Sony. Interfaz en español. No incluye publicidad, telemetría propia, cuentas ni servicios de pago.

**Estado:** el código y los archivos de compilación se entregan sin binarios. No se pudo ejecutar Flutter, Dart, Gradle, Android SDK ni Visual Studio en el entorno de creación, que tampoco tuvo acceso a las descargas. Por eso esta versión aún requiere la primera compilación y pruebas de integración; no se certifica como lista para producción. Los scripts ejecutan análisis y pruebas de modelo antes de compilar. No se ha creado un APK, EXE o AAB en este entorno.

## 1. Preparar Windows una sola vez

- Flutter estable: https://docs.flutter.dev/install — agrega `flutter\bin` al PATH; abre una terminal nueva y ejecuta `flutter doctor -v`.
- Para Android: Android Studio y su SDK, herramientas de línea de comandos, JDK compatible con Flutter; `flutter doctor --android-licenses`. Habilita depuración USB solo si quieres probar por cable. El proyecto usa Android API 23 o posterior como mínimo; versiones de dependencias pueden elevarlo.
- Para Windows: Visual Studio (no solamente VS Code) con la carga **Desktop development with C++**, MSVC y Windows SDK. `flutter doctor -v` debe confirmar la plataforma.
- Opcional: Inno Setup 6, https://jrsoftware.org/isinfo.php — para empaquetar el instalador Windows. Si no está, se genera la carpeta portable.
- La primera compilación requiere Internet para resolver dependencias de Flutter, Maven y bibliotecas multimedia nativas. No se necesitan cuentas de ChepeBeat, permisos de administrador para la instalación por usuario, ni un servidor propio.

Extrae el ZIP en una carpeta corta, por ejemplo `C:\Proyectos\ChepeBeat`. No ejecutes directamente desde el ZIP.

## 2. Compilar

- `COMPILAR_ANDROID.bat`: prepara la estructura Flutter, analiza y ejecuta pruebas, compila APK y lo copia en `SALIDA\ChepeBeat-Android-pruebas.apk`. Es una compilación local de pruebas con la firma que trae la plantilla Flutter, no una firma de distribución. No desinstales otra versión que contenga datos sin respaldo.
- `COMPILAR_WINDOWS.bat`: genera `SALIDA\ChepeBeat-Windows\chepebeat.exe` con sus DLL y datos. Mantén la carpeta completa; el EXE solo no funciona. Si Inno Setup está instalado, también crea `SALIDA\ChepeBeat-Windows-Setup.exe`.
- `COMPILAR_TODO.bat`: las dos plataformas, en ese orden.

Los scripts generan el proyecto anfitrión en `build_project` mediante `flutter create`; aplican el código fuente y las configuraciones Android/Windows. Puedes abrir `build_project` desde Android Studio o VS Code después de ejecutar la preparación. Modifica las fuentes originales en `lib`, no las copias generadas, porque se sobreescriben al recompilar. Los .bat no descargan instaladores desconocidos ni cambian credenciales. La política de ejecución de PowerShell solo se aplica al proceso invocado para ejecutar los scripts locales.

Si quieres preparar sin compilar, ejecuta desde PowerShell:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\Prepare.ps1
```

Si falla `pub get`, `analyze` o `test`, el script detiene la compilación. Conserva el error completo. Los paquetes directos principales están fijados a versiones concretas; el lockfile se creará con `pub get` y debe conservarse una vez obtenida una compilación válida.

## 3. Uso previsto

1. Abre un archivo o carpeta. En Android usa el selector del sistema (SAF), que conserva el permiso de lectura sobre los archivos elegidos; algunas ubicaciones de sistema no pueden seleccionarse. En Windows usa Abrir archivos o Abrir carpeta. No se modifica ni se copia la música; se guardan metadatos y carátulas pequeñas localmente.
2. Biblioteca: carpetas, artistas, álbumes, géneros, años, canciones, listas, favoritos, recientes y videos. El criterio seleccionado queda guardado. Actualizar biblioteca reescanea las carpetas registradas; no hay vigilancia automática de archivos en esta alfa.
3. Pulsa una pista para reproducir su grupo o la lista filtrada. Usa el control de velocidad: 0.1x a 2.5x de 0.1 en 0.1; luego 3.0x, 3.5x, 4.0x, 4.5x, 5.0x. Toca el número para abrir el selector. Mantén presionado para regresar a 1x. La ralentización no es reproducción hacia atrás.
4. A–B: marca A durante la reproducción, luego marca B. El intervalo se repite hasta quitarlo o cambiar pista. Repetir alterna entre apagado, pista y cola. Aleatorio selecciona otra pista al terminar; con aleatorio activo el ciclo puede continuar indefinidamente.
5. EQ: diez bandas, Bass Boost, control de tono y volumen. La respuesta de los filtros, calidad a velocidades extremas y codecs específicos se debe comprobar por dispositivo. Las barras naranjas son una animación decorativa (no una medición FFT del audio); pueden desactivarse en Ajustes.
6. Android: el controlador de medios publica la sesión y notificación y solicita foco de audio. Se requiere probar la reproducción bloqueada, controles Bluetooth, llamadas y la política de ahorro de energía específica del teléfono. Para video se permite ocultar la imagen manteniendo el audio local. No se ha validado Android Auto ni se promete reproducción tras forzar la detención de la app.
7. Windows: ventana principal normal, minimizar/restaurar/maximizar por el sistema, mini reproductor siempre visible, selección de monitor. La ventana mini restaura las dimensiones anteriores dentro de la sesión. No se guarda la posición entre reinicios ni hay bandeja del sistema en esta versión.
8. YouTube: navegador integrado en Android que abre la web móvil oficial, con restricciones de navegación a dominios de YouTube y botón de apertura externa. No modifica el reproductor ni bloquea anuncios de terceros, no extrae audio y no fuerza reproducción con pantalla apagada. Las condiciones y disponibilidad dependen de YouTube y su cliente oficial. Si la web integrada restringe reproducción, abre el cliente oficial desde el botón externo. Consulta https://developers.google.com/youtube/terms/developer-policies-guide.

## 4. Qué se guarda y dónde

El directorio de soporte privado de la app contiene `library.json` (biblioteca, favoritos, listas, historial y preferencias, última pista y posición aproximada) y carátulas. Android también conserva permisos SAF en el sistema. No hay sincronización entre dispositivos. El borrado de datos de la aplicación elimina la biblioteca y las preferencias, no los archivos musicales originales. La restauración de posición se debe validar en cada motor/formato.

## 5. Estado y alcance

Implementado en fuente, pendiente de compilación y pruebas funcionales: reproducción local, controles y agrupación, carátulas/metadatos, listas y favoritos, velocidad, bucle, temporizador, ecualizador, mini reproductor Windows y sesión multimedia Android. La lista completa de formatos es orientativa y depende de libmpv y el archivo. Los metadatos de videos y formatos no reconocidos pueden quedar vacíos.

Pendiente para una siguiente versión: FFT real, normalización de volumen, crossfade/gapless garantizado, letras LRC, arrastrar y soltar, copia de seguridad importable, detección automática de cambios, marcador persistente por pista, detección de duplicados por contenido, bandeja Windows, atajos de teclado, temas adicionales, autoinicio, firma de producción, optimización y medición de consumo. El concepto gráfico es una referencia, no una captura de la interfaz compilada. Requiere verificar licencias de todas las dependencias y de las bibliotecas multimedia nativas antes de redistribuir binarios públicamente (incluido libmpv/FFmpeg y sus componentes GPL/LGPL según la distribución). El código no contiene música ni credenciales.

## 6. Referencias técnicas

- Flutter: https://docs.flutter.dev/platform-integration
- Media Kit: https://pub.dev/packages/media_kit
- Audio Service: https://pub.dev/packages/audio_service
- Almacenamiento Android SAF: https://developer.android.com/training/data-storage/shared/documents-files
- Window Manager: https://pub.dev/packages/window_manager/versions/0.5.1
- Política YouTube: https://developers.google.com/youtube/terms/developer-policies

Consulta `PRUEBAS.md` para el protocolo de aceptación. `design/concepto_B.png` conserva el diseño elegido.
