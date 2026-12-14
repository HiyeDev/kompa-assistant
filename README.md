# Kompa

Asistente de voz personal para Android: apunta cosas en la lista de la compra y crea eventos en el calendario.

## Qué entiende

**Lista de la compra**
- "Apunta leche en la lista" · "Añade a la lista pan, huevos y tomates"
- "Se ha acabado el café" · "Hay que comprar detergente"
- "Quita los huevos de la lista" · "¿Qué hay en la lista?" · "Vacía la lista"

**Agenda** (se guarda en el calendario del móvil y se sincroniza con Google Calendar)
- "Agenda dentista el jueves a las 6" → jueves, 18:00, con aviso 30 min antes
- "Recuérdame llamar a mamá mañana a las 10 y media"
- "Reunión de equipo pasado mañana por la tarde" → 17:00
- "Cumpleaños de Laura el 3 de enero" → todo el día

Las horas de 1 a 7 sin "de la mañana" se interpretan como de la tarde.

## Instalar

Cada push a `main` compila el APK en GitHub Actions y lo publica en **Releases**.
Desde el móvil: Releases → última versión → `kompa.apk` → instalar (la primera vez pide permitir apps de origen desconocido).
Las nuevas versiones se instalan encima sin perder la lista.

## Abrirlo como asistente

Kompa responde al gesto de asistente (`ACTION_ASSIST`). Según el móvil/launcher se puede elegir en
Ajustes → Aplicaciones → Aplicaciones predeterminadas → Asistente digital. Si no aparece ahí,
lo más rápido es dejar el icono en la pantalla de inicio: al abrirse ya empieza a escuchar.

## Estructura

- `parser/` — intérprete de órdenes en Java puro (sin Android), con tests en `app/src/test`.
- `data/` — lista de la compra (SharedPreferences) y calendario (`CalendarContract`).
- `MainActivity.kt` — UI en Jetpack Compose, reconocimiento de voz y lectura en voz alta.
