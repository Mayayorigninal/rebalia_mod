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
    private static final String JUGADOR = "@00000000-0000-0000-0000-000000000001";
    private final Costumbres costumbres = Reglas.delMod().costumbres();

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
        return pueblo(semilla, GENTE);
    }

    private Pueblo pueblo(long semilla, int cuantos) {
        Random azar = new Random(semilla);
        Comunidad gente = new Comunidad(new Calendario(), azar);
        gente.usar(costumbres);
        List<Pasado.Rutina> rutinas = new ArrayList<>();
        for (int i = 0; i < cuantos; i++) {
            String id = "vecino" + semilla + "_" + i;
            Map<String, Lazo> familia = new HashMap<>();
            for (int otro = i / 3 * 3; otro < Math.min(cuantos, i / 3 * 3 + 3); otro++) {
                if (otro != i && i % 9 < 6) {
                    familia.put("vecino" + semilla + "_" + otro, Lazo.nuevo(45, Parentesco.PRIMOS, 0));
                }
            }
            gente.llega(id, "Vecino " + i, i % 2 == 0, Caracter.nuevo(azar, Map.of(), Map.of(), costumbres.valores().keySet(), List.of()), familia);
            rutinas.add(new Pasado.Rutina(id, "casa" + i / 3, azar.nextInt(10) < 7 ? "taller" + azar.nextInt(14) : null));
        }
        gente.pertenecer(Map.of());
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

    /** Se puede querer a alguien y no creerle, y casi todos tienen en quién confiar. */
    @Test
    void laConfianzaVaAparte() {
        double confia = 0;
        double nadie = 0;
        double quiereSinConfiar = 0;
        for (int i = 0; i < PUEBLOS; i++) {
            Pueblo pueblo = pueblo(i);
            pueblo.dias(60);
            var calendario = pueblo.gente().calendario();
            confia += pueblo.parte(una -> una.lazos().keySet().stream().anyMatch(otra -> una.lazo(otra, calendario).confianza() > 40));
            nadie += pueblo.parte(una -> una.lazos().keySet().stream().noneMatch(otra -> una.lazo(otra, calendario).confianza() > 15));
            quiereSinConfiar += pueblo.promedio(una -> una.lazos().keySet().stream().map(otra -> una.lazo(otra, calendario))
                    .filter(lazo -> lazo.carino() > 35 && lazo.confianza() < 15).count());
        }
        String resumen = String.format("confía en alguien %.2f, en nadie %.2f, quiere sin confiar %.2f", confia / PUEBLOS, nadie / PUEBLOS,
                quiereSinConfiar / PUEBLOS);
        System.out.println(resumen);
        assertTrue(nadie / PUEBLOS < 0.12, resumen);
        assertTrue(quiereSinConfiar / PUEBLOS > 0.03, resumen);
    }

    /** Un golpe con dos testigos se cuenta, pero no lo sabe todo el mundo. Unos lo exageran y otros no lo creen. */
    @Test
    void losChismesCorren() {
        double saben = 0;
        double despues = 0;
        double exagerado = 0;
        double dudan = 0;
        double fama = 0;
        for (int i = 0; i < PUEBLOS; i++) {
            Pueblo pueblo = pueblo(i);
            String base = "vecino" + i + "_";
            pueblo.gente().paso("golpe", JUGADOR, base + 3, List.of(base + 10, base + 20));
            int cual = pueblo.gente().numeros;
            pueblo.dias(4);
            saben += versiones(pueblo, cual).stream().filter(Version::laCree).count();
            fama += pueblo.parte(una -> una.aprecio(JUGADOR, pueblo.gente().calendario()) < -1);
            pueblo.dias(8);
            List<Version> suyas = versiones(pueblo, cual);
            List<Version> creen = suyas.stream().filter(Version::laCree).toList();
            despues += creen.size();
            exagerado += creen.stream().filter(una -> una.grado() > 1).count() / (double) creen.size();
            dudan += suyas.size() - creen.size();
        }
        String resumen = String.format("a 4 días saben %.0f de 50, a 12 días %.0f, exagerado %.2f, no lo creen %.1f, piensan mal %.2f", saben / PUEBLOS,
                despues / PUEBLOS, exagerado / PUEBLOS, dudan / PUEBLOS, fama / PUEBLOS);
        System.out.println(resumen);
        assertTrue(saben / PUEBLOS > 8 && saben / PUEBLOS < 42, resumen);
        assertTrue(despues / PUEBLOS < 46, resumen);
        assertTrue(exagerado / PUEBLOS > 0.10 && exagerado / PUEBLOS < 0.45, resumen);
        assertTrue(dudan / PUEBLOS > 0.5, resumen);
    }

    private static List<Version> versiones(Pueblo pueblo, int suceso) {
        return pueblo.gente().mentes().stream().filter(una -> una.versiones().containsKey(suceso)).map(una -> una.versiones().get(suceso)).toList();
    }

    /** Un robo que nadie vio: a veces culpan a quien no fue, pero eso nunca basta para castigarlo. */
    @Test
    void nadieVioElRobo() {
        int robos = 0;
        int acusan = 0;
        double culpan = 0;
        for (int i = 0; i < PUEBLOS; i++) {
            for (int victima = 30; victima < 35; victima++) {
                Pueblo pueblo = pueblo(i);
                pueblo.gente().aEscondidas("robo", JUGADOR, "vecino" + i + "_" + victima);
                int cual = pueblo.gente().numeros;
                robos++;
                String culpa = pueblo.gente().de("vecino" + i + "_" + victima).versiones().get(cual).culpa();
                pueblo.dias(12);
                if (culpa != null) {
                    acusan++;
                    culpan += versiones(pueblo, cual).stream().filter(una -> una.laCree() && culpa.equals(una.culpa())).count();
                }
                assertTrue(versiones(pueblo, cual).stream().noneMatch(una -> una.acusa(JUGADOR) || culpa != null && una.acusa(culpa)));
            }
        }
        String resumen = String.format("acusan sin pruebas %d de %d, y les creen %.1f de 50", acusan, robos, culpan / Math.max(1, acusan));
        System.out.println(resumen);
        assertTrue(acusan > robos * 0.10 && acusan < robos * 0.40, resumen);
        assertTrue(culpan / acusan < 20, resumen);
    }

    /** En un pueblo chico todos creen en lo mismo; en uno grande, casi todos. */
    @Test
    void cadaPuebloTieneSuFe() {
        double chico = 0;
        double grande = 0;
        for (int i = 0; i < PUEBLOS; i++) {
            chico += pueblo(i, 16).parte(una -> una.fe() != null && una.fe().principal());
            grande += pueblo(i).parte(una -> una.fe() != null && una.fe().principal());
        }
        assertEquals(1, chico / PUEBLOS);
        assertTrue(grande / PUEBLOS > 0.80 && grande / PUEBLOS < 0.95, "creen " + grande / PUEBLOS);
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
        assertTrue(crisis / PUEBLOS < 0.15 && estres / PUEBLOS > 10, resumen);
    }

    /** Lo que se guarda con el mundo vuelve igual. */
    @Test
    void seGuardaYSeLee() {
        Pueblo pueblo = pueblo(7);
        pueblo.dias(3);
        pueblo.gente().paso("golpe", JUGADOR, "vecino7_3", List.of("vecino7_10"));
        Map<String, Object> guardado = Archivo.de(pueblo.gente());
        Comunidad otra = Archivo.leer(guardado, new Random());
        assertEquals(guardado, Archivo.de(otra));
    }
}
