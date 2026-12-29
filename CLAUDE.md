# Guía para trabajar en este repositorio

Mod de NPCs para NeoForge 1.21.1. Código, comentarios y documentos en español.

## Reglas

- **El repositorio es público.** No subas historia, misiones, diálogos ni NPCs reales de ningún servidor, ni nombres, correos o direcciones. Los ejemplos son inventados.
- **Nada de otro proyecto entra sin registro.** Sigue los pasos de `COMO_SE_HIZO.md`.
- **No se compila contra mods de código cerrado**, como FTB Quests. Con ellos se habla por comandos, o desde un mod aparte en `complementos/`.
- Archivos de menos de 400 líneas. Una condición o acción nueva es un archivo nuevo.
- Los valores que el dueño del servidor quiera ajustar van en `Ajustes`, no en el código.
- Los mensajes de error dicen qué está mal, dónde y cómo se arregla. Los lee gente que no programa.

## Cómo funciona

1. `config/rebalia_mod/` tiene archivos YAML: `caminos/`, `casas/`, `agendas/`, `dias/`, `dialogos/`, `repertorios/`, `prendas/` (con sus PNG), `apariencias/`, `tiendas/`, `cartas/`, `mente/`, `piezas/`, `bloques/`, `correcciones/`, `notas/` (el juego la escribe y no la lee) y `npcs/`. Son la única fuente de verdad; de los NPCs solo se guarda en el mundo quién murió (`Difuntos`) y lo que sienten (`Mentes`). `Carpeta` los lee, `Resolvedor` une a cada NPC con lo que nombra de otros, y sale un `Datos` que no cambia. Su formato está en `src/main/resources/assets/rebalia_mod/LEEME.md`.
2. `Planificador` convierte la agenda de cada NPC en el `Plan` de un día. Con la hora basta para saber dónde está alguien, sin moverlo. Antes `Agenda` escoge las horas según los `Dia` que toquen. La lluvia es lo único que cambia un plan a medio día: se corta en la próxima esquina, para que nadie salte, y quien no le teme conserva sus tramos.
3. `Poblacion` revisa dos veces por segundo quién tiene un jugador cerca. A ese `Vecino` le da un cuerpo (`NpcEntity`); a los demás se lo quita.
4. `Caminante` sigue el plan: o va de camino (`Marcha`) o está instalado en su lugar (`Instalador`). `Marcha` mueve el cuerpo «sobre rieles»: sin física, sin colisiones y sin la inteligencia de Minecraft, que son lo caro. Solo si algo tapa el camino, `Rodeo` usa el buscador de rutas normal. Para que no se encimen, `Cortesia` dice a quién rodear y quién cede en un cruce (el que va mejor de tiempo), y `Huecos` busca a un lado si el lugar ya está ocupado; de lejos no se hace ninguna de las dos. Las puertas las abre quien pasa y las cierra `Portero`, uno solo para todos.
5. Al hacerle clic a un NPC, `Charlas` abre una `Charla`: una `Conversacion` (qué se dice y qué se puede contestar, sin Minecraft) más una `Pantalla` (`EnVentana` o `EnElChat`). La computadora del jugador solo manda «turno 41, opción 2»; el servidor vuelve a comprobar todo. Mientras dura, `Vecino.atender` detiene al NPC tick por tick, así que nunca se queda parado de más. Su plan sigue corriendo: al soltarlo va a lo que toque a esa hora. Si pasa `dialogos.espera` sin que le contesten o le compren algo, se despide solo (`PruebasDeRetener`).
6. Lo que los NPCs recuerdan de un jugador (`Memoria`) se guarda en el archivo del jugador, junto a su inventario: si el servidor se cae, los dos vuelven al mismo momento y ningún premio se duplica.
7. `Ambiente` decide dos veces por segundo quién saluda, suelta una frase o empieza una charla (`EntreVecinos`). Las frases están en `Repertorio` y usan las mismas condiciones que los diálogos; gana la que cumple más (`Condicion.peso`) y `Dichas` evita que se repitan. El servidor solo manda el texto ya elegido (`Red.Decir`), para que nadie lea en su computadora frases que aún no le tocan.
8. Los gestos no los manda el servidor: `Presencia` los saca del reloj del mundo y del UUID, así que todos ven lo mismo. `Animaciones` lee sus movimientos de `animaciones/npc.json` (formato de Blockbench) y `ModeloNpc` los aplica. Solo a menos de 12 bloques usa `CuerpoDoblado`, con codos y rodillas.
9. El editor (`cliente/editor`) cambia el **texto del archivo**, no objetos: `Documento` lleva el texto y cómo deshacer, y `Hoja` lo cambia por rutas (`hoja.escribir("Marta", "nombre")`) sin tocar comentarios, comillas ni orden. Al guardar manda el texto completo; `Mesa` comprueba el permiso (`Editores`) y `Guardador` lee la carpeta entera con el cambio puesto, guarda una copia y escribe. Todo eso va en un hilo aparte y solo se pone en uso en el del servidor. La `huella` dice si alguien más lo cambió mientras tanto.
10. En el cliente, `Guardarropa` pinta cada persona en una celda de una sola textura (`Atlas`), para que cien NPCs se dibujen juntos.
11. La ropa del servidor la lee `Ropero` y su parte se llama `propia/<id>/<huella>`. `Partes` busca cada dibujo: los del mod en el `.jar` y los propios se los pide al servidor (`RedDePrendas`), una vez y solo si va a dibujarlos. Como el nombre lleva la huella, cambiar el PNG cambia la apariencia y todos lo vuelven a pedir. Nada que venga de fuera se guarda tal cual: `Dibujo` mira la cabecera, lee los píxeles y escribe un PNG nuevo, en la computadora de quien sube y otra vez en el servidor (`MesaDePrendas`).
12. `Plantilla` saca varios NPCs de uno: decide nombre, cara, cama y mesa, y `Guardador.guardarJuntos` escribe todos o ninguno.
13. Cómo trabaja alguien es su `Faena` (viaja como un número) y cómo camina, su `Andar`. El movimiento está en `npc.json`; `Talleres` pone el sonido y las partículas en los segundos que ahí se dicen, solo en el cliente.
14. Todo pago pasa por `Caja.hacer`: ensaya los pasos en una `Bolsa` (copia del inventario y del saldo), comprueba que el dinero cambie justo lo dicho y solo entonces lo pone en uso y lo anota en el `Libro`. Si algo falla devuelve el motivo y no cambia nada. **Nadie más mueve dinero.** La `Cuenta` está en el archivo del jugador, junto a su inventario, así que comprar, vender, depositar y retirar vuelven juntos si el servidor se cae.
15. Mandar dinero toca dos archivos, y por eso va por pasos (`Envios`, donde se explica el orden): cada `Giro` lleva un número y quien lo recibe recuerda el último de cada quien, así que no se cobra dos veces. Espera en un `Buzon` con archivo propio hasta que se guardó el archivo de quien lo recibió.
16. Al abrir una tienda o un cajero, `Mercado` manda la ventana ya calculada y otra vez cada que algo cambia. El cliente solo contesta «este renglón, tantas veces, a este precio» y el servidor vuelve a comprobar todo. `RevisionDeTiendas` y `RevisionDelMercado` (esta con las recetas de los mods) avisan si con los precios escritos se puede sacar dinero sin fin.
17. Una misión es solo un nombre: cómo va (`Misiones`) se guarda en la `Memoria` del jugador, así que funciona sin FTB Quests. Al cambiar, `PuenteDeMisiones` corre `ftbquests change_progress @s … "#nombre"` **como el jugador** (no acepta su UUID) y así avanza la misión de FTB que tenga esa etiqueta; `nombre_inicio` es opcional y se completa al empezarla. De vuelta, FTB avisa con una recompensa de comando `/rebalia mision …`. FTB lleva el avance por equipo: sus premios automáticos les llegan a todos los conectados del equipo. Para que cobre solo quien entrega, paga desde el diálogo.
18. `PremioDeMision` paga desde FTB: sin `repetible`, completo y una vez por jugador, para siempre; con `repetible`, cada vez pero dentro de los topes. Si el jugador está muerto, espera en su `Buzon`.
19. Una `Carta` es un archivo de `cartas/`. `enviar_carta` guarda un `Sobre` (cuál, de quién y qué día llega) en el archivo del jugador (`CartasGuardadas`); el texto se lee al abrirla. `Cartero` avisa cuando llega y hace sus acciones la primera vez que se abre, una sola vez.
20. Quien pelea, huye o regresa se baja de los rieles: `Caminante.apartar` le da un `Suelto` (`Pelea`, `Huida`, `Regreso`), que usa la física y el buscador de rutas de Minecraft, y al terminar vuelve a su rutina. `Vigilancia` busca peligros una vez por segundo con una sola lista para todos, y `Reacciones` hace lo que cada quien decide: `Peligros` (sin Minecraft) sortea entre lo que `mente/peligros.yml` da para esa `Situacion`, según su carácter, y lo que ahora se puede (`puede`). Quien no tiene mente siempre huye o siempre pelea. `Recado` es ir corriendo a algún lado. Los sustos de fuera (golpes, explosiones, disparos) le llegan por `Oidos` y por `NpcEntity.hurt`. Lo que puede perder alguien está en `Vida` y lo que usa, en `Combate`. `Animo` es lo que el cliente ve.
21. Al morir, `Difuntos` anota quién y cuándo. Según `al_morir`, a los días que diga `Ajustes` vuelve la misma persona, llega otra o nadie. `Relevo` escribe a esa otra **en el mismo archivo**: conserva id, rutina y oficio, y cambia nombre y cara; `MesaDeRelevos` lo guarda con copia, como el editor.
22. Quien tiene mente (`Alma.tipo`: `aldeano` o `enfocado`; los de `proposito` no) guarda en `Mente` su `Caracter`, sus `Vivencia`, sus `Lazo`, sus `Version` y su estrés. `Comunidad` es el pueblo entero y no usa Minecraft; `Platicas` es cómo se llevan al verse y `Chismes`, qué se cuentan. Vive en el mundo y no en el cuerpo: la clave es la persona y su relevo (`panadera~1`), así que quien llega a reemplazar a otro empieza de cero y los demás siguen recordando al de antes. Los jugadores son `@uuid`.
    - Lo que pasó de verdad es un `Suceso`, uno solo. Lo que cada quien cree es su `Version`: a quién culpa, qué tan exagerado, si lo vio o lo oyó y qué tan seguro está. Para castigar a alguien se pregunta `Version.acusa`, que nunca acepta un chisme ni una sospecha.
    - `Sentir` va del suceso a lo que alguien siente. Quien lo vive usa las `emociones` de `sucesos.yml`; los demás, `dano`, `valores` y cuánto quieren a la víctima. Un `Lazo` lleva aparte cariño, confianza, respeto, miedo y `gusta`.
    - `Caracter` suma `Capa`: lo propio (`Mente.propio`, lo único que se guarda), la familia y la fe. Las reparte `Pertenencia`. Los valores no son un enum: están en `mente/valores.yml`.
