package rebalia.mod.datos;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.dialogo.LectorDeDialogo;
import rebalia.mod.dialogo.LoQueDicen;
import rebalia.mod.mente.Costumbres;
import rebalia.mod.mente.Fe;
import rebalia.mod.mente.Hecho;
import rebalia.mod.mente.LectorDeCostumbres;
import rebalia.mod.mente.LectorDeHechos;

/**
 * Cómo sienten, hablan y deciden todos los que tienen mente. El mod trae las suyas en assets/rebalia_mod/mente, y lo que haya
 * en mente/ de la carpeta del servidor las cambia: los sucesos y los valores, uno por uno; los demás archivos, enteros.
 */
public record Reglas(Costumbres costumbres, Dialogo dialogo, LoQueDicen frases) {
    static final String CARPETA = "mente";
    static final String SUCESOS = "sucesos";
    static final String DIALOGO = "dialogo";
    static final String FRASES = "frases";
    static final String VALORES = "valores";
    static final String FES = "fes";
    /** Lo que hay en el mod, para que se pueda copiar y cambiar. */
    public static final List<String> ARCHIVOS = List.of(SUCESOS, VALORES, FES, DIALOGO, FRASES);
    private static Reglas delMod;

    /** Las que trae el mod. */
    public static synchronized Reglas delMod() {
        if (delMod == null) {
            Consumer<Problema> fallar = problema -> {
                throw new IllegalStateException(problema.toString());
            };
            delMod = new Reglas(new Costumbres(LectorDeHechos.todos(incluido(SUCESOS, fallar)),
                    LectorDeCostumbres.valores(incluido(VALORES, fallar)), LectorDeCostumbres.fes(incluido(FES, fallar))), dialogo(incluido(DIALOGO, fallar)),
                    LoQueDicen.leer(CARPETA, incluido(FRASES, fallar)));
        }
        return delMod;
    }

    /** Lo que dice uno de sus archivos: sucesos sueltos, un diálogo o frases. */
    static Object leer(String archivo, Nodo nodo, Consumer<Problema> problemas) {
        Campos campos = new Campos(archivo, nodo, problemas);
        return switch (Carpeta.nombreCorto(archivo)) {
            case DIALOGO -> dialogo(campos);
            case FRASES -> LoQueDicen.leer(CARPETA, campos);
            case VALORES -> new Costumbres(Map.of(), LectorDeCostumbres.valores(campos), Map.of());
            case FES -> new Costumbres(Map.of(), Map.of(), LectorDeCostumbres.fes(campos));
            default -> new Costumbres(LectorDeHechos.todos(campos), Map.of(), Map.of());
        };
    }

    private static Dialogo dialogo(Campos campos) {
        Dialogo leido = LectorDeDialogo.leer(CARPETA, campos);
        campos.cerrar();
        return leido;
    }

    /** Estas, con lo escrito en la carpeta del servidor encima. */
    Reglas con(List<Object> suyos) {
        Map<String, Hecho> hechos = new HashMap<>(costumbres.hechos());
        Map<String, String> valores = new HashMap<>(costumbres.valores());
        Map<String, Fe> fes = costumbres.fes();
        Dialogo suyo = dialogo;
        LoQueDicen suyas = frases;
        for (Object uno : suyos) {
            switch (uno) {
                case Dialogo otro -> suyo = otro;
                case LoQueDicen otras -> suyas = otras;
                case Costumbres otras -> {
                    hechos.putAll(otras.hechos());
                    valores.putAll(otras.valores());
                    fes = otras.fes().isEmpty() ? fes : otras.fes();
                }
                default -> throw new IllegalStateException(uno.toString());
            }
        }
        return new Reglas(new Costumbres(Map.copyOf(hechos), Map.copyOf(valores), Map.copyOf(fes)), suyo, suyas);
    }

    public Map<String, Hecho> hechos() {
        return costumbres.hechos();
    }

    private static Campos incluido(String nombre, Consumer<Problema> fallar) {
        try (InputStream entrada = Reglas.class.getResourceAsStream("/assets/rebalia_mod/mente/" + nombre + ".yml")) {
            String texto = new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
            String archivo = CARPETA + "/" + nombre + ".yml";
            return new Campos(archivo, LectorYaml.leer(archivo, texto, fallar), fallar);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
