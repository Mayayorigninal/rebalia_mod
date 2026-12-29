package rebalia.mod.dialogo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
import rebalia.mod.mente.Perfil;
import rebalia.mod.mente.Quien;

/** Los datos de quien habla, y que no se confundan lo que dice, lo que le contaron y lo que pasó. */
class LoQueSeVeTest {
    private static final String ANA = "@ana";

    private final ContextoFalso ana = new ContextoFalso();
    private Comunidad pueblo;

    /** Marta y Bruno son pareja y tienen a Pedro. Lucio y Rosa no son nada de nadie. */
    @BeforeEach
    void unPueblo() {
        pueblo = new Comunidad(new Calendario(), new Random(4));
        pueblo.usar(Reglas.delMod().costumbres());
        pueblo.conocer(ANA, "Ana", true);
        Map<String, Alma> almas = new HashMap<>();
        for (String id : List.of("marta", "bruno", "pedro", "lucio", "rosa")) {
            almas.put(id, alma(id.equals("marta") ? "lazos: {pedro: {es: hijo}, bruno: {es: esposo}}" : ""));
            pueblo.llega(id, id, true, Caracter.nuevo(new Random(id.hashCode()), Map.of(), Map.of(), Set.of(), List.of()), Map.of());
        }
        almas.forEach((id, alma) -> pueblo.alDia(id, new Quien(Character.toUpperCase(id.charAt(0)) + id.substring(1) + " Olmo", id.endsWith("a")), alma, false, !id.equals("pedro"), false));
        pueblo.pertenecer(almas);
    }

    private static Alma alma(String mas) {
        List<Problema> problemas = new ArrayList<>();
        Alma leida = Alma.leer(new Campos("x.yml", LectorYaml.leer("x.yml", "tipo: aldeano\n" + mas, problemas::add), problemas::add));
        assertEquals(List.of(), problemas);
        return leida;
    }

    private Perfil.Dato dato(String id, String empieza) {
        return Perfil.de(new Interior(pueblo, pueblo.de(id), ANA), -1).stream().filter(uno -> uno.icono().startsWith(empieza)).findFirst().orElse(null);
    }

    @Test
    void seSabeQuienEsSuFamiliaYSuPareja() {
        assertEquals("Casada con Bruno Olmo", dato("marta", "pareja").texto());
        assertEquals("Soltero", dato("lucio", "soltero").texto());
        assertTrue(dato("marta", "familia").detalle().contains("Hijo: Pedro Olmo"), dato("marta", "familia").toString());
        assertEquals("Sin familia en el pueblo", dato("lucio", "familia").texto());
        assertNull(dato("pedro", "pareja"));
        assertNull(dato("pedro", "soltero"));
        assertEquals("Niño", dato("pedro", "edad").texto());
        for (String siempre : List.of("humor", "personalidad")) {
            assertTrue(dato("rosa", siempre).siempre() && !dato("rosa", siempre).texto().contains("{"), dato("rosa", siempre).toString());
        }
        pueblo.falta("bruno", true);
        assertEquals("Viuda de Bruno Olmo", dato("marta", "soltero").texto());
        assertTrue(dato("marta", "familia").detalle().contains("Esposo: Bruno Olmo (murió)"), dato("marta", "familia").toString());
    }

    private List<Parte> leDice(String id) {
        ana.interior = new Interior(pueblo, pueblo.de(id), ANA);
        ana.nuevaCharla();
        return Trozo.partes(ana.hablando.trozos(List.of("hecho")));
    }

    /** Lucio lo vio y Rosa solo lo oyó. */
    @Test
    void loQueLeContaronEsRumorYLoQueVioNo() {
        for (int vez = 0; vez < 60 && !esDeOidas(); vez++) {
            pueblo.paso("asesinato", ANA, "marta", List.of("lucio"));
            pueblo.platicar("lucio", "rosa");
        }
        assertEquals(List.of(Parte.Clase.RUMOR), leDice("rosa").stream().map(Parte::clase).toList());
        assertEquals(List.of(Parte.Clase.DICHO), leDice("lucio").stream().map(Parte::clase).toList());
    }

    private boolean esDeOidas() {
        ana.interior = new Interior(pueblo, pueblo.de("rosa"), ANA);
        ana.nuevaCharla();
        return ana.hablando.seLoContaron();
    }

