package rebalia.mod.cliente.editor;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Dibujo;
import rebalia.mod.cliente.Partes;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.EscritorDeApariencia;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.Indice;
import rebalia.mod.datos.Nombres;

/** Las apariencias guardadas: una galería para escoger, guardar la de ahora y sacarla como skin de jugador. */
final class Guardadas extends Emergente {
    private static final String CARPETA = "skins_de_npcs";
    private final Consumer<Apariencia> alEscoger;

    private Guardadas(Consumer<Apariencia> alEscoger) {
        super("Apariencias guardadas", 300, 210);
        this.alEscoger = alEscoger;
    }

    static void escoger(Consumer<Apariencia> alEscoger) {
        new Guardadas(alEscoger).abrir();
    }

    @Override
    void llenar() {
        var panel = new Panel(x + 1, y + 16, ancho - 2, alto - 20);
        addRenderableWidget(panel);
        List<Indice.Persona> todas = Mostrador.indice().apariencias();
        if (todas.isEmpty()) {
            panel.nota("Todavía no hay ninguna. Se guardan con «Guardar esta», en la pestaña «Cuerpo» de cualquier NPC.");
        } else {
            panel.agregar(new Galeria<>(panel, Galeria.Encuadre.ENTERO, todas, null, Indice.Persona::apariencia, Indice.Persona::nombre, una -> {
                onClose();
                alEscoger.accept(una.apariencia());
            }));
        }
        panel.acomodar();
    }

    /** Guarda en el servidor cómo se ve ahora, para usarlo en otros. */
    static void guardar(Apariencia actual, String nombre) {
        Preguntar.texto("Guardar apariencia", "Queda en el servidor para usarla en otros NPCs. Cambiarla después no cambia a quienes ya la usan.",
                nombre, "Guardia real", "Guardar", escrito -> {
                    List<String> hay = Mostrador.indice().apariencias().stream().map(Indice.Persona::id).toList();
                    var hoja = new Hoja("");
                    hoja.escribir(escrito, "nombre");
                    EscritorDeApariencia.escribir(hoja, actual, Mostrador.catalogo());
                    Mostrador.guardarNuevo("apariencias/" + Nombres.id(escrito, hay::contains) + ".yml", hoja.texto());
                });
    }

    /** Deja un PNG que cualquier jugador se puede poner, y dice dónde. */
    static void exportar(Apariencia actual, String id) {
        int[] pixeles = Partes.comoSkin(actual);
        if (pixeles == null) {
            new Preguntar("Falta un momento", "Todavía están llegando sus dibujos. Inténtalo otra vez.").salida("Entendido").abrir();
            return;
        }
        Path ruta = Minecraft.getInstance().gameDirectory.toPath().resolve(CARPETA).resolve(id + ".png");
        try {
            Files.createDirectories(ruta.getParent());
            Files.write(ruta, Dibujo.escribir(pixeles));
        } catch (IOException error) {
            LogUtils.getLogger().error("No se pudo escribir {}", ruta, error);
            new Preguntar("No se pudo", "No se pudo escribir " + ruta + ": " + error.getMessage()).salida("Entendido").abrir();
            return;
        }
        new Preguntar("Skin lista", "Quedó en tu carpeta del juego, en " + CARPETA + "/" + id + ".png. Es de brazos "
                + (actual.brazosDelgados() ? "delgados." : "normales."))
                .respuesta("Abrir la carpeta", Estilo.DORADO, () -> Util.getPlatform().openPath(ruta.getParent())).salida("Cerrar").abrir();
    }
}
