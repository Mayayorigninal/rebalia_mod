package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Nodo;
import rebalia.mod.datos.Parecidos;

/** Lee los campos «saludos», «frases», «charlas» y «sustos» de un archivo de repertorios/ o de npcs/. */
public final class LectorDeRepertorio {
    /** En una charla, el nombre de quien escucha. */
    public static final String VECINO = "{vecino}";
    /** Caben en un globo sobre la cabeza sin tapar la vista. */
    private static final int LARGO_MAXIMO = 90;
    private static final Set<String> HUECOS = Textos.conLosDeLaMente("jugador", "npc");

    private final Campos campos;
    private final Menciones menciones = new Menciones();

    private LectorDeRepertorio(Campos campos) {
        this.campos = campos;
    }

    /** Lee esos campos y deja los demás a quien llama. Null si no hay ninguno. */
    public static Repertorio leer(String id, Campos campos) {
        var lector = new LectorDeRepertorio(campos);
        List<Repertorio.Frase> saludos = lector.lista("saludos", lector::frases);
        List<Repertorio.Frase> frases = lector.lista("frases", lector::frases);
        List<Repertorio.Platica> charlas = lector.lista("charlas", nodo -> List.of(lector.charla(nodo)));
        List<Repertorio.Susto> sustos = lector.lista("sustos", lector::sustos);
        return saludos.isEmpty() && frases.isEmpty() && charlas.isEmpty() && sustos.isEmpty() ? null
                : new Repertorio(id, campos.archivo(), saludos, frases, charlas, sustos, lector.menciones);
    }

    private <T> List<T> lista(String campo, Function<Nodo, List<T>> cada) {
        Nodo nodo = campos.nodo(campo);
        if (nodo == null) {
            return List.of();
        }
        if (!nodo.esLista()) {
            campos.error(nodo.linea(), "«" + campo + "» es una lista, con «- » al principio de cada línea");
            return List.of();
        }
        List<T> todas = new ArrayList<>();
        nodo.lista().forEach(una -> todas.addAll(cada.apply(una)));
        return List.copyOf(todas);
    }

    /** Un texto a secas, o «{si: ..., texto: ...}». Varios textos con el mismo «si» son varias frases. */
    private List<Repertorio.Frase> frases(Nodo nodo) {
        return nodo.esTexto() ? List.of(new Repertorio.Frase(Condicion.SIEMPRE, revisar(nodo.texto(), nodo.linea(), false)))
                : frases(campos.de(nodo), nodo.linea());
    }

    private List<Repertorio.Frase> frases(Campos frase, int linea) {
        Condicion si = new Lectura(frase, menciones).condicion("si");
        List<String> textos = frase.textos("texto");
        if (textos.isEmpty()) {
            frase.error(linea, "falta «texto», lo que dice");
        }
        frase.cerrar();
        return textos.stream().map(texto -> new Repertorio.Frase(si, revisar(texto, frase.linea("texto"), false))).toList();
    }

    /** Como una frase, y además «por», con lo que tuvo que pasar. */
    private List<Repertorio.Susto> sustos(Nodo nodo) {
        Suceso por = null;
        List<Repertorio.Frase> frases;
        if (nodo.esTexto()) {
            frases = frases(nodo);
        } else {
            Campos susto = campos.de(nodo);
            String escrito = susto.texto("por", null);
            por = escrito == null ? null : Suceso.conNombre(escrito);
            if (escrito != null && por == null) {
                susto.error(susto.linea("por"), "«por» puede ser: " + String.join(", ", Suceso.nombres())
                        + Parecidos.pista(escrito, Suceso.nombres()));
            }
            frases = frases(susto, nodo.linea());
        }
        Suceso suceso = por;
        return frases.stream().map(una -> new Repertorio.Susto(una.si(), suceso, una.texto())).toList();
    }

    /** Una lista de textos, o «{si: ..., con: ..., lineas: [...]}». */
    private Repertorio.Platica charla(Nodo nodo) {
        if (nodo.esLista()) {
            List<String> lineas = nodo.lista().stream().filter(Nodo::esTexto)
                    .map(linea -> revisar(linea.texto(), linea.linea(), true)).toList();
            return completa(Condicion.SIEMPRE, List.of(), lineas, lineas.size() == nodo.lista().size(), nodo.linea());
        }
        Campos charla = campos.de(nodo);
        Condicion si = new Lectura(charla, menciones).condicion("si");
        List<String> con = charla.textos("con");
        con.forEach(id -> menciones.agregar(Menciones.Tipo.NPC, id, charla.linea("con")));
        List<String> lineas = charla.textos("lineas").stream()
                .map(texto -> revisar(texto, charla.linea("lineas"), true)).toList();
        charla.cerrar();
        return completa(si, con, lineas, true, nodo.linea());
    }

    private Repertorio.Platica completa(Condicion si, List<String> con, List<String> lineas, boolean soloTextos, int linea) {
        if (!soloTextos || lineas.size() < 2) {
            campos.error(linea, "una charla lleva al menos dos frases, una por turno, como «- [\"¿Qué tal?\", \"Bien.\"]»");
            return new Repertorio.Platica(si, con, List.of("", ""));
        }
        return new Repertorio.Platica(si, con, lineas);
    }

    private String revisar(String texto, int linea, boolean enCharla) {
        String limpio = texto.strip();
        if (limpio.isEmpty()) {
            campos.error(linea, "aquí hay una frase vacía");
        } else if (limpio.length() > LARGO_MAXIMO) {
            campos.aviso(linea, "esta frase tiene " + limpio.length() + " letras y no se alcanza a leer al pasar. Con "
                    + LARGO_MAXIMO + " o menos se ve mejor");
        }
        Textos.revisar(limpio, linea, campos, menciones, enCharla ? Set.of("jugador", "npc", "vecino") : HUECOS);
        return limpio;
    }
}
