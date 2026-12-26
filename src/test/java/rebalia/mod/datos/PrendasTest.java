package rebalia.mod.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.apariencia.Dibujo;
import rebalia.mod.apariencia.Prenda;

/** La ropa, los peinados y las skins que no vienen en el mod, y las apariencias guardadas. */
class PrendasTest {
    private static final String NPC = "nombre: Marta\nagenda: diaria\nlugares: {casa: plaza}\napariencia: ";

    @TempDir
    Path raiz;
    private Datos datos = Datos.VACIOS;

    @BeforeEach
    void unPueblo() throws IOException {
        for (String carpeta : new String[] {"caminos", "agendas", "npcs", "prendas", "apariencias"}) {
            Files.createDirectories(raiz.resolve(carpeta));
        }
        escribir("caminos/a.yml", "puntos:\n  plaza: [0, 64, 0]\n");
        escribir("agendas/diaria.yml", "horas:\n  - {hora: 6:00, hacer: esperar, en: casa}\n");
    }

    private void escribir(String archivo, String texto) throws IOException {
        Files.writeString(raiz.resolve(archivo), texto);
    }

    private static byte[] png(int color) {
        int[] pixeles = new int[64 * 64];
        Arrays.fill(pixeles, color);
        return Dibujo.escribir(pixeles);
    }

    private void dibujo(String nombre, int color) throws IOException {
        Files.write(raiz.resolve("prendas/" + nombre + ".png"), png(color));
    }

    private List<String> leer() {
        var lectura = Carpeta.leer(raiz, Catalogo.incluido(), datos);
        datos = lectura.datos();
        return lectura.problemas().stream().map(Problema::toString).toList();
    }

    private Apariencia marta() {
        return datos.fichas().get("marta").apariencia();
    }

    @Test
    void unNpcUsaRopaDelServidor() throws IOException {
        dibujo("vestido", 0xff0000ff);
        escribir("prendas/vestido.yml", "nombre: Vestido azul\ngenero: mujer\netiquetas: [fiesta, gala, panadero]\nautor: Ana\n");
        dibujo("suelta", 0xff00ff00);
        escribir("npcs/marta.yml", NPC + "{genero: mujer, ropa: propia/vestido}\n");
        escribir("npcs/por_etiqueta.yml", NPC + "{genero: mujer, ropa: gala}\n");
        escribir("npcs/corto.yml", NPC + "{ropa: suelta}\n");
        assertEquals(List.of(), leer());
        Prenda vestido = datos.prendas().todas().get("vestido");
        assertEquals("Vestido azul", vestido.nombre());
        assertEquals(vestido.parte(), marta().ropa());
        assertEquals(vestido.parte(), datos.fichas().get("por_etiqueta").apariencia().ropa());
        assertEquals("propia/suelta", datos.fichas().get("corto").apariencia().ropa().replaceFirst("/\\w+$", ""));
        assertTrue(datos.prendas().dibujos().containsKey(marta().ropa()));
        assertEquals(Faena.conNombre("amasar"), datos.fichas().get("marta").jornada().pasos().getFirst().faena(), "Trabaja de lo que dice su etiqueta");

        // Al cambiar el dibujo cambia el nombre de la parte: así los jugadores saben que deben pedirlo otra vez.
        String antes = marta().ropa();
        dibujo("vestido", 0xff00ffff);
        Files.setLastModifiedTime(raiz.resolve("prendas/vestido.png"), FileTime.fromMillis(1));
        assertEquals(List.of(), leer());
        assertNotEquals(antes, marta().ropa());
    }

    @Test
    void unaSkinReemplazaTodo() throws IOException {
        dibujo("capitan", 0xff884422);
        escribir("prendas/capitan.yml", "tipo: skin\n");
        escribir("npcs/marta.yml", NPC + "{skin: propia/capitan, estatura: 1.1}\n");
        assertEquals(List.of(), leer());
        assertEquals("", marta().ropa());
        assertEquals(datos.prendas().todas().get("capitan").parte(), marta().piel());
        assertEquals(1.1f, marta().estatura());

        escribir("npcs/marta.yml", NPC + "{ropa: propia/capitan}\n");
        assertTrue(leer().getFirst().contains("es de tipo «skin» y aquí va una de tipo «ropa»"));
    }

