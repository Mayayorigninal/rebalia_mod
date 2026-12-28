package rebalia.mod.dialogo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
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
import rebalia.mod.mente.Quien;

/** Corregir desde el juego lo que alguien acaba de decir. */
class CorreccionesTest {
    private static final Origen T1 = new Origen("piezas/todos.yml", "apertura", "T1");
    private final ContextoFalso ana = new ContextoFalso();
    private final List<Problema> problemas = new ArrayList<>();

    @BeforeEach
    void unaVecina() {
        var pueblo = new Comunidad(new Calendario(), new Random(4));
        pueblo.usar(Reglas.delMod().costumbres());
        pueblo.conocer("@ana", "Ana", true);
        pueblo.llega("rosa", "rosa", true, Caracter.nuevo(new Random(1), Map.of(), Map.of(), Set.of(), List.of()), Map.of());
        pueblo.alDia("rosa", new Quien("Rosa", true), Alma.leer(campos("tipo: aldeano\n")), false, true, false);
        ana.interior = new Interior(pueblo, pueblo.de("rosa"), "@ana");
    }

    private Campos campos(String texto) {
        return new Campos("x.yml", LectorYaml.leer("x.yml", texto, problemas::add), problemas::add);
    }

    private static Correccion cambia(Origen origen, String antes, String ahora) {
        return new Correccion(origen, antes, ahora, false, "Ana");
    }

    private Trozo saluda() {
        ana.nuevaCharla();
        return ana.hablando().trozos(List.of("apertura")).getFirst();
    }

    @Test
    void cadaPiezaDelModTieneUnCodigoQueNoSeConfunde() {
        Set<String> vistas = new HashSet<>();
        for (String momento : LectorDePiezas.MOMENTOS.keySet()) {
            for (Pieza una : Reglas.delMod().piezas().de(momento)) {
                assertFalse(una.origen().codigo().isEmpty(), "Le falta «c» a la de " + una.origen().archivo() + ", línea " + una.linea());
                Set<String> suyas = new HashSet<>(una.textos());
                suyas.addAll(una.femenino());
                suyas.forEach(texto -> assertTrue(vistas.add(una.origen().codigo() + texto), una.origen().codigo() + " repite «" + texto + "»"));
            }
        }
    }

    @Test
    void seDiceLoCorregidoYSigueSiendoLaMisma() {
        Trozo antes = saluda();
        assertEquals(antes.original(), antes.texto());
        assertFalse(antes.origen().codigo().isEmpty());
        ana.correcciones = ana.correcciones.con(cambia(antes.origen(), antes.original(), "¿Se te perdió algo, {jugador}?"));
        assertEquals("¿Se te perdió algo, Ana?", antes.con(ana.correcciones).dicho());
        // Ya se la dijo, así que no la repite mientras le quede otra.
        assertFalse(saluda().original().equals(antes.original()));
        // A otra persona que habría dicho lo mismo le sale la corregida.
        unaVecina();
        assertEquals("¿Se te perdió algo, Ana?", saluda().dicho());
    }

    @Test
    void laQueNoGustaSoloSaleSiNoHayOtra() {
        List<Pieza> saludos = Reglas.delMod().piezas().de("apertura").stream().filter(una -> una.origen().codigo().equals("T1")).toList();
        List<String> textos = saludos.getFirst().textos();
        for (String una : textos.subList(1, textos.size())) {
            ana.correcciones = ana.correcciones.con(new Correccion(T1, una, null, true, "Ana"));
        }
        for (int i = 0; i < 12; i++) {
            ana.azar = i * 80;
            Trozo dice = saluda();
            assertFalse(dice.marcado(), dice.original());
        }
    }

    @Test
    void enUnDialogoPropioSeReconocePorSuArchivo() {
        String texto = "dialogo:\n  a: {texto: [Hola., Buenas.]}\n";
        var dialogo = LectorDeDialogo.leer("rosa", campos(texto));
        var origen = Origen.de(dialogo.archivo());
        ana.interior = null;
        ana.correcciones = Correcciones.de(List.of(cambia(origen, "Hola.", "¿Qué tal, {jugador}?"), new Correccion(origen, "Buenas.", null, true, "Ana"),
                cambia(Origen.de("dialogos/otro.yml"), "Hola.", "Esto es de otro")));
        for (int i = 0; i < 4; i++) {
            ana.azar = i;
            assertEquals("¿Qué tal, Ana?", new Conversacion(dialogo, ana).empezar(false).dichos().getFirst().texto());
        }
    }

    @Test
    void loQueLlenaHoyTambienSeCorrige() {
        for (int i = 0; i < 200; i++) {
            ana.azar = i * 5;
            ana.nuevaCharla();
            List<Trozo> dice = ana.hablando().trozos(List.of("como_estas"));
            if (dice.size() > 1) {
                Trozo hoy = dice.get(1);
                assertTrue(hoy.dentro());
                assertEquals("hoy", hoy.origen().momento());
                assertEquals(dice.getFirst().dicho(), Trozo.juntar(dice));
                assertTrue(dice.getFirst().dicho().contains(hoy.dicho().substring(1)));
                return;
            }
        }
        throw new AssertionError("Nunca contó lo que hizo hoy");
    }

    @Test
    void elArchivoSeLeeIgualQueSeEscribe() {
        var raras = Correcciones.de(List.of(cambia(T1, "Hola. ¿Vienes de lejos?", "Dijo: \"no\" # y {jugador} \\ se fue"),
                new Correccion(Origen.de("dialogos/rosa.yml"), "no", null, true, "Ana"), new Correccion(T1, "Buenas", "sí", true, "123")));
        assertEquals(raras.todas(), LectorDeCorrecciones.leer(campos(raras.enArchivo())));
        assertEquals(List.of(), LectorDeCorrecciones.leer(campos(Correcciones.NINGUNA.enArchivo())));
        assertEquals(List.of(), problemas);
        var vuelve = raras.con(new Correccion(T1, "Buenas", null, false, "Ana"));
        assertNull(vuelve.de(T1, "Buenas"));
        assertEquals(2, vuelve.todas().size());
    }

    @Test
    void soloLosHuecosQueSePuedenLlenar() {
        assertEquals("Hola, {jugador}. {cuento}.", Correccion.limpiar(T1, "Supe que {cuento}.", "  Hola,\n {Jugador}. {Cuento}. "));
        assertThrows(IllegalArgumentException.class, () -> Correccion.limpiar(T1, "Hola.", "Hola, {victima}."));
        assertThrows(IllegalArgumentException.class, () -> Correccion.limpiar(new Origen("", "hoy", ""), "barrí", "saludé a {jugador}"));
        assertThrows(IllegalArgumentException.class, () -> Correccion.limpiar(T1, "Hola.", "   "));
        assertThrows(IllegalArgumentException.class, () -> Correccion.limpiar(T1, "Hola.", "a".repeat(401)));
        LectorDeCorrecciones.leer(campos("correcciones:\n  - {c: T1, antes: Hola.}\n  - {antes: Hola., ahora: Buenas.}\n"));
        assertEquals(2, problemas.size(), problemas.toString());
    }
}
