package rebalia.mod.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import rebalia.mod.apariencia.Catalogo;

class IndiceTest {
    @TempDir
    Path raiz;

    private void escribir(String archivo, String texto) throws IOException {
        Path ruta = raiz.resolve(archivo);
        Files.createDirectories(ruta.getParent());
        Files.writeString(ruta, texto);
    }

    @Test
    void diceQueHayQuienLoUsaYQueEstaMal() throws IOException {
        escribir("caminos/plaza.yml", "puntos:\n  plaza: [0, 64, 0]\n");
        escribir("agendas/oficio.yml", "horas:\n  - {hora: 6:00, hacer: trabajar, en: trabajo}\n  - {hora: 20:00, hacer: pasear, en: plaza}\n");
        escribir("dialogos/charla.yml", "dialogo:\n  a: {texto: Hola.}\n");
        escribir("repertorios/todos.yml", "saludos: [Hola.]\n");
        for (String quien : List.of("ana", "beto")) {
            escribir("npcs/" + quien + ".yml", "nombre: " + quien + "\nagenda: oficio\nlugares: {trabajo: plaza}\ndialogo: charla\n");
        }
        escribir("npcs/puerto/roto.yml", "nombre: [\n");
        Datos datos = Carpeta.leer(raiz, Catalogo.incluido(), Datos.VACIOS).datos();

        Indice indice = Indice.de(datos, raiz);

        assertEquals(List.of("ana", "beto", "roto"), indice.npcs().stream().map(Indice.Persona::id).toList());
        assertNotNull(indice.npcs().getFirst().apariencia());
        assertNull(indice.npcs().getLast().apariencia());
        assertEquals("npcs/puerto/roto.yml", indice.npcs().getLast().archivo());
        assertEquals(List.of(new Indice.Suelto("oficio", "agendas/oficio.yml", 2, List.of("trabajo"))), indice.agendas());
        assertEquals(List.of(new Indice.Suelto("charla", "dialogos/charla.yml", 2, List.of())), indice.dialogos());
        assertEquals(List.of("plaza"), indice.puntos().stream().map(Punto::nombre).toList());
    }

    @Test
    void elIdSaleDelNombre() {
        assertEquals("inigo_pena", Nombres.id("  Iñigo Peña ", id -> false));
        assertEquals("ana_3", Nombres.id("Ana", Set.of("ana", "ana_2")::contains));
        assertEquals("npc", Nombres.id("!!!", id -> false));
    }
}
