package rebalia.mod.dialogo;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Nodo;
import rebalia.mod.datos.Parecidos;
import rebalia.mod.dialogo.condiciones.Alguna;
import rebalia.mod.dialogo.condiciones.Aprecia;
import rebalia.mod.dialogo.condiciones.Clima;
import rebalia.mod.dialogo.condiciones.DeLaPlatica;
import rebalia.mod.dialogo.condiciones.EnLaMano;
import rebalia.mod.dialogo.condiciones.EnMision;
import rebalia.mod.dialogo.condiciones.Equipo;
import rebalia.mod.dialogo.condiciones.EsDeCaracter;
import rebalia.mod.dialogo.condiciones.EsDia;
import rebalia.mod.dialogo.condiciones.Etiqueta;
import rebalia.mod.dialogo.condiciones.Haciendo;
import rebalia.mod.dialogo.condiciones.Horario;
import rebalia.mod.dialogo.condiciones.Logro;
import rebalia.mod.dialogo.condiciones.Marcador;
import rebalia.mod.dialogo.condiciones.Murio;
import rebalia.mod.dialogo.condiciones.Nivel;
import rebalia.mod.dialogo.condiciones.No;
import rebalia.mod.dialogo.condiciones.PuedeContar;
import rebalia.mod.dialogo.condiciones.Recuerda;
import rebalia.mod.dialogo.condiciones.Sabe;
import rebalia.mod.dialogo.condiciones.Siente;
import rebalia.mod.dialogo.condiciones.Tiene;
import rebalia.mod.dialogo.condiciones.TieneMonedas;
import rebalia.mod.dialogo.condiciones.Todas;
import rebalia.mod.dialogo.condiciones.Vivio;
import rebalia.mod.dialogo.condiciones.Zona;

/** Todas las condiciones que se pueden escribir en «si». Para agregar una, escribe su archivo y anótala aquí. */
public final class Condiciones {
    private static final Map<String, Function<Lectura, Condicion>> TIPOS = new TreeMap<>(Map.ofEntries(
            Map.entry("alguna", Alguna::leer),
            Map.entry("aprecio", Aprecia::leer),
            Map.entry("caracter", EsDeCaracter::leer),
            Map.entry("clima", Clima::leer),
            Map.entry("dia", EsDia::leer),
            Map.entry("en_la_mano", EnLaMano::leer),
            Map.entry("equipo", Equipo::leer),
            Map.entry("etiqueta", Etiqueta::leer),
            Map.entry("haciendo", Haciendo::leer),
            Map.entry("hora", Horario::leer),
            Map.entry("logro", Logro::leer),
            Map.entry("marcador", Marcador::leer),
            Map.entry("mision", EnMision::leer),
            Map.entry("monedas", TieneMonedas::leer),
            Map.entry("murio", Murio::leer),
            Map.entry("nivel", Nivel::leer),
            Map.entry("no", No::leer),
            Map.entry("puede_contar", PuedeContar::leer),
            Map.entry("recuerda", Recuerda::leer),
            Map.entry("sabe", Sabe::leer),
            Map.entry("siente", Siente::leer),
            Map.entry("tiene", Tiene::leer),
            Map.entry("todas", Todas::leer),
            Map.entry("vivio", Vivio::leer),
            Map.entry("zona", Zona::leer)));

    static {
        DeLaPlatica.campos().forEach(uno -> TIPOS.put(uno, lectura -> DeLaPlatica.leer(uno, lectura)));
    }

    private Condiciones() {
    }

    public static Set<String> nombres() {
        return TIPOS.keySet();
    }

    /** Una condición, o una lista en la que se deben cumplir todas. */
    static Condicion leer(Campos padre, Nodo nodo, Menciones menciones) {
        if (nodo.esLista()) {
            List<Condicion> todas = nodo.lista().stream().map(una -> leer(padre, una, menciones)).toList();
            return todas.size() == 1 ? todas.getFirst() : new Todas(todas);
        }
        Campos campos = padre.de(nodo);
        if (campos.nombres().stream().anyMatch(DeLaPlatica.campos()::contains)) {
            // Lo de la plática se combina mucho, así que se puede escribir junto: {trato: amigo, voz: seco}.
            var lectura = new Lectura(campos, menciones);
            List<Condicion> juntas = campos.nombres().stream().filter(TIPOS::containsKey).map(uno -> TIPOS.get(uno).apply(lectura)).toList();
            campos.cerrar();
            return juntas.size() == 1 ? juntas.getFirst() : new Todas(juntas);
        }
        Condicion condicion = unaDe(TIPOS, campos, menciones, "condición");
        return condicion == null ? Condicion.SIEMPRE : condicion;
    }

    /** Lee lo que diga ese mapa, que debe llevar justo uno de esos nombres. */
    static <T> T unaDe(Map<String, Function<Lectura, T>> tipos, Campos campos, Menciones menciones, String queEs) {
        List<String> cuales = campos.nombres().stream().filter(tipos::containsKey).toList();
        if (cuales.size() != 1) {
            String escrito = campos.nombres().stream().findFirst().orElse("");
            campos.error(campos.linea(), cuales.size() > 1
                    ? "aquí hay dos cosas, «" + cuales.get(0) + "» y «" + cuales.get(1) + "»: escribe cada una en su "
                            + "propia línea de una lista, con «- » al principio"
                    : "no conozco la " + queEs + " «" + escrito + "». Puede ser: " + String.join(", ", tipos.keySet())
                            + Parecidos.pista(escrito, tipos.keySet()));
            return null;
        }
        T leida = tipos.get(cuales.getFirst()).apply(new Lectura(campos, menciones));
        campos.cerrar();
        return leida;
    }
}
