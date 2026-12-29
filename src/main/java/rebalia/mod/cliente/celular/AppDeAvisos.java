package rebalia.mod.cliente.celular;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import rebalia.mod.celular.RedDelCelular;
import rebalia.mod.editor.RedDelEditor;

/** Problemas y avisos del pueblo que conviene arreglar, primero los graves. */
final class AppDeAvisos extends PantallaDeApp {
    private static final int BOTON = 18;

    private final Lista<RedDelCelular.Aviso> lista = new Lista<>(38, this::unAviso);
    private List<RedDelCelular.Aviso> todos;
    private RedDelCelular.Aviso elegido;

    @Override
    protected void alAbrir() {
        pedir(RedDelCelular.Aplicacion.AVISOS);
    }

    @Override
    protected void armar() {
        lista.poner(x, y, ancho, alto - BOTON - 8);
    }

    @Override
    protected void recibir(CustomPacketPayload mensaje) {
        if (mensaje instanceof RedDelCelular.Avisos nuevos) {
            todos = nuevos.todos();
            lista.con(todos);
        }
    }

    @Override
    protected boolean regresar() {
        boolean estabaEnUno = elegido != null;
        elegido = null;
        return estabaEnUno;
    }

    @Override
    protected void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        if (elegido != null) {
            uno(dibujo, ratonX, ratonY);
            return;
        }
        lista.dibujar(this, dibujo, ratonX, ratonY);
        if (todos != null && todos.isEmpty()) {
            Trazos.redondo(dibujo, x + 6, y + 14, x + ancho - 6, y + 48, 6, Trazos.BLANCO);
            Trazos.circulo(dibujo, x + 16, y + 31, 4, Trazos.VERDE);
            Trazos.parrafo(dibujo, "Todo está en orden. No hay avisos.", x + 26, y + 22, ancho - 36, Trazos.NEGRO);
        }
        int by = y + alto - BOTON - 4;
        Trazos.boton(dibujo, x + 6, by, ancho - 12, BOTON, "Actualizar", Trazos.AZUL,
                Trazos.dentro(ratonX, ratonY, x + 6, by, ancho - 12, BOTON));
    }

    /** Entero, que en la lista casi nunca cabe. */
    private void uno(GuiGraphics dibujo, int ratonX, int ratonY) {
        int cy = y + 6 + Trazos.parrafo(dibujo, elegido.texto(), x + 8, y + 6, ancho - 16, Trazos.NEGRO) + 6;
        dibujo.fill(x, y + 4, x + 3, cy - 4, elegido.grave() ? Trazos.ROJO : Trazos.NARANJA);
        Trazos.parrafo(dibujo, elegido.donde(), x + 8, cy, ancho - 16, Trazos.GRIS);
        if (!elegido.archivo().isEmpty()) {
            int by = y + alto - BOTON - 4;
            Trazos.boton(dibujo, x + 6, by, ancho - 12, BOTON, "Abrir en el editor", Trazos.AZUL,
                    Trazos.dentro(ratonX, ratonY, x + 6, by, ancho - 12, BOTON));
        }
    }

    private void unAviso(GuiGraphics dibujo, RedDelCelular.Aviso cual, int rx, int ry, int rancho) {
        dibujo.fill(rx, ry, rx + 3, ry + 37, cual.grave() ? Trazos.ROJO : Trazos.NARANJA);
        Trazos.dosRenglones(dibujo, cual.texto(), rx + 7, ry + 3, rancho - 12, Trazos.NEGRO);
        String pie = cual.donde().isEmpty() ? cual.archivo()
                : cual.archivo().isEmpty() ? cual.donde() : cual.donde() + " · " + cual.archivo();
        if (!pie.isEmpty()) {
            dibujo.drawString(letra, Trazos.recortar(pie, rancho - 12), rx + 7, ry + 26, Trazos.GRIS, false);
        }
    }

    @Override
    protected boolean clic(double ratonX, double ratonY, int boton) {
        int by = y + alto - BOTON - 4;
        boolean enElBoton = Trazos.dentro(ratonX, ratonY, x + 6, by, ancho - 12, BOTON);
        if (elegido != null) {
            if (enElBoton && !elegido.archivo().isEmpty()) {
                mandar(new RedDelEditor.Pedir(elegido.archivo(), ""));
            }
            return true;
        }
        if (enElBoton) {
            pedir(RedDelCelular.Aplicacion.AVISOS);
            return true;
        }
        elegido = lista.en(ratonX, ratonY);
        return elegido != null;
    }

    @Override
    protected boolean rueda(double ratonX, double ratonY, double cuanto) {
        return lista.rueda(cuanto);
    }
}
