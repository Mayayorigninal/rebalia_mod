package rebalia.mod.dialogo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.LectorYaml;
import rebalia.mod.datos.Problema;
import rebalia.mod.datos.Reglas;
import rebalia.mod.mente.Alma;
import rebalia.mod.mente.Calendario;
import rebalia.mod.mente.Caracter;
import rebalia.mod.mente.Comunidad;
import rebalia.mod.mente.Interior;
import rebalia.mod.mente.Lazo;
import rebalia.mod.mente.Parentesco;
import rebalia.mod.mente.Quien;
import rebalia.mod.mente.Trato;
import rebalia.mod.mente.Voz;

/** Lo que dicen los que tienen mente, armado con piezas, y el menú de acciones. */
class PiezasTest {
    private static final String ANA = "@ana";
    private static final Dialogo DE_TODOS = Reglas.delMod().dialogo();

    private final ContextoFalso ana = new ContextoFalso();
    private final Random azar = new Random(11);
    private Comunidad pueblo;

    /** Marta es la madre de Pedro; Lucio y Rosa no son nada suyo. */
    @BeforeEach
    void unPueblo() {
        pueblo = new Comunidad(new Calendario(), new Random(4));
        pueblo.usar(Reglas.delMod().costumbres());
        pueblo.conocer(ANA, "Ana", true);
        Map<String, Alma> almas = new HashMap<>();
        for (String id : List.of("marta", "pedro", "lucio", "rosa")) {
            almas.put(id, alma(id, id.equals("pedro") ? "edad: 9" : ""));
            pueblo.llega(id, id, true, Caracter.nuevo(new Random(id.hashCode()), Map.of(), Map.of(), Set.of(), List.of()), Map.of());
        }
        almas.forEach((id, alma) -> pueblo.alDia(id, new Quien(Character.toUpperCase(id.charAt(0)) + id.substring(1), id.endsWith("a")), alma, false, !id.equals("pedro"), false));
        pueblo.pertenecer(almas);
        con("marta");
    }

    private static Alma alma(String id, String mas) {
        List<Problema> problemas = new ArrayList<>();
        String texto = "tipo: aldeano\n" + mas + (id.equals("marta") ? "\nlazos: {pedro: {es: hijo}}" : "");
        Alma leida = Alma.leer(new Campos("x.yml", LectorYaml.leer("x.yml", texto, problemas::add), problemas::add));
        assertEquals(List.of(), problemas);
        return leida;
    }

    private Interior con(String id) {
        ana.interior = new Interior(pueblo, pueblo.de(id), ANA);
        ana.azar = azar.nextInt(1000);
        ana.nuevaCharla();
        return ana.interior;
    }

    private static void sinHuecos(Conversacion.Turno turno) {
        for (var dicho : turno.dichos()) {
            assertFalse(dicho.texto().contains("{") || dicho.texto().contains("…….") || dicho.texto().equals("…"), dicho.texto());
        }
    }

    private static int opcion(Conversacion.Turno turno, String empieza) {
        return turno.respuestas().stream().filter(una -> una.texto().startsWith(empieza)).findFirst().orElseThrow(() -> new AssertionError(empieza + ": " + turno)).opcion();
    }

    @Test
    void aNadieLeFaltaQueDecir() {
        assertEquals(List.of(), RevisionDePiezas.avisos(Reglas.delMod()));
    }

    /** El saludo cambia cada vez, y quien ya te conoce no te trata como a un extraño. */
    @Test
    void noSeRepite() {
        Set<String> dichas = new HashSet<>();
        List<String> ultimas = new ArrayList<>();
        assertEquals(Trato.DESCONOCIDO, ana.interior.trato());
        for (int dia = 0; dia < 14; dia++) {
            con("marta");
            var turno = new Conversacion(DE_TODOS, ana).empezar(false);
            sinHuecos(turno);
            String saludo = turno.dichos().getFirst().texto();
            assertFalse(ultimas.contains(saludo), "repitió «" + saludo + "»");
            ultimas.add(saludo);
            dichas.add(saludo);
            pueblo.calendario().avanzar(Calendario.DIA, Set.of(ANA));
        }
        assertEquals(Trato.CONOCIDO, ana.interior.trato());
        assertEquals(14, dichas.size());
    }

