package rebalia.mod.datos;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

/** Nombres para quien no tiene. Están en assets/rebalia_mod/nombres.txt. */
public final class Gente {
    private static final int INTENTOS = 200;
    private static final Map<String, List<String>> LISTAS = leer();

    private Gente() {
    }

    public static List<String> nombres(boolean mujer) {
        return LISTAS.get(mujer ? "mujeres" : "hombres");
    }

    public static List<String> apellidos() {
        return LISTAS.get("apellidos");
    }

    /** Un nombre y un apellido, o dos si con uno ya se repite demasiado. */
    static String alguien(boolean mujer, Random azar, Predicate<String> yaSeUsa) {
        String nombre = "";
        for (int i = 0; i < INTENTOS; i++) {
            nombre = uno(nombres(mujer), azar) + " " + uno(apellidos(), azar) + (i < INTENTOS / 2 ? "" : " " + uno(apellidos(), azar));
            if (!yaSeUsa.test(nombre)) {
                break;
            }
        }
        return nombre;
    }

    private static String uno(List<String> lista, Random azar) {
        return lista.get(azar.nextInt(lista.size()));
    }

    private static Map<String, List<String>> leer() {
        try (InputStream entrada = Gente.class.getResourceAsStream("/assets/rebalia_mod/nombres.txt")) {
            Map<String, List<String>> listas = new HashMap<>();
            new String(entrada.readAllBytes(), StandardCharsets.UTF_8).lines().forEach(linea -> {
                List<String> palabras = List.of(linea.split(" "));
                listas.put(palabras.getFirst(), palabras.subList(1, palabras.size()));
            });
            return listas;
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
