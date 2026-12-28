package rebalia.mod.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Los comandos cambian solo su línea: lo que escribió una persona se queda como estaba. */
class HojaDeCaminosTest {
    private static final String ESCRITA_A_MANO = """
            # Barrio del puerto 🚢
            mundo: minecraft:overworld

            puntos:
                # la plaza grande
                plaza: {en: [0, 64, 0], radio: 4}   # con la fuente
                muelle: [20, 63, 5]
                almacén:
                    en: [30.5, 64, 8]
                    mira: 90

            # Las calles
            caminos:
                - [plaza, muelle, almacén]   # la principal
                - [muelle, plaza]
            """;

    private final HojaDeCaminos hoja = new HojaDeCaminos(ESCRITA_A_MANO);

    private void queda(String esperado) {
        assertEquals(List.of(), hoja.problemas("caminos/puerto.yml"));
        assertEquals(esperado, hoja.texto());
    }

    @Test
    void agregarPoneElPuntoAlFinalDeSuLista() {
        hoja.ponerPunto("faro", 41.256, 70, -3);
        queda(ESCRITA_A_MANO.replace("        mira: 90\n", "        mira: 90\n    faro: [41.26, 70, -3]\n"));
    }

    @Test
    void moverCambiaSoloLosNumeros() {
        hoja.ponerPunto("plaza", 1, 65, 2);
        hoja.ponerPunto("muelle", 1, 2, 3);
        hoja.ponerPunto("almacén", 4.5, 5, 6);
        queda(ESCRITA_A_MANO.replace("[0, 64, 0]", "[1, 65, 2]").replace("[20, 63, 5]", "[1, 2, 3]")
                .replace("[30.5, 64, 8]", "[4.5, 5, 6]"));
    }

    @Test
    void losDatosNuevosRespetanLaFormaDeCadaPunto() {
        hoja.ponerDato("plaza", "mira", "180");
        hoja.ponerDato("muelle", "estrecho", "sí");
        hoja.ponerDato("almacén", "radio", "2");
        hoja.ponerDato("almacén", "mira", "-45");
        queda(ESCRITA_A_MANO.replace("radio: 4}", "radio: 4, mira: 180}")
                .replace("muelle: [20, 63, 5]", "muelle: {en: [20, 63, 5], estrecho: sí}")
                .replace("        en: [30.5", "        radio: 2\n        en: [30.5").replace("mira: 90", "mira: -45"));
    }

    @Test
    void borrarUneALosVecinosYQuitaLoQueSobra() {
        hoja.borrar("muelle");
        queda(ESCRITA_A_MANO.replace("    muelle: [20, 63, 5]\n", "").replace("[plaza, muelle, almacén]", "[plaza, almacén]")
                .replace("    - [muelle, plaza]\n", ""));
    }

    @Test
    void borrarUnPuntoDeVariasLineasLasQuitaTodas() {
        hoja.borrar("almacén");
        queda(ESCRITA_A_MANO.replace("    almacén:\n        en: [30.5, 64, 8]\n        mira: 90\n", "")
                .replace("[plaza, muelle, almacén]", "[plaza, muelle]"));
    }

    @Test
    void unirAgregaUnaCalle() {
        hoja.unir(List.of("plaza", "almacén"), 0);
        queda(ESCRITA_A_MANO + "    - [plaza, almacén]\n");
    }

    @Test
    void unaHojaNuevaQuedaBienEscrita() {
        HojaDeCaminos nueva = HojaDeCaminos.nueva("minecraft:the_nether");
        nueva.ponerPunto("a", 1, 2, 3);
        nueva.ponerPunto("b", 4, 5, 6);
        nueva.unir(List.of("a", "b"), 0);
        assertEquals(List.of(), nueva.problemas("x"));
        assertEquals("minecraft:the_nether", nueva.mundo());
        assertEquals("mundo: minecraft:the_nether\npuntos:\n  a: [1, 2, 3]\n  b: [4, 5, 6]\ncaminos:\n  - [a, b]\n",
                nueva.texto());
    }

