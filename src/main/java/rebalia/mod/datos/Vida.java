package rebalia.mod.datos;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Cuánto aguanta un NPC y qué pasa si lo matan.
 *
 * @param mortal  si no, nada lo lastima
 * @param alMorir quién ocupa después su lugar
 * @param puntos  como los de un jugador, que tiene 20
 */
public record Vida(boolean mortal, AlMorir alMorir, int puntos) {
    public static final int PUNTOS = 20;

    public enum AlMorir {
        /** Llega alguien con su mismo oficio y su misma casa, pero con otro nombre y otra cara. */
        OTRO,
        /** Regresa la misma persona. */
        VUELVE,
        /** Nadie, hasta que un administrador lo decida. */
        NADIE;

        /** Como se escribe en los archivos. */
        public String nombre() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static List<String> nombres() {
            return Arrays.stream(values()).map(AlMorir::nombre).toList();
        }

        static AlMorir conNombre(String nombre) {
            return Arrays.stream(values()).filter(uno -> uno.nombre().equals(nombre)).findFirst().orElse(null);
        }
    }

    /** Lee «mortal», «al_morir» y «vida». */
    static Vida leer(Campos campos) {
        boolean mortal = campos.siNo("mortal", false);
        String escrito = campos.texto("al_morir", AlMorir.OTRO.nombre());
        AlMorir alMorir = AlMorir.conNombre(escrito);
        if (alMorir == null) {
            campos.error(campos.linea("al_morir"), "«al_morir» puede ser: " + String.join(", ", AlMorir.nombres())
                    + Parecidos.pista(escrito, AlMorir.nombres()));
            alMorir = AlMorir.OTRO;
        }
        int puntos = (int) campos.numero("vida", PUNTOS, 1, 1000);
        if (!mortal && (campos.tiene("al_morir") || campos.tiene("vida"))) {
            String campo = campos.tiene("al_morir") ? "al_morir" : "vida";
            campos.aviso(campos.linea(campo), "«" + campo + "» no hace nada sin «mortal: sí»: a este NPC nada lo lastima");
        }
        return new Vida(mortal, alMorir, puntos);
    }
}
