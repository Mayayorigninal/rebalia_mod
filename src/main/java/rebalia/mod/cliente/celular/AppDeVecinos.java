package rebalia.mod.cliente.celular;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import rebalia.mod.celular.RedDelCelular;
import rebalia.mod.celular.RedDelCelular.ConVecino;

/** Todos los vecinos, qué están haciendo y su día. Desde aquí se les edita y se llega con ellos. */
final class AppDeVecinos extends PantallaDeApp {
    private static final int CADA_CUANTO = 40;
    private static final int BUSCAR = 16;
    private static final int BOTON = 18;

    private final Lista<RedDelCelular.Vecino> lista = new Lista<>(30, this::unVecino);
    private final Lista<RedDelCelular.Rato> dia = new Lista<>(26, this::unRato);
    private List<RedDelCelular.Vecino> todos;
    private String buscando = "";
    private RedDelCelular.Vecino elegido;
    /** De quién se quiere ver el día, si se llegó aquí desde una foto y la lista aún no llega. */
    private String pendiente;
    private int ticks;

    @Override
    protected void alAbrir() {
        pedir(RedDelCelular.Aplicacion.VECINOS);
    }

    @Override
    protected void armar() {
        lista.poner(x, y + BUSCAR + 2, ancho, alto - BUSCAR - 2);
        dia.poner(x, y + 58, ancho, alto - 58 - 2 * BOTON - 10);
        if (elegido == null) {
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
    protected void tick() {
        if (elegido == null && ++ticks % CADA_CUANTO == 0) {
            pedir(RedDelCelular.Aplicacion.VECINOS);
        }
    }

    @Override
    protected void recibir(CustomPacketPayload mensaje) {
        if (mensaje instanceof RedDelCelular.Vecinos nuevos) {
            todos = nuevos.todos();
            filtrar();
            String quien = pendiente;
            pendiente = null;
            todos.stream().filter(uno -> uno.id().equals(quien)).findFirst().ifPresent(this::elegir);
        } else if (mensaje instanceof RedDelCelular.Rutina rutina && todos == null) {
            pendiente = rutina.npc();
        } else if (mensaje instanceof RedDelCelular.Rutina rutina && elegido != null && rutina.npc().equals(elegido.id())) {
            dia.con(rutina.ratos());
        }
    }

    private void filtrar() {
        String que = buscando.toLowerCase(Locale.ROOT).strip();
        lista.con(todos == null ? List.of() : todos.stream().filter(uno -> uno.nombre().toLowerCase(Locale.ROOT).contains(que)
                || uno.haciendo().toLowerCase(Locale.ROOT).contains(que)).toList());
    }

    private void elegir(RedDelCelular.Vecino cual) {
        elegido = cual;
        dia.con(List.of());
        if (cual != null) {
            hacer(ConVecino.RUTINA);
        }
        celular.rehacer();
    }

    private void hacer(ConVecino que) {
        mandar(new RedDelCelular.HacerCon(elegido.id(), que.ordinal()));
    }

    @Override
    protected boolean regresar() {
        if (elegido == null) {
            return false;
        }
        elegir(null);
        return true;
    }

    @Override
    protected String titulo() {
        return elegido == null ? "Vecinos" : elegido.nombre();
    }

    // ---- Dibujo ----

    @Override
    protected void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        if (elegido != null) {
            suDia(dibujo, ratonX, ratonY);
            return;
        }
        Trazos.redondo(dibujo, x + 5, y, x + ancho - 5, y + BUSCAR, 6, Trazos.SENALADO);
        lista.dibujar(this, dibujo, ratonX, ratonY);
        if (todos != null && todos.isEmpty()) {
            Trazos.parrafo(dibujo, "Todavía no hay vecinos. Se crean en el Editor", x + 8, y + 30, ancho - 16, Trazos.GRIS);
        }
    }

    private void unVecino(GuiGraphics dibujo, RedDelCelular.Vecino cual, int x, int y, int ancho) {
        String lejos = cual.aCuanto() < 0 ? "otro mundo" : cual.aCuanto() + " m";
        int mide = letra.width(lejos);
        dibujo.drawString(letra, lejos, x + ancho - mide - 6, y + 5, Trazos.GRIS, false);
        dibujo.drawString(letra, Trazos.recortar(cual.nombre(), ancho - mide - 18), x + 6, y + 5, Trazos.NEGRO, false);
        dibujo.drawString(letra, Trazos.recortar(cual.haciendo(), ancho - 14), x + 6, y + 17, Trazos.GRIS, false);
    }

    private void unRato(GuiGraphics dibujo, RedDelCelular.Rato cual, int x, int y, int ancho) {
        if (cual.ahora()) {
            dibujo.fill(x, y, x + 3, y + 25, Trazos.VERDE);
        }
        dibujo.drawString(letra, cual.hora(), x + 6, y + 4, Trazos.AZUL, false);
        dibujo.drawString(letra, Trazos.recortar(cual.que(), ancho - 44), x + 40, y + 4, Trazos.NEGRO, false);
        dibujo.drawString(letra, Trazos.recortar(cual.donde(), ancho - 44), x + 40, y + 14, Trazos.GRIS, false);
    }

    private void suDia(GuiGraphics dibujo, int ratonX, int ratonY) {
        dibujo.drawString(letra, Trazos.recortar(elegido.haciendo(), ancho - 12), x + 6, y + 2, Trazos.GRIS, false);
        dibujo.drawString(letra, Trazos.recortar(elegido.vive().isEmpty() ? "Sin casa" : "Vive en " + elegido.vive(), ancho - 12), x + 6, y + 16, Trazos.NEGRO, false);
        dibujo.drawString(letra, Trazos.recortar(elegido.trabaja().isEmpty() ? "Sin lugar de trabajo" : "Trabaja en " + elegido.trabaja(), ancho - 12),
                x + 6, y + 28, Trazos.NEGRO, false);
        dibujo.drawString(letra, "Hoy", x + 6, y + 46, Trazos.GRIS, false);
        dia.dibujar(this, dibujo, ratonX, ratonY);
        for (int i = 0; i < 2; i++) {
            Trazos.boton(dibujo, x + 6, yDelBoton(i), ancho - 12, BOTON, i == 0 ? "Editar" : "Ir con " + elegido.nombre(), i == 0 ? Trazos.AZUL : Trazos.VERDE,
                    enBoton(i, ratonX, ratonY));
        }
    }

    private int yDelBoton(int cual) {
        return y + alto - (2 - cual) * (BOTON + 4);
    }

    private boolean enBoton(int cual, double ratonX, double ratonY) {
        return Trazos.dentro(ratonX, ratonY, x + 6, yDelBoton(cual), ancho - 12, BOTON);
    }

    // ---- Ratón ----

    @Override
    protected boolean clic(double ratonX, double ratonY, int boton) {
        if (elegido == null) {
            RedDelCelular.Vecino cual = lista.en(ratonX, ratonY);
            if (cual != null) {
                elegir(cual);
            }
            return cual != null;
        }
        if (enBoton(0, ratonX, ratonY)) {
            hacer(ConVecino.EDITAR);
        } else if (enBoton(1, ratonX, ratonY)) {
            hacer(ConVecino.IR);
            celular.onClose();
        }
        return true;
    }

    @Override
    protected boolean rueda(double ratonX, double ratonY, double cuanto) {
        return (elegido == null ? lista : dia).rueda(cuanto);
    }
}
