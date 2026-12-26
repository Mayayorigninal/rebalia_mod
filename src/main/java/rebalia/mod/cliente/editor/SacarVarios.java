package rebalia.mod.cliente.editor;

import java.util.List;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.Plantilla;

/** Pregunta cuántos NPCs como ese se quieren y qué tanto se parecen. */
final class SacarVarios extends Emergente {
    private static final int ANCHO = 300;
    private static final int ALTO = 166;
    private static final int MAXIMO = 50;

    private final String archivo;
    private final String nombre;
    private int cuantos = 20;
    private Plantilla.Ropa ropa = Plantilla.Ropa.DEL_OFICIO;
    private boolean mezclados;

    /** @param titulo su oficio: «Panadera» no le queda a un hombre, así que entonces todos salen de su género */
    SacarVarios(String archivo, String nombre, String titulo) {
        super("Sacar varios como " + nombre, ANCHO, ALTO);
        this.archivo = archivo;
        this.nombre = nombre;
        this.mezclados = titulo.isEmpty();
    }

    @Override
    void llenar() {
        var filas = new Panel(x + 1, y + 13, ancho - 2, alto - 18 - Estilo.ALTO);
        addRenderableWidget(filas);
        filas.nota("Hacen y dicen lo mismo que " + nombre + ", pero cada quien tiene su nombre, su cara y su cama.");
        filas.campo("Cuántos", new Deslizador(cuantos, 1, MAXIMO, 1, nuevo -> cuantos = (int) Math.round(nuevo)));
        filas.campo("Ropa", ropa("La misma", Plantilla.Ropa.IGUAL), ropa("Del oficio", Plantilla.Ropa.DEL_OFICIO),
                ropa("Cualquiera", Plantilla.Ropa.CUALQUIERA));
        filas.campo("Son", genero("De su género", false), genero("Mezclados", true));
        filas.nota("La cama se busca por su nombre: si duerme en «casa_3_cama_1», a los demás les tocan las que estén libres y "
                + "solo cambien de número, con la mesa de esa misma casa.");
        filas.acomodar();
        int abajo = y + alto - Estilo.ALTO - 5;
        var sacar = Boton.justo("Sacar", () -> {
            onClose();
            Mostrador.sacarVarios(archivo, cuantos, ropa, mezclados);
        }).color(Estilo.DORADO);
        sacar.setPosition(x + ancho - 6 - sacar.getWidth(), abajo);
        addRenderableWidget(sacar);
        var cancelar = Boton.justo("Cancelar", this::onClose);
        cancelar.setPosition(x + 6, abajo);
        addRenderableWidget(cancelar);
    }

    private Boton ropa(String texto, Plantilla.Ropa cual) {
        return new Boton(texto, () -> {
            ropa = cual;
            rebuildWidgets();
        }).encendido(ropa == cual);
    }

    private Boton genero(String texto, boolean cual) {
        return new Boton(texto, () -> {
            mezclados = cual;
            rebuildWidgets();
        }).encendido(mezclados == cual);
    }

    /** Cuenta quiénes salieron, por si alguien prefiere empezar otra vez. */
    static void listos(List<String> nombres, int sinCama) {
        String quienes = nombres.size() > 6 ? String.join(", ", nombres.subList(0, 5)) + " y " + (nombres.size() - 5) + " más"
                : String.join(", ", nombres);
        new Preguntar(nombres.size() == 1 ? "Listo" : "Listos los " + nombres.size(), quienes + "." + (sinCama == 0 ? ""
                : " A " + sinCama + " no les tocó cama libre y duermen donde el original. Marca más camas con un nombre parecido y cámbiales "
                + "el lugar en «Rutina»."))
                .respuesta("Borrarlos", Estilo.ERROR, Mostrador::borrarLosQueSalieron)
                .respuesta("Se quedan", Estilo.DORADO, () -> { }).salida(null).abrir();
    }
}
