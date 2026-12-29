# Los NPCs de este servidor

Todo lo que hacen los NPCs está en esta carpeta, en archivos de texto. Se pueden cambiar dentro del juego con `/rebalia editar`, o aquí mismo con el servidor abierto: guarda el archivo y escribe `/rebalia recargar`. Si algo está mal escrito, el comando dice en qué archivo y en qué línea, y ese NPC sigue como estaba.

| Carpeta | Qué lleva |
|---|---|
| `caminos/` | Los lugares con nombre y por dónde se camina entre ellos |
| `agendas/` | Qué hace alguien a cada hora del día |
| `dias/` | Días distintos a los demás: de mercado, de descanso, de fiesta |
| `dialogos/` | Lo que alguien dice y lo que se le puede contestar |
| `repertorios/` | Lo que alguien dice sin que le hablen: saludos, frases sueltas y charlas con otros vecinos |
| `tiendas/` | Lo que alguien vende y compra, y a qué precio |
| `cartas/` | Cartas que un NPC puede mandarle a un jugador |
| `npcs/` | Una persona por archivo: su nombre, su agenda, sus lugares, su diálogo, su repertorio, su tienda y cómo se ve |
| `mente/` | Cómo sienten y hablan los que tienen [mente](#mente). Vacía, usan lo que trae el mod |
| `prendas/` | Ropa, peinados y skins que suben ustedes |
| `apariencias/` | Apariencias guardadas, para volver a usarlas en otro NPC |
| `copias/` | Cómo estaba cada archivo antes de cada cambio hecho dentro del juego |
| `ajustes.toml` | Distancias, cantidades y límites del servidor |

Puedes hacer subcarpetas, por ejemplo `npcs/puerto/`. Para verlo funcionando, en un mundo plano de prueba escribe `/rebalia prueba poblado 40 confirmar` y mira los archivos que aparecen aquí.

## Editar dentro del juego

`/rebalia editar` abre la lista de NPCs, diálogos, rutinas, días, frases, tiendas, ropa y apariencias. También puedes agacharte y hacer clic derecho en un NPC para abrir el suyo.

- **NPC aquí** crea uno donde estás parado. **Copiar** hace otro igual con otro nombre.
- **Sacar varios** hace hasta 50 de uno solo. Trabajan y hablan como él, pero cada quien tiene su nombre, su cara y su cama. Si su cama es `casa_1_cama`, a los demás les toca una libre que se llame igual salvo el número: `casa_2_cama`, `casa_3_cama`. Si no hay camas para todos, avisa y no crea a nadie. Si no te gustan, **Borrarlos** los quita.
- Las pestañas cambian su nombre, su cuerpo, su ropa, su pelo, su rutina, su diálogo, sus frases y su tienda. Arrastra el dibujo para girarlo y usa la rueda para acercarlo.
- **Texto** es el archivo tal cual. Lo que cambies en las otras pestañas conserva tus comentarios y el orden de lo que escribiste a mano.
- **Guardar** revisa todo antes de escribir. Si algo está mal, no se guarda y dice qué corregir. Si está bien, se ve al momento, sin recargar.
- **Versiones** enseña cómo estaba antes de cada cambio, quién lo cambió y cuándo, para volver a eso. Se guardan 30 por archivo; el número está en `ajustes.toml`.
- Si dos personas cambian el mismo archivo a la vez, la segunda recibe un aviso y elige con cuál quedarse.

### Corregir una frase que no te gusta

Mientras hablas con un NPC, si puedes editar verás un lápiz pequeño en la esquina superior derecha del cuadro de diálogo para corregir esa frase al momento. También puedes ver las últimas 20 que oíste (incluyendo globos) desde el botón **Últimas frases** en `/rebalia editar`, o escribiendo `/rebalia frase` en el chat. En cualquiera de los dos puedes:

- **Corregir**: pone la frase en el chat para que la cambies y presiones Enter. Lo que va entre llaves, como `{jugador}`, lo llena el juego: puedes moverlo o quitarlo, pero no poner uno que la frase no tenía, salvo `{jugador}` y `{npc}`.
- **No me gusta**: la marca para rehacerla después. Mientras, solo la dicen si no les queda otra que venga igual de bien al caso.
- **Volver a la de antes**: quita la corrección y la marca.
- **Explicar**: dice qué tiene de malo, con un clic en los motivos o con tus palabras, aunque dejes la frase igual.

Si una respuesta se armó con varias frases, cada una sale en su propio renglón. El cambio se oye desde la próxima vez, sin recargar, y vale para todos los que dicen esa frase. Queda en `correcciones/frases.yml`, con su código, lo que decía y lo que dice; el archivo original no se toca:

```
correcciones:
  - {c: T1, m: apertura, archivo: piezas/todos.yml, antes: "Hola. ¿Vienes de lejos?", ahora: "Hola. ¿Vienes de paso?", quien: Ana}
  - {archivo: dialogos/panadera.yml, antes: "¿Qué se te ofrece?", no_me_gusta: sí, quien: Ana}
```

Lo que explicas queda en `notas/frases.yml`, junto con el momento en que se dijo: lo que se habían dicho antes, cómo se sentía, cómo se llevaban y por qué salió esa frase. El juego no lo usa; es para quien después la reescriba, que así no tiene que haber estado ahí. Puedes borrar las que ya atendiste.

Si después cambias esa frase en su propio archivo, la corrección deja de aplicarse, porque ya no dice lo mismo.

### Lo que han hablado

Lo que cada jugador habla con cada NPC se guarda, con sus respuestas y el día en que fue. `/rebalia historial` lo enseña, y lo puede leer cualquiera. Quien puede editar corrige ahí mismo las frases viejas. Se guardan las últimas 80 con cada quien; el número es `frases.historial` en `ajustes.toml`.

Arriba de cada frase va cómo estaba al decirla: su emoción, cómo es, el tono y cómo se llevaba contigo. Es lo que sentía en ese momento, no lo de ahora. El tono es el que está escrito: si la frase es para quien habla con ironía dice «Con ironía», si es un chiste, «En broma», y si la diría cualquiera, «Sin tono propio». Quien puede editar ve además, al poner el ratón encima, por qué salió esa frase: qué pedía, y entre cuántas que venían igual al caso se escogió por suerte. Las frases que se dijeron antes de la 0.9.0-prueba.3 no lo tienen.

Ahí y en la ventana se distinguen tres cosas:

- **Lo que alguien dice**, de lo que vio, hizo o siente. Va en el color de siempre.
- **Un rumor**: lo que le contaron, y todo `{chisme}`. Va en morado y avisa que puede no ser cierto; nunca dice si lo es.
- **Algo que pasó de verdad**: un golpe, un abrazo, un regalo, un pago, una misión. Va en verde y aparte, porque no lo dice nadie.

Cómo se cuenta lo que pasó está en `paso` y `no_paso` de cada acción de `mente/acciones.yml`, y en `lo_que_hiciste` de `mente/sucesos.yml`. Un suceso sin `lo_que_hiciste` no sale.

### Quién puede editar

Puede editar quien administra el servidor y quien esté en la lista: `/rebalia editores agregar Ana`. Un mod de permisos también puede darlo con `rebalia_mod.editar`. Un diálogo puede dar objetos y ejecutar comandos, así que agrega solo a gente de confianza.

### Subir ropa, peinados y skins

En las pestañas **Ropa** y **Pelo**, **＋ Subir** acepta un PNG de tu computadora, uno arrastrado a la ventana o un enlace. Tiene que medir 64×64 y estar dibujado como una skin de Minecraft: lo que no sea ropa va transparente. También sirven las antiguas de 64×32 y las de brazos delgados.

- **Ropa** se pone sobre la piel del NPC. **Pelo** reemplaza su peinado; si está dibujado en grises toma el color de pelo de cada quien. **Skin** cubre todo el cuerpo.
- Antes de subirla la ves puesta. Después aparece en la sección «De Rebalia» y cualquiera que edite puede usarla.
- Las **etiquetas** sirven para vestir a muchos: con `ropa: gala`, a cada NPC le toca al azar una prenda con esa etiqueta. Si la etiqueta es un oficio, como `panadero`, quien la lleve también trabaja así.
- Una prenda no se puede borrar mientras alguien la use. El aviso dice quién.

Sube solo dibujos que puedas usar: cada jugador que vea al NPC los descarga.

En **Cuerpo**, **Usar guardada** abre las apariencias guardadas. Ahí también se guarda la del NPC que estás editando. **Exportar skin** la saca como un PNG que puede usar un jugador. Ponérsela a otro la copia: si después cambias la guardada, él sigue igual.

A mano es lo mismo. El dibujo va en `prendas/vestido_azul.png` y junto a él `prendas/vestido_azul.yml`. Sin ese segundo archivo, el dibujo es ropa para todos.

```yml
nombre: Vestido azul
tipo: ropa        # ropa, pelo o skin
genero: mujer     # mujer, hombre o todos
etiquetas: [gala, fiesta]
autor: Ana
```

## Celular

`/rebalia celular` te da uno, y clic derecho lo prende. También está en la pestaña de Rebalia del modo creativo. Para venderlo, ponlo en una [tienda](#tiendas) con el precio que quieras: `{objeto: rebalia_mod:celular, precio: 50}`.

Tiene dos modos, que se escogen en su configuración: **estándar**, para cualquiera, y **edición**, solo para quien puede [editar](#quién-puede-editar). Para usarlo hay que llevarlo consigo.

### Modo estándar

- **Red social**: publicar texto, fotos y videos, reaccionar y comentar. Se puede ver todo, solo lo de jugadores o solo lo de vecinos. Cada quien borra lo suyo, y un operador, cualquier cosa.
- **Mensajes**: se le puede escribir y mandar fotos también a quien no está conectado.
- **Llamadas**: hasta cuatro personas, con video ligero (no viaja imagen, cada computadora dibuja al otro) o real.
- **Banco**: cuánto tienes en tu cuenta y mandarle a alguien. Para sacar o meter monedas hace falta un [cajero](#cajero).

Las fotos se quedan en la computadora de quien las toma. Al servidor solo llega lo que se publica o se manda, y queda en `rebalia_mod/fotos/`, en la carpeta del mundo.

También publican los vecinos adultos con [mente](#mente), y comentan lo de los jugadores según cómo se lleven con ellos. Lo que dicen está en `piezas/red_social.yml`. Nada de esto da dinero ni premios.

En `ajustes.toml`, la parte `celular` dice cuánto publican y comentan los vecinos (con 0, nunca), cuánto dura un video, cuánto se guarda y cuántas llamadas pueden llevar video real. Con `red_social = false` se apaga entera.

### Modo edición

- **Cámara**: apunta a la puerta de una casa y toma la foto. El mod entiende la casa entera (camas, sillas, puestos de trabajo y por dónde se camina) y la guarda en [`casas/`](#casas). Después, otra foto a su puerta deja decir quién vive o trabaja ahí.
- **Caminos**: graba una calle mientras la caminas, sin escribir comandos. Con una pasada basta: el mod mide su ancho.
- **Vecinos**: qué hace cada quien, a cuántos bloques está y su día. Desde ahí se le edita o se llega con él.
- **Casas**, **Mapa** y **Avisos**: las casas que hay y quién vive en cada una, el pueblo visto desde arriba, y lo que conviene arreglar.

Los muebles de otros mods no los reconoce solo. Tómale una foto a uno y dile qué es: queda en `bloques/ensenados.yml` como `"otro_mod:silla": asiento`. Puede ser `asiento`, `guardar`, `nada` o un oficio, como `herrero`.

## Marcar caminos

Es más fácil dentro del juego:

1. `/rebalia camino editar puerto` elige el archivo `caminos/puerto.yml`.
2. Párate en un lugar y escribe `/rebalia camino grabar casa_1_mesa`.
3. Camina hasta el otro lugar, pasando por las puertas, y escribe `/rebalia camino terminar plaza`.
4. `/rebalia camino listo` cuando acabes.

Mientras editas ves los caminos: verde si se puede ir y volver, rojo si algo estorba o un escalón pasa de un bloque, amarillo en cada punto. Las líneas blancas son las orillas de la calle. También hay `punto`, `mirar`, `sirve_para`, `unir`, `borrar` y `deshacer`.

- **Calles anchas:** basta caminarlas una vez, aunque sea por una orilla. El mod busca hasta dónde sigue el mismo suelo a los dos lados, anota el ancho y lleva el camino al centro. Los vecinos se reparten por toda la calle.
- **Carriles:** si la calle tiene suelos distintos, camínala otra vez por el otro carril. No hace otra calle: ensancha la que ya estaba.
- **Cruces:** una calle nueva se une sola con las que cruza y con la calle en la que empieza o termina.
- `grabar` y `terminar` también sirven sin nombre. Escribe uno solo cuando el lugar te importe, como la puerta de una casa: esos puntos no se mueven.

Así queda el archivo:

```yaml
mundo: minecraft:overworld
puntos:
  plaza: {en: [0, 64, 0], radio: 4, se_llama: la plaza}
  muelle: {en: [30.5, 63, 2.5], se_llama: el muelle}
  horno: {en: [-20.5, 64, 3.5], mira: 180, techo: sí}
  casa_1_puerta: {en: [10.5, 64, 5.5], estrecho: sí}
  casa_1_mesa: [9.5, 64, 8.5]
  casa_1_cama: [12.5, 64, 9.5]
caminos:
  - [plaza, casa_1_puerta, casa_1_mesa, casa_1_cama]
  - [horno, plaza, muelle]
```

- `radio`: quienes vienen aquí se reparten en ese círculo en vez de amontonarse.
- `mira`: hacia dónde voltea quien llega, en grados. 0 es sur, 90 oeste, 180 norte y 270 este.
- `estrecho`: es una puerta o un pasillo, y se cruza por el centro.
- `techo`: ahí no llueve. Se anota solo al marcar el lugar. Si después construyes o quitas un techo, `/rebalia camino techos` revisa los que tengas cerca, del archivo que estás editando.
- `ancho`: cuánto mide la calle, de orilla a orilla: `- {por: [plaza, muelle], ancho: 5}`. Sin él, todos van cerca del centro.
- `se_llama`: cómo lo dice la gente. Con él, bajo el nombre de quien va para allá se lee «rumbo al muelle».
- `sirve_para`: qué necesidad se quita yendo ahí: `fe` en un templo, `tranquilidad` en un mirador, `novedad` en un mercado, `compania` en una taberna o `familia`. Quien tiene [mente](#mente) va por su cuenta cuando le hace falta. Por ejemplo, `sirve_para: [fe, tranquilidad]`.

Los NPCs abren y cierran puertas de madera y rejas. No usan escaleras de mano.

## Casas

Marcar punto por punto cada cama y cada silla es lento. Con una casa en `casas/`, basta con que el vecino diga `vive: casa_3` y `trabaja: panaderia`: la cama, la mesa y el puesto le tocan solos. Un archivo puede tener muchas casas, como `casas/centro.yml`:

```
mundo: minecraft:overworld
casa_3:
  se_llama: la Casa 3
  caja: [[10, 63, 4], [18, 70, 12]]
  puertas: [[14, 64, 4]]
  camas: [[11, 64, 10], [13, 64, 10]]
  asientos: [[12, 64, 6]]
  pasillos:
    - [[14, 64, 3], [14, 64, 4], [14, 64, 6], [12, 64, 6]]
    - [[14, 64, 6], [13, 64, 10], [11, 64, 10]]
panaderia:
  se_llama: la panadería
  puertas: [[24, 64, 4]]
  puestos: [{en: [26, 64, 8], mira: 90, de: panadero}]
```

- Cada posición es **donde se para la persona**, a dos bloques o menos de su cama o de su silla. Con números enteros es el centro de ese bloque.
- `caja`: dos esquinas opuestas de la casa. Adentro no llueve.
- `camas`: cada una es un lugar para alguien. Si viven más personas que camas, el servidor avisa.
- `puestos`: `de` es un oficio, como `panadero`. Se le da primero a quien sabe hacerlo, y quien no tiene oficio trabaja de lo que toque en su puesto.
- `pasillos`: por dónde se camina adentro, empezando afuera de la puerta. Sin ellos se va derecho desde la primera puerta.
- La casa se une sola a la calle más cercana, a 24 bloques o menos. Si prefieres hacerlo a mano, usa `casa_3_puerta_1` en un camino y el mod ya no la une.

En la agenda se escribe `casa`, `cama`, `mesa` y `trabajo`, y para cada quien son los suyos. Lo que diga en `lugares` gana. Cada mueble también es un punto del mapa: `casa_3_cama_1`, `casa_3_asiento_1`, `casa_3_puesto_1`.

## Agendas

```yaml
variacion: 20
horas:
  - {hora: 6:00, hacer: comer, en: mesa, mano: minecraft:bread}
  - {hora: 7:00, hacer: trabajar, en: trabajo}
  - {hora: 18:00, hacer: pasear, en: [plaza, muelle], pausa: 10-40}
  - {hora: 21:00, hacer: dormir, en: cama}
```

- `hacer` puede ser `esperar`, `trabajar`, `pasear`, `sentarse`, `comer` o `dormir`.
- `en` es un punto del mapa o un apodo, como `mesa`. Cada NPC dice en `lugares` cuál es la suya.
- Para dormir usa la cama libre más cercana al punto, y para comer o sentarse, el escalón más cercano. Si no hay, se acuesta en el suelo o se queda de pie.
- `variacion`: minutos del juego que cada quien puede salir tarde, para que no salgan todos a la vez.
- `pausa`: segundos que se queda en cada lugar al pasear.
- `mano`: lo que lleva. Con `nada`, las manos vacías.
- `faena`: cómo trabaja, si su ropa no lo dice. Se mueve, suena y salta lo que toca: `manos`, `martillar`, `clavar`, `amasar`, `mezclar`, `cortar`, `cosechar`, `picar`, `barrer`, `pescar`, `leer`, `escribir`, `atender` o `vigilar`. Un herrero martilla y un panadero amasa sin tener que decirlo.
- `se_lee`: lo que dice bajo su nombre mientras lo hace, como `se_lee: comprando pan`. Si falta, se deduce de lo que hace.
- `aunque_llueva: sí`: sigue paseando bajo la lluvia, como una ronda de guardias. Los demás se van al lugar con techo más cercano de los suyos y vuelven cuando escampa. Quien trabaja a la intemperie se queda.

### Días distintos

Cada archivo de `dias/` es un tipo de día. Este es `dias/mercado.yml`:

```yml
nombre: Día de mercado
cada: 7
empieza: 7
```

| Campo | Qué hace |
|---|---|
| `cada`, `empieza` | Toca cada tantos días, desde ese. Los días son los que cuenta F3 y cambian al amanecer |
| `probabilidad` | Toca por suerte: con 5, unos cinco días de cada cien. Con `cada_quien: sí`, la suerte de cada NPC es distinta, como al enfermarse |
| `fechas` | Días sueltos, como `[40, 41]` |

Si no lleva nada de eso, solo toca cuando alguien lo anuncia: `/rebalia dia anunciar fiesta` para hoy, o `/rebalia dia anunciar fiesta 3` para dentro de tres días. Lo que hace la gente ese día va en su agenda:

```yml
horas:
  - {hora: 7:00, hacer: trabajar, en: trabajo}
  - {hora: 21:00, hacer: dormir, en: cama}
otros_dias:
  mercado:
    - {hora: 6:00, hacer: trabajar, en: plaza, faena: atender}
    - {hora: 21:00, hacer: dormir, en: cama}
  fiesta: agenda_de_fiesta
```

Ahí va una lista de horas o el nombre de otra agenda. Si tocan dos el mismo día, gana el que está primero. A quien no lo diga, ese día le da igual.

## Personas

El nombre del archivo es su id: `npcs/marta.yml` es `marta`. Solo minúsculas, números y `_`.

```yaml
nombre: Marta Olmo
titulo: Panadera
agenda: panadero
lugares:
  trabajo: horno
  mesa: casa_1_mesa
  cama: casa_1_cama
mano: minecraft:bread
apariencia:
  genero: mujer
  ropa: panadero
```

Solo hacen falta `nombre` y `agenda`. También acepta `vive` y `trabaja`, con el nombre de una de [`casas/`](#casas); `faena`, para que siempre trabaje de esa forma, `velocidad`, en bloques por tick, y `tienda`, con el nombre de una de [`tiendas/`](#dinero-y-tiendas) o `cajero`. Lo que no digas de la apariencia se elige al azar, y siempre sale igual para el mismo id.

| En `apariencia` | Qué acepta |
|---|---|
| `genero` | `mujer` u `hombre` |
| `estatura`, `ancho` | De 0.5 a 1.3 y de 0.7 a 1.4. Un niño mide cerca de 0.65 |
| `brazos` | `delgados` o `normales` |
| `piel` | `{oscuro: 0.4, rojizo: 0.2}`, de 0 a 1, o `{color: "#c68642"}` |
| `ojos` | `{dibujo: 3, color: "#5a8bb0"}`. Con `color_izquierdo`, uno de cada color |
| `andar` | `normal`, `anciano`, `saltarin`, `firme`, `cansado` o `apurado`. Los niños van saltarines y los guardias, firmes |
| `ropa` | Un oficio, como `herrero`; una prenda exacta, como `herrero/2`; una de `prendas/`, como `propia/vestido_azul`, o una etiqueta de ellas, como `gala` |
| `pelo` | `{peinado: 12, color: castano}`, o por partes: `base`, `atras`, `flequillo`, `frente`, `extra`. También `{peinado: propia/trenza}` |
| `skin` | Una skin completa de `prendas/`, como `propia/robot`. Con ella no se ven la piel, los ojos, la ropa ni el pelo |

Ropa: albanil, armero, arquero, bebe, bibliotecario, carnicero, cartografo, civil, clerigo, cultista, espadero, flechero, granjero, guardia, herrero, minero, nino, ocioso, panadero, pastor, peletero, pequeno y pescador.

Colores de pelo con nombre: negro, castano_oscuro, castano, castano_claro, rubio_oscuro, rubio, pelirrojo, rojizo, gris y blanco.

## Diálogos

En el archivo de la persona, `dialogo: panaderia` usa `dialogos/panaderia.yml`. Varios NPCs pueden compartir el mismo. También se puede escribir ahí mismo, con estos campos dentro del archivo de `npcs/`.

```yaml
entrada:
  - si: {recuerda: pan_regalado}
    ir_a: otra_vez
  - ir_a: saludo

dialogo:
  saludo:
    texto: "¡Buenos días, {jugador}!"
    opciones:
      - {texto: "¿Me regalas un pan?", ir_a: regalo}
      - texto: "Te cambio trigo."
        hacer:
          - {quitar: minecraft:wheat, cantidad: 3}
          - {dar: minecraft:bread}
        ir_a: saludo
      - {texto: "Adiós.", cerrar: sí}

  regalo:
    texto: "Toma. **Solo uno**, ¿eh?"
    al_entrar: {una_vez: pan_regalado, hacer: [{dar: minecraft:bread}]}

  otra_vez:
    texto: ["Ya te di uno.", "*Niega con la cabeza.*"]
```

Un diálogo está hecho de **partes** con nombre. Cada una dice algo y ofrece opciones, y cada opción lleva a otra parte.

- `entrada` decide por dónde empieza: gana la primera regla que se cumpla. Sin `entrada`, empieza en la primera parte.
- `texto` es una frase, o una lista para elegir una al azar.
- `ir_a: inicio` vuelve a mirar `entrada`. Una opción sin `ir_a` termina la conversación.
- `ir_a` en una parte sin opciones sigue solo con «Seguir».
- `mostrar: chat`, al principio del archivo, lo escribe en el chat en vez de abrir una ventana. Solo se usa si `dialogos.siempre_en_ventana` está en `false` en `ajustes.toml`: normalmente todos hablan en la ventana.
- En los textos, `{jugador}` y `{npc}` son sus nombres, `{monedas}` es cuánto dinero tiene el jugador y `{cuenta:clave}` es un número que se anotó. `*Así*` sale en cursiva y `**así**` en negrita.
- Si un texto lleva `:` o empieza con `*`, `{`, `[` o `#`, va entre comillas.

Para que hablen varias personas, usa `lineas` en vez de `texto`:

```yaml
  pleito:
    lineas:
      - "¡Que te pago el viernes!"
      - {quien: marta, texto: "Ya van tres viernes."}
      - {como: Una voz, texto: "¡Silencio!"}
```

`quien` es el id de otro NPC. `como` es un nombre cualquiera.

### Cosas que pasan una sola vez

`una_vez: clave` recuerda por jugador que algo ya pasó, también después de reiniciar o morir. Con `cada: 1 dia` se puede repetir. Va en `al_entrar` o en una opción, junto a `hacer`:

```yaml
      - texto: "¿Tienes una muestra?"
        una_vez: muestra
        cada: 1 dia
        motivo: "Vuelve mañana"
        hacer: [{dar: minecraft:apple}]
```

Los tiempos son del juego, como `1 dia` o `6 horas`, o de verdad, como `20 horas reales` o `10 minutos reales`. Un día del juego cambia al amanecer.

La misma clave en dos diálogos es el mismo recuerdo. Para que cada NPC lleve su propia cuenta, escribe `{npc}` dentro de la clave, entre comillas: `una_vez: "muestra_de_{npc}"`.

### Condiciones

Van en `si`. Una opción que no la cumple no se ve; si tiene `motivo`, se ve bloqueada con esa explicación. Una lista pide que se cumplan todas: `si: [{nivel: 5}, {clima: lluvia}]`.

| Condición | Se cumple si |
|---|---|
| `{recuerda: clave}` | Se anotó. Con `hace: 2 dias`, si ya pasó ese tiempo. Con `minimo` o `maximo`, compara su número. Con `para: todos`, mira lo que es igual para todos los jugadores |
| `{tiene: minecraft:bread, cantidad: 3}` | Lo lleva encima. Acepta etiquetas: `{tiene: "#minecraft:logs"}` |
| `{mision: faro}` | Tiene activa esa [misión](#misiones). Con `estado: sin_empezar` o `completada`, si está así. Con `hace: 1 dia`, si lleva ese tiempo |
| `{en_la_mano: "#minecraft:swords"}` | Trae ese objeto en la mano, a la vista de todos. Acepta etiquetas |
| `{monedas: 50}` | Puede pagar esa cantidad, entre lo que lleva encima y su cuenta |
| `{hora: 6:00-12:00}` | Es esa hora |
| `{dia: mercado}` | Hoy toca ese día de `dias/`. |
| `{clima: lluvia}` | `despejado`, `lluvia` o `tormenta` |
| `{zona: plaza, radio: 8}` | El jugador está cerca de ese punto del mapa |
| `{haciendo: trabajar}` | El NPC hace eso. De camino cuenta como `pasear` |
| `{siente: enojo}` | Es lo que más siente ahora el NPC: `alegria`, `gratitud`, `alivio`, `tristeza`, `miedo`, `enojo`, `culpa` o `soledad`. También `algo`, si siente lo que sea, y `crisis`. Todas las que siguen son para quien tiene [mente](#mente) |
| `{aprecio: amistad}` | Qué tanto quiere al jugador: `odio`, `rencor`, `disgusto`, `neutral`, `simpatia`, `amistad` o `carino`. Con `amistad` también sirve el cariño. Con `por: marta`, qué tanto quiere a Marta |
| `{caracter: genio}` | Se le nota ese rasgo. Con `cuanto: poco`, si se le nota lo contrario |
| `{vivio: regalo}` | Recuerda que le pasó ese [suceso](#sucesos). Con `quien: jugador`, si se lo hizo este jugador |
| `{sabe: golpe}` | Se enteró de que este jugador hizo eso, porque lo vio o se lo contaron |
| `{puede_contar: chisme}` | Tiene con qué llenar ese hueco: `causa`, `chisme`, `amigo`, `rival`, `familiar`, `recuerdo` o `de_ti` |
| `{trato: amigo}`, `{rel: familia}`, `{animo: mal}` | Cómo lo recibe (`asustado`, `ofendido`, `agradecido`, `amigo`, `conocido` o `desconocido`), qué son (`nada`, `novios`, `pareja`, `hijo`, `familia` o `enemigo`) y si anda `bien`, `normal` o `mal` |
| `{voz: seco}`, `{fe: ninguna}`, `{devocion: poca}`, `{faena: amasar}` | Cómo habla, en qué cree y en qué trabaja |
| `{tema: pendiente}` | El jugador hizo algo importante y no lo han hablado. Con `conclusion`, cambió de opinión sobre él y no se lo ha dicho |
| `{fue: malo}`, `{suceso: golpe}`, `{rol: familia}`, `{via: visto}`, `{grado: 1}` | De eso pendiente: si fue `malo` o `bueno`, qué suceso, qué tuvo que ver (`victima`, `familia`, `beneficiado`, `autoridad`, `enemigo`, `testigo` u `oidas`), cómo lo supo y qué tan exagerado |
| `{emo: enojo}`, `{emo2: miedo}`, `{idea: cuidado_con}` | Lo que eso le hizo sentir, lo segundo que sintió, y lo que concluyó: `me_equivoque`, `se_puede_contar` o `cuidado_con` |
| `{a: disculpa}`, `{fin: acepta}` | Lo último que el jugador contestó o le hizo, y cómo lo tomó |
| `{otra_vez: sí}`, `{ayer: sí}` | Si hablaron hace un rato, o ayer |
| `{trae: foto}` | Solo en `comenta`, de `piezas/red_social.yml`: si lo que publicó el jugador trae `foto`, `video` o solo `texto` |
| `{le_cae: bien}`, `{cree: sí}`, `{soy: madre}`, `{habla_con: padre}` | Solo en [piezas/](#cómo-habla-cada-quien): qué piensa de `{otro}`, si cree el chisme, y quién le habla a quién entre padres e hijos |
| `{murio: marta}` | Ese NPC [murió](#combate) y todavía nadie ocupa su lugar |
| `{nivel: 10}` | El jugador tiene al menos ese nivel de experiencia |
| `{logro: minecraft:story/mine_diamond}` | Ya lo consiguió |
| `{etiqueta: vip}`, `{equipo: rojo}` | Se las pusieron con `/tag` o `/team` |
| `{marcador: puntos, minimo: 5}` | Sus puntos de `/scoreboard`. También `maximo` |
| `{no: {...}}`, `{alguna: [{...}, {...}]}`, `{todas: [...]}` | Lo contrario, al menos una, o todas |

Quien duerme no contesta, salvo que su `entrada` tenga una regla con `{haciendo: dormir}`.

### Acciones

Van en `hacer`, en una lista. Si algo de la lista no se puede quitar, la opción sale bloqueada y no pasa nada de lo demás.

| Acción | Qué hace |
|---|---|
| `{dar: minecraft:bread, cantidad: 2}` | Se escribe como en `/give`, así que puede llevar nombre o encantos. Queda anotado en el registro del servidor |
| `{quitar: minecraft:wheat, cantidad: 3}` | Primero toma los que no tienen nombre ni encantos. Nunca la armadura puesta |
| `{cobrar: 50}` | Toma esas [monedas](#dinero-y-tiendas), primero las que lleva encima y después las de su cuenta |
| `{pagar: 50}` | Se las da. Cuenta para lo que los NPCs le pueden pagar al día, y si se pasa la opción sale bloqueada hasta mañana. Con `sin_tope: sí` no cuenta: úsalo solo junto a `una_vez` |
| `{iniciar_mision: faro}`, `{completar_mision: faro}` | Le da esa [misión](#misiones), o la da por terminada |
| `{reiniciar_mision: faro}` | Se la quita, como si nunca la hubiera empezado |
| `{enviar_carta: gracias}` | Le manda esa [carta](#cartas). Con `en_dias: 2`, tarda dos días del juego en llegar |
| `{abrir: tienda}` | Abre la tienda del NPC. También `cajero`, o el nombre de otra tienda |
| `{anotar: clave}` | Lo recuerda. Con `valor: 5` guarda ese número y con `sumar: 1` lo aumenta. Con `para: todos`, es igual para todos los jugadores |
| `{olvidar: clave}` | Lo borra |
| `{atacar: sí}` | El NPC se lanza contra el jugador durante un minuto, y la charla se corta. Si no sabe [pelear](#combate), huye |
| `{sentir: ayuda}` | Le pasa ese [suceso](#sucesos), y se lo hizo el jugador. Así una misión bien hecha le da gusto, o un insulto le duele |
| `{regalar: sí}` | Toma uno de lo que trae en la mano y le da gusto, más si es de la etiqueta `rebalia_mod:buen_regalo`. No da nada a cambio |
| `{responder: disculpa}` | Lo que el jugador contesta a algo pendiente: `disculpa`, `justifica`, `niega`, `pregunta_por`, `por_mi`, `por_el` o `gracias`. Cómo lo toma depende de su carácter y de cuánto le dolió; se pregunta con `{fin: acepta}` |
| `{sonido: minecraft:block.bell.use}` | Suena en el NPC. También `volumen` y `tono` |
| `{comando: "effect give {jugador} minecraft:speed 30"}` | Lo ejecuta el servidor. No puede usar los que piden ser operador, como `/op`, ni los de `comandos_bloqueados` en `ajustes.toml` |

## Misiones

Un NPC puede dar una misión, preguntar en qué va y darla por terminada. Se recuerda por jugador, así que dos amigos pueden ir en partes distintas de la misma:

```yaml
dialogo:
  hola:
    texto: Se apagó el faro.
    opciones:
      - {texto: Yo lo arreglo., si: {mision: faro, estado: sin_empezar}, hacer: [{iniciar_mision: faro}], ir_a: gracias}
      - {texto: Traigo el carbón., si: {mision: faro}, hacer: [{quitar: minecraft:coal}, {completar_mision: faro}, {pagar: 30, sin_tope: sí}], ir_a: listo}
  gracias: {texto: Trae un carbón y vuelve a encender.}
  listo: {texto: ¡Ya se ve desde el mar!}
```

Iniciar una que ya completó la empieza de nuevo. Para que se pueda repetir cada día, dásela con `si: {alguna: [{mision: faro, estado: sin_empezar}, {mision: faro, estado: completada, hace: 1 dia}]}`.

Si solo debe servir un objeto especial, como lo que suelta un jefe, márcalo al darlo y pide la marca: `/give Ana minecraft:coal[custom_data={faro:1b}]` se entrega con `{quitar: "minecraft:coal[custom_data={faro:1b}]"}`. Un carbón cualquiera no sirve.

### Con FTB Quests

Para que también salga en el libro de misiones, ponle a la misión de FTB Quests la misma palabra como etiqueta: al editarla, en «Tags», escribe `faro`. Usa una tarea que nadie pueda marcar solo, como un «Custom Task».

| Cuando el NPC… | En FTB Quests… |
|---|---|
| la inicia | se completa la que tenga la etiqueta `faro_inicio`, si hay una. Haz que la de `faro` dependa de ella y aparecerá en ese momento |
| la completa | se completa la que tenga la etiqueta `faro` |
| la reinicia, o la inicia por segunda vez | las dos vuelven a empezar para todo el equipo, y sus premios se pueden cobrar otra vez |

Si la misión se cumple en FTB Quests, por ejemplo al matar a un jefe, avísale a los NPCs con un premio de comando («Command Reward») que diga `/rebalia mision completar {p} faro`, con permiso de nivel 2 y cobro automático.

FTB Quests lleva las misiones por equipo: si uno la completa, queda completa para todos, y un premio con cobro automático le llega a cada uno que esté conectado. Con los NPCs, en cambio, cada quien entrega y cobra lo suyo. Si quieres que solo cobre quien hizo el trabajo, paga con `pagar` en el diálogo y no con un premio de FTB Quests.

### Premios en dinero

En un premio de comando, `/rebalia mision pagar {p} 50 faro` le da 50 monedas. Se paga completo y una sola vez a cada jugador, aunque la misión se reinicie. Si la misión se puede repetir, agrega `repetible` al final: paga siempre, pero cuenta para los [topes](#topes) del día. Todo queda en el [registro](#registro).

## Cartas

Un NPC puede escribirle a un jugador. Sirve para una pista que llega días después o para dar las gracias. El texto va en `cartas/gracias.yml`:

```yml
de: Marta Olmo
asunto: "Lo del faro"
texto: |
  {jugador}:

  Anoche volvió a encender. Los pescadores no dejan de preguntar quién fue.
hacer:
  - {dar: minecraft:cooked_cod, cantidad: 4}
```

Se manda con la acción `{enviar_carta: gracias, en_dias: 1}` en un diálogo, o con `/rebalia carta Ana gracias 1`, que también sirve como premio de FTB Quests. Los días son del juego.

| Campo | Qué hace |
|---|---|
| `de` | Quién la firma. Si no se dice, el NPC que la manda |
| `asunto` | Lo que se ve en la lista, antes de abrirla |
| `texto` | Lo que dice. Para varios renglones, empieza con la barra vertical, como en el ejemplo |
| `hacer` | Lo que pasa al abrirla, una sola vez. Las mismas [acciones](#acciones), menos `cobrar`, `quitar` y `abrir` |

Cuando llega, el jugador ve un aviso en el chat con un botón para leerla. También las tiene en `/rebalia cartas` y en cualquier bloque `rebalia_mod:buzon`, que se fabrica con hierro, papel y una valla. Se guardan con su inventario. Si ya tiene una sin leer, no se le manda otra igual. Caben 60; después se tira la más vieja que ya leyó.

## Dinero y tiendas

Hay cuatro monedas, de tier 1 a tier 4, que valen 1, 10, 100 y 1,000. Son objetos: se llevan encima, se guardan en cofres y se pierden al morir como cualquier otro. No se fabrican ni salen en cofres del mundo. Cada jugador tiene además una **cuenta**, que no se pierde.

Los precios se escriben siempre en monedas de tier 1. Al cobrar, primero se toman las que el jugador lleva encima, con cambio si no las trae justas, y después lo que falte de su cuenta. Lo que no le quepa al recibir va a su cuenta.

### Tiendas

En el archivo de la persona, `tienda: panaderia` usa `tiendas/panaderia.yml`:

```yml
nombre: La panadería
vende:
  - {objeto: minecraft:bread, precio: 3}
  - {objeto: minecraft:cake, precio: 40, hay: 5}
  - {objeto: minecraft:golden_apple, precio: 400, hay: 3, surte: 1, si: {recuerda: amiga_de_marta}, motivo: "Solo para amigos"}
compra:
  - {objeto: minecraft:wheat, cantidad: 16, paga: 2, hasta: 20}
```

Si el NPC no tiene diálogo, al hacerle clic se abre su tienda. Si tiene, agrégale una opción con `hacer: [{abrir: tienda}]`. Varios NPCs pueden atender la misma, y comparten lo que hay.

En el juego, `/rebalia editar` tiene la lista «Tiendas». Su botón «Lo que llevo en la mano» agrega ese objeto con todo y su nombre, sus encantos y su color.

| Campo | Qué hace |
|---|---|
| `objeto` | Se escribe como en `/give`, así que puede llevar nombre o encantos |
| `precio`, `paga` | Cuánto cuesta, o cuánto le paga al jugador. Para que algo valga menos de una moneda, junta varios con `cantidad` |
| `cantidad` | Cuántos van por ese precio. Si no se dice, 1 |
| `hay`, `hasta` | Cuántas veces se puede comprar o vender, entre todos los jugadores, antes de que se acabe. Sin esto, nunca se acaba |
| `surte` | Cuántas de esas veces recupera por día del juego. Si no se dice, todas |
| `si`, `motivo` | Las mismas [condiciones](#condiciones) que los diálogos. Lo que no la cumple no se ve; con `motivo`, se ve con esa explicación |
| `cualquiera: sí` | En `compra`: también acepta lo gastado, encantado o con nombre. Nunca una caja o bolsa con cosas dentro |

Fuera de las listas, `si` dice cuándo abre la tienda y `cerrada`, lo que contesta el NPC cuando no. `tope` cambia lo más que esa tienda le paga a cada jugador por día.

`/rebalia recargar` avisa si algo se puede comprar en una tienda y vender más caro en otra, también después de fabricar algo con ello.

### Topes

Para que nadie saque dinero sin fin, una tienda le paga a cada jugador hasta 300 monedas por día, y entre todos los NPCs hasta 800. El día es de verdad, no del juego. Los dos números están en `ajustes.toml`, y con 0 no hay límite. Lo que el jugador compra no tiene tope.

### Cajero

Sirve para depositar, retirar, cambiar unas monedas por otras y mandar dinero a otro jugador, aunque no esté conectado. Puede ser el bloque `rebalia_mod:cajero`, que solo se pone y se quita en creativo, o un NPC con `tienda: cajero`.

### Selling Bin

Si está instalado, puede pagar con estas monedas. Viene apagado, porque **lo que pague no pasa por los topes ni queda en el registro**. Para encenderlo:

```
/datapack enable "mod/rebalia_mod:paquetes/selling_bin"
```

Selling Bin cuenta en puntos, y una moneda de tier 1 vale 10. Un objeto de 25 puntos paga 2 monedas y guarda lo que sobra. Para que pague menos por todo, baja el multiplicador en los ajustes de Selling Bin. Si otro mod ya le puso esmeraldas, el jugador escoge con qué le pagan; para quitarlas, usa `/datapack disable` con ese paquete, por ejemplo `"mod/starcatcher:compat/selling_bin_emeralds"`.

### Registro

Cada pago queda anotado con su hora, el jugador, con quién fue y cuánto. Está dentro del mundo, en `rebalia_mod/pagos/`, en un archivo por día que se abre con Excel.

Si el servidor se apaga de golpe, el inventario y la cuenta de cada jugador vuelven juntos a la última vez que se guardaron, así que no se pierde ni se duplica dinero al comprar, vender, depositar o mandar. Los cofres se guardan aparte, como siempre en Minecraft: una moneda que alguien metió a un cofre justo antes puede quedar en los dos lados o en ninguno.

## Saludos, frases y charlas

Es lo que los NPCs dicen sin que les hagan clic. Sale en un globo sobre su cabeza, nunca en el chat, y no da premios. En el archivo de la persona, `repertorio: panadero` usa `repertorios/panadero.yml`:

```yaml
saludos:
  - ¡Buenas!
  - {si: {hora: 5:00-11:00}, texto: ["¡Buenos días!", "Qué temprano, {jugador}."]}
  - {si: {recuerda: pan_regalado}, texto: "¿Qué tal estuvo el pan?"}

frases:
  - Este horno calienta más de un lado.
  - {si: {clima: lluvia}, texto: "¡Y yo con la ropa tendida!"}

charlas:
  - ["Te ves cansado, {vecino}.", "Dormí junto a la herrería.", "¿Y pudiste?", "No."]
  - {si: {hora: 18:00-21:00}, con: marta, lineas: ["¿Te quedó pan?", "Para ti, siempre."]}
```

- `saludos`: al ver de frente a un jugador a menos de 5 bloques. Saluda una vez a cada quien y espera un rato.
- `frases`: de vez en cuando, si hay un jugador cerca.
- `charlas`: con otro vecino que esté quieto a su lado. Hablan por turnos: empieza el dueño de la charla. Con `con`, solo la tiene con ese NPC, o con los de una lista.
- `sustos`: cuando pasa algo cerca, como `{por: monstruo, texto: "¡Un monstruo!"}`. `por` puede ser `golpe`, `monstruo`, `explosion`, `disparo`, `pelea` (le pegan a otro), `muerte` (matan a otro) o `atacar`. Sin `por`, sirve para todo.
- `si` lleva las mismas [condiciones](#condiciones) que los diálogos. **Gana la que cumple más**: si llueve, dice algo de la lluvia antes que algo que sirve siempre. Una charla se fija en el jugador más cercano.
- En los textos, `{jugador}` y `{npc}` son sus nombres, `{cuenta:clave}` es un número anotado y, en las charlas, `{vecino}` es el nombre de quien escucha.
- Nadie repite lo suyo antes de 10 minutos, ni lo que otro acaba de decir. Si no tiene nada nuevo, se queda callado: con unas diez frases por persona se siente natural.
- Más de 90 letras no se alcanzan a leer al pasar.

Se pueden juntar varios, como `repertorio: [pueblo, panadero]`, y escribir `saludos`, `frases`, `charlas` o `sustos` en el archivo de la persona para lo que solo dice ella. Lo que haya en `repertorios/todos.yml` lo dicen todos. Con `repertorio: nada`, no dice nada.

La distancia, las pausas y cada cuánto saludan están en la parte `frases` de `ajustes.toml`. Cada jugador puede cambiar o quitar los globos, y bajar el volumen de los que trabajan, en `config/rebalia_mod/dibujo.toml`, dentro de su juego.

## Mente

Cada NPC tiene su carácter, siente lo que le pasa, lo recuerda, hace amigos y rivales, y lo platica. Sucede aunque nadie lo vea, mientras haya alguien conectado. No hay que escribir nada: todo sale solo, distinto para cada quien.

| `tipo` | Cómo es |
|---|---|
| `aldeano` | Mente completa. Si no se dice, es este |
| `enfocado` | También siente y recuerda, pero no deja lo que hace: un guardia, un tendero |
| `proposito` | Sin mente. Siempre atiende y siempre reacciona igual. Para quien da misiones o no debe faltar nunca |

```yml
tipo: aldeano
caracter: {genio: alto, sociable: 30}
valores: {familia: alto, paz: bajo}
lazos:
  marta: {es: hermana, aprecio: 70}
  bruno: {aprecio: -30}
platicar: sí
```

- `caracter`: de 0 a 100, o `bajo`, `normal` o `alto`. Los rasgos son `sociable`, `genio`, `nervios`, `valor`, `bondad`, `orgullo`, `codicia`, `honradez` y `temple`, que es cuánto aguanta. Lo que no digas sale al azar.
- `valores`: lo que le importa, con la misma escala. Con más de 50 lo aprueba, y con menos le parece mal. Son `familia`, `amistad`, `trabajo`, `dinero`, `naturaleza`, `ley`, `justicia`, `paz`, `fe`, `tradicion`, `verdad`, `lealtad`, `alegria` y `honor`. Puedes agregar otros en `mente/valores.yml`.
- `fe`: en qué cree, o `ninguna`. Si no la dices, le toca una con toda su familia: en un pueblo chico, la misma que a los demás. `devocion` dice qué tanto: `mucha`, `normal` o `poca`. Las fes se escriben en `mente/fes.yml`.
- `lazos`: a quién quiere, de -100 a 100, y qué es suyo. Solo cuenta la primera vez; después manda lo que pase entre ellos. Basta escribirlo en uno de los dos.
- `edad`: en años. Sin ella se le toma por adulto, salvo que tenga estatura de niño, que su título lo diga o que en sus lazos tenga padre o madre: un hijo ya grande necesita su edad escrita. Nadie menor de 18 puede tener nada de pareja, y eso no se puede cambiar.
- `voz`: cómo habla: `comun`, `grunon`, `ironico`, `seco`, `solemne`, `platicador`, `timido` o `nino`. Si no la dices, sale de su carácter.
- `anhelo`: lo que más quiere, escrito como sigue a «quiero»: `"abrir mi propia panadería"`.
- `platicar: no`: quita la opción «¿Cómo estás?», que se agrega sola a los diálogos de quien tiene mente, y el menú de acciones.
- `romance: no`: a esta persona nadie la puede enamorar.

**Por dentro**, cada quien siente cuatro cosas distintas por cada persona: cariño, confianza, respeto y miedo. Puede quererte y no creerte nada. También tiene su propia versión de lo que pasa: quien lo vio lo sabe, y a quien se lo contaron le puede llegar exagerado, con otro culpable, o no creerlo. Un chisme nunca basta para una multa ni para que un guardia ataque.

**Lo que ve un jugador** es un corazón junto al nombre, que se llena si lo quieren y se rompe si le guardan rencor, y una flecha cuando sube o baja. Nadie ve un número. Quien está muy ofendido, o en plena crisis, puede no querer atenderlo ni venderle; se le pasa con el tiempo, con una disculpa o con un regalo. Para decir algo propio en ese caso, escribe una parte llamada `ofendido` en su diálogo.

En los textos de quien tiene mente se puede usar `{emocion}`, `{causa}` («porque me pegaste»), `{chisme}`, `{amigo}`, `{rival}`, `{familiar}`, `{recuerdo}`, `{de_ti}`, `{animo}`, `{caracter}` y `{le_importa}`. Pide antes `{puede_contar: chisme}`, para que solo salga si hay uno.

**Si da misiones**, piensa que un `aldeano` puede negarse a atender, salir a ver a alguien o, si es mortal, morir. Para una misión que siempre debe estar disponible, usa un NPC de `proposito` o `enfocado`.

**Lo que deciden solos.** En sus ratos libres (cuando su agenda dice pasear, sentarse, comer o esperar) un `aldeano` puede ir a ver a alguien que quiere, a rezar o a buscar calma. Si le hizo daño a alguien, a veces se propone pedirle perdón; si alguien se lo hizo, reclamarle. Quien está en crisis deja hasta el trabajo para desahogarse con quien más confía o para encerrarse en su casa. Nadie deja de dormir por eso, después cada quien retoma su agenda y los `enfocado` nunca se mueven de lo suyo. Se apaga en `ajustes.toml` con `deciden_solos`.

**Enamorarse tiene consecuencias**, para algunos: si ya tenía pareja y esa persona se entera, se pone celosa y hasta se pueden separar; si a su familia no le caes bien, le cuesta el doble quererte; y quizá alguien más ya le quería. Cada quien te lo dice una vez. Nunca cuesta dinero, cárcel ni golpes. Se apaga con `consecuencias_del_amor`.

**Morir de tristeza** es raro: solo quien es `mortal: sí`, después de diez días en crisis sin que nadie lo consuele, y como mucho una vez al mes en todo el pueblo. Con `mueren_de_tristeza` en 0 nunca pasa.

### Cómo habla cada quien

Lo que dicen se arma con piezas: un saludo, lo que saben, lo que sienten, una pregunta. Así dos personas cuentan lo mismo de distinta manera, y nadie te repite una frase mientras le quede otra. El mod trae unas 700 y puedes agregar las tuyas en `piezas/`, en un archivo con el nombre que quieras:

```yaml
piezas:
  - {m: apertura, si: {trato: amigo, clima: lluvia}, t: ["¡{jugador}! Métete, que te mojas."]}
  - {m: como_estas, voz: grunon, t: ["Mojad{o}. ¿Contento?"]}
  - {m: r, a: disculpa, si: {fin: acepta}, unica: sí, t: ["Mi abuela decía que perdonar cansa menos. Le voy a hacer caso."]}
```

- `m`: en qué momento va. Los más usados son `apertura`, `hecho`, `siento`, `pero`, `concluye`, `gancho`, `r` (contesta a lo que dijo el jugador, con `a`), `a` (contesta a una acción del menú, también con `a`), `cierre`, `como_estas`, `fe` y `hoy`, de donde sale `{hoy}`. En la red social, `publica`, `comenta` (a un jugador) y `responde` (a otro vecino). Si escribes uno que no existe, el error te dice todos.
- `si`: las mismas [condiciones](#condiciones). Aquí se pueden juntar varias en las mismas llaves. Gana la pieza que cumple más.
- `voz`: solo la dice quien habla así. `unica: sí`: en todo el pueblo la dice una sola persona.
- `c`: su código, para encontrarla al [corregirla desde el juego](#corregir-una-frase-que-no-te-gusta). En las tuyas puedes no ponerlo.
- `t`: varias maneras de decirlo. `f`: las mismas para una mujer, si no basta con `{o}`.
- Además de los huecos de arriba: `{victima}`, `{cuento}` («le pegaste a Pedro»), `{hoy}`, `{otro}`, `{su_fe}` y `{quiero}`. Una frase con un hueco que no se puede llenar no sale.

Si un archivo se llama igual que uno del mod, como `todos.yml`, lo reemplaza entero. Al recargar se comprueba que ninguna situación se quede sin frase. En un diálogo propio se usan así: `lineas: [{piezas: [apertura, hecho]}]`.

### El menú de acciones

A quien tiene mente se le puede platicar, contar un chiste, consolar, abrazar, coquetear, insultar y más. Cómo le cae depende de su carácter, de lo que siente por ese jugador, de su ánimo, de si hay gente mirando y de cuántas veces se hizo ese día. Insistir después de un no cae peor. Se cambian en `mente/acciones.yml`, y ninguna da dinero ni objetos. `/rebalia mente ver` dice por qué le cayó como le cayó lo último.

### Sucesos

Lo que puede pasarle a alguien, qué siente, cuánto le dura y qué tanto se cuenta. El mod trae los suyos: `golpe`, `amenaza`, `regalo`, `ayuda`, `disculpa`, `pleito`, `muerte`, `asesinato` y otros. Para cambiar uno o hacer otro, escribe un archivo en `mente/sucesos/`:

```yml
feria:
  fuerza: 30
  emociones: {alegria: {sube_con: sociable}}
  valores: {alegria: 1, tradicion: 0.5}
  dura: 10
  se_cuenta: 0.3
  cuenta_como:
    de_otro: "la feria estuvo muy buena"
    chisme: "dicen que la feria estuvo muy buena"
```

`emociones` es lo que siente quien lo vive. Lo que sienten los demás sale de `dano` (de 1, lo peor para quien le pasó, a -1, un gran bien), de `valores` y de cuánto lo quieren. `chisme` puede ser una frase o cuatro, de menos a más exagerada.

`mente/dialogo.yml` y `mente/frases.yml` reemplazan lo que contestan a «¿Cómo estás?» y lo que dicen solos según lo que sienten. Los originales, con cada campo explicado, están en el `.jar`, en `assets/rebalia_mod/mente/`.

## Combate

A un NPC nada lo lastima, salvo que en su archivo diga `mortal: sí`. Y no pelea, salvo que lleve `combate`. Son dos cosas aparte: puede haber un guardia que nunca muere y una panadera que sí.

| Campo del NPC | Qué hace |
|---|---|
| `mortal: sí` | Puede morir, pero solo si alguien lo mata. Una caída, el fuego o el agua no le hacen nada |
| `al_morir` | `otro`, si no se dice: llega otra persona. `vuelve`: regresa la misma. `nadie`: su lugar queda vacío hasta que un administrador lo decida |
| `vida` | De 1 a 1000. Si no se dice 20, como un jugador. Se cura solo |

Así pelea un guardia:

```yml
nombre: Bruno Valle
titulo: Guardia
agenda: guardia
mortal: sí
combate:
  arma: minecraft:iron_sword
  escudo: sí
  armadura: hierro
  ataca: [monstruos]
  cuida: 16
```

| En `combate` | Qué hace |
|---|---|
| `arma` | Se escribe como en `/give`. Con un arco o una ballesta pelea de lejos; con lo demás, de cerca. Sin arma, a puñetazos. Las armas de fuego de otros mods no las sabe usar |
| `escudo: sí` | Se cubre con él. Solo si pelea de cerca |
| `armadura` | `cuero`, `malla`, `hierro`, `oro`, `diamante` o `netherita`, o una lista de piezas, como `[minecraft:iron_helmet]` |
| `ataca` | Contra quién se lanza sin que lo provoquen: `monstruos`, `jugadores`, una criatura como `minecraft:pillager` o una etiqueta como `"#minecraft:raiders"`. Sin esto, solo se defiende |
| `si` | Si ataca a `jugadores`, a cuáles: las mismas [condiciones](#condiciones) que los diálogos, como `{equipo: rojo}` o `{en_la_mano: "#minecraft:swords"}` |
| `cuida` | A cuántos bloques de donde le toca estar llega a pelear. Si no se dice, 16. Persigue 8 más y regresa. Quien patrulla lleva su puesto consigo |

El arma la saca al pelear. Para que siempre se le vea, ponla también en `mano`; quien tiene la faena `vigilar` ya la lleva mientras trabaja.

**Los demás casi siempre huyen** si ven un monstruo, si algo explota o si les pegan. Corren, y si no tienen por dónde se agachan. Cuando pasa el peligro regresan a lo suyo. Quien tiene [mente](#mente) [decide](#decisiones-ante-el-peligro). Un disparo o una pelea ajena los hace voltear y decir algo: escríbelo en [`sustos`](#saludos-frases-y-charlas).

### Decisiones ante el peligro

Quien tiene mente escoge entre al menos dos cosas, según su carácter: alguien nervioso huye más y alguien valiente o de mal genio pelea más. Quien no la tiene siempre huye, o siempre pelea si sabe. Los niños nunca pelean.

| Si pasa esto | Quien no pelea | Quien lleva `combate` |
|---|---|---|
| `le_pegan` | huye, va por ayuda o, rara vez, se defiende a golpes | pelea o primero exige que pare |
| `lo_persigue_un_monstruo` | huye, va por ayuda o se defiende | pelea o retrocede |
| `ve_un_monstruo` | corre a su casa o va por ayuda | lo ataca o cuida su puesto |
| `atacan_a_quien_quiere` | va por ayuda, lo defiende o huye | pelea o atiende al herido |
| `atacan_a_otro` | huye o va por ayuda | pelea o llama a otro que también pelee |
| `malherido` | huye o suplica | retrocede o resiste |
| `son_muchos`, tres o más encima | huye o se agacha | se junta con otro que pelea o resiste |
| `se_escapa` el enemigo | vuelve a lo suyo o atiende a un herido | lo persigue o regresa |
| `ruido`, como una explosión | se agacha o corre a su casa | va a ver qué fue o cuida su puesto |

Ir por ayuda es correr hasta alguien que pelee: ese va al lugar aunque quede lejos de lo que cuida. Qué tan seguido escogen cada cosa se cambia en `mente/peligros.yml`, una situación a la vez:

```
ve_un_monstruo:
  vecino: {refugiarse: 60, pedir_ayuda: 40}
  guerrero: {pelear: 70, cuidar_su_puesto: 30}
```

`/rebalia mente ver` dice qué fue lo último que decidió.

**Los monstruos atacan** a los NPCs que pelean y a los que pueden morir. A los creepers, al warden y a los jefes nadie los provoca, para que no destruyan el pueblo.

**Si un jugador le pega a alguien**, los dos primeros golpes en un minuto se le perdonan. Al tercero, o si mata, quienes saben pelear y lo vieron van contra él durante un minuto, o hasta que muera. En creativo no lo persiguen.

**Cuando alguien muere**, al siguiente amanecer llega otra persona a ocupar su lugar. Tiene su mismo id, oficio, casa, tienda y diálogo, pero otro nombre y otra cara. Como el id es el mismo, lo que ese puesto ya le dio a un jugador no se vuelve a dar. El cambio queda escrito en el archivo, y quien era antes, en `copias/`. En los diálogos usa `{npc}` en vez del nombre, para que siga sirviendo con quien llegue.

Todo esto se ajusta en la parte `combate` de `ajustes.toml`: cuántos golpes se perdonan, cuántos días tarda en llegar alguien, si huyen, qué no se provoca.

## Comandos

| Comando | Qué hace |
|---|---|
| `/rebalia recargar` | Vuelve a leer esta carpeta |
| `/rebalia editar` | Abre la ventana para crear y cambiar NPCs. Con un id, abre ese NPC |
| `/rebalia celular` | Te da un [celular](#celular), o prende el que ya tienes |
| `/rebalia historial` | [Lo que has hablado](#lo-que-han-hablado) con cada NPC. La puede usar cualquiera |
| `/rebalia frase` | Las últimas frases que oíste, para [corregirlas](#corregir-una-frase-que-no-te-gusta) o marcar que no te gustan |
| `/rebalia editores` | Quién puede usarla sin administrar el servidor. `agregar Ana` y `quitar Ana` cambian la lista |
| `/rebalia npc lista` | Quién es quién y qué hace ahora |
| `/rebalia npc dia marta` | Su día de hoy, hora por hora |
| `/rebalia npc ir marta` | Te lleva con ella |
| `/rebalia npc hablar marta` | Empieza su diálogo desde donde estés. Con el nombre de una parte, empieza ahí |
| `/rebalia npc difuntos` | Quién murió y de qué. `revivir marta` lo trae de vuelta y `reemplazar marta` hace que llegue otra persona sin esperar |
| `/rebalia mente ver marta` | Cómo es, qué siente y por qué, a quién quiere y qué recuerda. Es el único lugar con números |
| `/rebalia mente pueblo` | Cuántos amigos y rivales tiene la gente, y si alguien está en crisis |
| `/rebalia mente sentir marta regalo Ana` | Le pasa ese suceso, por esa jugadora |
| `/rebalia mente olvidar_todo confirmar` | Todos olvidan todo y se vuelven a conocer |
| `/rebalia dia` | Qué día es hoy y cuándo tocan los especiales. `anunciar fiesta 3` lo pone dentro de tres días y `cancelar fiesta 3` lo quita |
| `/rebalia memoria Ana lista` | Qué recuerdan los NPCs de esa jugadora. Con `todos` en vez de su nombre, lo que es igual para todos |
| `/rebalia memoria Ana anotar clave 3` | Anota algo a mano. También sirve como recompensa de otro mod, por ejemplo de FTB Quests |
| `/rebalia memoria Ana olvidar clave` | Lo borra, por ejemplo para volver a probar un regalo |
| `/rebalia cartas` | Tus cartas. La puede usar cualquiera |
| `/rebalia carta Ana gracias 1` | Le manda esa [carta](#cartas), que le llega en un día |
| `/rebalia mision ver Ana` | En qué va cada misión de esa jugadora |
| `/rebalia mision iniciar Ana faro` | Cambia en qué va, sin avisarle a FTB Quests. También `completar` y `reiniciar` |
| `/rebalia mision pagar Ana 50 faro` | El premio de una [misión](#misiones), una sola vez. Con `repetible` al final, cada vez, pero cuenta para el tope del día |
| `/rebalia dinero ver Ana` | Cuánto tiene y cuánto le han pagado hoy los NPCs |
| `/rebalia dinero dar Ana 50` | Se lo pone en su cuenta, aunque no esté conectada. También `quitar`, y `poner` para dejarla justo en esa cantidad |
| `/rebalia dinero surtir panaderia` | La tienda vuelve a tener todo |
| `/rebalia consumo` | Cuánto tiempo del servidor usan los NPCs |

## En un terreno reclamado

Los mods que protegen terrenos también detienen los clics a los NPCs, al cajero y al buzón. Con Open Parties and Claims, en tierra de otro los jugadores ven «You are not allowed to interact with this entity» al querer hablar con alguien, o «with this block» al tocar el cajero. Para permitirlo, agrégalos a estas listas en `config/openpartiesandclaims-server.toml` y reinicia el servidor:

```toml
forcedEntityProtectionExceptionList = ["minecraft:minecart", "anything$rebalia_mod:npc"]
forcedBlockProtectionExceptionList = ["minecraft:crafting_table", "anything$rebalia_mod:cajero", "anything$rebalia_mod:buzon"]
```
