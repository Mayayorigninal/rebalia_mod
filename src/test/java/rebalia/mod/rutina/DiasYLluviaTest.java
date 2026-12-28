package rebalia.mod.rutina;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Carpeta;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Dia;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Hora;
import rebalia.mod.datos.Posicion;
import rebalia.mod.mente.Cambio;
import rebalia.mod.mente.Proposito;

/** Los días especiales y la lluvia cambian el plan, pero nadie da saltos por eso. */
class DiasYLluviaTest {
    private static final double CARRIL = 0.4;

    @TempDir
    Path raiz;
    private Datos datos;

    @BeforeEach
    void unPueblo() throws IOException {
        escribir("caminos/pueblo.yml", """
                puntos:
                  casa: {en: [0, 64, 0], techo: sí}
                  taller: {en: [40, 64, 0], techo: sí}
                  plaza: {en: [40, 64, 40], se_llama: la plaza}
                  muelle: {en: [90, 64, 40], se_llama: el muelle}
                  esquina_a: [60, 64, 40]
                  esquina_b: [20, 64, 0]
                  taberna: {en: [40, 64, 70], techo: sí}
                  isla: {en: [500, 64, 500], techo: sí}
                caminos:
                  - [casa, esquina_b, taller, plaza, esquina_a, muelle]
                  - [plaza, taberna]
                """);
        escribir("dias/mercado.yml", "nombre: Día de mercado\ncada: 4\nempieza: 2\n");
        escribir("dias/enfermo.yml", "probabilidad: 20\ncada_quien: sí\n");
        escribir("dias/fiesta.yml", "fechas: [5]\n");
        escribir("agendas/fiesta.yml", """
                horas:
                  - {hora: 9:00, hacer: pasear, en: [plaza, muelle], se_lee: de fiesta}
                  - {hora: 2:00, hacer: dormir, en: casa}
                """);
        escribir("npcs/ana.yml", """
                nombre: Ana
                titulo: Herrera
                agenda:
                  horas:
                    - {hora: 7:00, hacer: trabajar, en: taller, faena: martillar}
                    - {hora: 13:00, hacer: pasear, en: [plaza, muelle, taberna], pausa: 5-15}
                    - {hora: 20:00, hacer: dormir, en: casa}
                  otros_dias:
                    enfermo: [{hora: 6:00, hacer: dormir, en: casa, se_lee: "en cama, con fiebre"}]
                    fiesta: fiesta
                    mercado:
                      - {hora: 4:00, hacer: trabajar, en: plaza, faena: atender}
                      - {hora: 22:00, hacer: dormir, en: casa}
                """);
        escribir("npcs/guardia.yml", """
                nombre: Guardia
                agenda:
                  - {hora: 7:00, hacer: pasear, en: [plaza, muelle], pausa: 5-15, aunque_llueva: sí}
                  - {hora: 20:00, hacer: dormir, en: casa}
                """);
        escribir("npcs/sin_techo.yml", """
                nombre: Sin techo
                agenda:
                  - {hora: 7:00, hacer: pasear, en: [plaza, muelle], pausa: 5-15}
                  - {hora: 20:00, hacer: dormir, en: esquina_a}
                """);
        var lectura = Carpeta.leer(raiz, Catalogo.incluido(), Datos.VACIOS);
        assertEquals(List.of(), lectura.problemas());
        datos = lectura.datos();
    }

    private void escribir(String archivo, String texto) throws IOException {
        Path ruta = raiz.resolve(archivo);
        Files.createDirectories(ruta.getParent());
        Files.writeString(ruta, texto);
    }

    private Plan plan(String quien, long hora, boolean lluvia, Plan anterior) {
        return Planificador.planear(datos.fichas().get(quien), datos, hora, 1, lluvia, anterior == null ? List.of() : anterior.cambios(), anterior);
    }

