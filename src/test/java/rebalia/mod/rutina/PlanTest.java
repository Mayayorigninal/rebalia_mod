package rebalia.mod.rutina;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Carpeta;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Hora;
import rebalia.mod.datos.Posicion;

/** El nivel Simulado: con la hora basta para saber dónde está cada quien, y nadie da saltos. */
class PlanTest {
    private static final int VECINOS = 40;

    @TempDir
    Path raiz;
    private Datos datos;

    /** Una cuadrícula de 6 por 6 esquinas a 20 bloques, con un vecino distinto en cada esquina. */
    @BeforeEach
    void unPueblo() throws IOException {
        StringBuilder puntos = new StringBuilder("puntos:\n");
        StringBuilder caminos = new StringBuilder("caminos:\n");
        for (int x = 0; x < 6; x++) {
            for (int z = 0; z < 6; z++) {
                puntos.append("  p%d_%d: {en: [%d, 64, %d], radio: %d}%n".formatted(x, z, x * 20, z * 20, (x + z) % 3));
                if (x > 0) {
                    caminos.append("  - [p%d_%d, p%d_%d]%n".formatted(x - 1, z, x, z));
                }
                if (z > 0) {
                    caminos.append("  - [p%d_%d, p%d_%d]%n".formatted(x, z - 1, x, z));
                }
            }
        }
        escribir("caminos/pueblo.yml", puntos.toString() + caminos);
        escribir("agendas/vecino.yml", """
                horas:
                  - {hora: 6:30, hacer: trabajar, en: trabajo}
                  - {hora: 12:00, hacer: comer, en: p2_2}
                  - {hora: 13:00, hacer: pasear, en: [p0_0, p5_0, p2_2, p3_4, p5_5], pausa: 5-30}
                  - {hora: 18:00, hacer: sentarse, en: p3_3}
                  - {hora: 21:30, hacer: dormir, en: casa}
                """);
        escribir("agendas/vago.yml", "horas: [{hora: 8:00, hacer: pasear, en: [p0_0, p4_1, p5_5]}]\n");
        escribir("agendas/estatua.yml", "horas: [{hora: 8:00, hacer: esperar, en: p1_1}]\n");
        for (int i = 0; i < VECINOS; i++) {
            escribir("npcs/v%d.yml".formatted(i), "nombre: V%d%nagenda: vecino%nlugares: {casa: p%d_%d, trabajo: p%d_%d}%n"
                    .formatted(i, i % 6, i / 6 % 6, (i * 7 + 3) % 6, (i * 5 + 1) % 6));
        }
        escribir("npcs/vago.yml", "nombre: Vago\nagenda: vago\n");
        escribir("npcs/estatua.yml", "nombre: Estatua\nagenda: estatua\n");
        var lectura = Carpeta.leer(raiz, Catalogo.incluido(), Datos.VACIOS);
        assertEquals(List.of(), lectura.problemas());
        datos = lectura.datos();
    }

    private void escribir(String archivo, String texto) throws IOException {
        Path ruta = raiz.resolve(archivo);
        Files.createDirectories(ruta.getParent());
        Files.writeString(ruta, texto);
    }

    private Plan plan(Ficha ficha, long hora, double ritmo) {
        return Planificador.planear(ficha, datos.caminos(), datos.puestos(), hora, ritmo);
    }

    @Test
    void enTresDiasNadieDaUnSalto() {
        for (Ficha ficha : datos.fichas().values()) {
            double carril = 0.4;
            Plan plan = plan(ficha, 0, 1);
            Posicion antes = new Posicion();
            Posicion ahora = new Posicion();
            plan.posicion(0, carril, antes);
            for (long hora = 1; hora < 3 * Hora.DIA; hora++) {
                if (!plan.sirve(hora, 1)) {
                    plan = plan(ficha, hora, 1);
                }
                plan.posicion(hora, carril, ahora);
                double paso = Math.sqrt(ahora.distanciaCuadrada(antes.x, antes.y, antes.z));
                // En las esquinas, quien va por la orilla recorre un poco más que quien va por el centro.
                long cuando = hora;
                assertTrue(paso < ficha.velocidad() * 1.6 + 1e-6, () -> ficha.id() + " saltó " + paso
                        + " bloques el día " + cuando / Hora.DIA + " a las " + Hora.deTicks(cuando));
                antes.poner(ahora.x, ahora.y, ahora.z, ahora.giro);
            }
        }
    }