    /** El chisme que se cuentan dos vecinos sale entero, y quien lo oye contesta según si lo creyó. */
    @Test
    void dosVecinosSeCuentanUnChisme() {
        int salieron = 0;
        for (int vez = 0; vez < 200 && salieron < 5; vez++) {
            pueblo.paso("golpe", ANA, "marta", List.of("lucio"));
            var platica = pueblo.platicar("lucio", "rosa");
            if (platica.cuenta().isEmpty()) {
                continue;
            }
            salieron++;
            assertEquals("Marta", platica.cuenta().get("victima"));
            for (boolean cuenta : new boolean[] {true, false}) {
                ana.interior = new Interior(pueblo, pueblo.de(cuenta ? "lucio" : "rosa"), cuenta ? "rosa" : "lucio");
                ana.hablando = new Hablando(ana.interior, Reglas.delMod().piezas(), ana, cuenta ? platica.cuenta() : platica.oye());
                String dice = ana.hablando.decir(cuenta ? List.of("v_abre", "v_cuenta", "v_cierra") : List.of("v_oye"));
                assertFalse(dice == null || dice.contains("{") || dice.contains("……"), dice);
                assertTrue(!cuenta || dice.toLowerCase(Locale.ROOT).contains(platica.chisme().toLowerCase(Locale.ROOT)), dice + " / " + platica.chisme());
                System.out.println((cuenta ? "  — " : "    — ") + dice);
            }
        }
        assertTrue(salieron > 1, "salieron " + salieron);
    }

    /** Reclama una sola vez, lo dice de verdad, y según lo que le contesten cambia lo que siente. */
    @Test
    void loQueHicistePideRespuesta() {
        // A Lucio, que no es nada suyo, no le importa tanto como para reclamar.
        for (String quien : List.of("marta", "pedro")) {
            for (String contesta : List.of("Me pasé", "Yo no fui")) {
                unPueblo();
                pueblo.paso("golpe", ANA, "pedro", List.of("marta", "lucio"));
                Interior suyo = con(quien);
                var charla = new Conversacion(DE_TODOS, ana);
                var reclamo = charla.empezar(false);
                assertTrue(reclamo.respuestas().stream().anyMatch(una -> una.texto().startsWith("Me pasé")), quien + ": " + reclamo);
                sinHuecos(reclamo);
                double antes = suyo.lazo().confianza();
                var sigue = charla.elegir(reclamo.numero(), opcion(reclamo, contesta));
                sinHuecos(sigue);
                assertNotEquals(antes, suyo.lazo().confianza());
                if (contesta.startsWith("Yo")) {
                    assertTrue(suyo.lazo().confianza() < antes, "mentirle a quien lo vio sale peor");
                }
                // La siguiente vez ya no vuelve con lo mismo.
                con(quien);
                assertEquals(null, ana.deLaPlatica("tema"));
            }
        }
    }

    @Test
    void loBuenoSeAgradece() {
        pueblo.paso("defendido", ANA, "marta", List.of());
        con("marta");
        var charla = new Conversacion(DE_TODOS, ana);
        var gracias = charla.empezar(false);
        sinHuecos(gracias);
        assertTrue(gracias.respuestas().stream().noneMatch(una -> una.texto().contains("Perdóname")));
        sinHuecos(charla.elegir(gracias.numero(), opcion(gracias, "Lo haría")));
    }

    // ---- El menú ----

    private Menu.Accion accion(Conversacion.Turno turno, String id) {
        return turno.acciones().stream().filter(una -> una.id().equals(id)).findFirst().orElse(null);
    }

    private void querer(String id, double cuanto) {
        for (int i = 0; i < cuanto; i++) {
            pueblo.paso("defendido", ANA, id, List.of());
        }
        pueblo.calendario().avanzar(3 * Calendario.DIA, Set.of(ANA));
    }