    private static long a(int dia, String hora) {
        return (long) dia * Hora.DIA + Hora.aTicks(hora);
    }

    @Test
    void cadaDiaTocaLoSuyo() {
        Dia mercado = datos.dias().get("mercado");
        assertEquals(List.of(2L, 6L, 10L), LongStream.range(0, 12).filter(dia -> mercado.toca(dia, "ana")).boxed().toList());
        assertTrue(datos.dias().get("fiesta").toca(5, "ana"));
        assertFalse(datos.dias().get("fiesta").toca(6, "ana"));

        // Uno de cada cinco días, más o menos, y no todos a la vez.
        Dia enfermo = datos.dias().get("enfermo");
        long deAna = LongStream.range(0, 2000).filter(dia -> enfermo.toca(dia, "ana")).count();
        long juntos = LongStream.range(0, 2000).filter(dia -> enfermo.toca(dia, "ana") && enfermo.toca(dia, "beto")).count();
        assertTrue(deAna > 320 && deAna < 480, "Se enfermó " + deAna + " días de 2000");
        assertTrue(juntos < 130, "Se enfermaron a la vez " + juntos + " días de 2000");
    }

    /** Pasa por días normales, de mercado, de fiesta y enfermos, uno tras otro. */
    @Test
    void alCambiarDeTipoDeDiaNadieDaUnSalto() {
        for (Ficha ficha : datos.fichas().values()) {
            Plan plan = plan(ficha.id(), 0, false, null);
            Posicion antes = plan.posicion(0, CARRIL, new Posicion());
            Posicion ahora = new Posicion();
            for (long hora = 1; hora < 40L * Hora.DIA; hora++) {
                if (!plan.sirve(hora, 1)) {
                    plan = plan(ficha.id(), hora, false, null);
                }
                plan.posicion(hora, CARRIL, ahora);
                comprobarPaso(ficha, antes, ahora, hora);
                antes.poner(ahora.x, ahora.y, ahora.z, ahora.giro);
            }
        }
    }

    private static void comprobarPaso(Ficha ficha, Posicion antes, Posicion ahora, long hora) {
        double paso = Math.sqrt(ahora.distanciaCuadrada(antes.x, antes.y, antes.z));
        assertTrue(paso < ficha.velocidad() * 1.6 + CARRIL, () -> ficha.id() + " saltó " + paso + " bloques el día "
                + Dia.numero(hora) + " a las " + Hora.deTicks(hora));
    }

    @Test
    void enCadaDiaHaceLoQueLeToca() {
        int mercado = primero("mercado");
        int enfermo = primero("enfermo");

        assertEquals("Herrera, en la forja", seLee(a(normal(), "11:00")));
        assertEquals("Herrera, atendiendo", seLee(a(mercado, "11:00")));
        assertEquals("Herrera, atendiendo", seLee(a(mercado, "19:30")));
        assertEquals("Herrera, en cama, con fiebre", seLee(a(enfermo, "11:00")));
        assertEquals("Herrera, durmiendo", seLee(a(normal(), "23:30")));
    }

    private int normal() {
        return primero("");
    }

    private int primero(String tipo) {
        return (int) LongStream.range(0, 60).filter(dia -> tipo(dia).equals(tipo)).findFirst().orElseThrow();
    }

    private String tipo(long dia) {
        Dia cual = datos.fichas().get("ana").jornadaDe(dia).dia();
        return cual == null ? "" : cual.id();
    }

    private String seLee(long hora) {
        Plan plan = plan("ana", hora, false, null);
        Tramo tramo = plan.tramo(hora);
        return QueHace.de(datos.fichas().get("ana"), tramo, !plan.yaLlego(tramo, hora));
    }

