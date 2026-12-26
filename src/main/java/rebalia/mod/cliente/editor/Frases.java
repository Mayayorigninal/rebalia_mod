package rebalia.mod.cliente.editor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.Nodo;

/** Lo que dice sin que le hablen: saludos, frases sueltas y charlas con otros vecinos. */
final class Frases extends Pestana {
    private static final int LARGO = 90;
    private final ListaDeFormas formas = new ListaDeFormas(this);
    private final Set<String> abiertas = new HashSet<>();

    Frases(Editor editor) {
        super(editor);
    }

    @Override
    String nombre() {
        return "Frases";
    }

    @Override
    void llenar(Panel panel) {
        if (editor.esNpc()) {
            repertorios(panel);
        }
        seccion(panel, "saludos", "Saludos", "Al ver de frente a un jugador.", "\"¡Buenas!\"");
        seccion(panel, "frases", "Frases sueltas", "De vez en cuando, si hay alguien cerca.", "\"Qué calor hace.\"");
        seccion(panel, "sustos", "Sustos", "Cuando pasa algo cerca. Con «…» se escoge qué.", "{por: monstruo, texto: \"¡Ayuda!\"}");
        panel.titulo("Charlas");
        panel.nota("Con otro vecino que esté a su lado. Hablan por turnos y empieza quien tiene la charla. {vecino} es el nombre del otro.");
        for (int i = 0; i < hoja().cuantos("charlas"); i++) {
            charla(panel, i);
        }
        panel.agregar(new Boton("＋ Charla", () -> cambiar(hoja -> hoja.agregar("[\"¿Qué tal, {vecino}?\", \"Todo bien.\"]", "charlas"))));
    }

