package rebalia.mod.dialogo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.LectorYaml;
import rebalia.mod.datos.Problema;
import rebalia.mod.datos.Reglas;
import rebalia.mod.mente.Calendario;
import rebalia.mod.mente.Caracter;
import rebalia.mod.mente.Comunidad;
import rebalia.mod.mente.Interior;
import rebalia.mod.mente.Rasgo;

/** Charlas completas con un jugador de mentiras. */
class ConversacionTest {
    private static final String ANA = "@ana";
    private static final String PAN = "minecraft:bread";
    private final ContextoFalso ana = new ContextoFalso();

    private Conversacion con(String texto) {
        List<Problema> problemas = new ArrayList<>();
        var campos = new Campos("x.yml", LectorYaml.leer("x.yml", texto, problemas::add), problemas::add);
        Dialogo dialogo = LectorDeDialogo.leer("x", campos);
        campos.cerrar();
        assertEquals(List.of(), problemas);
        return new Conversacion(dialogo, ana);
    }

    /** Si esa condición se cumple ahora. */
    private boolean seCumple(String condicion) {
        return con("dialogo: {a: {texto: x, opciones: [{texto: y, si: %s}]}}".formatted(condicion))
                .empezar(false).respuestas().size() == 1;
    }

    private static String dice(Conversacion charla) {
        return charla.turno().dichos().getFirst().texto();
    }

    private static final String PANADERA = """
            entrada:
              - si: {recuerda: pan_regalado}
                ir_a: otra_vez
              - ir_a: saludo
            dialogo:
              saludo:
                texto: "Hola, {jugador}. Soy {npc}."
                opciones:
                  - {texto: "¿Me regalas uno?", ir_a: regalo}
                  - {texto: "Adiós.", cerrar: sí}
              regalo:
                texto: "Toma."
                al_entrar: {una_vez: pan_regalado, hacer: [{dar: minecraft:bread, cantidad: 2}]}
                opciones:
                  - {texto: "¿Otro?", ir_a: regalo}
                  - {texto: "Volvamos a empezar.", ir_a: inicio}
              otra_vez:
                texto: "Ya te di uno."
            """;

    @Test
    void regalaElPanUnaSolaVez() {
        var charla = con(PANADERA);
        var saludo = charla.empezar(false);
        assertEquals("Hola, Ana. Soy Marta Olmo.", dice(charla));
        var regalo = charla.elegir(saludo.numero(), 0);
        assertEquals(2, ana.cuantos(PAN));
        // Repetir el mismo clic, o insistir, no da otro.
        charla.elegir(saludo.numero(), 0);
        var otra = charla.elegir(regalo.numero(), 0);
        assertEquals(2, ana.cuantos(PAN));
        assertTrue(charla.elegir(otra.numero(), 1).respuestas().isEmpty());
        assertEquals("Ya te di uno.", dice(charla));
        charla.empezar(false);
        assertEquals("Ya te di uno.", dice(charla));
    }

    private Interior conMente(Map<Rasgo, Integer> caracter) {
        var pueblo = new Comunidad(new Calendario(), new Random(3));
        pueblo.usar(Reglas.delMod().costumbres());
        pueblo.conocer(ANA, "Ana", true);
        for (String id : List.of("marta", "pedro")) {
            pueblo.llega(id, id.equals("marta") ? "Marta Olmo" : "Pedro Gil", id.equals("marta"),
                    Caracter.nuevo(new Random(3), caracter, Map.of(), Set.of(), List.of()), Map.of());
        }
        ana.interior = new Interior(pueblo, pueblo.de("marta"), ANA);
        return ana.interior;
    }