23. **La mente no trabaja cada tick.** El `Calendario` avanza solo con alguien conectado y cada jugador lleva su propio reloj; lo que se desvanece se calcula al leerlo. `Sentidos` junta una vez por hora del juego a quienes coinciden según su plan, aunque nadie los vea, y le cuenta a la comunidad lo que pasa: `paso(suceso, quién, víctima)`. Qué se siente con cada suceso está en `assets/rebalia_mod/mente/sucesos.yml`.
    - `Voluntad` es lo que alguien decide por su cuenta: una vez por hora del juego sale un `Cambio` (a dónde, cuándo y para qué, su `Proposito`), que `Planificador` mete en el plan como la lluvia: corta el paseo en la próxima esquina y después retoma. Una `Meta` es un propósito que se intenta varios días, como pedir perdón. Lo que hay que saber del mundo se lo da `Quehaceres`. Un cambio nuevo siempre empieza después de ahora y los de hoy no se borran: el plan se retoma por número.
    - `Amores` son las consecuencias de enamorarse. Lo que alguien le quiere decir a un jugador queda en `Mente.avisos` con el nombre de su momento en `piezas/`, y sale después del saludo. Lo que el dueño ajusta de la mente viaja en `Limites`.
    - `Semblante` es la emoción que se le nota a alguien (`npc.semblante()`), revisada una vez por segundo: es lo único de la mente que llega a la computadora del jugador. `Decires` arma con piezas lo que se dicen dos vecinos: un chisme (`v_*`) o un padre con su hijo (`p_*`). Ahí `Hablando` recibe lo `sabido` de esa plática en vez de averiguarlo.
