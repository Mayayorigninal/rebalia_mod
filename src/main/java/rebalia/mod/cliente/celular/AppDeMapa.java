package rebalia.mod.cliente.celular;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.fml.ModList;
import org.joml.Matrix4f;
import rebalia.mod.celular.RedDelCelular;

/**
 * Mapa del pueblo con relieve y sombras ({@link TerrenoDelMapa}): en modo estándar solo muestra el terreno y lugares;
 * en edición agrega calles, casas y vecinos. Si Diorama está instalado, ofrece un botón opcional para abrirlo.
 */
final class AppDeMapa extends PantallaDeApp {
    private static final int LADO = 128;
    private static final int BOTON = 16;
    private static final int CADA_CUANTO = 12;
    private static final int SIN_CHUNK = TerrenoDelMapa.SIN_CHUNK;
    private static final boolean HAY_DIORAMA = ModList.get().isLoaded("diorama");

    private static DynamicTexture textura;
    private static ResourceLocation idTextura;

    private RedDelCelular.Mapa mapa = new RedDelCelular.Mapa(List.of(), List.of(), List.of(), List.of());
    private double centroX;
    private double centroZ;
    private int origenX;
    private int origenZ;
    private float zoom = 1.6f;
    private boolean sucia = true;
    private int ticks;

    @Override
    protected void alAbrir() {
        centrarEnJugador();
        pedir(RedDelCelular.Aplicacion.MAPA);
        asegurarTextura();
        actualizarSuelo();
    }

    @Override
    protected void tick() {
        if (++ticks % CADA_CUANTO == 0) {
            if (sucia || Math.abs(centroX - origenX) > 16 || Math.abs(centroZ - origenZ) > 16) {
                actualizarSuelo();
            }
        }
        if (ticks % 40 == 0) {
            pedir(RedDelCelular.Aplicacion.MAPA);
        }
    }

    @Override
    protected void recibir(CustomPacketPayload mensaje) {
        if (mensaje instanceof RedDelCelular.Mapa nuevo) {
            mapa = nuevo;
        }
    }

    private void centrarEnJugador() {
        var jugador = Minecraft.getInstance().player;
        if (jugador != null) {
            centroX = jugador.getX();
            centroZ = jugador.getZ();
            sucia = true;
        }
    }

    private static void asegurarTextura() {
        if (textura == null) {
            textura = new DynamicTexture(LADO, LADO, true);
            idTextura = Minecraft.getInstance().getTextureManager().register("rebalia_celular_mapa", textura);
        }
    }

    private void actualizarSuelo() {
        ClientLevel mundo = Minecraft.getInstance().level;
        if (mundo == null || textura == null) {
            return;
        }
        NativeImage imagen = textura.getPixels();
        if (imagen == null) {
            return;
        }
        origenX = Mth.floor(centroX);
        origenZ = Mth.floor(centroZ);
        TerrenoDelMapa.pintar(mundo, imagen, LADO, origenX, origenZ);
        textura.upload();
        sucia = false;
    }

    // ---- Coordenadas ----

    private int altoMapa() {
        return alto - BOTON - 18;
    }

    private float pantallaX(double wx) {
        return x + ancho / 2f + (float) ((wx - centroX) * zoom);
    }

    private float pantallaY(double wz) {
        return y + altoMapa() / 2f + (float) ((wz - centroZ) * zoom);
    }

    // ---- Dibujo ----

    @Override
    protected void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        int mh = altoMapa();
        recortar(dibujo, x, y, x + ancho, y + mh);
        dibujo.fill(x, y, x + ancho, y + mh, SIN_CHUNK);

        if (idTextura != null) {
            dibujo.flush();
            float tx = pantallaX(origenX - LADO / 2.0);
            float ty = pantallaY(origenZ - LADO / 2.0);
            dibujo.pose().pushPose();
            dibujo.pose().translate(tx, ty, 0);
            dibujo.pose().scale(zoom, zoom, 1);
            dibujo.blit(idTextura, 0, 0, 0, 0, LADO, LADO, LADO, LADO);
            dibujo.pose().popPose();
        }

        if (Aplicaciones.enEdicion()) {
            dibujarCalles(dibujo);
        }
        String bajoRaton = dibujarMarcadores(dibujo, ratonX, ratonY, mh);
        soltarRecorte(dibujo);

        String pie = bajoRaton != null ? bajoRaton : "Arrastra · Rueda: zoom";
        dibujo.drawString(letra, Trazos.recortar(pie, ancho - 10), x + 5, y + mh + 4, Trazos.secundario(), false);

