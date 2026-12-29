package rebalia.mod.cliente.celular;

import net.minecraft.client.gui.GuiGraphics;

/** Selector de cámara estándar: trasera/frontal, foto o video 15 s, filtro AR y galería local. */
final class AppDeFotos extends PantallaDeApp {
    private static final int BOTON = 18;

    private boolean frontal;
    private boolean modoVideo;
    private int cuantas;

    @Override
    protected void alAbrir() {
        cuantas = FotosLocales.listar().size();
    }

    @Override
    protected void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        int cy = y + 4;
        int half = (ancho - 24) / 2;

        Trazos.redondo(dibujo, x + 5, cy, x + ancho - 5, cy + 42, 6, Trazos.tarjeta());
        dibujo.drawString(letra, "Lente", x + 10, cy + 5, Trazos.texto(), false);
        Trazos.boton(dibujo, x + 10, cy + 17, half, BOTON, "Trasera", frontal ? Trazos.secundario() : Trazos.AZUL,
                Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, half, BOTON));
        Trazos.boton(dibujo, x + 14 + half, cy + 17, half, BOTON, "Frontal", frontal ? Trazos.MORADO : Trazos.secundario(),
                Trazos.dentro(ratonX, ratonY, x + 14 + half, cy + 17, half, BOTON));
        cy += 48;

        Trazos.redondo(dibujo, x + 5, cy, x + ancho - 5, cy + 42, 6, Trazos.tarjeta());
        dibujo.drawString(letra, "Modo", x + 10, cy + 5, Trazos.texto(), false);
        Trazos.boton(dibujo, x + 10, cy + 17, half, BOTON, "Foto", modoVideo ? Trazos.secundario() : Trazos.AZUL,
                Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, half, BOTON));
        Trazos.boton(dibujo, x + 14 + half, cy + 17, half, BOTON, "Video 15s", modoVideo ? Trazos.ROJO : Trazos.secundario(),
                Trazos.dentro(ratonX, ratonY, x + 14 + half, cy + 17, half, BOTON));
        cy += 48;

        FiltrosCamara.Filtro f = FiltrosCamara.actual();
        Trazos.redondo(dibujo, x + 5, cy, x + ancho - 5, cy + 42, 6, Trazos.tarjeta());
        dibujo.drawString(letra, "Filtro frontal", x + 10, cy + 5, Trazos.texto(), false);
        Trazos.boton(dibujo, x + 10, cy + 17, ancho - 20, BOTON, "Filtro: " + f.nombre,
                f == FiltrosCamara.Filtro.NINGUNO ? Trazos.secundario() : Trazos.NARANJA,
                Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, ancho - 20, BOTON));

        int gy = y + alto - BOTON - 6;
        int ay = gy - BOTON - 6;
        Trazos.boton(dibujo, x + 6, ay, ancho - 12, BOTON, modoVideo ? "Abrir video" : "Abrir cámara",
                modoVideo ? Trazos.ROJO : Trazos.VERDE, Trazos.dentro(ratonX, ratonY, x + 6, ay, ancho - 12, BOTON));
        String txtGal = "Ver galería (" + cuantas + ")";
        Trazos.boton(dibujo, x + 6, gy, ancho - 12, BOTON, txtGal, Trazos.AZUL,
                Trazos.dentro(ratonX, ratonY, x + 6, gy, ancho - 12, BOTON));
    }

    @Override
    protected boolean clic(double ratonX, double ratonY, int boton) {
        int cy = y + 4;
        int half = (ancho - 24) / 2;
        if (Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, half, BOTON)) {
            frontal = false;
            return true;
        }
        if (Trazos.dentro(ratonX, ratonY, x + 14 + half, cy + 17, half, BOTON)) {
            frontal = true;
            return true;
        }
        cy += 48;
        if (Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, half, BOTON)) {
            modoVideo = false;
            return true;
        }
        if (Trazos.dentro(ratonX, ratonY, x + 14 + half, cy + 17, half, BOTON)) {
            modoVideo = true;
            return true;
        }
        cy += 48;
        if (Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, ancho - 20, BOTON)) {
            FiltrosCamara.siguiente();
            return true;
        }
        int gy = y + alto - BOTON - 6;
        int ay = gy - BOTON - 6;
        if (Trazos.dentro(ratonX, ratonY, x + 6, ay, ancho - 12, BOTON)) {
            VisorDeFoto.abrir(frontal, modoVideo);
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