24. `Interior` es lo único que ven los diálogos: lo que alguien siente por quien le habla. `Injerto` agrega «¿Cómo estás?» a los diálogos propios. `Corazones` manda a cada jugador un nivel de -10 a 10 y una flecha; el número exacto solo sale en `/rebalia mente ver`.
25. Lo que dice quien tiene mente se arma con `Pieza`: una frase por momento (`apertura`, `hecho`, `siento`…). `Hablando` lleva lo que dura una charla: el `Asunto` pendiente (algo importante que hizo el jugador y no han hablado), qué contestó y cómo lo tomó. Escoge entre lo que no le ha dicho (`LoDicho`) lo que cumple más condiciones, con un poco de suerte. Las condiciones de la plática (`trato`, `rol`, `voz`…) comparten un archivo, `DeLaPlatica`, y se pueden juntar en las mismas llaves. `RevisionDePiezas` comprueba que ninguna situación se quede sin frase.
    - Lo que el jugador contesta es una `Respuesta` (acción `responder`); lo que le hace desde el menú, una `AccionDelMenu` de `mente/acciones.yml`. `Intento` suma razones y sale un `Fin`. El menú viaja en `Red.Mostrar` con números desde 1000 y se contesta con el mismo `Responder`.
    - **Lo de pareja es solo entre adultos sin parentesco.** Lo deciden `Edades` y `Permiso`, se pregunta al armar el menú y al recibir la acción, y ningún archivo ni ajuste lo cambia. Todo lo nuevo de romance pasa por `Permiso.puedeHaberAmor`.
