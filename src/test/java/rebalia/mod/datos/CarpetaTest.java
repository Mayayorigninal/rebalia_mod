package rebalia.mod.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.dialogo.Acciones;
import rebalia.mod.dialogo.Condiciones;
import rebalia.mod.dialogo.RevisionDeDialogos;
import rebalia.mod.dinero.RevisionDeTiendas;

/** Un pueblo inventado en una carpeta temporal: se carga bien, y cada error se señala con su línea. */
class CarpetaTest {
    @TempDir
    Path raiz;

    @BeforeEach
    void unPuebloSano() throws IOException {
        escribir("caminos/pueblo.yml", """
                puntos:
                  plaza: {en: [0, 64, 0], radio: 4}
                  esquina: [20, 64, 0]
                  horno: {en: [20, 64, 15], mira: 180}
                  cuarto: {en: [0, 64, 30], estrecho: sí}
                caminos:
                  - [plaza, esquina, horno]
                  - [plaza, cuarto]
                """);
        escribir("agendas/panadero.yml", """
                variacion: 10
                horas:
                  - {hora: 5:00, hacer: trabajar, en: trabajo, mano: minecraft:bread}
                  - {hora: 13:30, hacer: pasear, en: [plaza, esquina], pausa: 5-20}
                  - {hora: 21:00, hacer: dormir, en: casa}
                """);
        escribir("npcs/marta.yml", """
                nombre: Marta
                titulo: Panadera
                agenda: panadero
                lugares: {trabajo: horno, casa: cuarto}
                apariencia:
                  genero: mujer
                  ropa: panadero/2
                  pelo: {base: 1, flequillo: 7, color: castano}
                """);
    }

    private void escribir(String archivo, String texto) throws IOException {
        Path ruta = raiz.resolve(archivo);
        Files.createDirectories(ruta.getParent());
        Files.writeString(ruta, texto);
    }

    private Datos.Lectura leer() {
        return Carpeta.leer(raiz, Catalogo.incluido(), Datos.VACIOS);
    }

    private static void assertProblema(Datos.Lectura lectura, String archivo, int linea, String fragmento) {
        assertTrue(lectura.problemas().stream().anyMatch(p -> p.archivo().equals(archivo) && p.linea() == linea
                && p.mensaje().contains(fragmento)), () -> "Se esperaba «" + fragmento + "» y salió: " + lectura.problemas());
    }

    @Test
    void seCargaTodo() {
        var lectura = leer();
        assertEquals(List.of(), lectura.problemas());
        Ficha marta = lectura.datos().fichas().get("marta");
        assertEquals("Panadera", marta.titulo());
        assertEquals(List.of("13:30", "21:00", "5:00"), marta.pasos().stream().map(p -> Hora.deTicks(p.hora())).toList());
        assertEquals(List.of("horno"), marta.pasos().stream()
                .filter(p -> p.actividad() == Actividad.TRABAJAR).findFirst().orElseThrow().puntos());
        assertEquals("ropa/mujer/panadero/2", marta.apariencia().ropa());
        assertEquals(List.of("pelo/base/1", "pelo/flequillo/7"), marta.apariencia().pelo());
        assertEquals(35.0, lectura.datos().caminos().ruta("plaza", "horno").largo());
        assertTrue(lectura.datos().caminos().punto("cuarto").estrecho());
    }

