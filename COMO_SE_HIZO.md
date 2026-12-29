# Cómo se hizo

- **Diseño:** el dueño del servidor Rebalia ([Mayayorigninal](https://github.com/Mayayorigninal)) decide qué hace el mod y aprueba sus reglas.
- **Código:** lo escribe Claude, la IA de Anthropic, a partir de esas decisiones. Los commits hechos con Claude lo indican.
- **Estudio previo:** antes de empezar se leyó código de MCA Reborn, Easy NPC y Lightman's Currency, entre otros. Lo que se copia o adapta queda en [`procedencia.csv`](procedencia.csv).
- **Dibujos:** piel, ojos, ropa y pelo son de MCA Reborn, importados con [`importar_apariencia_de_mca.py`](herramientas/importar_apariencia_de_mca.py). Los marcos de la ventana de diálogo los dibuja [`dibujar_ventana.py`](herramientas/dibujar_ventana.py), un programa escrito por Claude.
- **Monedas, cajero y buzón:** los dibuja [`dibujar_monedas.py`](herramientas/dibujar_monedas.py), escrito por Claude. Son provisionales.
- **Economía:** las reglas y el código son propios. De Lightman's Currency solo se estudió qué ofrece; no se copió nada.
- **Celular:** el marco, la pantalla de inicio y el modelo salen de Blockphone, traducidos y recortados. Lo que cambió en cada archivo está en `procedencia.csv`. De sus llamadas, mensajes y red social se vio cómo funcionan, y lo del servidor (`social/` y `llamadas/`) se escribió de cero. Las aplicaciones y todo lo del servidor son propios.
- **Voz de las llamadas:** `complementos/voz` es otro mod, MIT, que usa la API de Simple Voice Chat. Ese mod es de código cerrado: no hay nada suyo en este repositorio ni en los `.jar`, y Rebalia Mod funciona sin él.
- **Animaciones:** los gestos los escribió Claude a mano en [`npc.json`](src/main/resources/assets/rebalia_mod/animaciones/npc.json), con el formato de Blockbench, y los lee código propio. No hay ninguna librería de animación.
- **Editor:** se revisó qué opciones ofrece el de MCA Reborn para dar las mismas. La ventana y su código son propios.
- **Ropa que sube la gente:** se queda en la carpeta de cada servidor. No forma parte del mod ni se publica con él.
- **Sonidos de los oficios:** son los de Minecraft. El mod solo dice cuál suena y en qué momento.
- **Herramientas:** Java 21, NeoForge, ModDevGradle, JUnit y GameTest.

## Cómo se anota lo que viene de otro proyecto

1. El archivo de código empieza con `// Origen: <proyecto>, <archivo original>`.
2. Se agrega su línea en `procedencia.csv`: proyecto, licencia, archivo original, versión exacta, fecha y qué se cambió.
3. Las imágenes, sonidos y estructuras se registran siempre, aunque sean propias.
4. El proyecto aparece en [`CREDITOS.md`](CREDITOS.md).

La prueba `ProcedenciaTest` falla si falta alguno de esos datos. No puede adivinar de dónde salió un texto copiado sin la nota del paso 1, así que esa nota es obligatoria.