    @Test
    void siLlueveQuienPaseaBuscaTechoYLuegoSigue() {
        for (int minuto = 0; minuto < 270; minuto += 7) {
            long empieza = a(normal(), "14:00") + Hora.minutosATicks(minuto);
            Plan seco = plan("ana", empieza, false, null);
            Plan mojado = plan("ana", empieza, true, seco);
            Ficha ana = datos.fichas().get("ana");
            Posicion antes = seco.posicion(empieza - 1, CARRIL, new Posicion());
            for (long hora = empieza; hora < empieza + 1500; hora++) {
                Posicion ahora = mojado.posicion(hora, CARRIL, new Posicion());
                comprobarPaso(ana, antes, ahora, hora);
                antes = ahora;
            }
            Tramo tramo = mojado.tramo(empieza + 1500);
            assertEquals("taberna", tramo.destino().nombre());
            assertEquals("Herrera, espera a que deje de llover", QueHace.de(ana, tramo, false));

            // Escampa: vuelve a pasear por donde siempre.
            Plan otra = plan("ana", empieza + 1500, false, mojado);
            assertFalse(Arrays.stream(otra.tramos()).skip(mojado.tramos().length + 1).anyMatch(Tramo::refugio));
        }
    }

    /** El cuerpo tarda unos ticks en enterarse: si la esquina estuviera más cerca, la pasaría y tendría que volver. */
    @Test
    void siLlueveNadieDoblaEnUnaEsquinaQueYaTieneEncima() {
        Ficha ana = datos.fichas().get("ana");
        int cambios = 0;
        for (long empieza = a(normal(), "13:30"); empieza < a(normal(), "18:00"); empieza += 3) {
            Plan seco = plan("ana", empieza, false, null);
            Tramo antes = seco.tramo(empieza);
            Tramo ahora = plan("ana", empieza, true, seco).tramo(empieza);
            if (!seco.yaLlego(antes, empieza) && !ahora.destino().equals(antes.destino())) {
                cambios++;
                assertTrue(ahora.ruta().largo() - seco.avance(antes, empieza) >= 10 * ana.velocidad(), Hora.deTicks(empieza));
            }
        }
        assertTrue(cambios > 20, "Solo cambió de rumbo " + cambios + " veces");
    }

    @Test
    void laLluviaNoCambiaLoQueNoEsPasear() {
        long trabajando = a(normal(), "11:00");
        Plan seco = plan("ana", trabajando, false, null);
        Plan mojado = plan("ana", trabajando, true, seco);
        assertEquals(seco.tramo(trabajando), mojado.tramo(trabajando));
        assertEquals(Actividad.DORMIR, mojado.tramo(a(normal(), "23:30")).actividad());
        assertTrue(mojado.yaLlego(mojado.tramo(a(normal(), "23:30")), a(normal(), "23:30")));

        // El guardia sigue su ronda, y quien no conoce ningún techo se moja.
        for (String quien : List.of("guardia", "sin_techo")) {
            for (Tramo tramo : plan(quien, trabajando, true, null).tramos()) {
                assertFalse(tramo.refugio() && !tramo.destino().techo(), quien);
            }
        }
        assertArrayEquals(plan("guardia", trabajando, false, null).tramos(),
                plan("guardia", trabajando, true, plan("guardia", trabajando, false, null)).tramos());
    }

    @Test
    void seLeeARumboDeDonde() {
        long hora = a(normal(), "13:00");
        Plan plan = plan("ana", hora, false, null);
        List<String> textos = Arrays.stream(plan.tramos())
                .map(tramo -> QueHace.de(datos.fichas().get("ana"), tramo, true)).distinct().toList();
        assertTrue(textos.contains("Herrera, rumbo al muelle"), textos.toString());
        assertTrue(textos.contains("Herrera, rumbo a la plaza"), textos.toString());
        assertTrue(textos.contains("Herrera, va a dormir"), textos.toString());
    }

    private static Cambio cambio(long desde, long hasta, String punto, boolean urgente) {
        return new Cambio(desde, hasta, punto, Actividad.ESPERAR, "visitando a Beto", "beto", urgente, Proposito.VISITA);
    }