    @Test
    void losErroresSeExplican() throws IOException {
        dibujo("vestido", 0xff0000ff);
        escribir("npcs/marta.yml", NPC + "{ropa: propia/vestdo}\n");
        assertTrue(leer().getFirst().contains("¿Quisiste decir «propia/vestido»?"));
        escribir("npcs/marta.yml", NPC + "{genero: mujer}\n");
        escribir("prendas/sin_dibujo.yml", "nombre: Nada\n");
        assertTrue(leer().getFirst().contains("falta su dibujo «prendas/sin_dibujo.png»"));
        Files.delete(raiz.resolve("prendas/sin_dibujo.yml"));
        escribir("prendas/texto.png", "esto no es un dibujo, es un texto que alguien renombró");
        assertTrue(leer().getFirst().contains("no es una imagen PNG"));
    }

    @Test
    void subirNoCambiaAQuienSeVisteAlAzar() throws IOException {
        escribir("npcs/marta.yml", NPC + "{genero: mujer}\n");
        leer();
        Apariencia antes = marta();
        dibujo("vestido", 0xff0000ff);
        leer();
        assertEquals(antes, marta());
    }

    @Test
    void seSubeYSeBorra() throws IOException {
        leer();
        var guardador = new Guardador(raiz, Catalogo.incluido(), 3);
        var subida = guardador.subir("prendas/capa.yml", png(0xff123456), "nombre: Capa\nautor: Ana\n", "Ana", datos);
        assertEquals(Guardador.Fin.GUARDADO, subida.fin());
        assertEquals("Capa", subida.lectura().datos().prendas().todas().get("capa").nombre());
        escribir("npcs/marta.yml", NPC + "{ropa: propia/capa}\n");
        leer();

        // Alguien la usa: no se puede borrar.
        String huella = Guardador.huella(guardador.leer("prendas/capa.yml"));
        var borrada = guardador.guardar("prendas/capa.yml", huella, null, "Ana", datos);
        assertEquals(Guardador.Fin.RECHAZADO, borrada.fin());
        assertEquals("npcs/marta.yml", borrada.problemas().getFirst().archivo());

        escribir("npcs/marta.yml", NPC + "{genero: mujer}\n");
        borrada = guardador.guardar("prendas/capa.yml", huella, null, "Ana", datos);
        assertEquals(Guardador.Fin.GUARDADO, borrada.fin());
        assertTrue(borrada.lectura().datos().prendas().todas().isEmpty());
        assertFalse(Files.exists(raiz.resolve("prendas/capa.png")));
        try (Stream<Path> copias = Files.list(raiz.resolve("copias/prendas/capa"))) {
            assertTrue(copias.anyMatch(ruta -> ruta.toString().endsWith(".png")), "Queda una copia del dibujo");
        }

        var mala = assertThrows(IllegalArgumentException.class,
                () -> guardador.subir("prendas/virus.yml", new byte[100], "nombre: X\n", "Ana", datos));
        assertTrue(mala.getMessage().contains("no es una imagen PNG"));
        assertNull(guardador.leer("prendas/virus.yml"));
        assertFalse(Guardador.sePuedeEditar("prendas/capa.png"));
    }

    @Test
    void loGuardadoSeLeeIgual() throws IOException {
        dibujo("capitan", 0xff884422);
        escribir("prendas/capitan.yml", "tipo: skin\n");
        dibujo("trenzas", 0xff999999);
        escribir("prendas/trenzas.yml", "tipo: pelo\n");
        leer();
        Catalogo catalogo = Catalogo.incluido().con(datos.prendas().todas());
        String[] muestras = {"{genero: hombre, ojos: {altura: -1}}", "{skin: capitan, brazos: normales}", "{pelo: {peinado: propia/trenzas}}",
            "{pelo: {peinado: ninguno}}", "{ropa: guardia, andar: anciano}", "{ojos: {color_izquierdo: \"#112233\"}}"};
        for (int i = 0; i < 300; i++) {
            Apariencia original = VistaPrevia.de("npcs/uno_" + i + ".yml",
                    new Hoja(i < muestras.length ? "apariencia: " + muestras[i] : ""), catalogo);
            var hoja = new Hoja("nombre: X\n");
            EscritorDeApariencia.escribir(hoja, original, catalogo);
            assertEquals(original, VistaPrevia.de("npcs/otro.yml", new Hoja(hoja.texto()), catalogo), hoja.texto());
        }
        escribir("apariencias/guardia_real.yml", "nombre: Guardia real\napariencia: {genero: hombre, ropa: guardia}\n");
        assertEquals(List.of(), leer());
        assertEquals("Guardia real", datos.apariencias().get("guardia_real").nombre());
        assertTrue(datos.apariencias().get("guardia_real").apariencia().ropa().contains("/guardia/"));
        escribir("apariencias/vacia.yml", "nombre: Vacía\n");
        assertTrue(leer().getFirst().contains("falta «apariencia»"));
    }
}