26. Una calle sabe cuánto mide (`Calle.ancho`), y cada vecino tiene su `lado`, de 0 a 1: `Ruta.carril` lo vuelve bloques a la derecha del centro. Al grabar un camino, `Grabacion` pregunta primero a `Carril` si es otra pasada de una calle que ya estaba; si no, `Calzada` busca las orillas por el suelo pisado y corrige el centro, y `Enlaces` la une con las que cruza. Esas tres solo ven el mundo por `Suelo`, así que se prueban sin Minecraft (`CalzadaTest`).
27. Una `Casa` (`casas/`) dice dónde se para la gente en su cama, su mesa y su puesto. `Enlazador` la vuelve puntos del mapa (`casa_3_cama_1`) y la une a la calle; esas calles agregadas no salen en `Caminos.tramos()`, que solo da las escritas, porque es lo que cambian la grabación y el editor. `Reparto` decide, antes de que `Resolvedor` arme las fichas, qué puntos son `cama`, `mesa` y `trabajo` para cada quien.
28. Lo que se dice viaja como `Trozo`: la frase escrita, su `Origen` (archivo, momento y código `c`) y cómo se llena. `Correcciones` la cambia **al decirla** y no toca el archivo: así `LoDicho` y `unica` siguen contando la original. Toda frase nueva que diga un NPC pasa por `contexto.correcciones().trozo(…)`. `Oidas` recuerda las últimas que leyó quien puede editar, `MesaDeFrases` guarda en `correcciones/frases.yml` y la ventana habla por `RedDeFrases`; sin ventana está `/rebalia frase`. Lo que se opina de una frase, la cambien o no, es una `NotaDeFrase` (`Motivo`, texto y su `Situacion`) y va a `notas/frases.yml`: **léelo antes de reescribir diálogos**. Los códigos de las piezas del mod no se cambian ni se repiten: `CorreccionesTest` lo revisa.
29. Con cada turno viaja `RedDeVecinos.DeQuien`: los datos de quien habla, que arma `Perfil` (sin Minecraft) como una lista de `Dato` (símbolo, texto y detalle). Para enseñar algo nuevo se agrega un `Dato` ahí; la red no cambia. Lo que se dicen queda en `Historial`, en el archivo del jugador; `Recordador` lo anota y lo enseña, y sus frases se corrigen igual que las recién oídas.
30. Lo que se lee va en `Parte`, con su `Clase`: `DICHO`, `RUMOR` (se lo contaron, o es un `{chisme}`; lo decide `Textos.clase`) o `EVENTO` (pasó de verdad). Nunca se le avisa al jugador si un rumor es cierto. Un evento entra por `Contexto.ocurrio` si lo hizo el diálogo, o por `Recordador.ocurrio` si pasó en el mundo; no es un `Dicho`, viaja en `DeQuien.ocurrido`. `Formato` les pone color y una marca en `Style.getInsertion()` para que la ventana los reconozca.
31. Cada línea del `Historial` guarda en `estaba` cómo se sentía quien la dijo. Se toma **antes** de decirla (`AlDecirlo.comoEsta`, en `Conversacion` y `Menu`), porque con solo saludar ya cambia el trato. `Razon` va en cada `Trozo`: qué pedía la pieza, su `voz` (de ahí sale el tono; si no la lleva no se inventa) y entre cuántas salió. El dato `porque` cuenta lo que esa persona se guarda y solo se manda a quien puede editar. Una condición nueva se explica sola si implementa `Condicion.explicar`; las de la plática llevan su renglón en `DeLaPlatica.QUE_ES`.

32. El celular (`celular/`) es la herramienta de quien arma el pueblo. `RedDelCelular` lleva todo: la ventana solo enseña lo que llega y contesta con números. La foto la entiende el servidor: `Camara` mira qué hay delante, `Reconocedor` dice para qué sirve un bloque (los de otros mods se enseñan en `bloques/`), `Explorador` recorre la casa desde su puerta (sin Minecraft: ve por `Vista`) y sale un `Visto` con opciones numeradas. `Escritorio` guarda como el editor. Los caminos se graban con la misma `Sesion` que `/rebalia camino`.
    - Lo abre cualquiera: `Abrir.edita` dice si además puede ver las herramientas. Lo de editar comprueba el permiso en cada mensaje; lo demás, `Celular.lleva`.
    - La ventana (`cliente/celular`) viene de Blockphone. Una aplicación es una `PantallaDeApp` y su línea en `Aplicaciones`; `AppDeVecinos` es el ejemplo. Pide sus datos en `alAbrir`, los recibe en `recibir` y dibuja en `x, y, ancho, alto` con `Trazos` y `Lista`. Si falla, se cierra sola. La cámara apunta con `Visor`, fuera de la ventana, y al llegar el `Visto` se abre la aplicación `camara`.

