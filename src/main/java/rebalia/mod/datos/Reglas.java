package rebalia.mod.datos;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import rebalia.mod.dialogo.Correcciones;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.dialogo.LectorDeDialogo;
import rebalia.mod.dialogo.LectorDePiezas;
import rebalia.mod.dialogo.LoQueDicen;
import rebalia.mod.dialogo.Piezas;
import rebalia.mod.mente.AccionDelMenu;
import rebalia.mod.mente.Costumbres;
import rebalia.mod.mente.Fe;
import rebalia.mod.mente.Hecho;
import rebalia.mod.mente.LectorDeAcciones;
import rebalia.mod.mente.LectorDeCostumbres;
import rebalia.mod.mente.LectorDeHechos;
import rebalia.mod.mente.Peligros;

/**
 * Cómo sienten, hablan y deciden todos los que tienen mente. El mod trae las suyas en assets/rebalia_mod/mente, y lo que haya
 * en mente/ de la carpeta del servidor las cambia: los sucesos y los valores, uno por uno; los demás archivos, enteros.
 */
public record Reglas(Costumbres costumbres, Dialogo dialogo, LoQueDicen frases, Map<String, Piezas> archivosDePiezas, Piezas piezas,
                     Peligros peligros, Correcciones correcciones) {
    private static final List<String> PIEZAS = List.of("todos", "acciones", "formas_de_hablar", "relaciones", "fe", "entre_vecinos", "consecuencias", "casos", "dia", "red_social");
    static final String CARPETA = "mente";
    static final String SUCESOS = "sucesos";
    static final String DIALOGO = "dialogo";
    static final String FRASES = "frases";
    static final String VALORES = "valores";
    static final String FES = "fes";
    static final String ACCIONES = "acciones";
    static final String PELIGROS = "peligros";
    /** Lo que hay en el mod, para que se pueda copiar y cambiar. */
    public static final List<String> ARCHIVOS = List.of(SUCESOS, VALORES, FES, ACCIONES, PELIGROS, DIALOGO, FRASES);
    /** De «archivosDePiezas» sale «piezas», que es lo que se usa al hablar. */
    private static Reglas nueva(Costumbres costumbres, Dialogo dialogo, LoQueDicen frases, Map<String, Piezas> piezas, Peligros peligros) {
        return new Reglas(costumbres, dialogo, frases, piezas, Piezas.juntar(piezas.values()), peligros, Correcciones.NINGUNA);
    }

    /** Las mismas, con esas frases corregidas y no otras. */
    public Reglas con(Correcciones otras) {
        return new Reglas(costumbres, dialogo, frases, archivosDePiezas, piezas, peligros, otras);
    }

    private static Reglas delMod;

    /** Las que trae el mod. */
    public static synchronized Reglas delMod() {
        if (delMod == null) {
            Consumer<Problema> fallar = problema -> {
                throw new IllegalStateException(problema.toString());
            };
            Map<String, Piezas> piezas = new TreeMap<>();
            for (String cual : PIEZAS) {
                piezas.put(cual, piezas(incluido(LectorDePiezas.CARPETA, cual, fallar)));
            }
            delMod = nueva(new Costumbres(LectorDeHechos.todos(incluido(SUCESOS, fallar)),
                    LectorDeCostumbres.valores(incluido(VALORES, fallar)), LectorDeCostumbres.fes(incluido(FES, fallar)),
                    LectorDeAcciones.todas(incluido(ACCIONES, fallar))), dialogo(incluido(DIALOGO, fallar)),
                    LoQueDicen.leer(CARPETA, incluido(FRASES, fallar)), piezas, Peligros.leer(incluido(PELIGROS, fallar)));
        }
        return delMod;
    }

    /** Lo que dice uno de sus archivos: sucesos sueltos, un diálogo o frases. */
    static Object leer(String archivo, Nodo nodo, Consumer<Problema> problemas) {
        Campos campos = new Campos(archivo, nodo, problemas);
        return switch (Carpeta.nombreCorto(archivo)) {
            case DIALOGO -> dialogo(campos);
            case FRASES -> LoQueDicen.leer(CARPETA, campos);
            case VALORES -> new Costumbres(Map.of(), LectorDeCostumbres.valores(campos), Map.of(), Map.of());
            case FES -> new Costumbres(Map.of(), Map.of(), LectorDeCostumbres.fes(campos), Map.of());
            case PELIGROS -> Peligros.leer(campos);
            case ACCIONES -> new Costumbres(Map.of(), Map.of(), Map.of(), LectorDeAcciones.todas(campos));
            default -> new Costumbres(LectorDeHechos.todos(campos), Map.of(), Map.of(), Map.of());
        };
    }

    static Piezas piezas(Campos campos) {
        Piezas leidas = LectorDePiezas.leer(Carpeta.nombreCorto(campos.archivo()), campos.archivo(), campos);
        campos.cerrar();
        return leidas;
    }

    private static Dialogo dialogo(Campos campos) {
        Dialogo leido = LectorDeDialogo.leer(CARPETA, campos);
        campos.cerrar();
        return leido;
    }

    /** Estas, con lo escrito en la carpeta del servidor encima. */
    Reglas con(List<Object> suyos, List<Piezas> suyasDePiezas) {
        Map<String, Hecho> hechos = new HashMap<>(costumbres.hechos());
        Map<String, String> valores = new HashMap<>(costumbres.valores());
        Map<String, Fe> fes = costumbres.fes();
        Map<String, AccionDelMenu> acciones = costumbres.acciones();
        Dialogo suyo = dialogo;
        LoQueDicen suyas = frases;
        Peligros ante = peligros;
        for (Object uno : suyos) {
            switch (uno) {
                case Dialogo otro -> suyo = otro;
                case LoQueDicen otras -> suyas = otras;
                case Peligros otros -> ante = ante.con(otros);
                case Costumbres otras -> {
                    hechos.putAll(otras.hechos());
                    valores.putAll(otras.valores());
                    fes = otras.fes().isEmpty() ? fes : otras.fes();
                    acciones = otras.acciones().isEmpty() ? acciones : otras.acciones();
                }
                default -> throw new IllegalStateException(uno.toString());
            }
        }
        Map<String, Piezas> piezas = new TreeMap<>(archivosDePiezas);
        suyasDePiezas.forEach(una -> piezas.put(una.id(), una));
        return nueva(new Costumbres(Map.copyOf(hechos), Map.copyOf(valores), Map.copyOf(fes), acciones), suyo, suyas, piezas, ante);
    }

    public Map<String, Hecho> hechos() {
        return costumbres.hechos();
    }

    private static Campos incluido(String nombre, Consumer<Problema> fallar) {
        return incluido(CARPETA, nombre, fallar);
    }

    private static Campos incluido(String carpeta, String nombre, Consumer<Problema> fallar) {
        try (InputStream entrada = Reglas.class.getResourceAsStream("/assets/rebalia_mod/" + carpeta + "/" + nombre + ".yml")) {
            String texto = new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
            String archivo = carpeta + "/" + nombre + ".yml";
            return new Campos(archivo, LectorYaml.leer(archivo, texto, fallar), fallar);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