    @Test
    void elDialogoVaEnSuArchivoOEnElDelNpc() throws IOException {
        Files.writeString(raiz.resolve("npcs/marta.yml"), "dialogo: panaderia\n", java.nio.file.StandardOpenOption.APPEND);
        assertProblema(leer(), "npcs/marta.yml", 9, "no existe el diálogo «panaderia»");
        escribir("dialogos/panaderia.yml", "dialogo: {hola: {texto: Hola}}\n");
        escribir("npcs/teo.yml", """
                nombre: Teo
                agenda: panadero
                lugares: {trabajo: horno, casa: cuarto}
                mostrar: chat
                dialogo:
                  hola:
                    lineas: [{quien: marta, texto: Hola}, {quien: martha, texto: Hola}]
                    opciones: [{texto: x, si: {zona: plasa}}, {texto: y, si: {recuerda: algo}}]
                """);
        var lectura = leer();
        assertEquals(List.of(), lectura.problemas());
        assertEquals("panaderia", lectura.datos().fichas().get("marta").dialogo().id());
        assertTrue(lectura.datos().fichas().get("teo").dialogo().enChat());
        assertEquals(List.of("no existe el NPC «martha». ¿Quisiste decir «marta»?", "no existe el punto «plasa». ¿Quisiste "
                + "decir «plaza»?", "ningún diálogo anota «algo». Si lo anota un comando, ignora este aviso"),
                RevisionDeDialogos.avisos(lectura.datos()).stream().map(Problema::mensaje).toList());

        // Un diálogo roto se queda con su última versión buena.
        escribir("dialogos/panaderia.yml", "dialogo: {hola: {texto: }}\n");
        lectura = Carpeta.leer(raiz, Catalogo.incluido(), lectura.datos());
        assertProblema(lectura, "dialogos/panaderia.yml", 1, "falta «texto»");
        assertEquals("panaderia", lectura.datos().fichas().get("marta").dialogo().id());

        escribir("npcs/teo.yml", "nombre: Teo\nagenda: panadero\nentrada: []\ndialogo: panaderia\n");
        assertProblema(leer(), "npcs/teo.yml", 3, "«entrada» va en dialogos/panaderia.yml");
    }

    @Test
    void unCampoMalEscritoDiceDondeYComoCorregirlo() throws IOException {
        escribir("npcs/marta.yml", """
                nombre: Marta
                agneda: panadero
                """);
        var lectura = leer();
        assertProblema(lectura, "npcs/marta.yml", 1, "falta «agenda»");
        assertProblema(lectura, "npcs/marta.yml", 2, "¿Quisiste decir «agenda»?");
        assertTrue(lectura.datos().fichas().isEmpty());
    }

    @Test
    void losErroresDeCadaTipoSeSenalan() throws IOException {
        escribir("agendas/panadero.yml", """
                horas:
                  - {hora: 25:00, hacer: trabajar, en: trabajo}
                  - {hora: 9:00, hacer: trabjar, en: trabajo}
                  - {hora: 21:00, hacer: dormir, en: [a, b]}
                """);
        escribir("caminos/pueblo.yml", """
                puntos:
                  plaza: [0, 64]
                  horno: [1, 64, 2]
                caminos:
                  - [horno, plasa]
                """);
        var lectura = leer();
        assertProblema(lectura, "agendas/panadero.yml", 2, "no es una hora");
        assertProblema(lectura, "agendas/panadero.yml", 3, "¿Quisiste decir «trabajar»?");
        assertProblema(lectura, "agendas/panadero.yml", 4, "solo «pasear»");
        assertProblema(lectura, "caminos/pueblo.yml", 2, "tres números");
        assertProblema(lectura, "npcs/marta.yml", 3, "no existe la agenda");
    }

    @Test
    void unLugarQueFaltaDiceComoAgregarlo() throws IOException {
        escribir("npcs/marta.yml", """
                nombre: Marta
                agenda: panadero
                lugares: {trabajo: orno}
                """);
        var lectura = leer();
        assertProblema(lectura, "npcs/marta.yml", 3, "¿Quisiste decir «horno»?");
        assertProblema(lectura, "npcs/marta.yml", 3, "Escribe «lugares: {casa: nombre_del_punto}»");
    }

    @Test
    void elYamlRotoDiceLaLinea() throws IOException {
        escribir("npcs/marta.yml", "nombre: Marta\nagenda: [panadero\nlugares: {}\n");
        assertTrue(leer().problemas().stream().anyMatch(p -> p.linea() > 0 && p.mensaje().contains("mal escrito")));
        escribir("npcs/marta.yml", "nombre: Marta\nlugares:\n\t- casa\n");
        assertTrue(leer().problemas().stream().anyMatch(p -> p.mensaje().contains("tabuladores")));
    }

