package rebalia.mod.cliente.celular;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.social.RedDeFotos;
import rebalia.mod.social.RedSocial;

/** Red social del pueblo: muro, filtros, reacciones, comentarios, publicar y visor de fotos/videos. */
final class AppDeRedSocial extends PantallaDeApp {
    private static final String[] FILTROS = {"Todos", "Jugadores", "Vecinos"};
    private static final int BOTON = VistasDeRedSocial.BOTON;

    static boolean ocultarVecinos;

    private enum Vista { MURO, PUBLICAR, COMENTARIOS, ADJUNTO, FOTOS }

    private Vista vista = Vista.MURO;
    private int filtro = RedSocial.Quienes.TODOS.ordinal();
    private boolean encendida = true;
    private boolean hayMas;
    private final List<RedSocial.Publicacion> muro = new ArrayList<>();
    private final List<RedSocial.Comentario> comentarios = new ArrayList<>();
    private RedSocial.Publicacion actual;
    private String textoPub = "";
    private String textoCom = "";
    private Path fotoElegida;
    private List<Path> fotosLocales = List.of();
    private EnvioDeFotos.Textura cuadroActual;
    private int indiceCuadro;
    private int ticksVideo;
    private double bajado;
    private int altoContenido;

    @Override
    protected void alAbrir() {
        mandar(new RedSocial.PedirMuro(0, filtro));
    }

    @Override
    protected void armar() {
        if (vista == Vista.PUBLICAR) {
            EditBox campo = agregar(new EditBox(letra, x + 10, y + 10, ancho - 20, 44, Component.literal("Qué pasa")));
            campo.setBordered(false);
            campo.setTextColor(Trazos.NEGRO);
            campo.setTextShadow(false);
            campo.setMaxLength(RedDeFotos.LARGO_DEL_TEXTO);
            campo.setValue(textoPub);
            campo.setHint(Component.literal("¿Qué quieres contar?"));
            campo.setResponder(t -> textoPub = t);
        } else if (vista == Vista.COMENTARIOS) {
            EditBox campo = agregar(new EditBox(letra, x + 10, y + alto - 20, ancho - 58, 14, Component.literal("Comentar")));
            campo.setBordered(false);
            campo.setTextColor(Trazos.NEGRO);
            campo.setTextShadow(false);
            campo.setMaxLength(RedSocial.LARGO_DEL_COMENTARIO);
            campo.setValue(textoCom);
            campo.setHint(Component.literal("Escribe un comentario"));
            campo.setResponder(t -> textoCom = t);
        }
    }

    @Override
    protected void tick() {
        if (vista == Vista.ADJUNTO && actual != null && actual.adjunto().hay()) {
            List<byte[]> cuadros = EnvioDeFotos.completo(actual.adjunto().album());
            if (cuadros != null && !cuadros.isEmpty()) {
                int fps = Math.max(1, actual.adjunto().porSegundo());
                if (cuadroActual == null || (cuadros.size() > 1 && ++ticksVideo >= Math.max(1, 20 / fps))) {
                    ticksVideo = 0;
                    indiceCuadro = (cuadroActual == null ? 0 : indiceCuadro + 1) % cuadros.size();
                    cerrarCuadro();
                    cuadroActual = EnvioDeFotos.decodificar(cuadros.get(indiceCuadro), 480, "rebalia_adj");
                }
            }
        }
    }

    @Override
    protected void recibir(CustomPacketPayload mensaje) {
        if (mensaje instanceof RedSocial.Hoja hoja) {
            encendida = hoja.encendida();
            hayMas = hoja.hayMas();
            if (hoja.antesDe() == 0) {
                muro.clear();
                bajado = 0;
            }
            muro.addAll(hoja.publicaciones());
        } else if (mensaje instanceof RedSocial.Cambio cambio) {
            RedSocial.Publicacion nueva = cambio.publicacion();
            for (int i = 0; i < muro.size(); i++) {
                if (muro.get(i).id() == nueva.id()) {
                    muro.set(i, nueva);
                    break;
                }
            }
            if (actual != null && actual.id() == nueva.id()) {
                actual = nueva;
            }
        } else if (mensaje instanceof RedSocial.SeFue fuera) {
            muro.removeIf(p -> p.id() == fuera.publicacion());
            if (actual != null && actual.id() == fuera.publicacion()) {
                actual = null;
                cambiarVista(Vista.MURO);
            }
        } else if (mensaje instanceof RedSocial.Comentarios coms && actual != null && coms.publicacion() == actual.id()) {
            comentarios.clear();
            comentarios.addAll(coms.todos());
        } else if (mensaje instanceof RedDeFotos.Respuesta resp && resp.bien() && vista == Vista.MURO) {
            mandar(new RedSocial.PedirMuro(0, filtro));
        }
    }

