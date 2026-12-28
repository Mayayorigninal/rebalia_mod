package rebalia.mod.mente;

/**
 * Algo que pasó de verdad. Hay uno solo para todo el pueblo y nunca cambia; lo que cambia es la {@link Version} de cada quien.
 *
 * @param numero     con el que lo recuerdan, o 0 si nadie lo contará
 * @param acto       qué fue: el id de un {@link Hecho}
 * @param autor      quién lo hizo, o null si nadie
 * @param victima    a quién le pasó, o null
 * @param beneficia  a quién le convino, o null
 * @param causadoPor el número de otro suceso que lo provocó, o 0
 * @param lugar      el punto del mapa donde fue, o null
 * @param cuando     en ticks del pueblo
 */
public record Suceso(int numero, String acto, String autor, String victima, String beneficia, int causadoPor, String lugar, long cuando) {
}