    @Test
    void unArchivoRotoConservaSuVersionAnterior() throws IOException {
        Datos sanos = leer().datos();
        escribir("npcs/marta.yml", "nombre: [\n");
        var lectura = Carpeta.leer(raiz, Catalogo.incluido(), sanos);
        assertEquals(1, lectura.graves());
        assertEquals("Marta", lectura.datos().fichas().get("marta").nombre());
        // Y al borrarlo sí desaparece.
        Files.delete(raiz.resolve("npcs/marta.yml"));
        assertTrue(Carpeta.leer(raiz, Catalogo.incluido(), lectura.datos()).datos().fichas().isEmpty());
    }

    @Test
    void sinCaminoEsSoloUnAviso() throws IOException {
        escribir("caminos/pueblo.yml", """
                puntos:
                  plaza: [0, 64, 0]
                  esquina: [20, 64, 0]
                  horno: [20, 64, 15]
                  cuarto: [0, 64, 30]
                caminos:
                  - [plaza, esquina, horno]
                """);
        var lectura = leer();
        assertEquals(0, lectura.graves());
        assertProblema(lectura, "npcs/marta.yml", 0, "no hay camino marcado");
        assertNotNull(lectura.datos().fichas().get("marta"));
    }

    @Test
    void laMismaPersonaSaleSiempreIgual() throws IOException {
        escribir("npcs/leo.yml", "nombre: Leo\nagenda: panadero\nlugares: {trabajo: horno, casa: cuarto}\n");
        var una = leer().datos().fichas().get("leo").apariencia();
        assertEquals(una, leer().datos().fichas().get("leo").apariencia());
        assertTrue(una.ropa().contains("panadero"), una.ropa());
    }

    @Test
    void lasHorasSeConvierten() {
        assertEquals(0, Hora.aTicks("6:00"));
        assertEquals(500, Hora.aTicks("06:30"));
        assertEquals(18000, Hora.aTicks("0:00"));
        assertEquals(-1, Hora.aTicks("24:00"));
        assertEquals("6:30", Hora.deTicks(500));
        assertEquals("5:59", Hora.deTicks(23999));
    }

    @Test
    void losDiasMalEscritosDicenComoSeArreglan() throws IOException {
        escribir("dias/mercado.yml", "nombre: Mercado\nempieza: 3\n");
        escribir("dias/enfermo.yml", "cada_quien: sí\nfechas: [mañana]\n");
        escribir("agendas/panadero.yml", """
                horas:
                  - {hora: 5:00, hacer: trabajar, en: trabajo, faena: amazar}
                  - {hora: 21:00, hacer: dormir, en: casa}
                otros_dias:
                  mercdo: panadero
                  mercado: panadera
                """);
        var lectura = leer();
        assertProblema(lectura, "dias/mercado.yml", 2, "le falta «cada»");
        assertProblema(lectura, "dias/enfermo.yml", 1, "le falta «probabilidad»");
        assertProblema(lectura, "dias/enfermo.yml", 2, "lleva números de día");
        assertProblema(lectura, "agendas/panadero.yml", 2, "¿Quisiste decir «amasar»?");

        escribir("dias/mercado.yml", "cada: 3\n");
        escribir("agendas/panadero.yml", """
                horas:
                  - {hora: 21:00, hacer: dormir, en: casa}
                otros_dias:
                  mercdo: panadero
                  mercado: panadera
                """);
        lectura = leer();
        assertProblema(lectura, "agendas/panadero.yml", 4, "¿Quisiste decir «mercado»?");
        assertProblema(lectura, "agendas/panadero.yml", 5, "¿Quisiste decir «panadero»?");
    }

