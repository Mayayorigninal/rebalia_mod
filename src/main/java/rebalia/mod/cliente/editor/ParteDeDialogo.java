package rebalia.mod.cliente.editor;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.Nodo;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.dialogo.LectorDePiezas;

/** Lo que el NPC dice en una parte del diálogo y lo que se le puede contestar. */
final class ParteDeDialogo {
    private static final String TERMINA = "";
    private static final String OTRA = "\u0000otra";
    private static final int MAXIMO_DE_OPCIONES = 9;
    private final Dialogos pestana;
    private final ListaDeFormas formas;
    /** Las opciones que se ven completas. */
    private final Set<String> abiertas = new HashSet<>();

    ParteDeDialogo(Dialogos pestana) {
        this.pestana = pestana;
        this.formas = new ListaDeFormas(pestana);
    }

    ListaDeFormas formas() {
        return formas;
    }

    private Hoja hoja() {
        return pestana.hoja();
    }

    void llenar(Panel panel, String nombre) {
        Object[] ruta = {Dialogos.DIALOGO, nombre};
        if (hoja().tiene(Pestana.mas(ruta, "lineas"))) {
            lineas(panel, Pestana.mas(ruta, "lineas"));
        } else {
            texto(panel, ruta);
        }
        opciones(panel, nombre, ruta);
        alEntrar(panel, Pestana.mas(ruta, "al_entrar"));
    }

    // ---- Lo que dice ----

    private void area(Panel panel, String pista, Boton quitar, Object... ruta) {
        int libre = panel.libre() - (quitar == null ? 0 : quitar.getWidth() + Estilo.ESPACIO);
        // Se escribe aunque quede vacío: borrar mientras se corrige quitaría la parte entera.
        var area = Area.frase(libre, hoja().texto(ruta), pista, texto ->
                pestana.editor.cambiar(List.of(ruta).toString(), hoja -> hoja.escribir(texto, ruta)));
        if (quitar == null) {
            panel.agregar(area);
        } else {
            panel.agregar(area, quitar);
        }
    }

    private Boton quitar(Object... ruta) {
        return Boton.justo("×", () -> pestana.cambiar(hoja -> hoja.quitar(ruta))).ayuda("Quitar");
    }

    private void texto(Panel panel, Object... ruta) {
        Object[] texto = Pestana.mas(ruta, "texto");
        Nodo nodo = hoja().nodo(texto);
        if (nodo != null && nodo.esLista()) {
            for (int i = 0; i < nodo.lista().size(); i++) {
                area(panel, "Lo que dice", quitar(Pestana.mas(texto, i)), Pestana.mas(texto, i));
            }
        } else {
            area(panel, "Lo que dice", null, texto);
        }
        panel.agregar(new Boton("＋ Otra forma", () -> pestana.cambiar(hoja -> hoja.agregar("\"…\"", texto)))
                .ayuda("Se elige una al azar cada vez"), new Boton("Que hablen varios", () -> pestana.cambiar(hoja -> {
                    List<String> frases = hoja.textos(texto);
                    hoja.poner("- " + Hoja.citar(frases.isEmpty() ? "…" : frases.getFirst()), Pestana.mas(ruta, "lineas"));
                    hoja.quitar(texto);
                })).ayuda("Una plática entre este NPC y otros"), new Boton("Por piezas", () -> pestana.cambiar(hoja -> {
                    hoja.poner("- {piezas: [apertura]}", Pestana.mas(ruta, "lineas"));
                    hoja.quitar(texto);
                })).ayuda("Arma lo que dice este NPC con las piezas de la mente"));
        panel.nota("{jugador} es el nombre de quien le habla. *Así* sale en cursiva y **así** en negrita.");
    }

