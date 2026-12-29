package rebalia.mod.cliente.celular;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.Items;
import rebalia.mod.celular.RedDelCelular;

/** Las aplicaciones del celular, en el orden en que se ven. Para agregar una se escribe su pantalla y se pone aquí. */
public final class Aplicaciones {
    static final List<App> TODAS = List.of(
            App.conPantalla("camara", "Cámara", Simbolo.objeto(Items.SPYGLASS, Trazos.MORADO), AppDeCamara::new),
            App.conPantalla("mapa", "Mapa", Simbolo.objeto(Items.FILLED_MAP, Trazos.AZUL), AppDeMapa::new),
            App.conPantalla("caminos", "Caminos", Simbolo.objeto(Items.COMPASS, Trazos.AMARILLO), AppDeCaminos::new),
            App.conPantalla("vecinos", "Vecinos", Simbolo.objeto(Items.PLAYER_HEAD, Trazos.VERDE), AppDeVecinos::new),
            App.conPantalla("casas", "Casas", Simbolo.objeto(Items.RED_BED, Trazos.NARANJA), AppDeCasas::new),
            App.conPantalla("avisos", "Avisos", Simbolo.objeto(Items.BELL, Trazos.ROJO), AppDeAvisos::new),
            App.queHace("editor", "Editor", Simbolo.objeto(Items.WRITABLE_BOOK, Trazos.NARANJA), () -> comando("rebalia editar")),
            App.queHace("historial", "Historial", Simbolo.objeto(Items.BOOK, Trazos.AZUL), () -> comando("rebalia historial")));

    private Aplicaciones() {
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
        if (mensaje instanceof RedDelCelular.Abrir) {
            Visor.dejar();
            mostrar();
        } else if (mensaje instanceof RedDelCelular.Visto && una("camara") != null) {
            Visor.dejar();
            VentanaDeCelular celular = mostrar();
            celular.abrir(una("camara"));
            celular.recibir(mensaje);
        } else if (juego.screen instanceof VentanaDeCelular celular) {
            if (mensaje instanceof RedDelCelular.Rutina && !celular.muestra("vecinos")) {
                // Se pidió desde una foto.
                celular.abrir(una("vecinos"));
            }
            celular.recibir(mensaje);
        } else if (mensaje instanceof RedDelCelular.Trazo trazo && !trazo.dicho().isEmpty() && juego.player != null) {
            // Al empezar a grabar el celular ya se quitó de en medio. Va al chat, porque abajo ya dice que está grabando.
            juego.player.displayClientMessage(Component.literal(trazo.dicho()), false);
        } else if (mensaje instanceof RedDelCelular.Noticia noticia && juego.player != null) {
            juego.player.displayClientMessage(Component.literal(noticia.texto()), !noticia.esError());
        }
    }
}
