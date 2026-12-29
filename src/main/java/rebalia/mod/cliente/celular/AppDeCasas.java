package rebalia.mod.cliente.celular;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Mth;
import rebalia.mod.celular.RedDelCelular;

/** Casas registradas, cuántas camas tienen y quiénes viven o trabajan ahí. */
final class AppDeCasas extends PantallaDeApp {
    private static final int BUSCAR = 16;

    private final Lista<RedDelCelular.UnaCasa> lista = new Lista<>(30, this::unaCasa);
    private List<RedDelCelular.UnaCasa> todas;
    private String buscando = "";
    private RedDelCelular.UnaCasa elegida;
    private double bajado;
    private int altoDetalle;

    @Override
    protected void alAbrir() {
        pedir(RedDelCelular.Aplicacion.CASAS);
    }

    @Override
    protected void armar() {
        lista.poner(x, y + BUSCAR + 2, ancho, alto - BUSCAR - 2);
        if (elegida == null) {
            EditBox campo = agregar(new EditBox(letra, x + 10, y + 4, ancho - 20, BUSCAR - 4, Component.literal("Buscar")));
            campo.setBordered(false);
            campo.setTextColor(Trazos.NEGRO);
            campo.setTextShadow(false);
            campo.setValue(buscando);
            campo.setHint(Component.literal("Buscar"));
            campo.setResponder(texto -> {
                buscando = texto;
                filtrar();
            });
        }
    }

    @Override
    protected void recibir(CustomPacketPayload mensaje) {
        if (mensaje instanceof RedDelCelular.Casas nuevas) {
            todas = nuevas.todas();
            filtrar();
        }
    }

    private void filtrar() {
        String que = buscando.toLowerCase(Locale.ROOT).strip();
        lista.con(todas == null ? List.of() : todas.stream().filter(una -> una.nombre().toLowerCase(Locale.ROOT).contains(que)
                || una.id().toLowerCase(Locale.ROOT).contains(que)).toList());
    }

    @Override
    protected boolean regresar() {
        if (elegida == null) {
            return false;
        }
        elegida = null;
        bajado = 0;
        celular.rehacer();
        return true;
    }

    @Override
    protected String titulo() {
        return elegida == null ? "Casas" : elegida.nombre();
    }

    // ---- Dibujo ----

    @Override
    protected void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        if (elegida != null) {
            dibujarDetalle(dibujo);
            return;
        }
        Trazos.redondo(dibujo, x + 5, y, x + ancho - 5, y + BUSCAR, 6, Trazos.SENALADO);
        lista.dibujar(this, dibujo, ratonX, ratonY);
        if (todas != null && todas.isEmpty()) {
            Trazos.parrafo(dibujo, "Todavía no hay casas. Usa la cámara frente a una puerta.", x + 8, y + 30, ancho - 16, Trazos.GRIS);
        }
    }

    private void unaCasa(GuiGraphics dibujo, RedDelCelular.UnaCasa cual, int rx, int ry, int rancho) {
        String lejos = cual.aCuanto() < 0 ? "otro mundo" : cual.aCuanto() + " m";
        int mide = letra.width(lejos);
        dibujo.drawString(letra, lejos, rx + rancho - mide - 6, ry + 5, Trazos.GRIS, false);
        dibujo.drawString(letra, Trazos.recortar(cual.nombre(), rancho - mide - 18), rx + 6, ry + 5, Trazos.NEGRO, false);
        String cupo = cual.viven().size() + "/" + cual.camas() + (cual.camas() == 1 ? " cama" : " camas")
                + (cual.trabajan().isEmpty() ? "" : " · " + cual.trabajan().size() + " trab.");
        dibujo.drawString(letra, Trazos.recortar(cupo, rancho - 14), rx + 6, ry + 17, Trazos.GRIS, false);
    }

    private void dibujarDetalle(GuiGraphics dibujo) {
        recortar(dibujo, x, y, x + ancho, y + alto);
        int cy = y + 4 - (int) bajado;
        String lejos = elegida.aCuanto() < 0 ? "otro mundo" : "a " + elegida.aCuanto() + " m";
        dibujo.drawString(letra, Trazos.recortar(elegida.id() + " · " + lejos, ancho - 12), x + 6, cy, Trazos.GRIS, false);
        cy += 14;
        dibujo.drawString(letra, "Camas: " + elegida.viven().size() + " ocupadas de " + elegida.camas(), x + 6, cy, Trazos.NEGRO, false);
        cy += 16;

        dibujo.drawString(letra, "Viven aquí", x + 6, cy, Trazos.AZUL, false);
        cy += 12;
        if (elegida.viven().isEmpty()) {
            dibujo.drawString(letra, "Nadie todavía", x + 10, cy, Trazos.GRIS, false);
            cy += 12;
        } else {
            for (String quien : elegida.viven()) {
                dibujo.drawString(letra, Trazos.recortar("· " + quien, ancho - 16), x + 10, cy, Trazos.NEGRO, false);
                cy += 11;
            }
        }
        cy += 6;
        dibujo.drawString(letra, "Trabajan aquí", x + 6, cy, Trazos.NARANJA, false);
        cy += 12;
        if (elegida.trabajan().isEmpty()) {
            dibujo.drawString(letra, "Nadie todavía", x + 10, cy, Trazos.GRIS, false);
            cy += 12;
        } else {
            for (String quien : elegida.trabajan()) {
                dibujo.drawString(letra, Trazos.recortar("· " + quien, ancho - 16), x + 10, cy, Trazos.NEGRO, false);
                cy += 11;
            }
        }
        altoDetalle = cy - (y + 4 - (int) bajado);
        soltarRecorte(dibujo);
    }

    // ---- Entrada ----

    @Override
    protected boolean clic(double ratonX, double ratonY, int boton) {
        if (elegida == null) {
            RedDelCelular.UnaCasa cual = lista.en(ratonX, ratonY);
            if (cual != null) {
                elegida = cual;
                bajado = 0;
                celular.rehacer();
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean rueda(double ratonX, double ratonY, double cuanto) {
        if (elegida == null) {
            return lista.rueda(cuanto);
        }
        bajado = Mth.clamp(bajado - cuanto * 16, 0, Math.max(0, altoDetalle - alto));
        return true;
    }
}