    private void cambiarVista(Vista nueva) {
        if (vista == Vista.ADJUNTO && nueva != Vista.ADJUNTO) {
            cerrarCuadro();
        }
        vista = nueva;
        bajado = 0;
        celular.rehacer();
    }

    private void cerrarCuadro() {
        if (cuadroActual != null) {
            cuadroActual.cerrar();
            cuadroActual = null;
        }
    }

    @Override
    protected boolean regresar() {
        if (vista == Vista.FOTOS) {
            cambiarVista(Vista.PUBLICAR);
            return true;
        }
        if (vista != Vista.MURO) {
            cambiarVista(Vista.MURO);
            return true;
        }
        cerrarCuadro();
        return false;
    }

    @Override
    protected String titulo() {
        return switch (vista) {
            case MURO -> "Muro";
            case PUBLICAR -> "Publicar";
            case COMENTARIOS -> "Comentarios";
            case ADJUNTO -> actual != null && actual.adjunto().esVideo() ? "Video" : "Foto";
            case FOTOS -> "Elegir foto";
        };
    }

    // ---- Dibujo ----

    @Override
    protected void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        switch (vista) {
            case MURO -> dibujarMuro(dibujo, ratonX, ratonY);
            case PUBLICAR -> VistasDeRedSocial.dibujarPublicar(dibujo, x, y, ancho, alto, fotoElegida, ratonX, ratonY);
            case COMENTARIOS -> {
                recortar(dibujo, x, y, x + ancho, y + alto - 28);
                altoContenido = VistasDeRedSocial.dibujarComentarios(dibujo, letra, x, y, ancho, alto, comentarios, ocultarVecinos, (int) bajado);
                soltarRecorte(dibujo);
                Trazos.redondo(dibujo, x + 4, y + alto - 22, x + ancho - 48, y + alto - 4, 5, Trazos.BLANCO);
                Trazos.boton(dibujo, x + ancho - 44, y + alto - 22, 40, 18, "Enviar", Trazos.AZUL,
                        Trazos.dentro(ratonX, ratonY, x + ancho - 44, y + alto - 22, 40, 18));
            }
            case ADJUNTO -> VistasDeRedSocial.dibujarAdjunto(dibujo, letra, x, y, ancho, alto, cuadroActual);
            case FOTOS -> VistasDeRedSocial.dibujarSelectorFotos(dibujo, letra, x, y, ancho, fotosLocales, (int) bajado, ratonX, ratonY);
        }
    }

    private int[] anchosFiltros() {
        int[] raw = new int[3];
        int suma = 0;
        for (int i = 0; i < 3; i++) {
            raw[i] = letra.width(FILTROS[i]) + 8;
            suma += raw[i];
        }
        int disponible = ancho - 14;
        int usado = 0;
        int[] res = new int[3];
        for (int i = 0; i < 3; i++) {
            res[i] = i == 2 ? disponible - usado : raw[i] * disponible / suma;
            usado += res[i];
        }
        return res;
    }

    private void dibujarMuro(GuiGraphics dibujo, int ratonX, int ratonY) {
        int[] fw = anchosFiltros();
        int fx = x + 4;
        for (int i = 0; i < 3; i++) {
            VistasDeRedSocial.dibujarPastilla(dibujo, letra, fx, y, fw[i], BOTON - 2, FILTROS[i],
                    filtro == i ? Trazos.AZUL : Trazos.secundario(),
                    Trazos.dentro(ratonX, ratonY, fx, y, fw[i], BOTON - 2));
            fx += fw[i] + 3;
        }
        int half = (ancho - 12) / 2;
        Trazos.boton(dibujo, x + 4, y + 17, half, BOTON - 2, ocultarVecinos ? "Vec: No" : "Vec: Sí",
                ocultarVecinos ? Trazos.secundario() : Trazos.VERDE, Trazos.dentro(ratonX, ratonY, x + 4, y + 17, half, BOTON - 2));
        Trazos.boton(dibujo, x + 8 + half, y + 17, half, BOTON - 2, "+ Publicar", Trazos.MORADO,
                Trazos.dentro(ratonX, ratonY, x + 8 + half, y + 17, half, BOTON - 2));

        int top = y + 34;
        int area = alto - 34;
        if (!encendida) {
            Trazos.parrafo(dibujo, "La red social está apagada en este servidor.", x + 10, top + 14, ancho - 20, Trazos.secundario());
            return;
        }
        recortar(dibujo, x, top, x + ancho, top + area);
        int cy = top + 2 - (int) bajado;
        if (muro.isEmpty()) {
            Trazos.parrafo(dibujo, "Todavía no hay publicaciones.", x + 10, cy + 10, ancho - 20, Trazos.secundario());
        }
        for (RedSocial.Publicacion pub : muro) {
            int h = VistasDeRedSocial.altoDePub(letra, ancho, pub);
            if (cy + h >= top && cy <= top + area) {
                VistasDeRedSocial.dibujarPub(dibujo, letra, x, ancho, pub, cy, h, ocultarVecinos);
            }
            cy += h + 5;
        }
        if (hayMas) {
            Trazos.boton(dibujo, x + 10, cy, ancho - 20, BOTON, "Cargar más", Trazos.AZUL,
                    Trazos.dentro(ratonX, ratonY, x + 10, cy, ancho - 20, BOTON));
            cy += BOTON + 6;
        }
        altoContenido = cy - (top + 2 - (int) bajado);
        soltarRecorte(dibujo);
    }

    // ---- Entrada ----

    @Override
    protected boolean clic(double rx, double ry, int boton) {
        return switch (vista) {
            case MURO -> clicMuro(rx, ry);
            case PUBLICAR -> clicPublicar(rx, ry);
            case COMENTARIOS -> clicComentarios(rx, ry);
            case FOTOS -> clicFotos(rx, ry);
            case ADJUNTO -> false;
        };
    }

    private boolean clicMuro(double rx, double ry) {
        int[] fw = anchosFiltros();
        int fx = x + 4;
        for (int i = 0; i < 3; i++) {
            if (Trazos.dentro(rx, ry, fx, y, fw[i], BOTON - 2)) {
                filtro = i;
                mandar(new RedSocial.PedirMuro(0, filtro));
                return true;
            }
            fx += fw[i] + 3;
        }
        int half = (ancho - 12) / 2;
        if (Trazos.dentro(rx, ry, x + 4, y + 17, half, BOTON - 2)) {
            ocultarVecinos = !ocultarVecinos;
            return true;
        }
        if (Trazos.dentro(rx, ry, x + 8 + half, y + 17, half, BOTON - 2)) {
            fotoElegida = null;
            cambiarVista(Vista.PUBLICAR);
            return true;
        }
        int top = y + 34;
        if (ry < top || ry >= y + alto) {
            return false;
        }
        int cy = top + 2 - (int) bajado;
        for (RedSocial.Publicacion pub : muro) {
            int h = VistasDeRedSocial.altoDePub(letra, ancho, pub);
            if (ry >= cy && ry < cy + h) {
                if (pub.sePuedeBorrar() && Trazos.dentro(rx, ry, x + ancho - 18, cy, 16, 16)) {
                    mandar(new RedSocial.Borrar(pub.id(), 0));
                    return true;
                }
                int mediaY = cy + 17 + (pub.texto().isEmpty() ? 0 : letra.split(Component.literal(pub.texto()), ancho - 20).size() * Trazos.RENGLON + 3);
                if (pub.adjunto().hay() && ry >= mediaY && ry < mediaY + 58) {
                    actual = pub;
                    indiceCuadro = 0;
                    cerrarCuadro();
                    EnvioDeFotos.completo(pub.adjunto().album());
                    cambiarVista(Vista.ADJUNTO);
                    return true;
                }
                int ryReac = cy + h - 34;
                if (ry >= ryReac && ry < ryReac + 14) {
                    int rw = (ancho - 16) / 6;
                    int cual = Math.clamp((int) ((rx - (x + 6)) / rw), 0, 5);
                    mandar(new RedSocial.Reaccionar(pub.id(), pub.cuentas().mia() == cual ? -1 : cual));
                    return true;
                }
                if (ry >= ryReac + 14) {
                    actual = pub;
                    comentarios.clear();
                    mandar(new RedSocial.Comentar(pub.id(), ""));
                    cambiarVista(Vista.COMENTARIOS);
                    return true;
                }
            }
            cy += h + 5;
        }
        if (hayMas && !muro.isEmpty() && Trazos.dentro(rx, ry, x + 10, cy, ancho - 20, BOTON)) {
            mandar(new RedSocial.PedirMuro(muro.getLast().id(), filtro));
            return true;
        }
        return false;
    }

    private boolean clicPublicar(double rx, double ry) {
        if (Trazos.dentro(rx, ry, x + 6, y + 66, ancho - 12, BOTON)) {
            fotosLocales = FotosLocales.listar();
            cambiarVista(Vista.FOTOS);
            return true;
        }
        if (fotoElegida != null && Trazos.dentro(rx, ry, x + 6, y + 86, ancho - 12, BOTON)) {
            fotoElegida = null;
            return true;
        }
        if (Trazos.dentro(rx, ry, x + 6, y + alto - BOTON - 6, ancho - 12, BOTON)) {
            if (fotoElegida != null) {
                EnvioDeFotos.subirFoto(RedDeFotos.PARA_TODOS, textoPub.strip(), fotoElegida);
            } else if (!textoPub.strip().isEmpty()) {
                EnvioDeFotos.subirTexto(RedDeFotos.PARA_TODOS, textoPub.strip());
            }
            textoPub = "";
            fotoElegida = null;
            cambiarVista(Vista.MURO);
            return true;
        }
        return false;
    }

    private boolean clicComentarios(double rx, double ry) {
        if (Trazos.dentro(rx, ry, x + ancho - 44, y + alto - 22, 40, 18) && actual != null && !textoCom.strip().isEmpty()) {
            mandar(new RedSocial.Comentar(actual.id(), textoCom.strip()));
            textoCom = "";
            celular.rehacer();
            return true;
        }
        int cy = y + 4 - (int) bajado;
        for (RedSocial.Comentario c : comentarios) {
            if (ocultarVecinos && c.firma().cara().isPresent()) {
                continue;
            }
            int h = 15 + letra.split(Component.literal(c.texto()), ancho - 20).size() * Trazos.RENGLON + 4;
            if (c.sePuedeBorrar() && Trazos.dentro(rx, ry, x + ancho - 18, cy, 16, 16) && actual != null) {
                mandar(new RedSocial.Borrar(actual.id(), c.id()));
                return true;
            }
            cy += h + 4;
        }
        return false;
    }

    private boolean clicFotos(double rx, double ry) {
        int cy = y + 4 - (int) bajado;
        for (Path f : fotosLocales) {
            if (Trazos.dentro(rx, ry, x, cy, ancho, 22)) {
                fotoElegida = f;
                cambiarVista(Vista.PUBLICAR);
                return true;
            }
            cy += 22;
        }
        return false;
    }

    @Override
    protected boolean tecla(int tecla) {
        if (vista == Vista.COMENTARIOS && actual != null && (tecla == GLFW.GLFW_KEY_ENTER || tecla == GLFW.GLFW_KEY_KP_ENTER)) {
            if (!textoCom.strip().isEmpty()) {
                mandar(new RedSocial.Comentar(actual.id(), textoCom.strip()));
                textoCom = "";
                celular.rehacer();
            }
            return true;
        }
        return false;
    }

    @Override
    protected boolean rueda(double rx, double ry, double cuanto) {
        int area = vista == Vista.MURO ? alto - 34 : alto - 28;
        bajado = Mth.clamp(bajado - cuanto * 22, 0, Math.max(0, altoContenido - area));
        return true;
    }
}