    private void lineas(Panel panel, Object... ruta) {
        for (int i = 0; i < hoja().cuantos(ruta); i++) {
            Object[] una = Pestana.mas(ruta, i);
            Nodo nodo = hoja().nodo(una);
            boolean conQuien = nodo != null && nodo.esMapa();
            boolean conPiezas = conQuien && hoja().tiene(Pestana.mas(una, "piezas"));
            panel.abrirCaja();
            if (conPiezas) {
                Object[] piezasRuta = Pestana.mas(una, "piezas");
                panel.agregar(new Letrero("Por piezas", 0, Estilo.DORADO), quitar(una));
                List<String> elegidas = hoja().textos(piezasRuta);
                Nodo nodoPiezas = hoja().nodo(piezasRuta);
                for (int j = 0; j < elegidas.size(); j++) {
                    String momento = elegidas.get(j);
                    Object[] rutaPieza = nodoPiezas != null && nodoPiezas.esLista() ? Pestana.mas(piezasRuta, j) : piezasRuta;
                    String desc = LectorDePiezas.MOMENTOS.getOrDefault(momento, "");
                    String etiqueta = desc.isEmpty() ? momento : momento + " — " + desc;
                    panel.agregar(new Letrero(etiqueta, 0, Estilo.TEXTO),
                            Boton.justo("×", () -> pestana.cambiar(hoja -> hoja.quitar(rutaPieza)))
                                    .ayuda("Quitar pieza").activo(elegidas.size() > 1));
                }
                panel.agregar(Selector.de("Qué pieza agregar", "", "＋ Pieza", () -> LectorDePiezas.MOMENTOS.entrySet().stream()
                        .sorted(Comparator.comparing(java.util.Map.Entry::getKey))
                        .map(e -> new Escoger.Opcion(e.getKey(), e.getKey(), e.getValue())).toList(), false,
                        elegida -> pestana.cambiar(hoja -> hoja.agregar(elegida, piezasRuta))));
                if (hoja().tiene(Pestana.mas(una, "texto"))) {
                    area(panel, "Lo que dice además", null, Pestana.mas(una, "texto"));
                }
            } else {
                String quien = conQuien ? hoja().texto(Pestana.mas(una, "quien")) + hoja().texto(Pestana.mas(una, "como")) : "";
                panel.agregar(new Letrero("Dice", 28, Estilo.TENUE), Selector.de("Quién lo dice", quien, "Este NPC", () -> Listas.con(
                        List.of(new Escoger.Opcion("", "Este NPC", "")), Listas.npcs()), true, elegido -> pestana.cambiar(hoja ->
                                hablante(hoja, elegido, una))), quitar(una));
                area(panel, "Lo que dice", null, conQuien ? Pestana.mas(una, "texto") : una);
            }
            if (conQuien && hoja().tiene(Pestana.mas(una, "si"))) {
                formas.condiciones(panel, Pestana.mas(una, "si"));
            }
            panel.cerrarCaja();
        }
        panel.agregar(new Boton("＋ Alguien más habla", () -> pestana.cambiar(hoja -> hoja.agregar("\"…\"", ruta))),
                new Boton("＋ Por piezas", () -> pestana.cambiar(hoja -> hoja.agregar("{piezas: [apertura]}", ruta)))
                        .ayuda("El NPC arma lo que dice según lo que siente y sabe"));
        panel.nota("Al escoger quién habla puedes escribir un nombre cualquiera, como «Una voz».");
    }

    private static void hablante(Hoja hoja, String quien, Object... ruta) {
        Nodo nodo = hoja.nodo(ruta);
        String texto = hoja.enUnaLinea(nodo != null && nodo.esMapa() ? Pestana.mas(ruta, "texto") : ruta);
        boolean esNpc = Mostrador.indice().npcs().stream().anyMatch(npc -> npc.id().equals(quien));
        hoja.poner(quien.isEmpty() ? texto : "{" + (esNpc ? "quien" : "como") + ": " + Hoja.citar(quien) + ", texto: " + texto + "}", ruta);
    }

    // ---- Lo que se le contesta ----

    private void opciones(Panel panel, String nombre, Object... ruta) {
        Object[] lista = Pestana.mas(ruta, "opciones");
        int cuantas = hoja().cuantos(lista);
        panel.titulo("Lo que se le puede contestar");
        for (int i = 0; i < cuantas; i++) {
            opcion(panel, nombre, i, cuantas, lista);
        }
        if (cuantas == 0) {
            panel.agregar(new Letrero("Después sigue", 74, Estilo.TENUE), destino(Pestana.mas(ruta, "ir_a")));
        }
        if (cuantas < MAXIMO_DE_OPCIONES) {
            panel.agregar(new Boton("＋ Respuesta", () -> {
                abiertas.add(nombre + cuantas);
                pestana.cambiar(hoja -> {
                    // Con respuestas, a dónde sigue lo dice cada una.
                    hoja.quitar(Pestana.mas(ruta, "ir_a"));
                    hoja.agregar("{texto: \"…\"}", lista);
                });
            }));
        }
    }

