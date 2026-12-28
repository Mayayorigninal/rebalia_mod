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
import rebalia.mod.mente.Hecho;
import rebalia.mod.mente.LectorDeHechos;

/**
 * Cómo sienten, hablan y deciden todos los que tienen mente. El mod trae las suyas en assets/rebalia_mod/mente, y lo que haya
 * en mente/ de la carpeta del servidor las cambia: los sucesos, uno por uno; los demás archivos, enteros.
 */
public record Reglas(Map<String, Hecho> hechos, Dialogo dialogo, LoQueDicen frases) {
    static final String CARPETA = "mente";
    static final String SUCESOS = "sucesos";
    static final String DIALOGO = "dialogo";
    static final String FRASES = "frases";
    /** Lo que hay en el mod, para que se pueda copiar y cambiar. */
    public static final List<String> ARCHIVOS = List.of(SUCESOS, DIALOGO, FRASES);
    private static Reglas delMod;

    /** Las que trae el mod. */
    public static synchronized Reglas delMod() {
        if (delMod == null) {
            Consumer<Problema> fallar = problema -> {
                throw new IllegalStateException(problema.toString());
            };
            delMod = new Reglas(LectorDeHechos.todos(incluido(SUCESOS, fallar)), dialogo(incluido(DIALOGO, fallar)),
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
            default -> LectorDeHechos.todos(campos);
        };
    }

    private static Dialogo dialogo(Campos campos) {
        Dialogo leido = LectorDeDialogo.leer(CARPETA, campos);
        campos.cerrar();
        return leido;
    }

    /** Estas, con lo escrito en la carpeta del servidor encima. */
    @SuppressWarnings("unchecked")
    Reglas con(List<Object> suyos) {
        Map<String, Hecho> todos = new HashMap<>(hechos);
        Dialogo suyo = dialogo;
        LoQueDicen suyas = frases;
        for (Object uno : suyos) {
            if (uno instanceof Dialogo otro) {
                suyo = otro;
            } else if (uno instanceof LoQueDicen otras) {
                suyas = otras;
            } else {
                todos.putAll((Map<String, Hecho>) uno);
            }
        }
        return new Reglas(Map.copyOf(todos), suyo, suyas);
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