    /** Lo que siente quien tiene mente cambia lo que dice, y quien no la tiene no siente nada. */
    @Test
    void lasCondicionesDeLaMente() {
        assertFalse(seCumple("{siente: algo}") || seCumple("{aprecio: neutral}") || seCumple("{puede_contar: causa}"));
        Interior marta = conMente(Map.of(Rasgo.GENIO, 90, Rasgo.NERVIOS, 10, Rasgo.VALOR, 90));
        assertTrue(seCumple("{aprecio: neutral}") && seCumple("{caracter: genio}") && seCumple("{caracter: nervios, cuanto: poco}"));
        assertFalse(seCumple("{siente: algo}") || seCumple("{vivio: golpe}") || seCumple("{sabe: golpe}"));
        marta.sentir("golpe");
        assertTrue(seCumple("{siente: enojo}") && seCumple("{siente: [tristeza, enojo]}") && seCumple("{vivio: golpe, quien: jugador}"));
        assertTrue(seCumple("{sabe: golpe}") && seCumple("{puede_contar: [causa, de_ti]}") && !seCumple("{siente: crisis}"));
        assertEquals("me pegaste", marta.cuenta("causa"));
        marta.sentir("golpe");
        marta.sentir("golpe");
        assertTrue(seCumple("{aprecio: disgusto}") && marta.estaOfendido());
        for (int i = 0; i < 6; i++) {
            marta.sentir("disculpa");
        }
        assertFalse(marta.estaOfendido());
        // Pedro oyó lo del golpe y se lo cuenta a otro jugador.
        marta.pueblo().paso("golpe", ANA, "marta", List.of("pedro"));
        var pedro = new Interior(marta.pueblo(), marta.pueblo().de("pedro"), "@otro");
        assertEquals("Ana le pegó a Marta", pedro.contar("chisme"));
        assertFalse("Ana le pegó a Marta".equals(pedro.contar("chisme")));
    }

    /** El diálogo que trae el mod nunca deja un hueco vacío, sienta lo que sienta. */
    @Test
    void elDialogoDeLaMente() {
        Dialogo deTodos = Reglas.delMod().dialogo();
        var azar = new Random(5);
        List<String> hechos = List.copyOf(Reglas.delMod().hechos().keySet());
        Set<String> vistas = new HashSet<>();
        for (int vez = 0; vez < 3000; vez++) {
            if (vez % 10 == 0) {
                conMente(Map.of());
            }
            ana.interior.pueblo().paso(hechos.get(azar.nextInt(hechos.size())), azar.nextBoolean() ? ANA : "pedro", "marta", List.of());
            ana.interior.pueblo().paso(hechos.get(azar.nextInt(hechos.size())), azar.nextBoolean() ? ANA : "marta", "pedro", List.of("marta"));
            ana.azar = azar.nextInt(20);
            ana.mano = azar.nextBoolean() ? Pedido.ALGO : "";
            ana.nuevaCharla();
            for (String parte : deTodos.partes().keySet()) {
                vistas.add(parte);
                if (parte.startsWith("lo_") && !parte.equals("lo_piensa")) {
                    // A estas solo se llega con algo pendiente: están en PiezasTest.
                    continue;
                }
                var turno = new Conversacion(deTodos, ana).irA(parte);
                for (var dicho : turno.dichos()) {
                    assertFalse(dicho.texto().contains("{") || dicho.texto().contains("……") || dicho.texto().equals("…"),
                            parte + ": " + dicho.texto());
                }
            }
        }
        assertTrue(vistas.contains(Dialogo.OFENDIDO));
    }

    @Test
    void aUnDialogoPropioSeLePuedePreguntarComoEsta() {
        List<Problema> problemas = new ArrayList<>();
        var campos = new Campos("x.yml", LectorYaml.leer("x.yml", PANADERA, problemas::add), problemas::add);
        Dialogo junto = Injerto.en(LectorDeDialogo.leer("x", campos), Reglas.delMod().dialogo());
        conMente(Map.of());
        var charla = new Conversacion(junto, ana);
        var saludo = charla.empezar(false);
        assertEquals(List.of("¿Me regalas uno?", "¿Cómo estás?", "Adiós."), saludo.respuestas().stream().map(Conversacion.Respuesta::texto).toList());
        var estado = charla.elegir(saludo.numero(), 1);
        int volver = estado.respuestas().stream().filter(una -> una.texto().startsWith("Volvamos")).findFirst().orElseThrow().opcion();
        charla.elegir(estado.numero(), volver);
        assertEquals("Hola, Ana. Soy Marta Olmo.", dice(charla));
    }

    /** Quien solo tiene una frase también se queda a platicar: sin nada que contestar no saldría el menú. */
    @Test
    void aQuienNoTieneOpcionesTambienSeLePuedeHablar() {
        List<Problema> problemas = new ArrayList<>();
        var campos = new Campos("x.yml", LectorYaml.leer("x.yml", "dialogo: {a: {texto: Qué gusto verte.}}\n", problemas::add), problemas::add);
        Dialogo junto = Injerto.en(LectorDeDialogo.leer("x", campos), Reglas.delMod().dialogo());
        conMente(Map.of());
        var saludo = new Conversacion(junto, ana).empezar(false);
        assertEquals(List.of("¿Cómo estás?", "Hasta luego."), saludo.respuestas().stream().map(Conversacion.Respuesta::texto).toList());
    }