33. La red social y los mensajes están en `social/`. `Muro` y `Conversaciones` llevan las reglas sin Minecraft; `Almacen` los guarda con el mundo y las fotos aparte, una por archivo, en `<mundo>/rebalia_mod/fotos/`. Una foto es un `Album` de un cuadro y un video, de varios. Todo JPEG pasa por `Fotograma.leer`, que solo deja lo que hace falta para verlo, y `Subidas` lo sube y lo baja por pedazos, revisando quién puede verlo. Las fotos sin publicar nunca llegan al servidor. Los vecinos publican y comentan en `Vecindario`: solo adultos con mente, con frases de `piezas/red_social.yml` (momentos `publica`, `comenta` y `responde`, códigos con S). **Nada de esto da dinero ni premios.**
34. Las llamadas están en `llamadas/`. `Centralita` lleva quién habla con quién, sin Minecraft; `Telefonista` la une con el juego. Con video `LIGERO` solo viaja una `Pose` diez veces por segundo; con `REAL`, cada `Cuadro` pasa a los otros sin guardarse, con los topes de `Ajustes` (peso, cuadros por segundo y cuántas llamadas a la vez). Se mide con `/banco video`. La voz no está en este mod: Simple Voice Chat es de código cerrado. `Telefonista` solo anota en cada jugador (`VOZ`, `OYE`) el número de su llamada, y lo lee `complementos/voz`, otro mod con su propia licencia que no usa código de este: `./gradlew -p complementos/voz build`.

## Dónde está cada cosa

| Paquete | Contenido | ¿Usa Minecraft? |
|---|---|---|
| `datos` | Lectura de los archivos, mapa de caminos, y cambiarlos: `Hoja`, `Guardador`, `Copias` y `HojaDeCaminos` | No |
| `casas` | Las casas: lectura, puntos, unión con la calle y a quién le toca cada cama | No |
| `rutina` | El plan del día | No |
| `apariencia` | Catálogo de partes, dibujos de fuera, formas de caminar y mezcla de texturas | No |
| `dialogo` | Diálogos y repertorios: lectura, condiciones, acciones, memoria y el paso de una parte a otra | No |
| `mente` | Carácter, emociones, recuerdos, amistades, chismes y el pasado de un pueblo | No |
| `dinero` | Las reglas del dinero: valores, cobrar con cambio, cuentas, envíos, topes, existencias y lectura de `tiendas/` | No |
| `mercado` | Las monedas y el cajero como objetos, `Caja`, comprar y vender, ventanas abiertas, red (`RedDelMercado`) y registro | Sí |
| `editor` | Lo que el servidor hace con el editor: permiso, red (`RedDelEditor`), guardar (`Mesa`), subir ropa (`MesaDePrendas`) y sacar varios (`MesaDePlantillas`) | Sí |
| `combate` | Quién ve un peligro, pelear, huir, flechas y a quién atacar | Sí |
| `consola` | `./gradlew validar` | No |
| `celular` | Lo que el celular hace en el servidor: fotos, casas, caminos, vecinos, mapa y avisos | Sí |
| `social` | La red social, los mensajes y sus fotos, del lado del servidor | `Muro`, `Conversaciones`, `Album` y `Fotograma` no; lo demás sí |
| `llamadas` | Quién le llama a quién, y pasar el video | Solo `Telefonista` y la red |
| `mapeo` | Entender una casa desde su puerta. Solo `VistaDelJuego` y `Reconocedor` usan Minecraft | Casi nada |
| `cliente/celular` | La ventana del celular y sus aplicaciones | Sí |
| `poblacion` | Quién existe, quién tiene cuerpo y cuánto cuesta | Sí |
| `entidad` | El cuerpo: caminar, puertas, camas, asientos, obstáculos, miradas y qué gesto toca | Sí |
| `charla` | Hablar dentro del juego: quién habla con quién, ventana, chat, red, objetos y comandos. También lo que dicen solos | Sí |
| `cliente/editor` | La ventana del editor: una clase por pestaña y sus piezas (`Panel`, `Campo`, `Selector`, `Galeria`…) | Sí |
| `cliente/mercado` | Las ventanas de la tienda y del cajero | Sí |
| `cliente/piezas` | Botones, campos y colores que comparten las ventanas | Sí |
| `cliente` | El dibujo, las animaciones, los globos y la ventana de diálogo. Solo se carga en el juego, no en el servidor | Sí |
| `caminos`, `comandos` | `/rebalia` y marcar caminos caminando | Sí |
| `muestra` | El pueblo de prueba | Sí |

