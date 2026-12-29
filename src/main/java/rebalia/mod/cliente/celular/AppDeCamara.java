package rebalia.mod.cliente.celular;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.celular.RedDelCelular;
import rebalia.mod.celular.RedDelCelular.Pide;

/** Cámara del celular: apunta a bloques o vecinos y ofrece las acciones que decida el servidor. */
final class AppDeCamara extends PantallaDeApp {
    private static final int BOTON = 18;
    private static final int CAMPO = 18;

    private final Lista<RedDelCelular.Vecino> listaVecinos = new Lista<>(28, this::unVecino);
    private RedDelCelular.Visto visto;
    private RedDelCelular.Opcion pidiendo;
    private String escrito = "";
    private double bajado;
    private int altoContenido;

    @Override
    protected void armar() {
        listaVecinos.poner(x, y + 20, ancho, alto - 24 - BOTON);
        if (pidiendo != null && pidiendo.pide() == Pide.TEXTO.ordinal()) {
            EditBox campo = agregar(new EditBox(letra, x + 10, y + 32, ancho - 20, CAMPO - 4, Component.literal("Texto")));
            campo.setBordered(false);
            campo.setTextColor(Trazos.NEGRO);
            campo.setTextShadow(false);
            campo.setMaxLength(100);
            campo.setValue(escrito);
            // Seleccionado entero: al teclear se cambia el nombre que venía puesto.
            campo.setHighlightPos(0);
            campo.setResponder(texto -> escrito = texto);
            celular.setFocused(campo);
        }
    }

    @Override
    protected void recibir(CustomPacketPayload mensaje) {
        if (mensaje instanceof RedDelCelular.Visto nuevo) {
            visto = nuevo;
            pidiendo = null;
            bajado = 0;
            celular.rehacer();
        } else if (mensaje instanceof RedDelCelular.Vecinos nuevos) {
            listaVecinos.con(nuevos.todos());
        } else if (mensaje instanceof RedDelCelular.Noticia) {
            pidiendo = null;
            celular.rehacer();
        }
    }

    @Override
    protected boolean regresar() {
        if (pidiendo != null) {
            pidiendo = null;
            celular.rehacer();
            return true;
        }
        return false;
    }

    @Override
    protected String titulo() {
        if (pidiendo != null) {
            return pidiendo.etiqueta();
        }
        return visto == null ? "Cámara" : visto.titulo();
    }

    // ---- Dibujo ----

    @Override
    protected void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        if (visto == null) {
            dibujarSinFoto(dibujo, ratonX, ratonY);
            return;
        }
        if (pidiendo != null) {
            dibujarPidiendo(dibujo, ratonX, ratonY);
            return;
        }
        int areaAlto = alto - BOTON - 8;
        recortar(dibujo, x, y, x + ancho, y + areaAlto);
        int cy = y + 4 - (int) bajado;
        for (String linea : visto.renglones()) {
            cy += Trazos.parrafo(dibujo, linea, x + 6, cy, ancho - 12, Trazos.NEGRO) + 3;
        }
        for (String aviso : visto.avisos()) {
            int h = Math.max(16, letra.split(Component.literal(aviso), ancho - 20).size() * Trazos.RENGLON + 6);
            Trazos.redondo(dibujo, x + 5, cy, x + ancho - 5, cy + h, 5, 0xFFFFF3E0);
            dibujo.fill(x + 5, cy + 2, x + 8, cy + h - 2, Trazos.NARANJA);
            Trazos.parrafo(dibujo, aviso, x + 12, cy + 3, ancho - 20, Trazos.NEGRO);
            cy += h + 4;
        }
        cy += 4;
        for (RedDelCelular.Opcion op : visto.opciones()) {
            int color = op.pide() == Pide.CONFIRMAR.ordinal() ? Trazos.NARANJA : Trazos.AZUL;
            boolean hover = ratonY >= y && ratonY < y + areaAlto && Trazos.dentro(ratonX, ratonY, x + 6, cy, ancho - 12, BOTON);
            Trazos.boton(dibujo, x + 6, cy, ancho - 12, BOTON, op.etiqueta(), color, hover);
            cy += BOTON + 4;
        }
        altoContenido = cy - (y + 4 - (int) bajado);
        soltarRecorte(dibujo);

