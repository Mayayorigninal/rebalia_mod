package rebalia.mod.cliente.celular;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.Items;
import rebalia.mod.celular.RedDelCelular;
import rebalia.mod.cliente.AjustesDelCliente;
import rebalia.mod.social.RedDeFotos;
import rebalia.mod.social.RedDeMensajes;
import rebalia.mod.social.RedSocial;

/** Las aplicaciones del celular, en el orden en que se ven. Filtra las de edición según permiso y modo elegido. */
public final class Aplicaciones {
    private static boolean puedeEditar;

    static final List<App> TODAS = List.of(
            // Estándar (siempre visibles)
            App.conPantalla("social", "Muro", Simbolo.objeto(Items.GOAT_HORN, Trazos.MORADO), AppDeRedSocial::new),
            App.conPantalla("mensajes", "Mensajes", Simbolo.objeto(Items.PAPER, Trazos.VERDE), AppDeMensajes::new),
            App.conPantalla("llamadas", "Llamadas", Simbolo.objeto(Items.BELL, Trazos.AZUL), AppDeLlamadas::new),
            App.conPantalla("banco", "Banco", Simbolo.objeto(Items.GOLD_INGOT, Trazos.AMARILLO), AppDeBanco::new),
            App.conPantalla("fotos", "Cámara", Simbolo.objeto(Items.SPYGLASS, Trazos.MORADO), AppDeFotos::new),
            App.conPantalla("galeria", "Galería", Simbolo.objeto(Items.PAINTING, Trazos.NARANJA), AppDeGaleria::new),
            App.conPantalla("mapa", "Mapa", Simbolo.objeto(Items.FILLED_MAP, Trazos.AZUL), AppDeMapa::new),
            App.queHace("historial", "Historial", Simbolo.objeto(Items.BOOK, Trazos.AZUL), () -> comando("rebalia historial")),
            App.conPantalla("ajustes", "Ajustes", Simbolo.objeto(Items.COMPARATOR, Trazos.GRIS), AppDeAjustes::new),
            // Solo modo edición (y solo si Abrir.edita() == true)
            App.deEdicion("escanear", "Escanear", Simbolo.objeto(Items.SPYGLASS, Trazos.NARANJA), AppDeCamara::new),
            App.deEdicion("caminos", "Caminos", Simbolo.objeto(Items.COMPASS, Trazos.AMARILLO), AppDeCaminos::new),
            App.deEdicion("vecinos", "Vecinos", Simbolo.objeto(Items.PLAYER_HEAD, Trazos.VERDE), AppDeVecinos::new),
            App.deEdicion("casas", "Casas", Simbolo.objeto(Items.RED_BED, Trazos.NARANJA), AppDeCasas::new),
            App.deEdicion("avisos", "Avisos", Simbolo.objeto(Items.BELL, Trazos.ROJO), AppDeAvisos::new),
            App.queHaceEdicion("editor", "Editor", Simbolo.objeto(Items.WRITABLE_BOOK, Trazos.NARANJA), () -> comando("rebalia editar")));

    private Aplicaciones() {
    }

    public static boolean puedeEditar() {
        return puedeEditar;
    }

    public static boolean enEdicion() {
        return puedeEditar && AjustesDelCliente.CELULAR_EDICION.get();
    }

    static List<App> visibles() {
        boolean edicion = enEdicion();
        return TODAS.stream().filter(app -> !app.soloEdicion() || edicion).toList();
    }

    static void comando(String cual) {
        Minecraft.getInstance().player.connection.sendCommand(cual);
    }

    /** Null si no hay ninguna con ese id. */
    static App una(String id) {
        return TODAS.stream().filter(cual -> cual.id().equals(id)).findFirst().orElse(null);
    }

    /** El celular que ya se ve, o uno recién prendido. */
    static VentanaDeCelular mostrar() {
        Minecraft juego = Minecraft.getInstance();
        if (juego.screen instanceof VentanaDeCelular ya) {
            return ya;
        }
        var nueva = new VentanaDeCelular();
        juego.setScreen(nueva);
        return nueva;
    }

    /** Lo que llega del servidor. */
    public static void recibir(CustomPacketPayload mensaje) {
        Minecraft juego = Minecraft.getInstance();
        if (mensaje instanceof RedDeFotos.Trozo trozo) {
            EnvioDeFotos.recibirTrozo(trozo);
            return;
        }
        if (mensaje instanceof RedDeMensajes.Llego llego && !llego.mensaje().mio()) {
            Tonos.sonarMensaje();
        } else if (mensaje instanceof RedSocial.Novedad novedad && !(novedad.esVecino() && AppDeRedSocial.ocultarVecinos)) {
            Tonos.sonarMensaje();
        }
        if (mensaje instanceof RedDelCelular.Abrir abrir) {
            puedeEditar = abrir.edita();
            Visor.dejar();
            VisorDeFoto.dejar();
            mostrar();
        } else if (mensaje instanceof RedDelCelular.Visto && enEdicion() && una("escanear") != null) {
            Visor.dejar();
            VentanaDeCelular celular = mostrar();
            celular.abrir(una("escanear"));
            celular.recibir(mensaje);
        } else if (juego.screen instanceof VentanaDeCelular celular) {
            if (mensaje instanceof RedDelCelular.Rutina && enEdicion() && !celular.muestra("vecinos")) {
                celular.abrir(una("vecinos"));
            }
            celular.recibir(mensaje);
            if (mensaje instanceof RedDeFotos.Respuesta resp && !resp.bien() && !resp.dicho().isEmpty()) {
                celular.recibir(new RedDelCelular.Noticia(resp.dicho(), true));
            }
        } else if (mensaje instanceof RedDelCelular.Trazo trazo && !trazo.dicho().isEmpty() && juego.player != null) {
            juego.player.displayClientMessage(Component.literal(trazo.dicho()), false);
        } else if (mensaje instanceof RedDelCelular.Noticia noticia && juego.player != null) {
            juego.player.displayClientMessage(Component.literal(noticia.texto()), !noticia.esError());
        } else if (mensaje instanceof RedDeFotos.Respuesta resp && !resp.dicho().isEmpty() && juego.player != null) {
            juego.player.displayClientMessage(Component.literal(resp.dicho()), !resp.bien());
        }
    }
}
