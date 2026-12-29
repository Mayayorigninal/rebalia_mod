package rebalia.mod.cliente.celular;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Galería local de fotos con cuadrícula de 2 columnas, caché LRU ligera y borrado en 2 toques. */
final class AppDeGaleria extends PantallaDeApp {
    private static final int MAX_CACHE = 12;
    private static final int COLUMNAS = 2;
    private static final int SEP = 4;
    private static final int BOTON = 18;

    private record Textura(ResourceLocation id, DynamicTexture din, int ancho, int alto) {
        void cerrar() {
            Minecraft.getInstance().getTextureManager().release(id);
            din.close();
        }
    }

    private final Map<Path, Textura> cache = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Path, Textura> eldest) {
            if (size() > MAX_CACHE) {
                eldest.getValue().cerrar();
                return true;
            }
            return false;
        }
    };

    private List<Path> fotos = List.of();
    private Path elegida;
    private Textura grande;
    private List<byte[]> cuadrosVideo = List.of();
    private int indiceCuadro;
    private int ticksVideo;
    private boolean confirmarBorrar;
    private double bajado;

    @Override
    protected void alAbrir() {
        recargar();
    }

    private void recargar() {
        fotos = FotosLocales.listar();
        bajado = 0;
    }

    private Textura miniatura(Path archivo) {
        Textura ya = cache.get(archivo);
        if (ya != null) {
            return ya;
        }
        DynamicTexture din = FotosLocales.cargarTextura(archivo, 160);
        if (din == null) {
            return null;
        }
        ResourceLocation id = Minecraft.getInstance().getTextureManager().register("rebalia_foto_mini", din);
        Textura nueva = new Textura(id, din, din.getPixels().getWidth(), din.getPixels().getHeight());
        cache.put(archivo, nueva);
        return nueva;
    }

    private void abrirFoto(Path archivo) {
        cerrarGrande();
        elegida = archivo;
        confirmarBorrar = false;
        cuadrosVideo = List.of();
        indiceCuadro = 0;
        ticksVideo = 0;
        if (FotosLocales.esVideo(archivo)) {
            cuadrosVideo = FotosLocales.leerCuadros(archivo);
            if (!cuadrosVideo.isEmpty()) {
                ponerCuadro(cuadrosVideo.getFirst());
            }
            return;
        }
        DynamicTexture din = FotosLocales.cargarTextura(archivo, 640);
        if (din != null) {
            ResourceLocation id = Minecraft.getInstance().getTextureManager().register("rebalia_foto_grande", din);
            grande = new Textura(id, din, din.getPixels().getWidth(), din.getPixels().getHeight());
        }
    }

    private void ponerCuadro(byte[] jpeg) {
        DynamicTexture din = FotosLocales.cargarCuadro(jpeg, 480);
        if (din != null) {
            cerrarGrande();
            ResourceLocation id = Minecraft.getInstance().getTextureManager().register("rebalia_foto_grande", din);
            grande = new Textura(id, din, din.getPixels().getWidth(), din.getPixels().getHeight());
        }
    }

    @Override
    protected void tick() {
        if (elegida != null && cuadrosVideo.size() > 1 && ++ticksVideo >= Math.max(1, 20 / GrabadorDeVideo.FPS)) {
            ticksVideo = 0;
            indiceCuadro = (indiceCuadro + 1) % cuadrosVideo.size();
            ponerCuadro(cuadrosVideo.get(indiceCuadro));
        }
    }

    private void cerrarGrande() {
        if (grande != null) {
            grande.cerrar();
            grande = null;
        }
    }

    private void liberarTodo() {
        cerrarGrande();
        cuadrosVideo = List.of();
        cache.values().forEach(Textura::cerrar);
        cache.clear();
    }

    @Override
    protected boolean regresar() {
        if (elegida != null) {
            cerrarGrande();
            cuadrosVideo = List.of();
            elegida = null;
            confirmarBorrar = false;
            return true;
        }
        liberarTodo();
        return false;
    }

    @Override
    protected String titulo() {
        return elegida == null ? "Galería" : FotosLocales.fecha(elegida);
    }

    // ---- Dibujo ----

    @Override
    protected void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        if (elegida != null) {
            dibujarGrande(dibujo, ratonX, ratonY);
            return;
        }
        if (fotos.isEmpty()) {
            Trazos.redondo(dibujo, x + 6, y + 12, x + ancho - 6, y + 54, 6, Trazos.tarjeta());
            Trazos.parrafo(dibujo, "Todavía no tienes fotos. Abre la Cámara para tomar una.", x + 12, y + 20, ancho - 24, Trazos.secundario());
            return;
        }
        int celdaW = (ancho - SEP * 3) / COLUMNAS;
        int celdaH = Math.round(celdaW * 0.72f);
        recortar(dibujo, x, y, x + ancho, y + alto);
        for (int i = 0; i < fotos.size(); i++) {
            int col = i % COLUMNAS;
            int fila = i / COLUMNAS;
            int cx = x + SEP + col * (celdaW + SEP);
            int cy = y + SEP + fila * (celdaH + SEP) - (int) bajado;
            if (cy + celdaH < y || cy > y + alto) {
                continue;
            }
            boolean hover = Trazos.dentro(ratonX, ratonY, cx, cy, celdaW, celdaH) && ratonY >= y && ratonY < y + alto;
            dibujo.fill(cx, cy, cx + celdaW, cy + celdaH, hover ? Trazos.AZUL : Trazos.tarjeta());
            Textura tex = miniatura(fotos.get(i));
            if (tex != null) {
                dibujo.flush();
                dibujo.blit(tex.id, cx + 1, cy + 1, celdaW - 2, celdaH - 2, 0, 0, tex.ancho, tex.alto, tex.ancho, tex.alto);
            }
        }
        soltarRecorte(dibujo);
    }

    private void dibujarGrande(GuiGraphics dibujo, int ratonX, int ratonY) {
        int maxW = ancho - 8;
        int maxH = alto - BOTON - 18;
        dibujo.fill(x + 4, y + 4, x + 4 + maxW, y + 4 + maxH, Trazos.tarjeta());
        if (grande != null) {
            float escala = Math.min(maxW / (float) grande.ancho, maxH / (float) grande.alto);
            int dw = Math.max(1, Math.round(grande.ancho * escala));
            int dh = Math.max(1, Math.round(grande.alto * escala));
            int dx = x + 4 + (maxW - dw) / 2;
            int dy = y + 4 + (maxH - dh) / 2;
            dibujo.flush();
            dibujo.blit(grande.id, dx, dy, dw, dh, 0, 0, grande.ancho, grande.alto, grande.ancho, grande.alto);
        }
        int by = y + alto - BOTON - 4;
        String texto = confirmarBorrar ? "¿Seguro? Borrar" : "Borrar";
        Trazos.boton(dibujo, x + 6, by, ancho - 12, BOTON, texto, confirmarBorrar ? Trazos.ROJO : Trazos.secundario(),
                Trazos.dentro(ratonX, ratonY, x + 6, by, ancho - 12, BOTON));
    }

    // ---- Entrada ----

    @Override
    protected boolean clic(double ratonX, double ratonY, int boton) {
        if (elegida != null) {
            int by = y + alto - BOTON - 4;
            if (Trazos.dentro(ratonX, ratonY, x + 6, by, ancho - 12, BOTON)) {
                if (!confirmarBorrar) {
                    confirmarBorrar = true;
                    return true;
                }
                Path aBorrar = elegida;
                cerrarGrande();
                Textura mini = cache.remove(aBorrar);
                if (mini != null) {
                    mini.cerrar();
                }
                FotosLocales.borrar(aBorrar);
                elegida = null;
                confirmarBorrar = false;
                recargar();
                return true;
            }
            confirmarBorrar = false;
            return false;
        }
        int celdaW = (ancho - SEP * 3) / COLUMNAS;
        int celdaH = Math.round(celdaW * 0.72f);
        for (int i = 0; i < fotos.size(); i++) {
            int col = i % COLUMNAS;
            int fila = i / COLUMNAS;
            int cx = x + SEP + col * (celdaW + SEP);
            int cy = y + SEP + fila * (celdaH + SEP) - (int) bajado;
            if (Trazos.dentro(ratonX, ratonY, cx, cy, celdaW, celdaH) && ratonY >= y && ratonY < y + alto) {
                abrirFoto(fotos.get(i));
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean rueda(double ratonX, double ratonY, double cuanto) {
        if (elegida != null) {
            return false;
        }
        int filas = Math.ceilDiv(fotos.size(), COLUMNAS);
        int celdaW = (ancho - SEP * 3) / COLUMNAS;
        int celdaH = Math.round(celdaW * 0.72f);
        int totalAlto = filas * (celdaH + SEP) + SEP;
        bajado = Mth.clamp(bajado - cuanto * 24, 0, Math.max(0, totalAlto - alto));
        return true;
    }
}