        int by = y + alto - BOTON - 2;
        if (HAY_DIORAMA) {
            int w3 = (ancho - 20) / 3;
            Trazos.boton(dibujo, x + 6, by, w3, BOTON, "Centrar", Trazos.AZUL,
                    Trazos.dentro(ratonX, ratonY, x + 6, by, w3, BOTON));
            Trazos.boton(dibujo, x + 10 + w3, by, w3, BOTON, "Relieve", Trazos.VERDE,
                    Trazos.dentro(ratonX, ratonY, x + 10 + w3, by, w3, BOTON));
            Trazos.boton(dibujo, x + 14 + w3 * 2, by, w3, BOTON, "Diorama", Trazos.MORADO,
                    Trazos.dentro(ratonX, ratonY, x + 14 + w3 * 2, by, w3, BOTON));
        } else {
            int mitadW = (ancho - 16) / 2;
            Trazos.boton(dibujo, x + 6, by, mitadW, BOTON, "Centrar", Trazos.AZUL,
                    Trazos.dentro(ratonX, ratonY, x + 6, by, mitadW, BOTON));
            Trazos.boton(dibujo, x + 10 + mitadW, by, mitadW, BOTON, "Actualizar", Trazos.VERDE,
                    Trazos.dentro(ratonX, ratonY, x + 10 + mitadW, by, mitadW, BOTON));
        }
    }

    private void dibujarCalles(GuiGraphics dibujo) {
        if (mapa.calles().isEmpty()) {
            return;
        }
        Matrix4f mat = dibujo.pose().last().pose();
        VertexConsumer buf = dibujo.bufferSource().getBuffer(RenderType.gui());
        for (RedDelCelular.Tramo tramo : mapa.calles()) {
            float x1 = pantallaX(tramo.x1() + 0.5);
            float y1 = pantallaY(tramo.z1() + 0.5);
            float x2 = pantallaX(tramo.x2() + 0.5);
            float y2 = pantallaY(tramo.z2() + 0.5);
            float dx = x2 - x1;
            float dy = y2 - y1;
            float len = (float) Math.hypot(dx, dy);
            if (len < 0.5f) {
                continue;
            }
            float grueso = Math.max(1.5f, (tramo.ancho() > 0 ? tramo.ancho() : 2) * zoom * 0.4f);
            float nx = -dy / len * grueso;
            float ny = dx / len * grueso;
            // En el mismo sentido que un rectángulo del juego: al revés no se dibuja.
            buf.addVertex(mat, x1 - nx, y1 - ny, 0).setColor(0xFFE6D4B3);
            buf.addVertex(mat, x1 + nx, y1 + ny, 0).setColor(0xFFE6D4B3);
            buf.addVertex(mat, x2 + nx, y2 + ny, 0).setColor(0xFFE6D4B3);
            buf.addVertex(mat, x2 - nx, y2 - ny, 0).setColor(0xFFE6D4B3);
        }
    }

    private String dibujarMarcadores(GuiGraphics dibujo, int ratonX, int ratonY, int mh) {
        String bajo = null;
        boolean enMapa = Trazos.dentro(ratonX, ratonY, x, y, ancho, mh);

        boolean edicion = Aplicaciones.enEdicion();
        for (RedDelCelular.EnElMapa casa : edicion ? mapa.casas() : List.<RedDelCelular.EnElMapa>of()) {
            int cx1 = Math.round(pantallaX(Math.min(casa.x1(), casa.x2())));
            int cy1 = Math.round(pantallaY(Math.min(casa.z1(), casa.z2())));
            int cx2 = Math.max(cx1 + 4, Math.round(pantallaX(Math.max(casa.x1(), casa.x2()) + 1)));
            int cy2 = Math.max(cy1 + 4, Math.round(pantallaY(Math.max(casa.z1(), casa.z2()) + 1)));
            dibujo.fill(cx1, cy1, cx2, cy2, 0x66FF9500);
            dibujo.fill(cx1, cy1, cx2, cy1 + 1, Trazos.NARANJA);
            dibujo.fill(cx1, cy2 - 1, cx2, cy2, Trazos.NARANJA);
            dibujo.fill(cx1, cy1, cx1 + 1, cy2, Trazos.NARANJA);
            dibujo.fill(cx2 - 1, cy1, cx2, cy2, Trazos.NARANJA);
            if (enMapa && ratonX >= cx1 && ratonX <= cx2 && ratonY >= cy1 && ratonY <= cy2) {
                bajo = "Casa: " + casa.nombre();
            }
        }

        for (RedDelCelular.EnElMapa lugar : mapa.lugares()) {
            int lx = Math.round(pantallaX(lugar.x1() + 0.5));
            int ly = Math.round(pantallaY(lugar.z1() + 0.5));
            dibujo.fill(lx - 2, ly - 2, lx + 3, ly + 3, Trazos.MORADO);
            if (enMapa && Math.abs(ratonX - lx) <= 4 && Math.abs(ratonY - ly) <= 4) {
                bajo = lugar.nombre();
            }
        }

        for (RedDelCelular.EnElMapa vecino : edicion ? mapa.vecinos() : List.<RedDelCelular.EnElMapa>of()) {
            int vx = Math.round(pantallaX(vecino.x1() + 0.5));
            int vy = Math.round(pantallaY(vecino.z1() + 0.5));
            dibujo.fill(vx - 3, vy - 3, vx + 3, vy + 3, Trazos.BLANCO);
            dibujo.fill(vx - 2, vy - 2, vx + 2, vy + 2, Trazos.VERDE);
            if (enMapa && Math.abs(ratonX - vx) <= 4 && Math.abs(ratonY - vy) <= 4) {
                bajo = vecino.nombre();
            }
        }

        var jugador = Minecraft.getInstance().player;
        if (jugador != null) {
            int jx = Math.round(pantallaX(jugador.getX()));
            int jy = Math.round(pantallaY(jugador.getZ()));
            dibujo.fill(jx - 3, jy - 3, jx + 3, jy + 3, Trazos.BLANCO);
            dibujo.fill(jx - 2, jy - 2, jx + 2, jy + 2, Trazos.AZUL);
        }
        return bajo;
    }

    // ---- Entrada ----

    @Override
    protected boolean clic(double ratonX, double ratonY, int boton) {
        int by = y + alto - BOTON - 2;
        if (HAY_DIORAMA) {
            int w3 = (ancho - 20) / 3;
            if (Trazos.dentro(ratonX, ratonY, x + 6, by, w3, BOTON)) {
                centrarEnJugador();
                actualizarSuelo();
                return true;
            }
            if (Trazos.dentro(ratonX, ratonY, x + 10 + w3, by, w3, BOTON)) {
                pedir(RedDelCelular.Aplicacion.MAPA);
                actualizarSuelo();
                return true;
            }
            if (Trazos.dentro(ratonX, ratonY, x + 14 + w3 * 2, by, w3, BOTON)) {
                abrirDiorama();
                return true;
            }
            return false;
        }
        int mitadW = (ancho - 16) / 2;
        if (Trazos.dentro(ratonX, ratonY, x + 6, by, mitadW, BOTON)) {
            centrarEnJugador();
            actualizarSuelo();
            return true;
        }
        if (Trazos.dentro(ratonX, ratonY, x + 10 + mitadW, by, mitadW, BOTON)) {
            pedir(RedDelCelular.Aplicacion.MAPA);
            actualizarSuelo();
            return true;
        }
        return false;
    }

    /** Abre la pantalla de Diorama vía reflexión segura si el mod opcional está instalado. */
    private static void abrirDiorama() {
        String[] candidatas = {
                "com.diorama.client.gui.DioramaMapScreen",
                "diorama.client.MapScreen"
        };
        for (String nombre : candidatas) {
            try {
                Class<?> clase = Class.forName(nombre);
                if (Screen.class.isAssignableFrom(clase)) {
                    Screen pantalla = (Screen) clase.getDeclaredConstructor().newInstance();
                    Minecraft.getInstance().setScreen(pantalla);
                    return;
                }
            } catch (ReflectiveOperationException ignored) {
                // Seguimos intentando otra clase conocida o nos quedamos en el mapa propio.
            }
        }
    }

    @Override
    protected boolean arrastrar(double ratonX, double ratonY, double cuantoX, double cuantoY) {
        if (!Trazos.dentro(ratonX, ratonY, x, y, ancho, altoMapa())) {
            return false;
        }
        centroX -= cuantoX / zoom;
        centroZ -= cuantoY / zoom;
        sucia = true;
        return true;
    }

    @Override
    protected boolean rueda(double ratonX, double ratonY, double cuanto) {
        zoom = Mth.clamp(zoom * (cuanto > 0 ? 1.2f : 1 / 1.2f), 0.6f, 4.0f);
        return true;
    }
}