    @Test
    void elEjemploDelLeemeFunciona() throws IOException {
        String leeme = Files.readString(Path.of("src/main/resources/assets/rebalia_mod/LEEME.md"));
        List<String> ejemplos = Pattern.compile("```yaml\n(.*?)```", Pattern.DOTALL).matcher(leeme).results()
                .map(resultado -> resultado.group(1)).toList();
        Files.delete(raiz.resolve("caminos/pueblo.yml"));
        escribir("caminos/puerto.yml", ejemplos.get(0));
        escribir("agendas/panadero.yml", ejemplos.get(1));
        escribir("npcs/marta.yml", ejemplos.get(2));
        var lectura = leer();
        assertEquals(List.of(), lectura.problemas());
        assertEquals("Marta Olmo", lectura.datos().fichas().get("marta").nombre());

        List<String> otros = Pattern.compile("```yml\n(.*?)```", Pattern.DOTALL).matcher(leeme).results()
                .map(resultado -> resultado.group(1)).toList();
        escribir("prendas/vestido_azul.yml", otros.get(0));
        ImageIO.write(new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB), "png", raiz.resolve("prendas/vestido_azul.png").toFile());
        escribir("dias/mercado.yml", otros.get(1));
        escribir("dias/fiesta.yml", "nombre: Fiesta\n");
        escribir("agendas/agenda_de_fiesta.yml", ejemplos.get(1));
        escribir("agendas/panadero.yml", otros.get(2));
        lectura = leer();
        assertEquals(List.of(), lectura.problemas());
        assertEquals("Vestido azul", lectura.datos().prendas().todas().get("vestido_azul").nombre());
        assertEquals("mercado", lectura.datos().fichas().get("marta").jornadaDe(14).dia().id());
        assertNull(lectura.datos().fichas().get("marta").jornadaDe(15).dia());
        escribir("cartas/gracias.yml", otros.get(3));
        lectura = leer();
        assertEquals(List.of(), lectura.problemas());
        assertEquals("Marta Olmo", lectura.datos().cartas().get("gracias").de());
        escribir("tiendas/panaderia.yml", otros.get(4));
        escribir("npcs/marta.yml", ejemplos.get(2) + "\ntienda: panaderia\n");
        escribir("dialogos/amistad.yml", "dialogo: {a: {texto: x, al_entrar: {hacer: [{anotar: amiga_de_marta}]}}}");
        lectura = leer();
        assertEquals(List.of(), lectura.problemas());
        assertEquals("panaderia", lectura.datos().fichas().get("marta").tienda());
        assertEquals(List.of(), RevisionDeTiendas.avisos(lectura.datos()));
        assertEquals(List.of(), RevisionDeDialogos.avisos(lectura.datos()));
        Files.delete(raiz.resolve("dialogos/amistad.yml"));
        escribir("npcs/bruno.yml", otros.get(7).replace("agenda: guardia", "agenda: [{hora: 6:00, hacer: esperar, en: horno}]"));
        lectura = leer();
        assertEquals(List.of(), lectura.problemas());
        assertEquals(4, lectura.datos().fichas().get("bruno").combate().armadura().size());
        escribir("npcs/carla.yml", "nombre: Carla\nagenda: [{hora: 6:00, hacer: esperar, en: horno}]\n" + otros.get(5));
        escribir("mente/sucesos/feria.yml", otros.get(6));
        escribir("piezas/mias.yml", ejemplos.get(8));
        lectura = leer();
        assertEquals(List.of(), lectura.problemas());
        assertEquals(2, lectura.datos().fichas().get("carla").alma().lazos().size());
        assertEquals(30, lectura.datos().reglas().hechos().get("feria").fuerza());
        assertEquals(3, lectura.datos().reglas().archivosDePiezas().get("mias").porMomento().size());
        Files.delete(raiz.resolve("npcs/carla.yml"));
        Files.delete(raiz.resolve("npcs/bruno.yml"));
        for (String oficio : Catalogo.incluido().oficios()) {
            assertTrue(leeme.contains(oficio), "El LEEME no menciona la ropa de " + oficio);
        }

        escribir("dialogos/panaderia.yml", ejemplos.get(3) + ejemplos.get(4));
        escribir("dialogos/puesto.yml", "dialogo:\n  a:\n    texto: x\n    opciones:\n" + ejemplos.get(5));
        lectura = leer();
        assertEquals(List.of("nada lleva a la parte «pleito»"), lectura.problemas().stream().map(Problema::mensaje).toList());

        escribir("dialogos/panaderia.yml", ejemplos.get(6));
        assertEquals(List.of(), leer().problemas());
        assertTrue(RevisionDeDialogos.avisos(leer().datos()).stream().noneMatch(uno -> uno.mensaje().contains("misión")));