    @Test
    void despedirseTerminaLaCharla() {
        var charla = con(PANADERA);
        assertNull(charla.elegir(charla.empezar(false).numero(), 1));
        assertNull(charla.elegir(1, 0));
    }

    @Test
    void unTruequeCobraTodoONada() {
        var charla = con("""
                dialogo:
                  a:
                    texto: x
                    opciones:
                      - texto: Trueque
                        hacer:
                          - {dar: minecraft:bread}
                          - {quitar: minecraft:wheat, cantidad: 3}
                          - {quitar: minecraft:wheat, cantidad: 2}
                          - {quitar: minecraft:egg}
                        ir_a: a
                """);
        ana.mochila.put("minecraft:wheat", 4);
        ana.mochila.put("minecraft:egg", 1);
        var turno = charla.empezar(false);
        assertEquals(new Pedido("minecraft:wheat", 2), turno.respuestas().getFirst().falta());
        assertSame(turno, charla.elegir(turno.numero(), 0));
        assertEquals(4, ana.cuantos("minecraft:wheat"));

        // Consigue lo que falta con la ventana abierta: su clic vale sin volver a empezar.
        ana.mochila.put("minecraft:wheat", 6);
        var otro = charla.elegir(turno.numero(), 0);
        assertEquals(1, ana.cuantos("minecraft:wheat"));
        assertEquals(0, ana.cuantos("minecraft:egg"));
        assertEquals(1, ana.cuantos(PAN));
        assertEquals(new Pedido("minecraft:wheat", 3), otro.respuestas().getFirst().falta());
    }

    @Test
    void siAlgoCambiaAntesDelClicSeBloquea() {
        var charla = con("""
                dialogo:
                  a:
                    texto: x
                    opciones:
                      - {texto: Vender, hacer: [{quitar: minecraft:egg}, {dar: minecraft:bread}]}
                """);
        ana.mochila.put("minecraft:egg", 1);
        var turno = charla.empezar(false);
        ana.mochila.clear();
        var nuevo = charla.elegir(turno.numero(), 0);
        assertNotEquals(turno.numero(), nuevo.numero());
        assertTrue(nuevo.dichos().isEmpty() && nuevo.respuestas().getFirst().estaBloqueada());
        assertEquals(0, ana.cuantos(PAN));
    }

    @Test
    void lasOpcionesSeEscondenOSeBloqueanConMotivo() {
        var charla = con("""
                dialogo:
                  a:
                    texto: x
                    opciones:
                      - {texto: Escondida, si: {nivel: 10}}
                      - {texto: Bloqueada, si: {nivel: 10}, motivo: "Necesitas nivel 10"}
                      - {texto: Libre}
                """);
        var turno = charla.empezar(false);
        assertEquals(List.of(1, 2), turno.respuestas().stream().map(Conversacion.Respuesta::opcion).toList());
        assertEquals("Necesitas nivel 10", turno.respuestas().getFirst().motivo());
        // Una opción escondida no se puede elegir aunque alguien mande su número.
        assertSame(turno, charla.elegir(turno.numero(), 0));
        assertSame(turno, charla.elegir(turno.numero(), 1));
        ana.nivel = 10;
        assertEquals(3, charla.empezar(false).respuestas().size());
    }

