package rebalia.mod.cliente.celular;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import rebalia.mod.celular.RedDelCelular;

/** Problemas y avisos del pueblo que conviene arreglar, primero los graves. */
final class AppDeAvisos extends PantallaDeApp {
    private static final int BOTON = 18;

    private final Lista<RedDelCelular.Aviso> lista = new Lista<>(38, this::unAviso);
    private List<RedDelCelular.Aviso> todos;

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
    protected void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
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

    private void unAviso(GuiGraphics dibujo, RedDelCelular.Aviso cual, int rx, int ry, int rancho) {
        dibujo.fill(rx, ry, rx + 3, ry + 37, cual.grave() ? Trazos.ROJO : Trazos.NARANJA);
        Trazos.parrafo(dibujo, Trazos.recortar(cual.texto(), (rancho - 14) * 2), rx + 7, ry + 3, rancho - 12, Trazos.NEGRO);
        String pie = cual.donde().isEmpty() ? cual.archivo()
                : cual.archivo().isEmpty() ? cual.donde() : cual.donde() + " · " + cual.archivo();
        if (!pie.isEmpty()) {
            dibujo.drawString(letra, Trazos.recortar(pie, rancho - 12), rx + 7, ry + 26, Trazos.GRIS, false);
        }
    }

    @Override
    protected boolean clic(double ratonX, double ratonY, int boton) {
        int by = y + alto - BOTON - 4;
        if (Trazos.dentro(ratonX, ratonY, x + 6, by, ancho - 12, BOTON)) {
            pedir(RedDelCelular.Aplicacion.AVISOS);
            return true;
        }
        RedDelCelular.Aviso cual = lista.en(ratonX, ratonY);
        if (cual != null && !cual.archivo().isEmpty()) {
            Aplicaciones.comando("rebalia editar");
            return true;
        }
        return false;
    }

    @Override
    protected boolean rueda(double ratonX, double ratonY, double cuanto) {
        return lista.rueda(cuanto);
    }
}