    /** Con un niño o con la familia no sale nada de pareja, por más cariño que haya. */
    @Test
    void loDePareja() {
        querer("pedro", 8);
        querer("lucio", 8);
        for (String id : List.of("pedro", "lucio")) {
            con(id);
            var turno = new Conversacion(DE_TODOS, ana).irA("saludo");
            sinHuecos(turno);
            assertNotNull(accion(turno, "chiste"));
            for (String de : List.of("coquetear", "besar")) {
                assertEquals(id.equals("lucio"), accion(turno, de) != null, id + " " + de);
            }
            assertEquals(id.equals("lucio"), accion(turno, "abrazar") != null);
            assertEquals(null, accion(turno, "tener_hijo"));
        }
        assertEquals("Todavía no hay esa confianza", accion(new Conversacion(DE_TODOS, ana).irA("saludo"), "besar").motivo());
        // Aunque la computadora del jugador lo mande, el servidor no lo hace.
        var menu = Reglas.delMod().costumbres().acciones().keySet().stream().toList();
        con("pedro");
        assertEquals(null, Menu.hacer(Menu.PRIMERA + menu.indexOf("coquetear"), ana));
        assertEquals(null, Menu.hacer(Menu.PRIMERA + menu.indexOf("tener_hijo"), ana));
        assertEquals(0, ana.interior.lazo().gusta());
    }

    @Test
    void unaAccionContestaYSePuedeSeguir() {
        con("rosa");
        var charla = new Conversacion(DE_TODOS, ana);
        var turno = charla.irA("saludo");
        double antes = ana.interior.lazo().carino();
        var sigue = charla.elegir(turno.numero(), accion(turno, "insultar").numero());
        sinHuecos(sigue);
        assertEquals(1, sigue.dichos().size());
        assertTrue(sigue.respuestas().containsAll(turno.respuestas()));
        assertNotEquals(turno.numero(), sigue.numero());
        assertTrue(ana.interior.lazo().carino() < antes);
        // Todas contestan algo, se repitan lo que se repitan.
        for (int i = 0; i < 60; i++) {
            ana.azar = azar.nextInt(1000);
            var una = sigue.acciones().get(azar.nextInt(sigue.acciones().size()));
            sigue = charla.elegir(sigue.numero(), una.numero());
            assertTrue(sigue.dichos().isEmpty() ? una.motivo() != null : !sigue.dichos().getFirst().texto().equals("…"), una.toString());
        }
    }

    /** Insistir después de un cae peor cada vez, y al otro día se olvida la cuenta. */
    @Test
    void insistirCaeMal() {
        con("lucio");
        int numero = Menu.PRIMERA + List.copyOf(Reglas.delMod().costumbres().acciones().keySet()).indexOf("coquetear");
        double antes = ana.interior.lazo().carino();
        List<Double> bajo = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Menu.hacer(numero, ana);
            bajo.add(antes - ana.interior.lazo().carino());
            antes = ana.interior.lazo().carino();
        }
        assertTrue(bajo.getLast() > bajo.getFirst(), bajo.toString());
        assertEquals(3, ana.interior.mente().loDicho(ANA).ultimo().razones().stream().filter(una -> una.cual().equals("ya se lo hizo hoy")).findFirst().orElseThrow().cuanto() / -14, 0.01);
    }

    /** Una frase única no la dicen dos personas del mismo pueblo. */
    @Test
    void lasUnicas() {
        assertTrue(pueblo.leToca("Una vez se apagó", "lucio") && pueblo.leToca("Una vez se apagó", "rosa"));
        pueblo.esDe("Una vez se apagó", pueblo.personaDe("lucio"));
        assertTrue(pueblo.leToca("Una vez se apagó", pueblo.personaDe("lucio")));
        assertFalse(pueblo.leToca("Una vez se apagó", pueblo.personaDe("rosa")));
    }

    @Test
    void laVozSaleDelCaracterODelArchivo() {
        assertEquals(Voz.NINO, pueblo.de("pedro").voz());
        assertEquals(Parentesco.HIJOS, pueblo.de("marta").lazos().get(pueblo.personaDe("pedro")).es());
        assertEquals(Voz.SECO, alma("x", "voz: seco").voz());
        assertEquals(0, Lazo.nuevo(0, null, 0).gusta());
    }
}
