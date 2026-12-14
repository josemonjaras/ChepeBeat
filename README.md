# ChepeBeat — Concepto B

## Compilación en GitHub Actions (sin instalar SDK localmente)

1. Crea un repositorio privado con README.
2. Extrae este ZIP y arrastra **el contenido** de la carpeta ChepeBeat_GitHub a Code > Add file > Upload files. Conserva las carpetas y asegúrate de que `.github/workflows/compilar.yml` quede en la raíz del repositorio. Si GitHub omite esa carpeta, créala con Add file > Create new file, nombre `.github/workflows/compilar.yml`, y copia el contenido del archivo del ZIP. Confirma los cambios en main.
3. En Actions, elige Compilar ChepeBeat > Run workflow > Run workflow. Si está deshabilitado, revisa Settings > Actions > General. Se ejecutan dos trabajos independientes.
4. Si los trabajos terminan correctamente, abre la ejecución y descarga los Artifacts ChepeBeat-Android-APK y ChepeBeat-Windows-EXE. Extrae los ZIP resultantes. Los artefactos se conservan 7 días; guarda tus copias locales.
5. Si un trabajo falla, abre el paso rojo y copia el error completo para corregirlo. No hay binarios hasta que la compilación concluya correctamente.

Se reutiliza la fuente alfa 0.1.0 sin cambios funcionales. El flujo usa Flutter estable y runners Windows 2025; no se ha ejecutado ni validado en GitHub. El APK de prueba usa la firma de depuración generada por el runner; las actualizaciones de otro runner pueden requerir una firma estable o desinstalación (con respaldo previo de datos). El EXE no tiene firma de distribución. Revisa la cuota de GitHub Actions y las licencias antes de redistribuir. No subas claves ni contraseñas.

Consulta LEEME.md y PRUEBAS.md para el alcance y las limitaciones del reproductor.
