package rebalia.mod.cliente.editor;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import net.minecraft.client.gui.components.AbstractWidget;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Faena;
import rebalia.mod.datos.Nodo;

/** Los renglones de lo que hace a cada hora. Sirve para su día de siempre y para los especiales. */
final class Horas {
    private static final String AQUI = "\u0000aqui";
    private static final List<Escoger.Opcion> ACTIVIDADES = List.of(
            new Escoger.Opcion("esperar", "Esperar", "de pie"),
            new Escoger.Opcion("trabajar", "Trabajar", "de pie, en su oficio"),
            new Escoger.Opcion("pasear", "Pasear", "de un lugar a otro"),
            new Escoger.Opcion("sentarse", "Sentarse", "en el escalón más cercano"),
            new Escoger.Opcion("comer", "Comer", "sentado, si hay dónde"),
            new Escoger.Opcion("dormir", "Dormir", "en la cama más cercana"));

    private final Pestana pestana;
    /** La que tiene a la vista sus detalles. */
    private String abierta = "";

    Horas(Pestana pestana) {
        this.pestana = pestana;
    }

    static String unLugar() {
        return Listas.puntos().stream().findFirst().map(Escoger.Opcion::valor).orElse("plaza");
    }

    /** Las opciones para elegir cómo trabaja. */
    static Selector faena(String actual, Pestana pestana, Object... ruta) {
        List<Escoger.Opcion> todas = Listas.con(List.of(new Escoger.Opcion("", "Según su ropa", "")), Arrays.stream(Faena.values())
                .map(una -> new Escoger.Opcion(una.nombre(), una.nombre(), una.haciendo())).toList());
        return Selector.entre("Cómo trabaja", actual, todas, elegida -> pestana.poner(elegida, ruta));
    }

    void llenar(Panel panel, Object... ruta) {
        for (int i = 0; i < pestana.hoja().cuantos(ruta); i++) {
            hora(panel, i, ruta);
        }
        panel.agregar(new Boton("＋ Otra hora", () -> {
            int cuantas = pestana.hoja().cuantos(ruta);
            String antes = cuantas == 0 ? "" : pestana.hoja().enUnaLinea(Pestana.mas(ruta, cuantas - 1, "en"));
            String donde = antes.isEmpty() ? unLugar() : antes;
            pestana.cambiar(hoja -> hoja.agregar("{hora: 12:00, hacer: esperar, en: " + donde + "}", ruta));
        }));
    }

    private void hora(Panel panel, int cual, Object... ruta) {
        Object[] una = Pestana.mas(ruta, cual);
        String clave = List.of(una).toString();
        boolean conDetalles = abierta.equals(clave);
        panel.abrirCaja();
        panel.agregar(campo("6:00", una, "hora").ancho(38).ayuda("Hora del juego, de 0:00 a 23:59"),
                Selector.entre("Qué hace", texto(una, "hacer"), ACTIVIDADES, elegida -> pestana.poner(elegida, Pestana.mas(una, "hacer"))),
                Boton.justo("…", () -> {
                    abierta = conDetalles ? "" : clave;
                    pestana.editor.rearmar();
                }).encendido(conDetalles).ayuda("Lo que lleva en la mano y otros detalles"),
                Boton.justo("×", () -> pestana.cambiar(hoja -> hoja.quitar(una))).ayuda("Quitar esta hora"));
        lugares(panel, una);
        String hace = texto(una, "hacer");
        boolean pasea = hace.equals(Actividad.PASEAR.nombre());
        if (pasea) {
            panel.agregar(new Boton("＋ Otro lugar", () -> pestana.cambiar(hoja -> hoja.agregar(unLugar(), Pestana.mas(una, "en")))));
        }
        if (conDetalles) {
            if (hace.equals(Actividad.TRABAJAR.nombre())) {
                panel.campo("Cómo trabaja", faena(texto(una, "faena"), pestana, Pestana.mas(una, "faena")));
            }
            panel.campo("En la mano", Selector.de("Qué lleva a esta hora", texto(una, "mano"), "Lo de siempre", () -> Listas.con(
                    List.of(new Escoger.Opcion("", "Lo de siempre", ""), new Escoger.Opcion("nada", "Nada", "")), Listas.objetos()), true,
                    elegida -> pestana.poner(elegida, Pestana.mas(una, "mano"))));
            panel.campo("Se lee", campo("comprando pan", una, "se_lee").ayuda("Lo que dice bajo su nombre mientras lo hace"));
            if (pasea) {
                panel.campo("Se queda", campo("10-40", una, "pausa").ayuda("Segundos que se queda en cada lugar"));
                boolean seMoja = pestana.diceQueSi(Pestana.mas(una, "aunque_llueva"));
                panel.campo("Si llueve", siNo("Busca techo", !seMoja, "", una), siNo("Sigue", seMoja, "sí", una));
            }
        }
        panel.cerrarCaja();
    }

    private Boton siNo(String nombre, boolean encendido, String valor, Object... una) {
        return new Boton(nombre, () -> pestana.poner(valor, Pestana.mas(una, "aunque_llueva"))).encendido(encendido);
    }

    private String texto(Object[] una, String campo) {
        return pestana.hoja().texto(Pestana.mas(una, campo));
    }

    private Campo campo(String pista, Object[] una, String campo) {
        return new Campo(texto(una, campo), pista, nuevo -> pestana.escribir(nuevo, Pestana.mas(una, campo)));
    }

    // ---- Lugares ----

    private void lugares(Panel panel, Object... una) {
        List<String> lugares = pestana.hoja().textos(Pestana.mas(una, "en"));
        Nodo nodo = pestana.hoja().nodo(Pestana.mas(una, "en"));
        for (int i = 0; i < Math.max(1, lugares.size()); i++) {
            Object[] suyo = nodo != null && nodo.esLista() ? Pestana.mas(una, "en", i) : Pestana.mas(una, "en");
            AbstractWidget quitar = lugares.size() > 1 ? Boton.justo("×", () -> pestana.cambiar(hoja -> hoja.quitar(suyo))) : null;
            panel.agregar(Stream.of(new Letrero(i == 0 ? "en" : "y", 12, Estilo.TENUE), lugar(i < lugares.size() ? lugares.get(i) : "", suyo),
                    quitar).filter(Objects::nonNull).toArray(AbstractWidget[]::new));
        }
    }

    Selector lugar(String actual, Object... ruta) {
        return Selector.de("En qué lugar", actual, "Escoger un lugar", () -> {
            List<Escoger.Opcion> propios = !pestana.editor.esNpc() ? List.of() : pestana.hoja().claves("lugares").stream()
                    .map(apodo -> new Escoger.Opcion(apodo, apodo, "es " + pestana.hoja().texto("lugares", apodo))).toList();
            return Listas.con(List.of(new Escoger.Opcion(AQUI, "＋ Aquí, donde estoy parado", "")), Listas.con(propios, Listas.puntos()));
        }, true, elegido -> {
            if (elegido.equals(AQUI)) {
                Preguntar.texto("Un lugar nuevo", "Queda donde estás parado, viendo hacia donde ves. Ponle un nombre sin espacios, "
                        + "como «casa_1_mesa».", "", "casa_1_mesa", "Crear", nombre -> {
                            Mostrador.marcarLugar(nombre);
                            pestana.poner(nombre, ruta);
                        });
            } else {
                pestana.poner(elegido, ruta);
            }
        });
    }
}
