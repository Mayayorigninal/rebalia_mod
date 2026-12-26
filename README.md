# Rebalia Mod

Mod de NPCs para Minecraft 1.21.1 con NeoForge: diálogos, rutinas, familia, oficios y economía, pensado para servidores de rol.

**Estado: 0.1.0, en construcción.** Por ahora solo existe la base: el mod carga, responde a `/rebalia version` y tiene pruebas automáticas. Todavía no hay NPCs.

## Compilar y probar

Hace falta Java 21.

| Comando | Qué hace |
|---|---|
| `./gradlew build` | Compila y revisa la procedencia de los archivos. El `.jar` queda en `build/libs` |
| `./gradlew runGameTestServer` | Corre las pruebas dentro del juego |
| `./gradlew runClient` | Abre Minecraft con el mod |
| `./gradlew runServer` | Abre un servidor. Pide aceptar el [EULA de Minecraft](https://www.minecraft.net/es-mx/eula) en `run/eula.txt` |
| `./gradlew runServer -PconFtb` | Lo mismo, con FTB Quests al lado |

## Licencia

[GPL-3.0](LICENSE). Puedes usar, cambiar y compartir el mod si mantienes la misma licencia y entregas el código.

- [Créditos](CREDITOS.md): qué proyectos usa y con qué permiso.
- [Procedencia](procedencia.csv): de dónde salió cada archivo que no es nuestro.
- [Cómo se hizo](COMO_SE_HIZO.md)
