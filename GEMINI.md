# NexoDesk — Reglas del Proyecto

## Flujo de Trabajo Automático tras Modificaciones

Cada vez que se realice cualquier cambio o modificación en la aplicación y se vaya a dar por finalizada la tarea, se debe ejecutar OBLIGATORIAMENTE la siguiente secuencia de 4 pasos:

1. **Revisión de las modificaciones realizadas**: Comprobar el diff de cambios, validar la compilación sin errores ni advertencias y ejecutar **solo los tests unitarios/UI correspondientes a lo modificado** (`./gradlew testDebugUnitTest --tests "com.example.<TestAfectado>"`), evitando lanzar la suite completa ni `lintDebug` en cada cambio para agilizar la entrega.
   - **Test completo mensual automático**: La suite completa (`./gradlew testDebugUnitTest lintDebug`) se ejecuta automáticamente **una vez al mes** (el día 1 de cada mes mediante [monthly-full-tests.yml](.github/workflows/monthly-full-tests.yml) en GitHub Actions, o manualmente cuando se solicite).
2. **Creación del APK y ZIP en el lugar y nombre correspondiente**: Generar el nuevo APK firmado en Release y el archivo ZIP del código fuente listo para compilar con Google/Android Studio (`./gradlew assembleRelease`), verificando que siempre se llamen `NexoDesk.apk` y `NexoDesk.zip`, usen versionado automático `YY.MM.DD` (`versionCode = yyMMdd`, `versionName = "yy.MM.dd"`), y se guarden/sobreescriban por defecto en:
   `C:\Users\perez\Desktop\basura\Aplicaciones\NexoDesk\NexoDesk.apk`
   `C:\Users\perez\Desktop\basura\Aplicaciones\NexoDesk\NexoDesk.zip`
   (además de en `app/build/outputs/apk/release/NexoDesk.apk`).
3. **Subida en el apartado correspondiente en GitHub**: Añadir los cambios (`git add`), realizar commit con un mensaje descriptivo y hacer push a la rama principal en GitHub (`git push origin main`), asegurando que el estado remoto y local quede limpio y sincronizado.
4. **Resumen del día**: Mostrar en la respuesta un resumen claro y estructurado con todo lo que se ha modificado y realizado durante ese día (sin mostrar bloques de código en las respuestas salvo petición expresa).

## Generación de APK y ZIP del Proyecto

- **Nombre y Ubicación fija del APK y ZIP**: Cada vez que se genere un APK o se finalicen cambios, los archivos finales deben llamarse siempre `NexoDesk.apk` y `NexoDesk.zip` y guardarse (sobreescribiendo si ya existen) por defecto en:
  `C:\Users\perez\Desktop\basura\Aplicaciones\NexoDesk\NexoDesk.apk`
  `C:\Users\perez\Desktop\basura\Aplicaciones\NexoDesk\NexoDesk.zip`
  (mediante las tareas `copyNexoDeskReleaseApk` y `bundleNexoDeskProjectZip` configuradas en `app/build.gradle.kts`).
- **Contenido del ZIP**: Incluye todos los códigos, módulos y archivos necesarios para compilar directamente en Google/Android Studio (código fuente, recursos, configuración de Gradle, `.env.example` y wrappers), excluyendo artefactos temporales, secretos y cachés (`build`, `.gradle`, `.idea`, `.git`, `.antigravity`, `.aistudio`, `.vscode`, `.kotlin`, `.env`, `local.properties`, `*.jks`, `*.keystore`, `*.apk`, `*.zip`).
- **Versionado automático `YY.MM.DD`**: El `versionName` en `app/build.gradle.kts` sigue el formato Año.Mes.Día de dos dígitos (`yy.MM.dd`, p. ej. `26.12.15`) calculado desde la fecha de compilación, y `versionCode` usa el entero monotónico `yyMMdd` (p. ej. `261215`). No usar otros formatos de versión.
- **Firma de Release y APIs**: Las credenciales del keystore (`TRAVEL_CASH_STORE_FILE`, `TRAVEL_CASH_STORE_PASSWORD`, `TRAVEL_CASH_KEY_ALIAS`, `TRAVEL_CASH_KEY_PASSWORD`) se leen desde el `gradle.properties` del usuario (fuera del repositorio) y nunca deben escribirse ni subirse a archivos rastreados por Git.
  - En un clon nuevo sin `gradle.properties` de usuario, también pueden definirse por variables de entorno (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) o usar el `debug.keystore` del proyecto para compilaciones de prueba (`assembleDebug`).
  - Opcionalmente, la carpeta destino de `NexoDesk.apk` y `NexoDesk.zip` puede sobreescribirse con `-PNEXODESK_CUSTOM_APK_DIR=/ruta` o con la variable de entorno `NEXODESK_CUSTOM_APK_DIR`.
