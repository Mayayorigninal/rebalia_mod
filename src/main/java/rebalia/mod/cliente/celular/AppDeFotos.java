package rebalia.mod.cliente.celular;

import net.minecraft.client.gui.GuiGraphics;

/** Selector de cámara estándar: trasera o frontal, abrir visor y acceso rápido a la galería local. */
final class AppDeFotos extends PantallaDeApp {
    private static final int BOTON = 20;

    private boolean frontal;
    private int cuantas;

    @Override
    protected void alAbrir() {
        cuantas = FotosLocales.listar().size();
    }

    @Override
    protected void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        int cy = y + 6;
        Trazos.redondo(dibujo, x + 5, cy, x + ancho - 5, cy + 52, 6, Trazos.tarjeta());
        dibujo.drawString(letra, "Lente", x + 10, cy + 6, Trazos.texto(), false);
        int half = (ancho - 24) / 2;
        Trazos.boton(dibujo, x + 10, cy + 20, half, BOTON, "Trasera", frontal ? Trazos.secundario() : Trazos.AZUL,
                Trazos.dentro(ratonX, ratonY, x + 10, cy + 20, half, BOTON));
        Trazos.boton(dibujo, x + 14 + half, cy + 20, half, BOTON, "Frontal", frontal ? Trazos.MORADO : Trazos.secundario(),
                Trazos.dentro(ratonX, ratonY, x + 14 + half, cy + 20, half, BOTON));

        cy += 60;
        Trazos.parrafo(dibujo, frontal
                ? "Selfie en tercera persona frente a ti. Puedes girar la cámara agachándote y haciendo clic derecho."
                : "Vista normal del mundo sin interfaz al disparar.",
                x + 8, cy, ancho - 16, Trazos.secundario());

        int gy = y + alto - BOTON - 6;
        int ay = gy - BOTON - 6;
        Trazos.boton(dibujo, x + 6, ay, ancho - 12, BOTON, "Abrir cámara", Trazos.VERDE,
                Trazos.dentro(ratonX, ratonY, x + 6, ay, ancho - 12, BOTON));
        String txtGal = "Ver galería (" + cuantas + ")";
        Trazos.boton(dibujo, x + 6, gy, ancho - 12, BOTON, txtGal, Trazos.AZUL,
                Trazos.dentro(ratonX, ratonY, x + 6, gy, ancho - 12, BOTON));
    }

    @Override
    protected boolean clic(double ratonX, double ratonY, int boton) {
        int cy = y + 6;
        int half = (ancho - 24) / 2;
        if (Trazos.dentro(ratonX, ratonY, x + 10, cy + 20, half, BOTON)) {
            frontal = false;
            return true;
        }
        if (Trazos.dentro(ratonX, ratonY, x + 14 + half, cy + 20, half, BOTON)) {
            frontal = true;
            return true;
        }
        int gy = y + alto - BOTON - 6;
        int ay = gy - BOTON - 6;
        if (Trazos.dentro(ratonX, ratonY, x + 6, ay, ancho - 12, BOTON)) {
            VisorDeFoto.abrir(frontal);
            return true;
        }
        if (Trazos.dentro(ratonX, ratonY, x + 6, gy, ancho - 12, BOTON)) {
            App gal = Aplicaciones.una("galeria");
            if (gal != null) {
                celular.abrir(gal);
            }
            return true;
        }
        return false;
    }
}