    private void repertorios(Panel panel) {
        List<String> suyos = hoja().textos("repertorio");
        boolean esLista = hoja().nodo("repertorio") != null && hoja().nodo("repertorio").esLista();
        for (int i = 0; i < suyos.size(); i++) {
            String uno = suyos.get(i);
            Object[] ruta = esLista ? new Object[] {"repertorio", i} : new Object[] {"repertorio"};
            var archivo = Mostrador.indice().repertorios().stream().filter(otro -> otro.id().equals(uno)).findFirst().orElse(null);
            panel.campo(i == 0 ? "También dice" : "", new Letrero(uno.equals("nada") ? "nada" : uno, 0, Estilo.TEXTO),
                    Boton.justo("Abrir", () -> Mostrador.pedir(archivo.archivo())).activo(archivo != null),
                    Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(ruta))));
        }
        panel.campo(suyos.isEmpty() ? "También dice" : "", Selector.de("Frases compartidas", "", "＋ Frases compartidas", () -> Listas.con(
                List.of(new Escoger.Opcion("nada", "Que no diga nada", "")), Listas.compartidos(Mostrador.indice().repertorios())), false,
                elegido -> cambiar(hoja -> {
                    if (elegido.equals("nada") || suyos.equals(List.of("nada"))) {
                        hoja.escribir(elegido, "repertorio");
                    } else if (!suyos.contains(elegido)) {
                        hoja.agregar(elegido, "repertorio");
                    }
                })));
    }

    private void seccion(Panel panel, String campo, String titulo, String cuando, String ejemplo) {
        panel.titulo(titulo);
        panel.nota(cuando);
        for (int i = 0; i < hoja().cuantos(campo); i++) {
            frase(panel, campo, i);
        }
        panel.agregar(new Boton("＋ " + (campo.equals("saludos") ? "Saludo" : campo.equals("sustos") ? "Susto" : "Frase"), () ->
                cambiar(hoja -> hoja.agregar(ejemplo, campo))));
    }

    private void frase(Panel panel, String campo, int cual) {
        Object[] ruta = {campo, cual};
        Nodo nodo = hoja().nodo(ruta);
        boolean conMas = nodo != null && nodo.esMapa();
        Object[] texto = conMas ? mas(ruta, "texto") : ruta;
        String clave = campo + cual;
        Boton mas = Boton.justo("…", () -> alternar(clave)).encendido(abiertas.contains(clave)).ayuda("Cuándo la dice");
        Boton quitar = Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(ruta))).ayuda("Quitar");
        Nodo suyo = hoja().nodo(texto);
        boolean varias = suyo != null && suyo.esLista();
        boolean encerrada = conMas || abiertas.contains(clave);
        if (encerrada) {
            panel.abrirCaja();
        }
        int libre = panel.libre() - mas.getWidth() - quitar.getWidth() - Estilo.ESPACIO * 2;
        for (int i = 0; i < (varias ? suyo.lista().size() : 1); i++) {
            Object[] una = varias ? mas(texto, i) : texto;
            var area = Area.frase(libre, hoja().texto(una), "Lo que dice", nuevo -> decir(nuevo, una));
            if (i == 0) {
                panel.agregar(area, mas, quitar);
            } else {
                panel.agregar(area, Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(una))));
            }
        }
        if (encerrada) {
            if (!conMas) {
                // Al poner una condición, la frase pasa a ser «{texto: …, si: …}».
                panel.agregar(new Boton("＋ Solo si…", () -> cambiar(hoja ->
                        hoja.poner("{si: {hora: 6:00-12:00}, texto: " + hoja.enUnaLinea(ruta) + "}", ruta))));
            } else {
                if (campo.equals("sustos")) {
                    cuando(panel, mas(ruta, "por"));
                }
                panel.agregar(new Boton("＋ Otra forma de decirlo", () -> cambiar(hoja -> hoja.agregar("\"Otra frase.\"", texto))));
                formas.condiciones(panel, mas(ruta, "si"));
            }
            panel.cerrarCaja();
        }
    }

    private void cuando(Panel panel, Object... ruta) {
        panel.campo("Cuando", Selector.entre("Cuándo lo dice", hoja().texto(ruta), List.of(
                new Escoger.Opcion("", "Pasa cualquier cosa", ""), new Escoger.Opcion("golpe", "Le pegan", ""),
                new Escoger.Opcion("monstruo", "Ve un monstruo", ""), new Escoger.Opcion("explosion", "Algo explota", ""),
                new Escoger.Opcion("disparo", "Alguien dispara", ""), new Escoger.Opcion("pelea", "Le pegan a otro", ""),
                new Escoger.Opcion("muerte", "Matan a otro", ""), new Escoger.Opcion("atacar", "Un diálogo lo hace enojar", "")),
                elegido -> poner(elegido, ruta)));
    }

    private void alternar(String clave) {
        if (!abiertas.remove(clave)) {
            abiertas.add(clave);
        }
        editor.rearmar();
    }

    /** Se escribe aunque quede vacía: borrarla mientras se corrige la quitaría de la lista. */
    private void decir(String texto, Object... ruta) {
        editor.cambiar(List.of(ruta).toString(), hoja -> hoja.escribir(texto, ruta));
        if (texto.length() > LARGO) {
            editor.avisar("Tiene " + texto.length() + " letras. Con " + LARGO + " o menos se alcanza a leer", true);
        }
    }

    private void charla(Panel panel, int cual) {
        Object[] ruta = {"charlas", cual};
        Nodo nodo = hoja().nodo(ruta);
        boolean conMas = nodo != null && nodo.esMapa();
        Object[] lineas = conMas ? mas(ruta, "lineas") : ruta;
        panel.abrirCaja();
        List<String> textos = new ArrayList<>(hoja().textos(lineas));
        for (int i = 0; i < textos.size(); i++) {
            Object[] una = mas(lineas, i);
            Boton quitar = Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(una))).activo(textos.size() > 2)
                    .ayuda("Quitar. Una charla lleva al menos dos");
            var quien = new Letrero(i % 2 == 0 ? "Este" : "El otro", 40, Estilo.TENUE);
            panel.agregar(quien, Area.frase(panel.libre() - 40 - quitar.getWidth() - Estilo.ESPACIO * 2, textos.get(i), "Lo que dice",
                    nuevo -> decir(nuevo, una)), quitar);
        }
        panel.agregar(new Boton("＋ Turno", () -> cambiar(hoja -> hoja.agregar("\"…\"", lineas))),
                new Boton("＋ Solo si…", () -> cambiar(hoja -> {
                    if (conMas) {
                        hoja.agregar("{hora: 6:00-12:00}", mas(ruta, "si"));
                    } else {
                        hoja.poner("{si: {hora: 6:00-12:00}, lineas: " + hoja.enUnaLinea(ruta) + "}", ruta);
                    }
                })), new Boton("Quitar charla", () -> cambiar(hoja -> hoja.quitar(ruta))));
        if (conMas) {
            String con = String.join(", ", hoja().textos(mas(ruta, "con")));
            panel.campo("Solo con", Selector.de("Con quién", con, "Cualquiera", () -> Listas.con(
                    List.of(new Escoger.Opcion("", "Cualquiera", "")), Listas.npcs()), false, elegido -> {
                        escribir(elegido, mas(ruta, "con"));
                        editor.rearmar();
                    }));
            formas.condiciones(panel, mas(ruta, "si"));
        }
        panel.cerrarCaja();
    }
}
