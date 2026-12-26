# Los NPCs de este servidor

Todo lo que hacen los NPCs está en esta carpeta, en archivos de texto. Se pueden editar con el servidor abierto: guarda el archivo y escribe `/rebalia recargar`. Si algo está mal escrito, el comando dice en qué archivo y en qué línea, y ese NPC sigue como estaba.

| Carpeta | Qué lleva |
|---|---|
| `caminos/` | Los lugares con nombre y por dónde se camina entre ellos |
| `agendas/` | Qué hace alguien a cada hora del día |
| `npcs/` | Una persona por archivo: su nombre, su agenda, sus lugares y cómo se ve |
| `ajustes.toml` | Distancias y cantidades del servidor |

Puedes hacer subcarpetas, por ejemplo `npcs/puerto/`. Para verlo funcionando, en un mundo plano de prueba escribe `/rebalia prueba poblado 40 confirmar` y mira los archivos que aparecen aquí.

## Marcar caminos

Es más fácil dentro del juego:

1. `/rebalia camino editar puerto` elige el archivo `caminos/puerto.yml`.
2. Párate en un lugar y escribe `/rebalia camino grabar casa_1_mesa`.
3. Camina hasta el otro lugar, pasando por las puertas, y escribe `/rebalia camino terminar plaza`.
4. `/rebalia camino listo` cuando acabes.

Mientras editas ves los caminos: verde si se puede ir y volver, rojo si algo estorba o un escalón pasa de un bloque, amarillo en cada punto. También hay `punto`, `mirar`, `unir`, `borrar` y `deshacer`.

Así queda el archivo:

```yaml
mundo: minecraft:overworld
puntos:
  plaza: {en: [0, 64, 0], radio: 4}
  muelle: [30.5, 63, 2.5]
  horno: {en: [-20.5, 64, 3.5], mira: 180}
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

Los NPCs abren y cierran puertas de madera y rejas. No usan escaleras de mano.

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

Solo hacen falta `nombre` y `agenda`. Lo que no digas de la apariencia se elige al azar, y siempre sale igual para el mismo id.

| En `apariencia` | Qué acepta |
|---|---|
| `genero` | `mujer` u `hombre` |
| `estatura`, `ancho` | De 0.5 a 1.3 y de 0.7 a 1.4. Un niño mide cerca de 0.65 |
| `brazos` | `delgados` o `normales` |
| `piel` | `{oscuro: 0.4, rojizo: 0.2}`, de 0 a 1, o `{color: "#c68642"}` |
| `ojos` | `{dibujo: 3, color: "#5a8bb0"}`. Con `color_izquierdo`, uno de cada color |
| `ropa` | Un oficio, como `herrero`, o una prenda exacta, como `herrero/2` |
| `pelo` | `{peinado: 12, color: castano}`, o por partes: `atras`, `base`, `flequillo`, `frente`, `extra` |

Ropa: albanil, armero, arquero, bebe, bibliotecario, carnicero, cartografo, civil, clerigo, cultista, espadero, flechero, granjero, guardia, herrero, minero, nino, ocioso, panadero, pastor, peletero, pequeno y pescador.

Colores de pelo con nombre: negro, castano_oscuro, castano, castano_claro, rubio_oscuro, rubio, pelirrojo, rojizo, gris y blanco.

## Comandos

| Comando | Qué hace |
|---|---|
| `/rebalia recargar` | Vuelve a leer esta carpeta |
| `/rebalia npc lista` | Quién es quién y qué hace ahora |
| `/rebalia npc dia marta` | Su día de hoy, hora por hora |
| `/rebalia npc ir marta` | Te lleva con ella |
| `/rebalia consumo` | Cuánto tiempo del servidor usan los NPCs |