Lo que no usa Minecraft se prueba en `src/test` (JUnit, segundos). Lo demás, en `src/pruebas` (GameTest), que es un mod aparte, `rebalia_pruebas`, y también trae el banco de medición. Nada de eso va en el `.jar`.

## Pasos para los cambios más comunes

Busca siempre primero un vecino parecido y cópialo: cada tipo de cosa tiene un solo lugar.

**Agregar una condición o una acción de los diálogos**
1. Copia un archivo de `dialogo/condiciones` o `dialogo/acciones` (`Nivel` y `Sonido` son los más simples). `leer` valida y `seCumple` o `hacer` lo usa.
2. Anótala en `Condiciones` o `Acciones`, en orden alfabético.
3. Si necesita algo nuevo del juego, agrega un método a `Contexto` y complétalo en `ContextoDelJuego` y en `ContextoFalso` (pruebas).
4. Si nombra algo que debe existir, usa `lectura.nombre(campo, Menciones.Tipo.…)`. Lo revisa `RevisionDeDialogos` si está en los archivos, o `NombresDelJuego` si depende de los mods.
5. Si algo se cobra, `pide()` debe decirlo, para que la lista entera se haga o no se haga.
6. Agrega su renglón en `cliente/editor/Forma`, para que el editor la ofrezca con sus campos. Sin eso funciona, pero sale como texto.
7. Pruébala en `ConversacionTest.lasCondiciones` y agrégala a la tabla del `LEEME.md` de recursos.

**Agregar un campo a los NPCs**: léelo en `LectorDeFicha`, súmalo a `Leida` y a `Ficha`, y pásalo en `Carpeta.resolver`. Ponlo en `Hoja.ORDEN` y, si se debe cambiar desde el juego, en su pestaña: casi siempre es una línea `panel.campo("Título", new Campo(…))` como las de `Identidad`. La red no cambia. `Campos` avisa solo de los nombres mal escritos.

**Cambiar el combate**: qué se escribe, en `LectorDeCombate`; a quién atacan, en `Enemigos` y `Vigilancia.enemigoDe`; qué deciden, en `mente/peligros.yml` (una cosa nueva que hacer es un valor de `Reaccion` y su caso en `Reacciones.hacer`; las pruebas dejan casi una sola salida, ver `PruebasDeDecidir`); cómo pelean, en `Pelea`; cuánto aguantan, en `Golpes`; lo que llevan puesto, en `Equipo`; y su pestaña, en `cliente/editor/Peleas`. Lo que gritan es la lista `sustos` de los repertorios (`Suceso`). Míralo con `herramientas/guiones/combate.txt`. Después prueba varios días con `/banco vigilar` soltando zombis y esqueletos en el pueblo.

**Hacer algo fuera de la rutina** (seguir a alguien, entregarse): una clase que extienda `Suelto`, como `Huida`. Usa `irA`, `vaEnCamino` y `lejosDe`; `tick` devuelve false al terminar. Dásela con `npc.caminante().apartar(…)`.

**Cambiar las cartas**: el formato en `LectorDeCarta`, cuándo llegan en `Cartero`, la ventana en `cliente/VentanaDeCartas` y su pestaña en `cliente/editor/EscribirCarta`. Míralo con `herramientas/guiones/cartas.txt`, que hace una misión de principio a fin.

**Probar misiones con FTB Quests**: `./gradlew runServer -PconFtb`. Sus archivos van en `run/config/ftbquests/quests`, con `tags: ["nombre"]` en la misión. Por consola, `/banco hablar <npc> <jugador>`, `/banco elegir <jugador> <opción>` y `/banco como <jugador> <comando>` hacen lo que haría cada jugador.

**Cambiar cuánto pagan nuestras monedas en Selling Bin**: `src/main/resources/paquetes/selling_bin`. Es un paquete de datos que viene apagado, porque lo que paga no pasa por `Caja`.

**Cambiar lo que sienten**: el suceso, en `mente/sucesos.yml`; las reglas, en `Comunidad` y `Mente`. Después corre `PuebloTest`, que vive 60 días en 20 pueblos de 50: un cambio pequeño puede dejar a todos peleados o enterados de todo, y ahí se ve. Un suceso nuevo se cuenta con `poblacion.sentidos().paso("nombre", quien, vecino)`. Míralo con `herramientas/guiones/mente.txt`. Si cambia lo que se guarda, sube `Archivo.VERSION` y sigue leyendo lo de antes.