    private void opcion(Panel panel, String nombre, int cual, int cuantas, Object... lista) {
        Object[] ruta = Pestana.mas(lista, cual);
        String clave = nombre + cual;
        boolean abierta = abiertas.contains(clave);
        panel.abrirCaja();
        var mas = Boton.justo("…", () -> {
            if (!abiertas.remove(clave)) {
                abiertas.add(clave);
            }
            pestana.editor.rearmar();
        }).encendido(abierta).ayuda("Condiciones, premios y orden").color(tieneMas(ruta) ? Estilo.DORADO : Estilo.TEXTO);
        area(panel, "Lo que contesta el jugador", mas, Pestana.mas(ruta, "texto"));
        panel.agregar(new Letrero("Lleva a", 42, Estilo.TENUE), destino(Pestana.mas(ruta, "ir_a")));
        if (abierta) {
            formas.condiciones(panel, Pestana.mas(ruta, "si"));
            unaVez(panel, ruta);
            if (hoja().tiene(Pestana.mas(ruta, "si")) || hoja().tiene(Pestana.mas(ruta, "una_vez"))) {
                panel.campo("Si no se puede", new Campo(hoja().texto(Pestana.mas(ruta, "motivo")), "No se ve", texto ->
                        pestana.escribir(texto, Pestana.mas(ruta, "motivo"))).ayuda("Sale bloqueada con esta explicación. Vacío, no se ve"));
            }
            formas.acciones(panel, Pestana.mas(ruta, "hacer"));
            panel.agregar(new Boton("↑ Subir", () -> pestana.cambiar(hoja -> hoja.mover(cual, cual - 1, lista))).activo(cual > 0),
                    new Boton("↓ Bajar", () -> pestana.cambiar(hoja -> hoja.mover(cual, cual + 1, lista))).activo(cual < cuantas - 1),
                    new Boton("Quitar", () -> pestana.cambiar(hoja -> hoja.quitar(ruta))).color(Estilo.ERROR));
        }
        panel.cerrarCaja();
    }

    private boolean tieneMas(Object... ruta) {
        return hoja().claves(ruta).stream().anyMatch(campo -> !Set.of("texto", "ir_a", "cerrar").contains(campo));
    }

    /** A qué parte lleva. Sin ninguna, termina la conversación. */
    Selector destino(Object... ruta) {
        String actual = hoja().texto(ruta);
        List<Escoger.Opcion> opciones = Listas.con(List.of(new Escoger.Opcion(TERMINA, "Termina la conversación", ""),
                new Escoger.Opcion(Dialogo.INICIO, "Vuelve a empezar", ""), new Escoger.Opcion(OTRA, "＋ Una parte nueva", "")),
                Listas.simples(pestana.partes()));
        return Selector.entre("A dónde lleva", actual, opciones, elegida -> {
            if (elegida.equals(OTRA)) {
                pestana.nueva(nombre -> pestana.cambiar(hoja -> llevar(hoja, nombre, ruta)));
            } else {
                pestana.cambiar(hoja -> llevar(hoja, elegida, ruta));
            }
        });
    }

    private static void llevar(Hoja hoja, String parte, Object... ruta) {
        if (parte.equals(TERMINA)) {
            hoja.quitar(ruta);
            return;
        }
        // No se puede llevar a otra parte y cerrar a la vez.
        Object[] cerrar = ruta.clone();
        cerrar[ruta.length - 1] = "cerrar";
        hoja.quitar(cerrar);
        hoja.escribir(parte, ruta);
    }

    private void unaVez(Panel panel, Object... ruta) {
        Object[] clave = Pestana.mas(ruta, "una_vez");
        panel.campo("Una sola vez", new Campo(hoja().texto(clave), "Las veces que quiera", texto -> pestana.escribir(texto, clave))
                .ayuda("Un nombre con el que se recuerda por jugador que ya pasó, como «pan_regalado»"));
        if (hoja().tiene(clave)) {
            panel.campo("Se repite cada", new Campo(hoja().texto(Pestana.mas(ruta, "cada")), "Nunca", texto ->
                    pestana.escribir(texto, Pestana.mas(ruta, "cada"))).ayuda("«1 dia» o «6 horas» del juego, o «20 horas reales»"));
        }
    }

    // ---- Al llegar a esta parte ----

    private void alEntrar(Panel panel, Object... ruta) {
        Nodo nodo = hoja().nodo(ruta);
        panel.titulo("Al llegar a esta parte");
        if (nodo == null) {
            panel.agregar(new Boton("＋ Que pase algo", () -> pestana.cambiar(hoja ->
                    hoja.poner("{hacer: [{dar: minecraft:bread}]}", ruta))).ayuda("Dar algo, recordar algo o ejecutar un comando"));
            return;
        }
        for (int i = 0; i < hoja().cuantos(ruta); i++) {
            Object[] una = nodo.esLista() ? Pestana.mas(ruta, i) : ruta;
            panel.abrirCaja();
            formas.acciones(panel, Pestana.mas(una, "hacer"));
            unaVez(panel, una);
            formas.condiciones(panel, Pestana.mas(una, "si"));
            panel.agregar(new Boton("Quitar", () -> pestana.cambiar(hoja -> hoja.quitar(una))).color(Estilo.ERROR));
            panel.cerrarCaja();
        }
    }
}