    /** Aunque quien lo cuenta lo haya visto: el jugador no tiene cómo saber si es cierto. */
    @Test
    void unChismeSiempreEsRumor() {
        pueblo.paso("golpe", "bruno", "marta", List.of("lucio"));
        ana.interior = new Interior(pueblo, pueblo.de("lucio"), ANA);
        ana.nuevaCharla();
        var trozo = Correcciones.NINGUNA.trozo(Origen.de("x.yml"), "¿Supiste? {chisme}.", ana);
        assertEquals(Parte.Clase.RUMOR, trozo.clase());
        assertTrue(trozo.dicho().contains("Marta"), trozo.dicho());
        assertEquals(trozo.dicho(), trozo.con(Correcciones.NINGUNA).dicho(), "al corregirla sigue siendo el mismo chisme");
        assertEquals(Parte.Clase.DICHO, Correcciones.NINGUNA.trozo(Origen.de("x.yml"), "Hola, {jugador}.", ana).clase());
    }

    /** Contaba el último chisme y enseguida decía que no había nada nuevo. */
    @Test
    void siCuentaUnChismeNoDiceQueNoHayNadaNuevo() {
        pueblo.paso("golpe", "bruno", "marta", List.of("lucio"));
        ana.interior = new Interior(pueblo, pueblo.de("lucio"), ANA);
        ana.nuevaCharla();
        var dichos = new Conversacion(Reglas.delMod().dialogo(), ana).irA("que_se_cuenta").dichos();
        assertEquals(1, dichos.size(), dichos.toString());
        assertEquals(Parte.Clase.RUMOR, dichos.getFirst().partes().getFirst().clase());
    }

    /** Lo que se guarda con cada frase es de ese momento, y dice por qué salió. */
    @Test
    void conCadaFraseQuedaComoEstaba() {
        pueblo.paso("golpe", ANA, "lucio", List.of());
        ana.interior = new Interior(pueblo, pueblo.de("lucio"), ANA);
        ana.nuevaCharla();
        var dicho = new Conversacion(Reglas.delMod().dialogo(), ana).empezar(false).dichos().getFirst();
        var todos = AlDecirlo.con(dicho.estaba(), dicho.trozos());
        assertEquals(List.of("humor", "personalidad", "tono", "trato", "porque"), todos.stream().map(uno -> uno.icono().replaceAll("_.*", "")).toList());
        assertEquals(dicho.trozos().size(), todos.getLast().detalle().stream().filter(uno -> uno.contains("caso")).count(), todos.toString());
        for (var uno : todos) {
            assertTrue(!uno.texto().isEmpty() && !(uno + "").contains("{") && !(uno + "").contains("null"), todos.toString());
        }
        assertEquals("No te conoce", AlDecirlo.comoEsta(new Interior(pueblo, pueblo.de("rosa"), ANA)).get(2).texto());
    }

    /** El tono es el de la frase, no el de quien la dice: si está escrita para cualquiera, no se inventa. */
    @Test
    void elTonoSoloEsElQueEstaEscrito() {
        var reglas = Reglas.delMod();
        for (var una : reglas.piezas().de("apertura")) {
            var trozo = Correcciones.NINGUNA.trozo(una.origen(), "Hola.", ana).por(new Razon("", "apertura", una.si().vozQuePide(), List.of(), 1));
            var tono = AlDecirlo.con(List.of(new Perfil.Dato("trato", true, "", List.of())), List.of(trozo)).getFirst();
            assertEquals(una.si().vozQuePide().isEmpty(), tono.texto().equals("Sin tono propio"), una.toString());
        }
    }

    @Test
    void loQuePasoSeCuentaComoFue() {
        assertEquals("Le pegaste a Marta", pueblo.loQueHizo("golpe", "marta"));
        assertEquals("Le pediste perdón a Marta", pueblo.loQueHizo("disculpa", "marta"));
        assertNull(pueblo.loQueHizo("platica", "marta"));
        assertNull(pueblo.loQueHizo("susto", "marta"));
    }

    @Test
    void lasAccionesDelMenuQuedanComoAlgoQuePaso() {
        ana.interior = new Interior(pueblo, pueblo.de("lucio"), ANA);
        ana.nuevaCharla();
        var conversacion = new Conversacion(Reglas.delMod().dialogo(), ana);
        var turno = conversacion.empezar(false);
        var chiste = turno.acciones().stream().filter(una -> una.id().equals("chiste")).findFirst().orElseThrow();
        conversacion.elegir(turno.numero(), chiste.numero());
        assertTrue(ana.hechos.contains("ocurrió: Le contaste un chiste a " + ana.nombreDelNpc()), ana.hechos.toString());
    }
}
