package rebalia.mod.celular;

import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.RebaliaMod;
import rebalia.mod.casas.Casa;
import rebalia.mod.casas.EscritorDeCasas;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.Nombres;
import rebalia.mod.datos.Problema;

/** Guarda casas y dice quién vive y quién trabaja en cada una. */
final class Casero {
    private static final int LARGO_DEL_NOMBRE = 60;

    private Casero() {
    }

    /** Las casas nuevas van a un archivo por mundo. */
    private static String archivoDe(String mundo) {
        return "casas/casas" + (mundo.equals("minecraft:overworld") ? "" : "_" + mundo.replaceAll("[^a-z0-9]+", "_")) + ".yml";
    }

    static void guardarNueva(ServerPlayer jugador, Casa vista, String nombre) {
        String seLlama = nombre.strip();
        if (seLlama.isEmpty() || seLlama.length() > LARGO_DEL_NOMBRE) {
            throw new IllegalStateException("El nombre de una casa lleva de 1 a " + LARGO_DEL_NOMBRE + " letras");
        }
        Datos datos = RebaliaMod.poblacion().datos();
        String id = Nombres.id(seLlama.replaceFirst("^(?i)(la|el|las|los) ", ""),
                uno -> datos.casas().todas().containsKey(uno) || datos.caminos().punto(uno) != null);
        guardar(jugador, new Casa(id, archivoDe(vista.mundo()), 0, seLlama, vista.mundo(), vista.caja(), vista.puertas(), vista.camas(), vista.asientos(),
                vista.puestos(), vista.pasillos()), seLlama + " quedó guardada como «" + id + "»");
    }

    static void actualizar(ServerPlayer jugador, Casa vieja, Casa ahora) {
        guardar(jugador, EscritorDeCasas.actualizar(vieja, ahora), "Quedó al día: " + vieja.nombre());
    }

    private static void guardar(ServerPlayer jugador, Casa casa, String dicho) {
        Escritorio.cambiar(jugador, (guardador, datos) -> {
            String texto = guardador.leer(casa.archivo());
            var hoja = new Hoja(texto == null ? "" : texto);
            EscritorDeCasas.escribir(hoja, casa);
            return Map.of(casa.archivo(), hoja.texto());
        }, avisos -> terminar(jugador, dicho, avisos));
    }

    static void nombrar(ServerPlayer jugador, Casa casa, String nombre) {
        if (nombre.isBlank() || nombre.length() > LARGO_DEL_NOMBRE) {
            throw new IllegalStateException("El nombre de una casa lleva de 1 a " + LARGO_DEL_NOMBRE + " letras");
        }
        Escritorio.cambiar(jugador, (guardador, datos) -> {
            var hoja = new Hoja(guardador.leer(casa.archivo()));
            hoja.escribir(nombre.strip(), casa.id(), "se_llama");
            return Map.of(casa.archivo(), hoja.texto());
        }, avisos -> Celular.decir(jugador, "Ahora se llama " + nombre.strip(), false));
    }

    static void borrar(ServerPlayer jugador, Casa casa) {
        var casas = RebaliaMod.poblacion().datos().casas();
        List<String> suyos = casas.vivenEn(casa.id()).isEmpty() ? casas.trabajanEn(casa.id()) : casas.vivenEn(casa.id());
        if (!suyos.isEmpty()) {
            throw new IllegalStateException("Ahí vive o trabaja " + nombre(suyos.getFirst()) + (suyos.size() > 1 ? " y " + (suyos.size() - 1) + " más" : "")
                    + ". Dales otra casa primero");
        }
        Escritorio.cambiar(jugador, (guardador, datos) -> {
            var hoja = new Hoja(guardador.leer(casa.archivo()));
            hoja.quitar(casa.id());
            return Map.of(casa.archivo(), hoja.texto());
        }, avisos -> Celular.decir(jugador, "Ya no es una casa. Los bloques siguen ahí", false));
    }

    /**
     * Cambia de casa o de trabajo a alguien.
     *
     * @param mueble el punto exacto que usará, como «casa_3_cama_1», o null para que le toque el que esté libre
     */
    static void mudar(ServerPlayer jugador, String npc, Casa casa, boolean aTrabajar, String mueble) {
        Datos ahora = RebaliaMod.poblacion().datos();
        if (!ahora.fichas().containsKey(npc)) {
            throw new IllegalStateException("No existe ese vecino");
        }
        String archivo = ahora.archivoDelNpc(npc);
        List<String> apodos = aTrabajar ? List.of("trabajo") : List.of("casa", "cama", "mesa");
        Escritorio.cambiar(jugador, (guardador, datos) -> {
            var hoja = new Hoja(guardador.leer(archivo));
            hoja.escribir(casa.id(), aTrabajar ? "trabaja" : "vive");
            // Lo que decía a mano era de su casa de antes.
            apodos.stream().filter(apodo -> hoja.tiene("lugares", apodo)).forEach(apodo -> hoja.quitar("lugares", apodo));
            if (mueble != null) {
                hoja.escribir(mueble, "lugares", aTrabajar ? "trabajo" : "cama");
            }
            return Map.of(archivo, hoja.texto());
        }, avisos -> {
            Ficha ficha = RebaliaMod.poblacion().datos().fichas().get(npc);
            boolean va = ficha != null && ficha.todosLosPasos().anyMatch(paso -> paso.puntos().stream().anyMatch(punto -> punto.equals(casa.id()) || punto.startsWith(casa.id() + "_")));
            Celular.decir(jugador, va ? nombre(npc) + (aTrabajar ? " ya trabaja en " : " ya vive en ") + casa.nombre()
                    : "Quedó escrito, pero la agenda de " + nombre(npc) + " nunca va ahí. Usa " + (aTrabajar ? "«trabajo»" : "«cama», «mesa» o «casa»")
                    + " como lugar en su agenda", !va);
        });
    }

    static String nombre(String npc) {
        Ficha ficha = RebaliaMod.poblacion().datos().fichas().get(npc);
        return ficha == null ? npc : ficha.nombre();
    }

    private static void terminar(ServerPlayer jugador, String dicho, List<Problema> avisos) {
        Celular.decir(jugador, dicho + (avisos.isEmpty() ? "" : ". Hay algo que arreglar: míralo en Avisos"), false);
    }
}
