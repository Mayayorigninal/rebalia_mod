package rebalia.mod.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import rebalia.mod.apariencia.Catalogo;

/** Guardar desde el editor: solo entra lo que sirve, y siempre se puede volver atrás. */
class GuardadorTest {
    private static final String MARTA = "nombre: Marta\nagenda: diaria\nlugares: {casa: plaza}\n";

    @TempDir
    Path raiz;
    private Guardador guardador;

    @BeforeEach
    void unPueblo() throws IOException {
        for (String carpeta : new String[] {"caminos", "agendas", "npcs"}) {
            Files.createDirectories(raiz.resolve(carpeta));
        }
        Files.writeString(raiz.resolve("caminos/a.yml"), "puntos:\n  plaza: [0, 64, 0]\n");
        Files.writeString(raiz.resolve("agendas/diaria.yml"), "horas:\n  - {hora: 6:00, hacer: esperar, en: casa}\n");
        Files.writeString(raiz.resolve("npcs/marta.yml"), MARTA);
        guardador = new Guardador(raiz, Catalogo.incluido(), 3);
    }

    private Guardador.Resultado guardar(String archivo, String texto) throws IOException {
        return guardador.guardar(archivo, Guardador.huella(guardador.leer(archivo)), texto, "Ana", Datos.VACIOS);
    }

    @Test
    void guardaYDejaCopia() throws IOException {
        var resultado = guardar("npcs/marta.yml", MARTA.replace("Marta", "Marta Olmo"));
        assertEquals(Guardador.Fin.GUARDADO, resultado.fin());
        assertEquals("Marta Olmo", resultado.lectura().datos().fichas().get("marta").nombre());
        var copias = guardador.copias().de("npcs/marta.yml");
        assertEquals("Ana", copias.getFirst().quien());
        assertEquals(MARTA, guardador.copias().leer("npcs/marta.yml", copias.getFirst().nombre()));
        assertNull(guardador.copias().leer("npcs/marta.yml", "../../../a.yml"));

        for (int i = 0; i < 5; i++) {
            guardar("npcs/marta.yml", MARTA + "titulo: Número " + i + "\n");
        }
        assertEquals(3, guardador.copias().de("npcs/marta.yml").size());
        assertTrue(guardador.copias().leer("npcs/marta.yml", guardador.copias().de("npcs/marta.yml").getFirst().nombre())
                .contains("Número 3"), "La primera es la más nueva");
    }

    @Test
    void creaYBorra() throws IOException {
        assertEquals(Guardador.Fin.GUARDADO, guardar("npcs/puerto/bruno.yml", MARTA.replace("Marta", "Bruno")).fin());
        var borrado = guardar("npcs/puerto/bruno.yml", null);
        assertEquals(Guardador.Fin.GUARDADO, borrado.fin());
        assertFalse(borrado.lectura().datos().fichas().containsKey("bruno"));
        assertNull(guardador.leer("npcs/puerto/bruno.yml"));
        assertEquals(1, guardador.copias().de("npcs/puerto/bruno.yml").size());
    }

    @Test
    void loQueEstaMalNoSeGuarda() throws IOException {
        var resultado = guardar("npcs/marta.yml", MARTA.replace("diaria", "diariaa"));
        assertEquals(Guardador.Fin.RECHAZADO, resultado.fin());
        assertEquals("npcs/marta.yml, línea 2: no existe la agenda «diariaa». ¿Quisiste decir «diaria»?",
                resultado.problemas().getFirst().toString());
        assertEquals(MARTA, guardador.leer("npcs/marta.yml"));
    }

    /** Borrar una agenda que alguien usa dejaría a esa persona sin nada que hacer. */
    @Test
    void noDescomponeAOtros() throws IOException {
        var resultado = guardar("agendas/diaria.yml", null);
        assertEquals(Guardador.Fin.RECHAZADO, resultado.fin());
        assertEquals("npcs/marta.yml", resultado.problemas().getFirst().archivo());
        // Un error que ya estaba en otro archivo no impide guardar este.
        Files.writeString(raiz.resolve("npcs/roto.yml"), "nombre: Roto\nagenda: ninguna\n");
        assertEquals(Guardador.Fin.GUARDADO, guardar("npcs/marta.yml", MARTA + "titulo: Panadera\n").fin());
    }

    @Test
    void notaSiAlguienMasLoCambio() throws IOException {
        String huella = Guardador.huella(MARTA);
        guardar("npcs/marta.yml", MARTA + "titulo: Panadera\n");
        assertEquals(Guardador.Fin.CAMBIO_MIENTRAS,
                guardador.guardar("npcs/marta.yml", huella, MARTA, "Beto", Datos.VACIOS).fin());
        assertEquals(Guardador.Fin.CAMBIO_MIENTRAS,
                guardador.guardar("npcs/marta.yml", "", MARTA, "Beto", Datos.VACIOS).fin(), "Crear encima de otro");
    }

    @Test
    void noSaleDeSuCarpeta() {
        for (String archivo : new String[] {"../server.properties", "npcs/../../x.yml", "ajustes.toml", "npcs/.yml",
            "npcs/a.toml", "/npcs/a.yml", "npcs\\a.yml", "copias/npcs/a.yml", "npcs/a.yml\n"}) {
            assertFalse(Guardador.sePuedeEditar(archivo), archivo);
            assertThrows(IllegalArgumentException.class, () -> guardador.leer(archivo));
        }
    }
}
