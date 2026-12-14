# Pruebas de aceptación — ChepeBeat alfa

Estado inicial: pendientes de ejecutar en el entorno destino. El análisis estático de empaquetado no equivale a compilación.

| ID | Plataforma | Prueba | Resultado esperado |
|---|---|---|---|
| P01 | Ambas | Abrir MP3, FLAC y MP4 reales | Sonido, imagen en video, duración y pausa correctos |
| P02 | Ambas | Archivo sin etiquetas o sin carátula | Nombre de archivo y carátula genérica, sin cierre |
| P03 | Ambas | Carpeta con subcarpetas | Indexación recursiva, sin alterar archivos |
| P04 | Android | Seleccionar tarjeta SD o carpeta autorizada y reiniciar | Acceso persistente y reproducción |
| P05 | Ambas | Buscar artista, álbum, género, carpeta y lista | Grupo correcto, selección de vista persistente |
| P06 | Ambas | Cambiar 1.0 → 1.1 → 2.5 → 3.0 → 5.0 → 1.0, luego 0.1 | Velocidad efectiva medida, sin bloqueo; anotar límites |
| P07 | Ambas | Bucle A=10 s, B=20 s | Regresa a A y repite hasta desactivar |
| P08 | Ambas | Repetir pista, repetir lista, aleatorio, anterior/siguiente | Comportamiento acorde al modo |
| P09 | Android | Bloquear pantalla 10 minutos, probar pausa y siguiente desde notificación | Continúa reproducción local, controles responden |
| P10 | Android | Bluetooth, llamada, desconectar auriculares | Pausa/gestión de foco sin reproducción inesperada |
| P11 | Windows | Minimizar, maximizar, mini reproductor, seleccionar monitor, restaurar | Audio continuo y ventana correcta |
| P12 | Ambas | Guardar favoritos y lista, cerrar y reabrir | Datos conservados, última pista disponible |
| P13 | Ambas | Aplicar EQ, cambiar tono y Bass Boost | Cambio de sonido audible sin distorsión excesiva |
| P14 | Ambas | Quitar carpeta de biblioteca | Original intacto |
| P15 | Android | Abrir YouTube y usar botón externo | Navegación oficial o alternativa externa; sin promesa de bloqueo publicitario |
| P16 | Ambas | Temporizador de 5 minutos | Pausa al vencimiento |
| P17 | Ambas | Biblioteca de 1.000 archivos, medir memoria y CPU | Registrar consumo en reposo y reproducción, sin fijar umbral sin medición |
| P18 | Windows | Instalar/desinstalar con Inno Setup y abrir carpeta portable | Acceso directo correcto; archivos originales intactos |

Registrar modelo del teléfono, Android, arquitectura y versión Windows, Flutter, versión de dependencias, formato de archivo y mensaje de error si existe.
