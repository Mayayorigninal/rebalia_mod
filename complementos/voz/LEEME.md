# Rebalia Voz

Hace que se oiga la voz en las llamadas del celular de Rebalia Mod, con [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat).

- Va en la carpeta `mods` **del servidor**, junto a `rebalia_mod` y Simple Voice Chat. Los jugadores solo necesitan estos dos últimos.
- Simple Voice Chat usa un puerto UDP propio (24454 de fábrica) que debe estar abierto en el servidor.
- Quien está en una llamada oye a los demás aunque estén lejos o en otra dimensión. Si están cerca se oyen como siempre.
- Sin este complemento, las llamadas funcionan igual, pero sin sonido.

## Por qué es un mod aparte

Simple Voice Chat es de código cerrado y Rebalia Mod es GPL-3.0. Este complemento es MIT, no usa código de ninguno de los dos y no los trae dentro: a Rebalia Mod le lee dos números que deja anotados en cada jugador (`rebalia_mod_llamada` y `rebalia_mod_oye`, el número de su llamada), y a Simple Voice Chat le habla por la API que publica para otros mods.

## Compilar

Desde la raíz del repositorio: `./gradlew -p complementos/voz build`. Queda en `complementos/voz/build/libs`.