        Files.delete(raiz.resolve("dialogos/puesto.yml"));
        Files.delete(raiz.resolve("dialogos/panaderia.yml"));
        escribir("repertorios/panadero.yml", ejemplos.get(7));
        escribir("npcs/marta.yml", ejemplos.get(2) + "\nrepertorio: panadero\n");
        lectura = leer();
        assertEquals(List.of(), lectura.problemas());
        assertEquals(2, lectura.datos().fichas().get("marta").repertorios().getFirst().charlas().size());
    }

    @Test
    void unaTiendaQueRegalaDineroSeAvisa() throws IOException {
        escribir("tiendas/panaderia.yml", "vende: [{objeto: minecraft:bread, cantidad: 2, precio: 5}]\n");
        escribir("tiendas/muelle.yml", "compra:\n  - {objeto: minecraft:bread, cantidad: 3, paga: 7}\n");
        assertEquals(List.of(), RevisionDeTiendas.avisos(leer().datos()));
        escribir("tiendas/muelle.yml", "compra:\n  - {objeto: minecraft:bread, cantidad: 3, paga: 8}\n");
        List<Problema> avisos = RevisionDeTiendas.avisos(leer().datos());
        assertEquals(1, avisos.size());
        assertEquals(2, avisos.getFirst().linea());
        assertTrue(avisos.getFirst().mensaje().contains("tiendas/panaderia.yml, línea 1"), avisos.toString());
    }

    @Test
    void laTiendaDeAlguienDebeExistirYPoderseAbrir() throws IOException {
        escribir("tiendas/panaderia.yml", "vende: [{objeto: minecraft:bread, precio: 5}]\n");
        String marta = Files.readString(raiz.resolve("npcs/marta.yml"));
        escribir("npcs/marta.yml", marta + "tienda: panaderai\n");
        assertTrue(leer().problemas().getFirst().mensaje().contains("¿Quisiste decir «panaderia»?"));
        escribir("npcs/marta.yml", marta + "tienda: panaderia\ndialogo: {a: {texto: Hola.}}\n");
        assertTrue(RevisionDeTiendas.avisos(leer().datos()).getFirst().mensaje().contains("abrir: tienda"));
        escribir("npcs/marta.yml", marta + "dialogo: {a: {texto: Hola., al_entrar: {hacer: [{abrir: tienda}]}}}\n");
        assertTrue(RevisionDeTiendas.avisos(leer().datos()).getFirst().mensaje().contains("no tiene ninguna"));
        escribir("tiendas/cajero.yml", "vende: [{objeto: minecraft:bread, precio: 5}]\n");
        assertEquals(1, leer().graves());
    }

    /** Lo que está en las tablas de diálogos del LEEME se puede copiar tal cual, y no falta nada. */
    @Test
    void lasTablasDelLeemeEstanCompletas() throws IOException {
        String leeme = Files.readString(Path.of("src/main/resources/assets/rebalia_mod/LEEME.md"));
        String condiciones = ejemplosDeLaTabla(leeme, "### Condiciones");
        String acciones = ejemplosDeLaTabla(leeme, "### Acciones");
        escribir("dialogos/tablas.yml", "dialogo:\n  a:\n    texto: x\n    opciones:\n      - texto: y\n        si:\n"
                + condiciones + "        hacer:\n" + acciones);
        assertEquals(List.of(), leer().problemas());
        Condiciones.nombres().forEach(una -> assertTrue(condiciones.contains("{" + una + ":"), "Falta la condición " + una));
        Acciones.nombres().forEach(una -> assertTrue(acciones.contains("{" + una + ":"), "Falta la acción " + una));
    }

    /** Lo escrito como `{...}` en la primera columna, un ejemplo por línea. */
    private static String ejemplosDeLaTabla(String leeme, String titulo) {
        String seccion = leeme.substring(leeme.indexOf(titulo) + titulo.length()).split("\n##", 2)[0];
        String primeras = seccion.lines().filter(renglon -> renglon.startsWith("| `")).map(renglon -> renglon.split(" \\| ")[0])
                .collect(Collectors.joining("\n"));
        return Pattern.compile("`(\\{.*?})`").matcher(primeras).results().map(uno -> "          - " + uno.group(1)
                .replace("[...]", "[{nivel: 1}]").replace("{...}", "{nivel: 1}") + "\n").collect(Collectors.joining());
    }
}
