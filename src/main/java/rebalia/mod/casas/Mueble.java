package rebalia.mod.casas;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import rebalia.mod.datos.Faena;

/**
 * Para qué le sirve un bloque a un vecino.
 *
 * @param oficio el de un puesto, como «panadero», o null
 */
public record Mueble(Tipo tipo, String oficio) {
    public enum Tipo {
        CAMA("cama"), PUERTA("puerta"), PORTON("portón"), ASIENTO("asiento"), PUESTO("puesto de trabajo"), GUARDAR("para guardar cosas"),
        CAMPANA("campana"), LETRERO("letrero"), NADA("nada");

        private final String comoSeLlama;

        Tipo(String comoSeLlama) {
            this.comoSeLlama = comoSeLlama;
        }
    }

    public static final Mueble CAMA = new Mueble(Tipo.CAMA, null);
    public static final Mueble PUERTA = new Mueble(Tipo.PUERTA, null);
    public static final Mueble PORTON = new Mueble(Tipo.PORTON, null);
    public static final Mueble ASIENTO = new Mueble(Tipo.ASIENTO, null);
    public static final Mueble GUARDAR = new Mueble(Tipo.GUARDAR, null);
    public static final Mueble CAMPANA = new Mueble(Tipo.CAMPANA, null);
    public static final Mueble LETRERO = new Mueble(Tipo.LETRERO, null);
    public static final Mueble NADA = new Mueble(Tipo.NADA, null);

    public static Mueble puesto(String oficio) {
        return new Mueble(Tipo.PUESTO, oficio);
    }

    /** Lo que alguien le puede enseñar al mod sobre un bloque de otro mod: «asiento», «guardar», «nada» o un oficio. Null si no existe. */
    public static Mueble conNombre(String nombre) {
        return switch (nombre) {
            case "asiento" -> ASIENTO;
            case "guardar" -> GUARDAR;
            case "nada" -> NADA;
            default -> Faena.delOficio(nombre) == null ? null : puesto(nombre);
        };
    }

    public static List<String> nombres() {
        return Stream.concat(Stream.of("asiento", "guardar", "nada"), Faena.oficios().stream()).toList();
    }

    /** Cómo se le explica a una persona, como «puesto de trabajo (panadero)». */
    public String queEs() {
        return tipo.comoSeLlama + (oficio == null ? "" : " (" + oficio + ")");
    }

    boolean es(Tipo... tipos) {
        return Arrays.asList(tipos).contains(tipo);
    }

    public boolean esPuerta() {
        return es(Tipo.PUERTA, Tipo.PORTON);
    }
}
