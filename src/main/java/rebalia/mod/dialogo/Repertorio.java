package rebalia.mod.dialogo;

import java.util.List;

/**
 * Lo que alguien dice sin que le hablen: al ver pasar a un jugador, a solas o con otro vecino.
 *
 * @param saludos se le dicen a quien pasa
 * @param frases  se dicen al aire
 * @param sustos  se gritan cuando pasa algo
 */
public record Repertorio(String id, String archivo, List<Frase> saludos, List<Frase> frases, List<Platica> charlas,
                         List<Susto> sustos, Menciones menciones) implements Escrito {
    /** En «repertorio», para alguien que no dice nada, ni lo que dicen todos. */
    public static final String NADA = "nada";
    /** El archivo que usan todos, además del suyo. */
    public static final String TODOS = "todos";

    /** Algo que solo se dice cuando viene al caso. */
    public interface Ocasion {
        Condicion si();

        /** Con qué se reconoce, para no repetirlo. */
        String clave();
    }

    public record Frase(Condicion si, String texto) implements Ocasion {
        @Override
        public String clave() {
            return texto;
        }
    }

    /** @param por con qué suceso, o null si con cualquiera */
    public record Susto(Condicion si, Suceso por, String texto) implements Ocasion {
        @Override
        public String clave() {
            return texto;
        }
    }

    /**
     * Una charla entre dos vecinos, que hablan por turnos. Empieza quien la tiene en su repertorio.
     *
     * @param con ids de con quién puede ser; vacía si con cualquiera
     */
    public record Platica(Condicion si, List<String> con, List<String> lineas) implements Ocasion {
        @Override
        public String clave() {
            return lineas.getFirst();
        }
    }
}