    @Test
    void unaVezAlDia() {
        var charla = con("""
                dialogo:
                  a:
                    texto: "Llevas {cuenta:panes_{npc}}."
                    opciones:
                      - texto: Pan
                        una_vez: pan_de_hoy
                        cada: 1 dia
                        motivo: Vuelve mañana
                        hacer: [{dar: minecraft:bread}, {anotar: "panes_{npc}", sumar: 1}]
                        ir_a: a
                """);
        ana.ahora = new Instante(23_000, 23_000, 0);
        charla.elegir(charla.empezar(false).numero(), 0);
        assertEquals("Llevas 1.", dice(charla));
        assertEquals("Vuelve mañana", charla.turno().respuestas().getFirst().motivo());
        assertEquals(1, ana.memoria.valor("panes_marta"));
        // Al amanecer ya es otro día, aunque no hayan pasado 24 horas.
        ana.ahora = new Instante(24_100, 24_100, 0);
        assertFalse(charla.empezar(false).respuestas().getFirst().estaBloqueada());
        // Si alguien atrasa el reloj, cuentan los ticks que de verdad pasaron.
        ana.ahora = new Instante(1000, 30_000, 0);
        assertTrue(charla.empezar(false).respuestas().getFirst().estaBloqueada());
        ana.ahora = new Instante(1000, 47_000, 0);
        assertFalse(charla.empezar(false).respuestas().getFirst().estaBloqueada());
    }

    @Test
    void lasCondiciones() {
        ana.mochila.put(PAN, 2);
        ana.clima = "lluvia";
        ana.cerca = "plaza";
        ana.dia = "mercado";
        ana.mano = "#minecraft:swords";
        ana.muerto = "bruno";
        ana.nivel = 5;
        ana.monedas = 50;
        ana.memoria.anotar("visitas", 3, new Instante(0, 0, 0));
        ana.deTodos.anotar("puente", 1, ana.ahora);
        Misiones.poner(ana.memoria, "faro", Misiones.Estado.ACTIVA, new Instante(0, 0, 0));
        ana.ahora = new Instante(17_000, 17_000, 3_600_000);
        for (String si : List.of("{tiene: minecraft:bread, cantidad: 2}", "{clima: [lluvia, tormenta]}", "{zona: plaza}",
                "{dia: mercado}", "{en_la_mano: \"#minecraft:swords\"}", "{murio: bruno}",
                "{monedas: 50}", "{nivel: 5}", "{recuerda: visitas}", "{recuerda: visitas, minimo: 3, maximo: 3}",
                "{recuerda: nada, maximo: 2}", "{recuerda: puente, para: todos}", "{recuerda: visitas, hace: 17 horas}",
                "{recuerda: visitas, hace: 60 minutos reales}", "{hora: 22:00-5:00}", "{hora: 23:00-23:01}",
                "{haciendo: trabajar}", "{no: {nivel: 6}}", "{alguna: [{nivel: 6}, {nivel: 5}]}",
                "{mision: \"#faro\"}", "{mision: faro, hace: 17 horas}", "{mision: pozo, estado: sin_empezar}",
                "{mision: faro, estado: [activa, completada]}",
                "[{nivel: 5}, {clima: lluvia}]")) {
            assertTrue(seCumple(si), si);
        }
        for (String no : List.of("{tiene: minecraft:bread, cantidad: 3}", "{clima: despejado}", "{zona: muelle}", "{dia: descanso}",
                "{en_la_mano: minecraft:bread}", "{murio: marta}",
                "{monedas: 51}", "{nivel: 6}", "{recuerda: puente}", "{recuerda: visitas, minimo: 4}", "{recuerda: visitas, hace: 1 dia}",
                "{recuerda: nada, hace: 1 hora}", "{recuerda: visitas, hace: 2 horas reales}", "{hora: 6:00-12:00}",
                "{haciendo: [dormir, comer]}", "{no: [{nivel: 5}, {clima: lluvia}]}", "{todas: [{nivel: 5}, {nivel: 6}]}",
                "{mision: pozo}", "{mision: faro, estado: completada}", "{mision: faro, hace: 1 dia}")) {
            assertFalse(seCumple(no), no);
        }
    }

    @Test
    void lasMisiones() {
        var charla = con("""
                dialogo:
                  a:
                    texto: Hola
                    opciones:
                      - {texto: Voy, ir_a: a, hacer: {iniciar_mision: "#faro"}}
                      - {texto: Listo, ir_a: a, hacer: {completar_mision: faro}}
                      - {texto: Ya no, ir_a: a, hacer: {reiniciar_mision: faro}}
                """);
        int turno = charla.empezar(false).numero();
        turno = charla.elegir(turno, 0).numero();
        turno = charla.elegir(turno, 0).numero();
        assertEquals(List.of("faro activa"), ana.hechos, "Iniciar dos veces no hace nada la segunda");
        turno = charla.elegir(turno, 1).numero();
        turno = charla.elegir(turno, 0).numero();
        charla.elegir(turno, 2);
        assertEquals(List.of("faro activa", "faro completada", "faro activa", "faro sin_empezar"), ana.hechos);
        assertEquals(List.of(), Misiones.todas(ana.memoria));
        assertEquals(Set.of("faro", "faro_inicio"), EtiquetasDeFtb.en("{quests: [{ id: \"1\" tags: [\"faro\"] }, {\n\t\ttags: [\n\"faro_inicio\"\n] title: \"tags\"}]}"));
    }