    @Test
    void siNoSabeCambiarloLoDiceYNoTocaNada() {
        var enUnaLinea = new HojaDeCaminos("puntos: {a: [1, 2, 3], b: [4, 5, 6]}\ncaminos:\n- - a\n  - b\n");
        String antes = enUnaLinea.texto();
        assertThrows(IllegalStateException.class, () -> enUnaLinea.ponerPunto("c", 1, 2, 3));
        assertThrows(IllegalStateException.class, () -> enUnaLinea.borrar("a"));
        assertEquals(antes, enUnaLinea.texto());
        assertThrows(IllegalStateException.class, () -> new HojaDeCaminos("puntos: [").tiene("a"));
    }

    @Test
    void unaCalleConAnchoSeEscribeYSeBorraIgual() {
        hoja.unir(List.of("plaza", "almacén", "muelle"), 5);
        String escrita = ESCRITA_A_MANO + "    - {por: [plaza, almacén, muelle], ancho: 5}\n";
        queda(escrita);
        hoja.borrar("almacén");
        assertEquals(true, hoja.texto().endsWith("    - {por: [plaza, muelle], ancho: 5}\n"), hoja.texto());
    }

    @Test
    void unTramoPuedePasarPorOtroPuntoOMedirOtraCosa() {
        hoja.ponerPunto("faro", 10, 64, 2);
        String conFaro = hoja.texto();
        hoja.cambiarTramo(List.of("plaza", "faro", "muelle"), Double.NaN);
        queda(conFaro.replace("[plaza, muelle, almacén]", "[plaza, faro, muelle, almacén]").replace("[muelle, plaza]", "[muelle, faro, plaza]"));
        hoja.cambiarTramo(List.of("muelle", "almacén"), 7);
        queda(conFaro.replace("[plaza, muelle, almacén]", "[plaza, faro, muelle]\n    - {por: [muelle, almacén], ancho: 7}")
                .replace("[muelle, plaza]", "[muelle, faro, plaza]"));
        hoja.cambiarTramo(List.of("faro", "almacén"), 7);
        hoja.cambiarTramo(List.of("almacén", "muelle"), 7);
        hoja.cambiarTramo(List.of("almacén", "faro", "muelle"), 7);
        assertEquals(true, hoja.texto().contains("- {por: [muelle, faro, almacén], ancho: 7}"), hoja.texto());
    }

    @Test
    void sirveParaSeEscribeYSeQuita() {
        hoja.ponerPunto("templo", 10, 64, 5);
        hoja.ponerDato("templo", "sirve_para", "[fe, tranquilidad]");
        assertEquals(List.of(), hoja.problemas("caminos/pueblo.yml"));
        assertEquals(true, hoja.texto().contains("templo: {en: [10, 64, 5], sirve_para: [fe, tranquilidad]}"), hoja.texto());
        hoja.quitarDato("templo", "sirve_para");
        assertEquals(List.of(), hoja.problemas("caminos/pueblo.yml"));
        assertEquals(true, hoja.texto().contains("templo: [10, 64, 5]"), hoja.texto());

        hoja.ponerDato("plaza", "sirve_para", "compania");
        assertEquals(List.of(), hoja.problemas("caminos/pueblo.yml"));
        hoja.quitarDato("plaza", "sirve_para");
        assertEquals(true, hoja.texto().contains("plaza: {en: [0, 64, 0], radio: 4}"), hoja.texto());

        hoja.ponerDato("almacén", "sirve_para", "novedad");
        assertEquals(List.of(), hoja.problemas("caminos/pueblo.yml"));
        hoja.quitarDato("almacén", "sirve_para");
        assertEquals(true, hoja.texto().contains("    almacén:\n        en: [30.5, 64, 8]\n        mira: 90\n"), hoja.texto());
    }
}
