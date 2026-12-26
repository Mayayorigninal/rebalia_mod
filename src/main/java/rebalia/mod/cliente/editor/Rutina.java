package rebalia.mod.cliente.editor;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.Indice;
import rebalia.mod.datos.Nodo;

/** Qué hace a cada hora y dónde. En un NPC puede ser una agenda compartida, con sus propios lugares. */
final class Rutina extends Pestana {
    private static final String AGENDA = "agenda";
    private static final String HORAS = "horas";
    private static final String OTROS_DIAS = "otros_dias";
    private static final String PROPIA = "";

    private final Horas horas = new Horas(this);

    Rutina(Editor editor) {
        super(editor);
    }

    @Override
    String nombre() {
        return "Rutina";
    }

    @Override
    void llenar(Panel panel) {
        if (!editor.esNpc()) {
            suya(panel);
            return;
        }
        String compartida = hoja().texto(AGENDA);
        var selector = Selector.entre("Qué rutina sigue", compartida, agendas("Solo suya"), elegida -> cambiar(hoja -> {
            if (elegida.equals(PROPIA)) {
                hoja.poner("- {hora: 6:00, hacer: esperar, en: " + Horas.unLugar() + "}", AGENDA);
            } else {
                hoja.escribir(elegida, AGENDA);
            }
        }));
        if (compartida.isEmpty()) {
            panel.campo("Rutina", selector);
            suya(panel, AGENDA);
        } else {
            panel.campo("Rutina", selector, abrir(compartida));
        }
        lugares(panel, compartida);
    }

    private static List<Escoger.Opcion> agendas(String propia) {
        return Listas.con(List.of(new Escoger.Opcion(PROPIA, propia, "")), Listas.compartidos(Mostrador.indice().agendas()));
    }

    private static Boton abrir(String agenda) {
        Indice.Suelto suya = Mostrador.indice().agendas().stream().filter(una -> una.id().equals(agenda)).findFirst().orElse(null);
        return Boton.justo("Abrir", () -> Mostrador.pedir(suya.archivo())).activo(suya != null)
                .ayuda("Cambiar las horas para todos los que la siguen");
    }

    /** Las horas escritas en este archivo. Una agenda corta puede ser solo la lista. */
    private void suya(Panel panel, Object... raiz) {
        Nodo nodo = raiz.length == 0 ? null : hoja().nodo(raiz);
        boolean soloLista = nodo != null && nodo.esLista();
        horas.llenar(panel, soloLista ? raiz : mas(raiz, HORAS));
        if (!soloLista) {
            panel.campo("Puede tardar", new Campo(hoja().texto(mas(raiz, "variacion")), "10", texto ->
                    escribir(texto, mas(raiz, "variacion"))).ayuda("Minutos del juego que cada quien puede salir tarde"));
        }
        panel.nota("Hace lo mismo desde esa hora hasta la siguiente. Se llega caminando por los caminos que se marcan con "
                + "/rebalia camino.");
        otrosDias(panel, soloLista, raiz);
    }

    // ---- Otros días ----

    private void otrosDias(Panel panel, boolean soloLista, Object... raiz) {
        panel.titulo("Días distintos");
        Object[] otros = mas(raiz, OTROS_DIAS);
        List<String> puestos = soloLista ? List.of() : hoja().claves(otros);
        List<Escoger.Opcion> faltan = Listas.compartidos(Mostrador.indice().dias()).stream()
                .filter(dia -> !puestos.contains(dia.valor())).toList();
        if (Mostrador.indice().dias().isEmpty()) {
            panel.nota("Aquí se dice qué hace en un día de mercado, de descanso o de fiesta. Primero crea ese día en la lista «Días».");
        }
        for (String dia : puestos) {
            Object[] ruta = mas(otros, dia);
            String otra = hoja().texto(ruta);
            Boton quitar = Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(ruta))).ayuda("Que ese día sea como los demás");
            var selector = Selector.entre("Qué hace en «" + dia + "»", otra, agendas("Estas horas"), elegida -> cambiar(hoja -> {
                if (elegida.equals(PROPIA)) {
                    hoja.poner(horaDeEjemplo(), ruta);
                } else {
                    hoja.escribir(elegida, ruta);
                }
            }));
            if (otra.isEmpty()) {
                panel.campo(dia, selector, quitar);
                horas.llenar(panel, ruta);
            } else {
                panel.campo(dia, selector, abrir(otra), quitar);
            }
        }
        if (puestos.size() > 1) {
            panel.nota("Si tocan dos el mismo día, gana el que está primero.");
        }
        if (!faltan.isEmpty()) {
            panel.agregar(new Boton("＋ Un día distinto", () -> new Escoger("Qué día", faltan, "", false, dia -> {
                cambiar(hoja -> {
                    if (soloLista) {
                        hoja.envolver(HORAS, raiz);
                    }
                    if (puestos.isEmpty()) {
                        hoja.poner(Hoja.citar(dia) + ":\n  " + horaDeEjemplo(), otros);
                    } else {
                        hoja.poner(horaDeEjemplo(), mas(otros, dia));
                    }
                });
                editor.rearmarAlFinal();
            }).abrir()));
        }
    }

    private static String horaDeEjemplo() {
        return "- {hora: 8:00, hacer: pasear, en: " + Horas.unLugar() + "}";
    }

    // ---- Lugares ----

    /** Los apodos que la agenda usa, y cuál es el de este NPC. */
    private void lugares(Panel panel, String compartida) {
        Set<String> apodos = new LinkedHashSet<>();
        Mostrador.indice().agendas().stream().filter(una -> una.id().equals(compartida)).forEach(una -> apodos.addAll(una.apodos()));
        apodos.addAll(hoja().claves("lugares"));
        if (apodos.isEmpty()) {
            return;
        }
        panel.titulo("Sus lugares");
        if (!compartida.isEmpty()) {
            panel.nota("Esta rutina dice cosas como «mesa» o «cama». Aquí se elige cuál es la suya.");
        }
        for (String apodo : apodos) {
            panel.campo(apodo, horas.lugar(hoja().texto("lugares", apodo), "lugares", apodo),
                    Boton.justo("×", () -> cambiar((Hoja hoja) -> hoja.quitar("lugares", apodo))).activo(hoja().tiene("lugares", apodo)));
        }
    }
}
