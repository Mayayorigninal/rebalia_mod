package rebalia.mod.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import rebalia.mod.apariencia.Catalogo;

/** Quién puede morir, cómo pelea y quién llega en su lugar. */
class CombateTest {
    private static final String BRUNO = "nombre: Bruno Valle # el de siempre\nagenda: [{hora: 6:00, hacer: trabajar, en: puerta}]\n"
            + "faena: vigilar\ntitulo: Guardia\n";

    @TempDir
    Path raiz;
    private Datos.Lectura lectura;

    @BeforeEach
    void unaPuerta() throws IOException {
        Files.createDirectories(raiz.resolve("npcs"));
        Files.createDirectories(raiz.resolve("caminos"));
        Files.writeString(raiz.resolve("caminos/a.yml"), "puntos: {puerta: [0, 64, 0]}\n");
    }

    private Ficha bruno(String ademas) throws IOException {
        Files.writeString(raiz.resolve("npcs/bruno.yml"), BRUNO + ademas);
        lectura = Carpeta.leer(raiz, Catalogo.incluido(), Datos.VACIOS);
        return lectura.datos().fichas().get("bruno");
    }

    private void falla(String ademas, String fragmento) throws IOException {
        bruno(ademas);
        assertTrue(lectura.problemas().stream().anyMatch(uno -> uno.linea() == 5 && uno.mensaje().contains(fragmento)),
                () -> ademas + ": " + lectura.problemas());
    }

    @Test
    void siNoLoDiceNiMuereNiPelea() throws IOException {
        Ficha bruno = bruno("");
        assertEquals(List.of(), lectura.problemas());
        assertFalse(bruno.vida().mortal());
        assertNull(bruno.combate());
    }

    @Test
    void seLeeUnGuardia() throws IOException {
        Ficha bruno = bruno("mortal: sí\nvida: 30\nal_morir: vuelve\ncombate:\n  arma: minecraft:iron_sword\n  escudo: sí\n"
                + "  armadura: hierro\n  ataca: [monstruos, jugadores, '#minecraft:raiders']\n  si: {equipo: rojo}\n  cuida: 10\n");
        assertEquals(List.of(), lectura.problemas());
        assertEquals(new Vida(true, Vida.AlMorir.VUELVE, 30), bruno.vida());
        assertEquals(4, bruno.combate().armadura().size());
        assertTrue(bruno.combate().armadura().contains("minecraft:iron_boots"));
        assertEquals("minecraft:iron_sword", bruno.pasos().getFirst().mano(), "Quien vigila lleva su arma");
    }

    @Test
    void cadaErrorDiceQueHacer() throws IOException {
        falla("vida: 30\n", "no hace nada sin «mortal: sí»");
        falla("al_morir: otra\nmortal: sí\n", "¿Quisiste decir «otro»?");
        falla("combate: {ataca: [monstruo]}\n", "¿Quisiste decir «monstruos»?");
        falla("combate: {armadura: hiero}\n", "¿Quisiste decir «hierro»?");
        falla("combate: {si: {equipo: rojo}}\n", "le falta «ataca: [jugadores]»");
        falla("combate: {cuida: 200}\n", "«cuida»");
        falla("combate: {armas: minecraft:bow}\n", "¿Quisiste decir «arma»?");
        falla("sustos: [{por: monstro, texto: Ay}]\n", "¿Quisiste decir «monstruo»?");
    }

    @Test
    void elRelevoConservaElPuestoYCambiaALaPersona() throws IOException {
        Ficha antes = bruno("mortal: sí\napariencia: {genero: hombre, ropa: guardia}\ncombate: {arma: minecraft:bow}\n");
        Set<String> nombres = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            String texto = Relevo.escribir(Files.readString(raiz.resolve("npcs/bruno.yml")), antes, lectura.datos(), Catalogo.incluido(),
                    new Random(i));
            Files.writeString(raiz.resolve("npcs/bruno.yml"), texto);
            lectura = Carpeta.leer(raiz, Catalogo.incluido(), Datos.VACIOS);
            assertEquals(List.of(), lectura.problemas(), texto);
            Ficha ahora = lectura.datos().fichas().get("bruno");
            assertNotEquals(antes.nombre(), ahora.nombre());
            assertNotEquals(antes.apariencia(), ahora.apariencia());
            assertFalse(ahora.apariencia().mujer());
            assertTrue(ahora.apariencia().ropa().contains("/guardia/"), ahora.apariencia().ropa());
            assertEquals(antes.titulo(), ahora.titulo());
            assertEquals(antes.combate().arma(), ahora.combate().arma());
            assertTrue(texto.contains("# el de siempre"), texto);
            nombres.add(ahora.nombre());
            antes = ahora;
        }
        assertTrue(nombres.size() > 15, "Casi todos se llaman igual: " + nombres);
    }
}
