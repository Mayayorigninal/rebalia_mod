# Rebalia Mod

Mod de NPCs para Minecraft 1.21.1 con NeoForge: diálogos, rutinas, familia, oficios y economía, pensado para servidores de rol.

**Estado: 0.8.0, en construcción.** Ya hay NPCs con rutina, diálogos, gestos y charlas entre ellos, un editor dentro del juego que acepta ropa y skins propias, monedas, tiendas, cajeros, misiones, cartas y combate. Faltan el crimen y la familia.

## Qué hace hoy

- Cada NPC tiene su casa, su trabajo y su horario: camina por las calles, abre puertas, trabaja, come sentado y duerme en su cama.
- Quien no tiene un jugador cerca no existe en el mundo, pero su día sigue. Al acercarte está donde le toca.
- Todo se escribe en archivos de texto en español, que se pueden cambiar con el servidor abierto. Un error dice en qué archivo y en qué línea está.
- Al hacerles clic hablan, en una ventana o en el chat. Las opciones pueden depender de la hora, del clima, de lo que llevas o de lo que hiciste antes. Dan y piden objetos, y recuerdan a cada jugador aunque el servidor se reinicie.
- Saludan al pasar, platican entre ellos y comentan la hora o el clima en un globo sobre su cabeza. Mientras esperan cruzan los brazos o se rascan la cabeza, y se cubren de la lluvia.
- Se crean y se cambian dentro del juego, con `/rebalia editar`: cuerpo, ropa y pelo en una galería, rutina, diálogos y frases. Guarda los mismos archivos de texto, sin perder lo escrito a mano, y una copia de cada versión.
- Se sube ropa, peinados y skins desde el juego, y todos los ven sin instalar nada. De un NPC se sacan hasta cincuenta, cada uno con su nombre, su cara y su cama.
- Hay días distintos, como el de mercado o una fiesta que se anuncia. Si llueve, quien puede busca techo.
- Se les nota el oficio: el herrero martilla y suena, el panadero amasa, la gente barre, pesca o cosecha. Un anciano no camina como un niño, y bajo el nombre se lee qué hace cada quien.
- Venden y compran, con existencias que se acaban o no. Hay cuatro monedas, una cuenta por jugador y un cajero para guardar, cambiar y mandar dinero. Cada pago queda anotado, lo que pagan los NPCs tiene un tope por día, y si el servidor se cae el dinero ni se pierde ni se duplica.
- Dan misiones, saben cómo va cada jugador y las completan. Si el servidor tiene FTB Quests, su libro avanza al mismo tiempo; si no, funcionan solas.
- Escriben cartas que llegan días después, se leen en una ventana o en un buzón, y pueden traer algo dentro.
- Pelean o huyen: los guardias usan espada, arco, escudo y armadura, no le disparan a quien está en medio y vuelven a su puesto. Los demás corren, gritan y se agachan si no tienen salida. Tú decides quién puede morir y si llega otra persona a ocupar su lugar, con otro nombre y otra cara.
- Los caminos se marcan caminando, con `/rebalia camino`.
- Cuerpo, ojos, ropa y pelo se combinan por partes. Los dibujos son de [Minecraft Comes Alive Reborn](https://github.com/Luke100000/minecraft-comes-alive).

Para verlo: en un **mundo plano de prueba**, escribe `/rebalia prueba poblado 100 confirmar`. Construye un pueblo inventado con cien habitantes, encima de lo que haya.

La primera vez, el mod deja en `config/rebalia_mod/LEEME.md` la [guía para escribir NPCs](src/main/resources/assets/rebalia_mod/LEEME.md). El mod va en el servidor y en cada jugador.

## Cuánto pesa

Tiempo de cada tick de un servidor vacío de otros mods, con 10 jugadores simulados dentro del pueblo de prueba. Un servidor tiene 50 ms por tick para no atrasarse.

| En el pueblo | A velocidad normal, en la hora más concurrida | Promedio de un día acelerado |
|---|---|---|
| Nadie | 2.3 ms | 0.8 ms |
| 100 NPCs de este mod | 3.3 ms | 1.3 ms |
| 100 aldeanos de Minecraft | 13.2 ms | 10.3 ms |

Con otros 113 mods instalados, los 100 NPCs cuestan lo mismo: el tick pasa de 2.5 a 3.5 ms. Doscientos NPCs que nadie ve gastan 0.01 ms. En una noche con unos 200 monstruos alrededor, 100 NPCs suman 1.9 ms.

Medido el 26 de diciembre de 2026 en una máquina en la nube de 4 núcleos. En otra computadora cambian los números.

## Compilar y probar

Hace falta Java 21.

| Comando | Qué hace |
|---|---|
| `./gradlew build` | Compila y corre las pruebas sin Minecraft. El `.jar` queda en `build/libs` |
| `./gradlew runGameTestServer` | Corre las pruebas dentro del juego |
| `./gradlew runInstalado` | Las mismas pruebas, con el `.jar` instalado como lo tendría un jugador |
| `./gradlew validar -Pcarpeta=ruta` | Revisa los archivos de un servidor sin abrir Minecraft |
| `./gradlew runClient` | Abre Minecraft con el mod |
| `./gradlew runClient -Pguion=herramientas/guiones/pueblo.txt` | El juego se maneja solo y toma capturas |
| `./gradlew runServer` | Abre un servidor. Pide aceptar el [EULA de Minecraft](https://www.minecraft.net/es-mx/eula) en `run/eula.txt` |
| `./gradlew runServer -PconFtb` | Lo mismo, con FTB Quests al lado |

## Licencia

[GPL-3.0](LICENSE). Puedes usar, cambiar y compartir el mod si mantienes la misma licencia y entregas el código.

- [Créditos](CREDITOS.md): qué proyectos usa y con qué permiso.
- [Procedencia](procedencia.csv): de dónde salió cada archivo que no es nuestro.
- [Cómo se hizo](COMO_SE_HIZO.md)
