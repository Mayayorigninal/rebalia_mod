package rebalia.mod.dinero;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Un servidor de mentiras con su disco, que se cae en el peor momento. Se caiga donde se caiga, el dinero es el mismo. */
class EnviosTest {
    private static final UUID ANA = new UUID(1, 1);
    private static final UUID BETO = new UUID(2, 2);
    private static final UUID CARLA = new UUID(3, 3);
    private static final List<UUID> TODOS = List.of(ANA, BETO, CARLA);

    /** Se apagó de golpe: lo que estaba solo en la memoria ya no existe. */
    private static final class SeCayo extends RuntimeException {
    }

    private static final class Servidor implements Envios.Disco {
        final Map<UUID, Cuenta> archivos = new HashMap<>();
        Buzon archivoDelBuzon = new Buzon();
        final Map<UUID, Cuenta> conectados = new HashMap<>();
        Buzon buzon;
        Envios envios;
        long reloj = 1000;
        /** Cuántas veces más puede escribir antes de caerse. */
        int escrituras = Integer.MAX_VALUE;
        /** Si se cae justo después de escribir, y no antes. */
        boolean despues;
        boolean discoLleno;

        Servidor() {
            for (UUID uno : TODOS) {
                archivos.put(uno, new Cuenta(1000, 0, List.of(), Map.of(), new Topes()));
            }
            abrir();
        }

        void abrir() {
            conectados.clear();
            buzon = copia(archivoDelBuzon);
            envios = new Envios(buzon, this);
            escrituras = Integer.MAX_VALUE;
        }

        static Cuenta copia(Cuenta una) {
            return new Cuenta(una.saldo(), una.ultimoEnviado(), una.enviados(), una.recibidos(), una.topes());
        }

        static Buzon copia(Buzon uno) {
            return new Buzon(uno.pendientes(), uno.conocidos(), uno.ultimoDelServidor());
        }

        private boolean escribir(Runnable cosa) {
            if (discoLleno) {
                return false;
            }
            if (escrituras-- == 0) {
                if (despues) {
                    cosa.run();
                }
                throw new SeCayo();
            }
            cosa.run();
            return true;
        }

        @Override
        public boolean guardarJugador(UUID quien) {
            Cuenta suya = conectados.get(quien);
            boolean seEscribio = escribir(() -> archivos.put(quien, copia(suya)));
            if (seEscribio) {
                buzon.yaSeGuardo(quien, suya);
            }
            return seEscribio;
        }

        @Override
        public boolean guardarBuzon() {
            return escribir(() -> archivoDelBuzon = copia(buzon));
        }

        void entrar(UUID quien) {
            Cuenta suya = copia(archivos.get(quien));
            conectados.put(quien, suya);
            envios.alEntrar(suya).stream().filter(conectados::containsKey).forEach(uno -> buzon.entregar(uno, conectados.get(uno)));
            buzon.entregar(quien, suya);
        }

        void salir(UUID quien) {
            guardarJugador(quien);
            conectados.remove(quien);
        }

        boolean mandar(UUID de, UUID para, long cantidad) {
            boolean seMando = envios.mandar(de, "x", conectados.get(de), para, cantidad, reloj);
            if (conectados.containsKey(para)) {
                buzon.entregar(para, conectados.get(para));
            }
            return seMando;
        }

        /** Cuando todos ya entraron y cobraron lo suyo. */
        long todoElDinero() {
            abrir();
            TODOS.forEach(this::entrar);
            return conectados.values().stream().mapToLong(Cuenta::saldo).sum();
        }
    }

    @Test
    void llegaAQuienEstaYAQuienNo() {
        var servidor = new Servidor();
        servidor.entrar(ANA);
        servidor.entrar(BETO);
        assertTrue(servidor.mandar(ANA, BETO, 100));
        assertTrue(servidor.mandar(ANA, CARLA, 50));
        assertEquals(850, servidor.conectados.get(ANA).saldo());
        assertEquals(1100, servidor.conectados.get(BETO).saldo());
        servidor.entrar(CARLA);
        assertEquals(1050, servidor.conectados.get(CARLA).saldo());
        servidor.salir(CARLA);
        servidor.salir(BETO);
        assertEquals(List.of(), servidor.buzon.pendientes());
        assertEquals(List.of(), servidor.conectados.get(ANA).enviados());
    }

    @Test
    void siElDiscoNoEscribeNoSeMandaNada() {
        var servidor = new Servidor();
        servidor.entrar(ANA);
        servidor.discoLleno = true;
        assertFalse(servidor.mandar(ANA, BETO, 100));
        assertFalse(servidor.envios.regalar(BETO, "premio", 5, 1));
        assertEquals(1000, servidor.conectados.get(ANA).saldo());
        servidor.discoLleno = false;
        servidor.salir(ANA);
        assertEquals(3000, servidor.todoElDinero());
    }

