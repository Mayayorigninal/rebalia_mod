package rebalia.mod.cliente;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.function.Consumer;
import net.minecraft.client.gui.components.AbstractWidget;
import rebalia.mod.charla.RedDeFrases;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.dialogo.Motivo;
import rebalia.mod.dialogo.NotaDeFrase;

/** Lo que se dice de una frase en {@link VentanaDeFrases}: motivos que se marcan con un clic y un renglón para explicarlo. */
final class OpinionDeFrase {
    private static final int RENGLON = Estilo.ALTO + 3;

    private final TreeSet<Integer> motivos;
    private String nota;
    /** Lo que ya está guardado, para no mandarlo dos veces. */
    private RedDeFrases.Trozo guardada;
    private final List<Boton> botones = new ArrayList<>();
    private Campo campo;
    private int ancho;

    OpinionDeFrase(RedDeFrases.Trozo trozo) {
        motivos = new TreeSet<>(trozo.motivos());
        nota = trozo.nota();
        guardada = trozo;
    }

    void seGuardo(RedDeFrases.Trozo trozo) {
        guardada = trozo;
    }

    /** Si hay algo escrito o marcado que todavía no se guarda. */
    boolean cambio() {
        return !nota.strip().equals(guardada.nota()) || !List.copyOf(motivos).equals(guardada.motivos());
    }

    List<Integer> motivos() {
        return List.copyOf(motivos);
    }

    String nota() {
        return nota.strip();
    }

    boolean es(Object enfocado) {
        return campo == enfocado;
    }

    /** Crea sus botones y su campo. Devuelve cuánto miden de alto. */
    int crear(int anchoLibre, Consumer<AbstractWidget> agregar) {
        ancho = anchoLibre;
        botones.clear();
        for (Motivo motivo : Motivo.values()) {
            int cual = motivo.ordinal();
            Boton[] suyo = new Boton[1];
            suyo[0] = Boton.justo(motivo.texto, () -> {
                if (!motivos.remove(cual)) {
                    motivos.add(cual);
                }
                suyo[0].encendido(motivos.contains(cual));
            }).encendido(motivos.contains(cual));
            botones.add(suyo[0]);
            agregar.accept(suyo[0]);
        }
        campo = new Campo(nota, "¿Qué está mal? Explícalo si quieres, aunque dejes la frase igual", texto -> nota = texto).ancho(ancho);
        campo.setMaxLength(NotaDeFrase.LARGO_MAXIMO);
        campo.setValue(nota);
        agregar.accept(campo);
        return colocar(0, 0, 0, 0);
    }

    /** Pone cada cosa en su lugar y esconde lo que no se alcance a ver entero. Devuelve cuánto miden. */
    int colocar(int x, int y, int desde, int hasta) {
        int bx = x;
        int by = y;
        for (Boton boton : botones) {
            if (bx > x && bx + boton.getWidth() > x + ancho) {
                bx = x;
                by += RENGLON;
            }
            poner(boton, bx, by, desde, hasta);
            bx += boton.getWidth() + 3;
        }
        by += RENGLON;
        poner(campo, x, by, desde, hasta);
        return by + RENGLON - y;
    }

    static void poner(AbstractWidget cual, int x, int y, int desde, int hasta) {
        cual.setPosition(x, y);
        cual.visible = y >= desde - 2 && y + Estilo.ALTO <= hasta + 2;
    }
}
