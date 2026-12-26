# Guía para trabajar en este repositorio

Mod de NPCs para NeoForge 1.21.1. Código, comentarios y documentos en español.

## Reglas

- **El repositorio es público.** No subas historia, misiones, diálogos ni NPCs reales de ningún servidor, ni nombres, correos o direcciones. Los ejemplos son inventados.
- **Nada de otro proyecto entra sin registro.** Sigue los pasos de `COMO_SE_HIZO.md`.
- **No se compila contra mods de código cerrado**, como FTB Quests. Con ellos se habla por comandos.
- Archivos de menos de 400 líneas. Una condición o acción nueva es un archivo nuevo.
- Los valores que el dueño del servidor quiera ajustar van en configuración, no en el código.

## Dónde está cada cosa

| Ruta | Contenido |
|---|---|
| `src/main/java/rebalia/mod/RebaliaMod.java` | Entrada del mod |
| `src/main/java/rebalia/mod/Comandos.java` | `/rebalia` |
| `src/main/java/rebalia/mod/pruebas/` | Pruebas dentro del juego (GameTest) |
| `src/test/java/` | Pruebas sin Minecraft (JUnit) |
| `procedencia.csv` | Origen de cada archivo ajeno |

## Antes de subir un cambio

`./gradlew build` y `./gradlew runGameTestServer` deben pasar.