    @Test
    void cadaQuienEstaDondeDiceSuAgenda() {
        Ficha ficha = datos.fichas().get("v7");
        long dia = 5L * Hora.DIA;
        assertEstaEn(ficha, dia + Hora.aTicks("11:00"), Actividad.TRABAJAR, "p4_0");
        assertEstaEn(ficha, dia + Hora.aTicks("12:55"), Actividad.COMER, "p2_2");
        assertEstaEn(ficha, dia + Hora.aTicks("20:00"), Actividad.SENTARSE, "p3_3");
        assertEstaEn(ficha, dia + Hora.aTicks("2:00"), Actividad.DORMIR, "p1_1");
        assertEstaEn(datos.fichas().get("estatua"), dia + 777, Actividad.ESPERAR, "p1_1");
    }

    private void assertEstaEn(Ficha ficha, long hora, Actividad actividad, String punto) {
        Plan plan = plan(ficha, hora, 1);
        Tramo tramo = plan.tramo(hora);
        assertEquals(actividad, tramo.actividad(), ficha.id() + " a las " + Hora.deTicks(hora));
        assertEquals(punto, tramo.destino().nombre());
        assertTrue(plan.yaLlego(tramo, hora));
    }

    @Test
    void elPlanNoDependeDeCuandoSeCalcula() {
        for (Ficha ficha : datos.fichas().values()) {
            Plan temprano = plan(ficha, 100, 1);
            for (long hora = 100; hora < Hora.DIA; hora += 997) {
                if (temprano.sirve(hora, 1)) {
                    Posicion una = temprano.posicion(hora, 0.3, new Posicion());
                    Posicion otra = plan(ficha, hora, 1).posicion(hora, 0.3, new Posicion());
                    assertEquals(0, una.distanciaCuadrada(otra.x, otra.y, otra.z), ficha.id());
                }
            }
        }
    }

    @Test
    void conDiasMasLargosCaminanIgualDeRapido() {
        Ficha ficha = datos.fichas().get("v3");
        double ritmo = 0.25;
        Plan plan = plan(ficha, 0, ritmo);
        for (Tramo tramo : plan.tramos()) {
            if (tramo.ruta() != null) {
                double ticksReales = (tramo.llegada() - tramo.inicio()) / ritmo;
                assertEquals(tramo.ruta().largo() / ficha.velocidad(), ticksReales, 1 / ritmo + 1);
            }
        }
    }

    @Test
    void pasearCambiaCadaDiaYQuienesCompartenLugarNoSeEnciman() {
        Ficha ficha = datos.fichas().get("v1");
        Set<List<String>> paseos = new HashSet<>();
        for (int dia = 0; dia < 5; dia++) {
            List<String> paradas = new ArrayList<>();
            for (Tramo tramo : plan(ficha, dia * (long) Hora.DIA, 1).tramos()) {
                if (tramo.actividad() == Actividad.PASEAR) {
                    paradas.add(tramo.destino().nombre());
                }
            }
            assertTrue(paradas.size() > 3, paradas.toString());
            paseos.add(paradas);
        }
        assertTrue(paseos.size() > 1, "Todos los días hizo el mismo paseo");

        // Los 40 vecinos comen en p2_2, que tiene radio 1: todos en un sitio distinto y dentro del círculo.
        Set<String> sitios = new HashSet<>();
        var centro = datos.caminos().punto("p2_2");
        for (int i = 0; i < VECINOS; i++) {
            var sitio = datos.puestos().de("v" + i, centro);
            sitios.add(sitio.x() + " " + sitio.z());
            assertTrue(sitio.distancia(centro) <= centro.radio());
        }
        assertEquals(VECINOS, sitios.size());
    }

    /** Doscientos simulados consultados cada tick deben costar mucho menos de 0.5 ms. */
    @Test
    void preguntarDondeEstaAlguienCasiNoCuesta() {
        Plan plan = plan(datos.fichas().get("v1"), 0, 1);
        Posicion salida = new Posicion();
        double suma = 0;
        long antes = System.nanoTime();
        for (int i = 0; i < 2_000_000; i++) {
            suma += plan.posicion(plan.comienzo() + i % Hora.DIA, 0.3, salida).x;
        }
        double nanos = (System.nanoTime() - antes) / 2e6;
        assertTrue(suma != 0 && nanos < 1000, "Cada consulta tardó " + nanos + " ns");
    }
}