    /** Cae antes y después de cada escritura de un envío. */
    @Test
    void seCaigaDondeSeCaigaNoSePierdeNiSeDuplica() {
        for (int escritura = 0; escritura < 5; escritura++) {
            for (boolean despues : new boolean[] {false, true}) {
                for (boolean estaBeto : new boolean[] {false, true}) {
                    var servidor = new Servidor();
                    servidor.entrar(ANA);
                    if (estaBeto) {
                        servidor.entrar(BETO);
                    }
                    servidor.escrituras = escritura;
                    servidor.despues = despues;
                    try {
                        servidor.mandar(ANA, BETO, 100);
                        List.copyOf(servidor.conectados.keySet()).stream().sorted().forEach(servidor::guardarJugador);
                        servidor.guardarBuzon();
                    } catch (SeCayo seCayo) {
                        // Es lo que se prueba.
                    }
                    assertEquals(3000, servidor.todoElDinero(), "escritura " + escritura + ", después " + despues);
                    // Y otra vez, sin que nadie hubiera alcanzado a guardar.
                    assertEquals(3000, servidor.todoElDinero());
                }
            }
        }
    }

    /** Miles de días de tres personas mandándose dinero, con caídas en cualquier parte. */
    @Test
    void conMilesDeCaidasElDineroEsElMismo() {
        var azar = new Random(3);
        int caidas = 0;
        int mandados = 0;
        for (int mundo = 0; mundo < 300; mundo++) {
            var servidor = new Servidor();
            long regalado = 0;
            for (int paso = 0; paso < 200; paso++) {
                servidor.reloj += azar.nextInt(3);
                UUID uno = TODOS.get(azar.nextInt(3));
                UUID otro = TODOS.get(azar.nextInt(3));
                if (azar.nextInt(12) == 0) {
                    servidor.escrituras = azar.nextInt(3);
                    servidor.despues = azar.nextBoolean();
                }
                try {
                    boolean esta = servidor.conectados.containsKey(uno);
                    switch (azar.nextInt(esta ? 6 : 2)) {
                        case 0 -> servidor.guardarBuzon();
                        case 1 -> {
                            if (esta) {
                                servidor.salir(uno);
                            } else {
                                servidor.entrar(uno);
                            }
                        }
                        case 2 -> servidor.guardarJugador(uno);
                        default -> {
                            long saldo = servidor.conectados.get(uno).saldo();
                            if (!uno.equals(otro) && saldo > 0) {
                                servidor.mandar(uno, otro, 1 + azar.nextLong(saldo));
                                mandados++;
                            }
                        }
                    }
                } catch (SeCayo seCayo) {
                    caidas++;
                    servidor.abrir();
                }
                if (azar.nextInt(40) == 0) {
                    servidor.escrituras = Integer.MAX_VALUE;
                    if (servidor.envios.regalar(otro, "premio", 7, servidor.reloj)) {
                        regalado += 7;
                    }
                }
            }
            assertEquals(3000 + regalado, servidor.todoElDinero(), "mundo " + mundo);
        }
        assertTrue(caidas > 1000 && mandados > 5000, caidas + " caídas y " + mandados + " envíos");
    }

    @Test
    void siNoCabeEsperaSinPerderse() {
        var buzon = new Buzon();
        var ana = new Cuenta(1000, 0, List.of(), Map.of(), new Topes());
        var beto = new Cuenta(Cuenta.MAXIMO - 50, 0, List.of(), Map.of(), new Topes());
        var carla = new Cuenta(1000, 0, List.of(), Map.of(), new Topes());
        buzon.dejar(ana.enviar(ANA, "Ana", BETO, 100, 1));
        buzon.dejar(ana.enviar(ANA, "Ana", BETO, 10, 2));
        buzon.dejar(carla.enviar(CARLA, "Carla", BETO, 20, 3));
        // El de 10 sí cabría, pero entonces el de 100 contaría como ya cobrado.
        assertEquals(List.of(20L), buzon.entregar(BETO, beto).stream().map(Giro::cantidad).toList());
        buzon.yaSeGuardo(BETO, beto);
        assertEquals(2, buzon.pendientes().size());
        beto.poner(500);
        assertEquals(List.of(100L, 10L), buzon.entregar(BETO, beto).stream().map(Giro::cantidad).toList());
        assertEquals(610, beto.saldo());
        assertEquals(List.of(), buzon.entregar(BETO, beto));
        buzon.yaSeGuardo(BETO, beto);
        assertEquals(List.of(), buzon.pendientes());
    }

    @Test
    void unNombreEsDeUnaSolaPersona() {
        var buzon = new Buzon();
        assertTrue(buzon.conocer(ANA, "Ana"));
        assertFalse(buzon.conocer(ANA, "Ana"));
        assertEquals(ANA, buzon.buscar("ana"));
        assertTrue(buzon.conocer(BETO, "ANA"));
        assertEquals(BETO, buzon.buscar("Ana"));
        assertEquals(1, buzon.conocidos().size());
    }
}