    @Test
    void quienDuermeSoloContestaSiSuEntradaLoDice() {
        assertNull(con(PANADERA).empezar(true));
        ana.haciendo = Actividad.DORMIR;
        var charla = con("""
                entrada:
                  - {si: {haciendo: dormir}, ir_a: suenos}
                  - ir_a: dia
                dialogo:
                  suenos: {texto: "zzz…"}
                  dia: {texto: Hola}
                """);
        charla.empezar(true);
        assertEquals("zzz…", dice(charla));
    }

    @Test
    void variasVocesYFrasesAlAzar() {
        ana.azar = 1;
        var charla = con("""
                dialogo:
                  a:
                    lineas:
                      - "¿Otra vez tarde?"
                      - {quien: tomas, texto: [Perdón, "El horno no prendía."]}
                      - {como: "Una voz", texto: "¡{jugador}!"}
                      - {si: {nivel: 99}, texto: "Esto no se dice"}
                    ir_a: b
                  b:
                    texto: Fin
                """);
        var turno = charla.empezar(false);
        assertEquals(List.of("null null ¿Otra vez tarde?", "tomas null El horno no prendía.", "null Una voz ¡Ana!"),
                turno.dichos().stream().map(uno -> uno.quien() + " " + uno.como() + " " + uno.texto()).toList());
        assertEquals("", turno.respuestas().getFirst().texto());
        assertEquals("Fin", charla.elegir(turno.numero(), 0).dichos().getFirst().texto());
    }

    @Test
    void losComandosNoConfundenLlavesConHuecos() {
        var charla = con("""
                dialogo:
                  a:
                    texto: x
                    opciones:
                      - texto: y
                        hacer: [{comando: '/tellraw {jugador} {"text":"{npc}"}'}, {sonido: minecraft:block.bell.use}]
                """);
        charla.elegir(charla.empezar(false).numero(), 0);
        assertEquals(List.of("tellraw Ana {\"text\":\"marta\"}", "sonido minecraft:block.bell.use"), ana.hechos);
    }

    @Test
    void cobrarYPagarSeComprueban() {
        ana.monedas = 60;
        ana.porPagarle = 30;
        Conversacion charla = con("""
                dialogo:
                  puesto:
                    texto: "Tienes {monedas}."
                    opciones:
                      - {texto: Dos cobros, hacer: [{cobrar: 40}, {cobrar: 30}], ir_a: puesto}
                      - {texto: Uno, hacer: [{cobrar: 40}], ir_a: puesto}
                      - {texto: Mucho, hacer: [{pagar: 20}, {pagar: 20}], ir_a: puesto}
                      - {texto: Poco, hacer: [{pagar: 20}], ir_a: puesto}
                      - {texto: Premio, hacer: [{pagar: 500, sin_tope: sí}], ir_a: puesto}
                      - {texto: Tienda, hacer: [{abrir: tienda}], cerrar: sí}
                """);
        charla.empezar(false);
        assertEquals("Tienes 60.", dice(charla));
        assertEquals(new Pedido(Pedido.MONEDAS, 70), charla.turno().respuestas().get(0).falta());
        assertNotNull(charla.turno().respuestas().get(2).motivo());
        for (int cual : new int[] {0, 2}) {
            charla.elegir(charla.turno().numero(), cual);
            assertEquals(60, ana.monedas);
        }
        charla.elegir(charla.turno().numero(), 1);
        assertEquals(20, ana.monedas);
        charla.elegir(charla.turno().numero(), 3);
        assertEquals(40, ana.monedas);
        assertTrue(charla.turno().respuestas().get(3).estaBloqueada(), "hoy solo quedaban 10");
        charla.elegir(charla.turno().numero(), 4);
        assertEquals(540, ana.monedas);
        assertNull(charla.elegir(charla.turno().numero(), 5));
        assertEquals(List.of("abrir tienda"), ana.hechos);
    }
}
