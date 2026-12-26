# Guía para trabajar en este repositorio

Mod de NPCs para NeoForge 1.21.1. Código, comentarios y documentos en español.

## Reglas

- **El repositorio es público.** No subas historia, misiones, diálogos ni NPCs reales de ningún servidor, ni nombres, correos o direcciones. Los ejemplos son inventados.
- **Nada de otro proyecto entra sin registro.** Sigue los pasos de `COMO_SE_HIZO.md`.
- **No se compila contra mods de código cerrado**, como FTB Quests. Con ellos se habla por comandos.
- Archivos de menos de 400 líneas. Una condición o acción nueva es un archivo nuevo.
- Los valores que el dueño del servidor quiera ajustar van en `Ajustes`, no en el código.
- Los mensajes de error dicen qué está mal, dónde y cómo se arregla. Los lee gente que no programa.

## Cómo funciona

1. `config/rebalia_mod/` tiene archivos YAML: `caminos/`, `agendas/` y `npcs/`. Son la única fuente de verdad; en el mundo no se guarda nada. `Carpeta` los lee y da un `Datos` que no cambia. Su formato está en `src/main/resources/assets/rebalia_mod/LEEME.md`.
2. `Planificador` convierte la agenda de cada NPC en el `Plan` de un día. Con la hora basta para saber dónde está alguien, sin moverlo.
3. `Poblacion` revisa dos veces por segundo quién tiene un jugador cerca. A ese `Vecino` le da un cuerpo (`NpcEntity`); a los demás se lo quita.
4. `Caminante` sigue el plan: o va de camino (`Marcha`) o está instalado en su lugar (`Instalador`). `Marcha` mueve el cuerpo «sobre rieles»: sin física, sin colisiones y sin la inteligencia de Minecraft, que son lo caro. Solo si algo tapa el camino, `Rodeo` usa el buscador de rutas normal.
5. En el cliente, `Guardarropa` pinta cada persona en una celda de una sola textura (`Atlas`), para que cien NPCs se dibujen juntos.

## Dónde está cada cosa

| Paquete | Contenido | ¿Usa Minecraft? |
|---|---|---|
| `datos` | Lectura de los archivos, mapa de caminos, edición de `caminos/` | No |
| `rutina` | El plan del día | No |
| `apariencia` | Catálogo de partes y mezcla de texturas | No |
| `consola` | `./gradlew validar` | No |
| `poblacion` | Quién existe, quién tiene cuerpo y cuánto cuesta | Sí |
| `entidad` | El cuerpo: caminar, puertas, camas, asientos, obstáculos | Sí |
| `cliente` | El dibujo. Solo se carga en el juego, no en el servidor | Sí |
| `caminos`, `comandos` | `/rebalia` y marcar caminos caminando | Sí |
| `muestra` | El pueblo de prueba | Sí |

Lo que no usa Minecraft se prueba en `src/test` (JUnit, segundos). Lo demás, en `src/pruebas` (GameTest), que también trae el banco de medición. Nada de eso va en el `.jar`.

## Rendimiento

- Meta: 100 NPCs en menos de 3 ms por tick de servidor, 200 sin cuerpo en menos de 0.5.
- En el servidor de pruebas: `/banco jugadores 10`, `/banco medir 24000 nombre` y `/tick sprint 24000`. `/banco vigilar` anota lo que un jugador notaría: saltos, retrasos, gente atorada o puertas abiertas.
- Dos mediciones iguales varían hasta 0.3 ms. Compáralas en la misma corrida y repítelas.
- El tick más pesado es el autoguardado de Minecraft: sale igual sin NPCs.
- Después de tocar cómo caminan, deja correr 200 NPCs varios días con `/banco vigilar`. Las fallas raras salen una vez por día y son casi siempre alguien que aparece junto a una puerta.
- `setPos` hacia un chunk sin cargar obliga a cargarlo: revisa antes `isPositionEntityTicking`.

## Antes de subir un cambio

`./gradlew build` y `./gradlew runGameTestServer` deben pasar.