        int by = y + alto - BOTON - 4;
        Trazos.boton(dibujo, x + 6, by, ancho - 12, BOTON, "Otra foto", Trazos.MORADO,
                Trazos.dentro(ratonX, ratonY, x + 6, by, ancho - 12, BOTON));
    }

    private void dibujarSinFoto(GuiGraphics dibujo, int ratonX, int ratonY) {
        Trazos.parrafo(dibujo, "Apunta a una puerta, cama, puesto o vecino y haz clic derecho para tomar la foto.",
                x + 8, y + 18, ancho - 16, Trazos.GRIS);
        int by = y + alto - BOTON - 8;
        Trazos.boton(dibujo, x + 6, by, ancho - 12, BOTON, "Tomar foto", Trazos.MORADO,
                Trazos.dentro(ratonX, ratonY, x + 6, by, ancho - 12, BOTON));
    }

    private void dibujarPidiendo(GuiGraphics dibujo, int ratonX, int ratonY) {
        int tipo = pidiendo.pide();
        int by = y + alto - BOTON - 4;
        if (tipo == Pide.TEXTO.ordinal()) {
            Trazos.parrafo(dibujo, "Escríbelo aquí:", x + 8, y + 12, ancho - 16, Trazos.GRIS);
            Trazos.redondo(dibujo, x + 6, y + 28, x + ancho - 6, y + 28 + CAMPO, 6, Trazos.BLANCO);
            Trazos.boton(dibujo, x + 6, by - BOTON - 4, ancho - 12, BOTON, "Aceptar", Trazos.VERDE,
                    Trazos.dentro(ratonX, ratonY, x + 6, by - BOTON - 4, ancho - 12, BOTON));
        } else if (tipo == Pide.CONFIRMAR.ordinal()) {
            Trazos.parrafo(dibujo, "¿Seguro que quieres hacer esto?", x + 8, y + 14, ancho - 16, Trazos.NEGRO);
            Trazos.parrafo(dibujo, pidiendo.etiqueta(), x + 8, y + 32, ancho - 16, Trazos.GRIS);
            Trazos.boton(dibujo, x + 6, by - BOTON - 4, ancho - 12, BOTON, "Sí, confirmar", Trazos.ROJO,
                    Trazos.dentro(ratonX, ratonY, x + 6, by - BOTON - 4, ancho - 12, BOTON));
        } else if (tipo == Pide.VECINO.ordinal()) {
            dibujo.drawString(letra, "Elige un vecino:", x + 6, y + 6, Trazos.GRIS, false);
            listaVecinos.dibujar(this, dibujo, ratonX, ratonY);
        }
        Trazos.boton(dibujo, x + 6, by, ancho - 12, BOTON, "Cancelar", Trazos.GRIS,
                Trazos.dentro(ratonX, ratonY, x + 6, by, ancho - 12, BOTON));
    }

    private void unVecino(GuiGraphics dibujo, RedDelCelular.Vecino cual, int rx, int ry, int rancho) {
        dibujo.drawString(letra, Trazos.recortar(cual.nombre(), rancho - 12), rx + 6, ry + 5, Trazos.NEGRO, false);
        dibujo.drawString(letra, Trazos.recortar(cual.haciendo(), rancho - 12), rx + 6, ry + 16, Trazos.GRIS, false);
    }

    // ---- Entrada ----

    @Override
    protected boolean clic(double ratonX, double ratonY, int boton) {
        int by = y + alto - BOTON - 4;
        if (visto == null) {
            if (Trazos.dentro(ratonX, ratonY, x + 6, y + alto - BOTON - 8, ancho - 12, BOTON)) {
                Visor.apuntar();
                return true;
            }
            return false;
        }
        if (pidiendo != null) {
            if (Trazos.dentro(ratonX, ratonY, x + 6, by, ancho - 12, BOTON)) {
                pidiendo = null;
                celular.rehacer();
                return true;
            }
            if (pidiendo.pide() == Pide.VECINO.ordinal()) {
                RedDelCelular.Vecino elegido = listaVecinos.en(ratonX, ratonY);
                if (elegido != null) {
                    elegir(pidiendo, elegido.id());
                    return true;
                }
                return false;
            }
            if (Trazos.dentro(ratonX, ratonY, x + 6, by - BOTON - 4, ancho - 12, BOTON)) {
                elegir(pidiendo, pidiendo.pide() == Pide.TEXTO.ordinal() ? escrito.strip() : "");
                return true;
            }
            return false;
        }
        if (Trazos.dentro(ratonX, ratonY, x + 6, by, ancho - 12, BOTON)) {
            Visor.apuntar();
            return true;
        }
        int areaAlto = alto - BOTON - 8;
        if (ratonY < y || ratonY >= y + areaAlto) {
            return false;
        }
        int cy = y + 4 - (int) bajado;
        for (String linea : visto.renglones()) {
            cy += letra.split(Component.literal(linea), ancho - 12).size() * Trazos.RENGLON + 3;
        }
        for (String aviso : visto.avisos()) {
            cy += Math.max(16, letra.split(Component.literal(aviso), ancho - 20).size() * Trazos.RENGLON + 6) + 4;
        }
        cy += 4;
        for (RedDelCelular.Opcion op : visto.opciones()) {
            if (Trazos.dentro(ratonX, ratonY, x + 6, cy, ancho - 12, BOTON)) {
                tocarOpcion(op);
                return true;
            }
            cy += BOTON + 4;
        }
        return false;
    }

    private void tocarOpcion(RedDelCelular.Opcion op) {
        if (op.pide() == Pide.NADA.ordinal()) {
            elegir(op, "");
            return;
        }
        pidiendo = op;
        escrito = op.sugerido();
        if (op.pide() == Pide.VECINO.ordinal()) {
            listaVecinos.con(List.of());
            pedir(RedDelCelular.Aplicacion.VECINOS);
        }
        celular.rehacer();
    }

    private void elegir(RedDelCelular.Opcion op, String dato) {
        mandar(new RedDelCelular.Elegir(visto.foto(), op.numero(), dato));
        pidiendo = null;
        celular.rehacer();
    }

    @Override
    protected boolean tecla(int tecla) {
        if (pidiendo != null && pidiendo.pide() == Pide.TEXTO.ordinal()
                && (tecla == GLFW.GLFW_KEY_ENTER || tecla == GLFW.GLFW_KEY_KP_ENTER)) {
            elegir(pidiendo, escrito.strip());
            return true;
        }
        return false;
    }

    @Override
    protected boolean rueda(double ratonX, double ratonY, double cuanto) {
        if (pidiendo != null && pidiendo.pide() == Pide.VECINO.ordinal()) {
            return listaVecinos.rueda(cuanto);
        }
        int areaAlto = alto - BOTON - 8;
        bajado = Mth.clamp(bajado - cuanto * 18, 0, Math.max(0, altoContenido - areaAlto));
        return true;
    }
}