**Agregar frases**: un renglón en `assets/rebalia_mod/piezas/`, con un código `c` nuevo (los que no vienen del mapa de diálogos empiezan con G, K, D o S). Si algo lo diría cualquiera, va en `todos.yml` o `acciones.yml` y no lleva `voz`, `fe` ni huecos que a veces no se llenan. Corre `PiezasTest`.

**Agregar una acción al menú**: un renglón en `mente/acciones.yml` y sus cuatro respuestas en `piezas/acciones.yml`. No lleva código, salvo que pida algo nuevo (`Pide` y `Permiso`).

**Agregar una condición de la plática**: su valor en `Hablando.campo` y su renglón en `DeLaPlatica.CAMPOS` y en la tabla del `LEEME.md`.

**Agregar un campo a las tiendas**: léelo en `LectorDeTienda`, súmalo a `Tienda` o a `Renglon`, úsalo en `Tratos`, ponlo en `cliente/editor/Tiendas` y en la tabla de «Tiendas» del `LEEME.md` de recursos. Si el jugador debe verlo, va también en `RedDelMercado.Oferta`.

**Cobrar o pagar desde código nuevo** (una misión, una multa): `Caja.cobrar(jugador, cantidad, con, detalle)` y `Caja.pagar(…, tope)`. Devuelven null si se hizo. Si además se entrega o se quita algo, usa `Caja.hacer` con todos los pasos juntos. Si es un premio nuevo, el dueño del servidor lo aprueba antes. Después de tocar algo de `dinero` o `Caja`, prueba caídas de verdad: `/banco jugadores 6`, `/banco dinero`, `kill -9` al servidor, ábrelo otra vez, `/banco jugadores 6` y `/banco dinero contar`, que debe dar lo mismo. Necesita una tienda `banco` que venda y compre pan a 3 con `tope: 0`, y `tope_total = 0`.

**Cambiar las ventanas del dinero**: `cliente/mercado`. Míralas con `herramientas/guiones/mercado.txt`, y la pestaña del editor con `tiendas.txt`.

**Cambiar el editor**: copia un campo parecido. `escribir(texto, ruta)` es para lo que se teclea y `cambiar(hoja -> …)` para lo que agrega o quita renglones. Una pestaña nueva extiende `Pestana` y se anota en `Editor`. En un `Panel`, una pieza con ancho 0 ocupa lo que sobre. Míralo con `./gradlew runClient -Pguion=herramientas/guiones/editor.txt`: hace clic en los botones por su texto y toma capturas. Borra antes `run-cliente/config/rebalia_mod` para empezar de cero.

**Cambiar cómo se mueve un gesto**: edita `assets/rebalia_mod/animaciones/npc.json`. Los huesos son `head`, `rightArm`, `rightElbow`, `leftArm`, `leftElbow`, `rightLeg`, `rightKnee`, `leftLeg` y `leftKnee`, en grados. Si de lejos, sin codos, se ve mal, agrega otra que termine en `_de_lejos`. Míralo con `./gradlew runClient -Pguion=herramientas/guiones/gestos.txt`; `platica.txt` muestra un saludo, una charla y la lluvia. En el juego abierto, F3+T vuelve a leer el archivo.

**Agregar un gesto**: un valor en `Gesto`, su animación con el mismo nombre en minúsculas en `npc.json`, y cuándo se hace en `Presencia.toca`.

**Agregar una forma de trabajar o de caminar**: un valor al final de `Faena` o de `Andar` (su orden viaja por la red). La faena lleva además su animación en `npc.json`, con `sound_effects` y `particle_effects` si suena o salta algo. Míralas con `herramientas/guiones/oficios.txt`.

**Agregar un campo a las prendas**: léelo en `Ropero`, súmalo a `Prenda`, ponlo en `SubirPrenda` y `DatosDePrenda`, y en `RedDelEditor.Subir` si se escribe al subirla. Míralo con `herramientas/guiones/prendas.txt`; `dibujos` crea los PNG de prueba y `soltar` hace como si se arrastraran a la ventana.

**Probar con el juego conectado a un servidor aparte**, que es como lo usa la gente: abre `./gradlew runServer` y luego `./gradlew runClient -Pservidor=localhost -Pguion=…`. En cuanto entre, dale permiso desde la consola con `op Dev`.

**Agregar un tipo de día**: no lleva código, es un archivo en `dias/`. Cuándo toca lo decide `Dia`.

