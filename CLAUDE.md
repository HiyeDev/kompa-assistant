# Kompa — notas para Claude

- App Android personal (Kotlin + Jetpack Compose, minSdk 26). Español de España en UI y respuestas.
- El intérprete (`app/src/main/java/com/hiyedev/kompa/parser`) es Java puro y no debe depender de Android:
  así sus tests corren en la JVM. Cualquier frase nueva que deba entender → añadir test en `CommandParserTest`.
- Compilación: GitHub Actions (`.github/workflows/build.yml`) ejecuta `gradle testDebugUnitTest assembleDebug`
  y publica `kompa.apk` como release. No hay Gradle wrapper; se usa Gradle 8.10.2 desde la action.
- El keystore de `keystore/` es de debug y está a propósito en el repo para que las actualizaciones se instalen encima.
- Próximo paso previsto: cerebro opcional con la API de Claude (tool use) detrás de la misma interfaz `Command`.
