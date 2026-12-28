package rebalia.mod.mente;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;
import rebalia.mod.datos.Reglas;

/** Que un pueblo de cincuenta se vea vivo: con amigos, algún pleito y nadie hundido. */
class PuebloTest {
    private static final int GENTE = 50;
    private static final int PUEBLOS = 20;
    private final Map<String, Hecho> hechos = Reglas.delMod().hechos();

    private record Pueblo(Comunidad gente, List<Pasado.Rutina> rutinas) {
        double promedio(ToDoubleFunction<Mente> que) {
            return gente.mentes().stream().mapToDouble(que).average().orElse(0);
        }

        double parte(Predicate<Mente> quienes) {
            return promedio(una -> quienes.test(una) ? 1 : 0);
        }

        void dias(int cuantos) {
            for (int dia = 0; dia < cuantos; dia++) {
                Pasado.dia(gente, rutinas);
            }
        }
    }

    private Pueblo pueblo(long semilla) {
        Random azar = new Random(semilla);
        Comunidad gente = new Comunidad(new Calendario(), azar);
        gente.usar(hechos);
        List<Pasado.Rutina> rutinas = new ArrayList<>();
        for (int i = 0; i < GENTE; i++) {
            String id = "vecino" + semilla + "_" + i;
            Map<String, Lazo> familia = new HashMap<>();
            for (int otro = i / 3 * 3; otro < i / 3 * 3 + 3; otro++) {
                if (otro != i && i % 9 < 6) {
                    familia.put("vecino" + semilla + "_" + otro, new Lazo(45, 0, Parentesco.PRIMOS, 0));
                }
            }
            gente.llega(id, "Vecino " + i, i % 2 == 0, Caracter.nuevo(azar, Map.of(), List.of(), List.of()), familia);
            rutinas.add(new Pasado.Rutina(id, "casa" + i / 3, azar.nextInt(10) < 7 ? "taller" + azar.nextInt(14) : null));
        }
        Pasado.vivir(gente, rutinas, Pasado.DIAS);
        return new Pueblo(gente, rutinas);
    }

    @Test
    void unPuebloTranquilo() {
        double[] todo = new double[7];
        for (int i = 0; i < PUEBLOS; i++) {
            Pueblo pueblo = pueblo(i);
            pueblo.dias(60);
            Comunidad gente = pueblo.gente();
            todo[0] += pueblo.parte(una -> gente.lazosDe(una, Aprecio.AMISTAD) > 0);
            todo[1] += pueblo.promedio(una -> gente.lazosDe(una, Aprecio.AMISTAD));
            todo[2] += pueblo.promedio(una -> gente.lazosDe(una, Aprecio.DISGUSTO));
            todo[3] += pueblo.parte(Mente::estaEnCrisis);
            todo[4] += pueblo.promedio(Mente::estres);
            todo[5] += pueblo.promedio(una -> una.animo(gente.calendario()));
            todo[6] += pueblo.parte(una -> una.lazos().keySet().stream().anyMatch(otra -> Math.abs(una.aprecio(otra, gente.calendario())) > 95));
        }
        for (int i = 0; i < todo.length; i++) {
            todo[i] /= PUEBLOS;
        }
        String resumen = String.format("con amigo %.2f, amigos %.1f, rivales %.2f, en crisis %.3f, estrés %.0f, ánimo %.0f, al tope %.2f",
                todo[0], todo[1], todo[2], todo[3], todo[4], todo[5], todo[6]);
        System.out.println(resumen);
        assertTrue(todo[0] >= 0.75, resumen);
        assertTrue(todo[1] <= 8, resumen);
        assertTrue(todo[2] >= 0.15 && todo[2] < 3, resumen);
        assertTrue(todo[3] < 0.05, resumen);
        assertTrue(todo[6] < 0.05, resumen);
    }

    /** Un golpe con dos testigos se cuenta, pero no lo sabe todo el mundo. */
    @Test
    void losChismesCorren() {
        double saben = 0;
        double fama = 0;
        String jugador = "@00000000-0000-0000-0000-000000000001";
        for (int i = 0; i < PUEBLOS; i++) {
            Pueblo pueblo = pueblo(i);
            String base = "vecino" + i + "_";
            pueblo.gente().paso("golpe", jugador, base + 3, List.of(base + 10, base + 20));
            int cual = pueblo.gente().numeros;
            pueblo.dias(4);
            saben += pueblo.gente().mentes().stream().filter(una -> una.noticias.containsKey(cual)).count();
            fama += pueblo.parte(una -> una.aprecio(jugador, pueblo.gente().calendario()) < -1);
        }
        String resumen = String.format("saben %.0f de 50, piensan mal %.2f", saben / PUEBLOS, fama / PUEBLOS);
        System.out.println(resumen);
        assertTrue(saben / PUEBLOS > 8 && saben / PUEBLOS < 42, resumen);
    }

    /** Veinte días con ataques: se nota, pero el pueblo no se hunde. */
    @Test
    void unAsedio() {
        double crisis = 0;
        double estres = 0;
        for (int i = 0; i < PUEBLOS; i++) {
            Pueblo pueblo = pueblo(i);
            Random azar = new Random(i);
            for (int dia = 0; dia < 20; dia++) {
                for (Mente una : pueblo.gente().mentes()) {
                    if (azar.nextInt(100) < 15) {
                        pueblo.gente().paso("ataque_de_monstruo", null, una.persona(), List.of());
                    }
                }
                pueblo.dias(1);
            }
            crisis += pueblo.parte(Mente::estaEnCrisis);
            estres += pueblo.promedio(Mente::estres);
        }
        String resumen = String.format("en crisis %.3f, estrés %.0f", crisis / PUEBLOS, estres / PUEBLOS);
        System.out.println(resumen);
        assertTrue(crisis / PUEBLOS < 0.15 && estres / PUEBLOS > 20, resumen);
    }

    /** Lo que se guarda con el mundo vuelve igual. */
    @Test
    void seGuardaYSeLee() {
        Pueblo pueblo = pueblo(7);
        pueblo.dias(3);
        pueblo.gente().paso("golpe", "@00000000-0000-0000-0000-000000000001", "vecino7_3", List.of("vecino7_10"));
        Map<String, Object> guardado = Archivo.de(pueblo.gente());
        Comunidad otra = Archivo.leer(guardado, new Random());
        assertEquals(guardado, Archivo.de(otra));
    }
}