**Cambiar el nombre o el dibujo de una moneda**: el nombre está en `lang/`, el dibujo en `herramientas/dibujar_monedas.py`, y cómo se llama el dinero en los mensajes, en `Ajustes`. No cambies `moneda_t1` a `moneda_t4`: con ese nombre están guardadas en los mundos.

**Agregar frases al pueblo de prueba**: `assets/rebalia_mod/muestra/repertorios`. Un archivo nuevo se anota en `Habitantes`.

**Agregar un ajuste**: una constante en `Ajustes` (servidor) o `AjustesDelCliente` (cada jugador), con su explicación.

**Agregar una aplicación al celular**: copia `AppDeVecinos`, ponla en `Aplicaciones` y, si necesita datos nuevos, agrega un `record` a `RedDelCelular` con su línea en `registrar` y sube `VERSION`. Las pruebas del servidor están en `PruebasDelCelular` (herramientas) y `PruebasDeLaRedSocial` (lo de cualquier jugador).

**Agregar un comando**: un archivo `Comando…` y su línea en `Comandos.registrar` y en `Comandos.ayuda`.

**Mandar algo nuevo por la red**: un `record` en `charla/Red` con su `CODEC`, y sube `VERSION`. Lo que llega del jugador no se cree: se comprueba.

**Cambiar cómo se ve la ventana**: los marcos se dibujan con `Marco`, nunca con `blitSprite`: repite el centro en cuadritos, son cientos de envíos por cuadro y en una computadora modesta se caen los FPS. Mídelo con `herramientas/guiones/cuadros_de_ventanas.txt`. colores en `herramientas/dibujar_ventana.py`, medidas en `VentanaDeDialogo`. Míralo con `./gradlew runClient -Pguion=herramientas/guiones/dialogos.txt`; sin pantalla, con `xvfb-run -a` delante. Las capturas quedan en `run-cliente/screenshots`.

**Cambiar algo del pueblo de prueba**: edificios en `muestra/Pueblo` y `Edificios`, gente en `Habitantes`, diálogos y tiendas en `assets/rebalia_mod/muestra`.

**Probar algo dentro del juego**: una `@GameTest` en `src/pruebas`, con su propio `batch`. `Escenario` escribe los archivos (quien no diga su `tipo` queda sin mente, para que no estorbe) y `JugadorFalso` camina, hace clic (`hablarCon`), contesta (`elegir`) y guarda lo que le dicen. Para ver un caso a mano: `./gradlew runServer`, y por consola `/banco jugadores 1`, `/banco hablar id_del_npc`, `/banco cajero x y z` y `/execute as Falso0 run …`.

**Archivos que rompen `CarpetaTest`**: los tres primeros bloques `yaml` del `LEEME.md` se cargan tal cual, el cuarto como diálogo, el séptimo como el de las misiones, el octavo como repertorio y el noveno como piezas. Los `yml` son, en orden, el de `prendas/`, el de `dias/`, su agenda, el de `cartas/`, el de `tiendas/`, el de la mente de un NPC, el de `mente/sucesos/` y el del guardia. Si cambias el ejemplo, debe seguir funcionando.

## Rendimiento

- Meta: 100 NPCs en menos de 3 ms por tick de servidor, 200 sin cuerpo en menos de 0.5.
- En el servidor de pruebas: `/banco jugadores 10`, `/banco medir 24000 nombre` y `/tick sprint 24000`. `/banco vigilar` anota lo que un jugador notaría: saltos, retrasos, gente atorada, encimada o puertas abiertas. `/banco charlas` le habla varias veces a cada vecino y dice cuántos no contestan bien.
- Dos mediciones iguales varían hasta 0.3 ms. Compáralas en la misma corrida y repítelas.
- El tick más pesado es el autoguardado de Minecraft: sale igual sin NPCs.
- Después de tocar cómo caminan, deja correr 200 NPCs varios días con `/banco vigilar`. Las fallas raras salen una vez por día y son casi siempre alguien que aparece junto a una puerta.
- `setPos` hacia un chunk sin cargar obliga a cargarlo: revisa antes `isPositionEntityTicking`.
- Para medir junto a otros mods, escribe antes `/gamerule doDaylightCycle true`: Puzzles Lib y oωo detienen el reloj cuando el juego se abre desde Gradle.

## Antes de subir un cambio

`./gradlew build runInstalado` debe pasar. Corre las mismas pruebas que `runGameTestServer`, pero con el `.jar` ya armado, y encuentra fallas que en desarrollo no se ven: de una librería que va dentro del `.jar` solo se pueden usar los paquetes que su `module-info` exporta.

`neo_version` es la versión más vieja de NeoForge en la que el mod funciona, no la más nueva. Súbela solo si hace falta algo que trae una posterior.