    private Plan con(String quien, long hora, List<Cambio> cambios, boolean lluvia, Plan anterior) {
        return Planificador.planear(datos.fichas().get(quien), datos, hora, 1, lluvia, cambios, anterior);
    }

    @Test
    void loQueDecideHacerCabeEnSuDiaYLuegoRetomaLoSuyo() {
        var visita = List.of(cambio(a(8, "15:00"), a(8, "16:30"), "taberna", false));
        Plan plan = con("guardia", a(8, "14:30"), visita, false, plan("guardia", a(8, "14:30"), false, null));
        assertEquals("taberna", plan.tramo(a(8, "16:15")).destino().nombre());
        assertEquals("visitando a Beto", plan.tramo(a(8, "16:15")).paso().haciendo());
        assertEquals(Actividad.PASEAR, plan.tramo(a(8, "18:00")).actividad());
        // Se para junto a quien va a ver, no encima.
        var donde = plan.tramo(a(8, "16:15")).destino();
        assertEquals(1.4, donde.distancia(datos.caminos().punto("taberna")), 0.01);
        // Por gusto nadie deja el trabajo; si no puede más, sí. Dormir, nunca.
        for (boolean urgente : new boolean[] {false, true}) {
            var enElTrabajo = List.of(cambio(a(8, "10:00"), a(8, "11:30"), "casa", urgente));
            assertEquals(urgente ? "casa" : "taller", con("ana", a(8, "9:00"), enElTrabajo, false, null).tramo(a(8, "11:00")).destino().nombre());
        }
        var deNoche = List.of(cambio(a(8, "23:00"), a(9, "1:00"), "plaza", true));
        assertEquals("casa", con("ana", a(8, "9:00"), deNoche, false, null).tramo(a(8, "23:59")).destino().nombre());
    }

    /** Cuarenta días decidiendo cosas a cualquier hora, con lluvia y sin ella: todos van caminando a todo. */
    @Test
    void porMasQueDecidaNadieDaUnSalto() {
        String[] puntos = {"casa", "taller", "plaza", "muelle", "taberna"};
        int fueron = 0;
        for (Ficha ficha : datos.fichas().values()) {
            var azar = new Random(5);
            List<Cambio> cambios = List.of();
            boolean lluvia = false;
            Plan plan = plan(ficha.id(), 0, false, null);
            Posicion antes = plan.posicion(0, CARRIL, new Posicion());
            Posicion ahora = new Posicion();
            for (long hora = 1; hora < 40L * Hora.DIA; hora++) {
                long esta = hora;
                boolean otra = false;
                if (hora % 1000 == 0 && azar.nextInt(4) == 0 && cambios.stream().allMatch(uno -> uno.hasta() <= esta)) {
                    long desde = hora + 150 + azar.nextInt(500);
                    cambios = Stream.concat(cambios.stream().filter(uno -> uno.hasta() >= esta - Hora.DIA),
                            Stream.of(cambio(desde, desde + 1500 + azar.nextInt(1500), puntos[azar.nextInt(puntos.length)], azar.nextBoolean()))).toList();
                    otra = true;
                } else if (hora % 1700 == 0) {
                    lluvia = azar.nextInt(4) == 0;
                    otra = true;
                }
                if (otra || !plan.sirve(hora, 1)) {
                    plan = con(ficha.id(), hora, cambios, lluvia, plan.sirve(hora, 1) ? plan : null);
                }
                plan.posicion(hora, CARRIL, ahora);
                comprobarPaso(ficha, antes, ahora, hora);
                antes.poner(ahora.x, ahora.y, ahora.z, ahora.giro);
                fueron += "visitando a Beto".equals(plan.tramo(hora).paso().haciendo()) ? 1 : 0;
            }
        }
        assertTrue(fueron > 100_000, "Casi nadie fue: " + fueron);
    }
}
