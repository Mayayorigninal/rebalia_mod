package rebalia.mod.mente;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import rebalia.mod.datos.Reglas;

/** Lo que la gente decide por su cuenta. */
class VoluntadTest {
    /** Un pueblo donde de día todos pueden ir a cualquier lado. */
    private static final Voluntad.Mapa MAPA = new Voluntad.Mapa() {
        @Override
        public boolean libre(String persona, long hora, boolean urgente) {
            long deHoy = hora % Calendario.DIA;
            return deHoy < 14 * Calendario.HORA && (urgente || deHoy > 10 * Calendario.HORA);
        }

        @Override
        public String donde(String persona, String quienVa, long hora) {
            return "con_" + persona;
        }

        @Override
        public String casa(String persona) {
            return "casa_" + persona;
        }

        @Override
        public List<String> para(String persona, Necesidad cual) {
            return List.of(cual.nombre());
        }
    };

    private static Mente llega(Comunidad pueblo, String id, Caracter caracter, Map<String, Lazo> lazos) {
        Mente una = pueblo.llega(id, id, false, caracter, lazos);
        una.adulto = true;
        return una;
    }

    private static Caracter comun(Map<Rasgo, Integer> escrito) {
        return Caracter.de(Collections.nCopies(Rasgo.values().length, 50), Map.of()).con(escrito, Map.of());
    }

    /** Pasa ese tiempo; quien va a un lugar llega y encuentra ahí a quien buscaba. */
    private static Map<Proposito, Integer> vivir(Comunidad pueblo, int dias) {
        Map<Proposito, Integer> cuantos = new EnumMap<>(Proposito.class);
        for (long hora = 0; hora < dias * Calendario.DIA; hora += Calendario.HORA) {
            pueblo.calendario.avanzar(Calendario.HORA, List.of());
            for (Mente una : pueblo.voluntad().decidir(MAPA, hora)) {
                cuantos.merge(una.cambios.getLast().que(), 1, Integer::sum);
            }
            for (Mente una : pueblo.mentes.values()) {
                Cambio suyo = una.enSuyo(hora);
                if (suyo != null && suyo.con() != null) {
                    pueblo.voluntad().seVieron(List.of(una.persona, suyo.con()), hora);
                } else if (suyo != null) {
                    pueblo.voluntad().estuvo(una.persona, suyo.que() == Proposito.ENCERRARSE ? List.of()
                            : List.of(Necesidad.valueOf(suyo.punto().toUpperCase())), true, hora);
                }
            }
            List<String> juntos = new ArrayList<>(pueblo.mentes.keySet());
            Collections.shuffle(juntos, pueblo.azar);
            // En un pueblo la gente también se topa.
            pueblo.encuentro(juntos.subList(0, juntos.size() / 4));
            if (hora % Calendario.DIA == 0) {
                pueblo.amanece();
            }
        }
        return cuantos;
    }

    @Test
    void unPuebloDecideDeTodoSinQuedarseVacio() {
        var costumbres = Reglas.delMod().costumbres();
        var azar = new Random(4);
        var pueblo = new Comunidad(new Calendario(), azar);
        pueblo.usar(costumbres);
        for (int i = 0; i < 50; i++) {
            Map<String, Lazo> lazos = new HashMap<>();
            for (int otro = 0; otro < 4; otro++) {
                int cual = azar.nextInt(50);
                if (cual != i) {
                    lazos.put("v" + cual, Lazo.nuevo(azar.nextInt(120) - 40, null, 0));
                }
            }
            Mente una = llega(pueblo, "v" + i, Caracter.nuevo(azar, Map.of(), Map.of(), costumbres.valores().keySet(), List.of()), lazos);
            una.fe = i % 3 == 0 ? null : costumbres.fes().values().iterator().next();
        }
        var cuantos = vivir(pueblo, 60);
        int total = cuantos.values().stream().mapToInt(uno -> uno).sum();
        System.out.println("decidieron " + cuantos + ", por persona y día " + total / 50.0 / 60);
        assertTrue(total / 50.0 / 60 > 0.1 && total / 50.0 / 60 < 1, "" + cuantos);
        for (Proposito uno : List.of(Proposito.VISITA, Proposito.CALMA, Proposito.NOVEDAD, Proposito.REZO)) {
            assertTrue(cuantos.getOrDefault(uno, 0) > 0, "Nadie: " + uno + " en " + cuantos);
        }
    }

    @Test
    void quienHizoDanoPidePerdonYLeSirve() {
        var pueblo = new Comunidad(new Calendario(), new Random(2));
        pueblo.usar(Reglas.delMod().costumbres());
        llega(pueblo, "ana", comun(Map.of(Rasgo.BONDAD, 100, Rasgo.ORGULLO, 0)), Map.of());
        Mente beto = llega(pueblo, "beto", comun(Map.of(Rasgo.GENIO, 10)), Map.of());
        pueblo.paso("robo", "ana", "beto", List.of());
        double antes = beto.aprecio("ana", pueblo.calendario);
        var cuantos = vivir(pueblo, 5);
        assertNotNull(cuantos.get(Proposito.DISCULPA), "" + cuantos);
        assertTrue(beto.aprecio("ana", pueblo.calendario) > antes);
        assertTrue(beto.vivencias().stream().anyMatch(una -> una.hecho().equals("disculpa")), "" + beto.vivencias());
    }

    @Test
    void enCrisisSeDesahogaYMejora() {
        var pueblo = new Comunidad(new Calendario(), new Random(2));
        pueblo.usar(Reglas.delMod().costumbres());
        Mente ana = llega(pueblo, "ana", comun(Map.of(Rasgo.SOCIABLE, 80)), Map.of("beto", Lazo.nuevo(70, null, 0)));
        llega(pueblo, "beto", comun(Map.of()), Map.of("ana", Lazo.nuevo(70, null, 0)));
        ana.estres = 1000;
        ana.enCrisis = 4;
        var cuantos = vivir(pueblo, 5);
        assertNotNull(cuantos.get(Proposito.CONSUELO), "" + cuantos);
        assertTrue(ana.estres < Mente.CRISIS, "" + ana.estres);
        assertEquals(0, ana.enCrisis);
    }

    @Test
    void loDecididoSeGuarda() {
        var pueblo = new Comunidad(new Calendario(), new Random(2));
        pueblo.usar(Reglas.delMod().costumbres());
        Mente ana = llega(pueblo, "ana", comun(Map.of()), Map.of());
        ana.cambios.add(new Cambio(100, 2000, "plaza", rebalia.mod.datos.Actividad.ESPERAR, "visitando a Beto", "beto", true, Proposito.VISITA));
        ana.meta = new Meta(Proposito.RECLAMO, "beto", 1, 5000);
        Mente otra = Archivo.leer(Archivo.de(pueblo), new Random()).de("ana");
        assertEquals(new ArrayList<>(ana.cambios), otra.cambios);
        assertEquals(ana.meta, otra.meta);
    }
}
