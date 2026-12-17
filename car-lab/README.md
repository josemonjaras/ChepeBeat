# ChepeBeat Car Lab v0.1
APK independiente: sv.chepebeat.carlab. Android 6.0 o superior.
Con el vehículo estacionado, emparejar SP 800, abrir Lab, permitir dispositivos cercanos, pulsar Detectar SP 800 y Consultar servicios (SDP). Copiar diagnóstico y compartirlo manualmente.
Solo consulta los UUID del dispositivo emparejado; no abre sockets RFCOMM, no solicita contactos ni Internet, no escribe firmware. Los resultados pueden ser de caché; la ausencia de SPP no es concluyente. No prueba un protocolo propietario ni proyección de pantalla. La detección A2DP indica una salida disponible en Android, no necesariamente la ruta de un reproductor.
Compilación independiente en Ubuntu con herramientas Android SDK 35, sin Flutter ni Gradle. Firma de prueba generada por ejecución, no apta para actualizaciones sin reinstalación con otra firma. No se altera main ni los instaladores originales.
