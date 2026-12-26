package rebalia.mod.cliente.editor;

import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import rebalia.mod.datos.Guardador;
import rebalia.mod.datos.Indice;
import rebalia.mod.editor.RedDelEditor;

/** Recibe lo que el servidor manda al editor y lo pasa a la ventana que toca. */
public final class Mostrador {
    private static Indice indice = Indice.VACIO;

    private Mostrador() {
    }

    /** Lo que hay en la carpeta del servidor, según lo último que dijo. */
    static Indice indice() {
        return indice;
    }

    public static void recibir(CustomPacketPayload mensaje) {
        PantallaDelEditor abierta = abierta();
        switch (mensaje) {
            case RedDelEditor.Catalogo catalogo -> {
                indice = catalogo.indice();
                if (abierta != null) {
                    abierta.alCambiarElIndice();
                } else if (catalogo.abrir()) {
                    Minecraft.getInstance().setScreen(new ListaDeNpcs());
                }
            }
            case RedDelEditor.Archivo archivo -> abrir(archivo, abierta);
            case RedDelEditor.Respuesta respuesta -> {
                Editor editor = editorDe(respuesta.archivo(), abierta);
                if (editor != null) {
                    editor.alResponder(Guardador.Fin.values()[respuesta.fin()], respuesta.huella(), respuesta.problemas());
                }
            }
            case RedDelEditor.Noticia noticia -> {
                if (abierta != null) {
                    abierta.avisar(noticia.texto(), noticia.esError());
                    if (abierta instanceof Editor editor) {
                        editor.dejarDeEsperar();
                    }
                } else if (Minecraft.getInstance().player != null) {
                    Minecraft.getInstance().player.displayClientMessage(Component.literal(noticia.texto()), false);
                }
            }
            default -> { }
        }
    }

    private static void abrir(RedDelEditor.Archivo archivo, PantallaDelEditor abierta) {
        Editor editor = editorDe(archivo.archivo(), abierta);
        if (editor != null) {
            editor.alLlegar(archivo);
            return;
        }
        var documento = new Documento(archivo.archivo(), archivo.huella(), archivo.texto());
        documento.copias(archivo.copias());
        Minecraft.getInstance().setScreen(new Editor(documento, abierta));
    }

    /** La ventana del editor que se ve, aunque tenga una lista o una pregunta encima. */
    private static PantallaDelEditor abierta() {
        Screen cual = Minecraft.getInstance().screen;
        while (cual instanceof Emergente encima) {
            cual = encima.debajo;
        }
        return cual instanceof PantallaDelEditor propia ? propia : null;
    }

    private static Editor editorDe(String archivo, PantallaDelEditor desde) {
        for (PantallaDelEditor una = desde; una != null; una = una.anterior) {
            if (una instanceof Editor editor && editor.documento().archivo().equals(archivo)) {
                return editor;
            }
        }
        return null;
    }

    // ---- Pedir ----

    static void pedir(String archivo) {
        PacketDistributor.sendToServer(new RedDelEditor.Pedir(archivo, ""));
    }

    static void pedirCopia(String archivo, String copia) {
        PacketDistributor.sendToServer(new RedDelEditor.Pedir(archivo, copia));
    }

    static void guardar(Documento documento, String texto) {
        PacketDistributor.sendToServer(new RedDelEditor.Guardar(documento.archivo(), documento.huella(), Optional.ofNullable(texto)));
    }

    static void crear(String nombre, String como) {
        PacketDistributor.sendToServer(new RedDelEditor.Crear(nombre, como));
    }

    static void marcarLugar(String nombre) {
        PacketDistributor.sendToServer(new RedDelEditor.MarcarLugar(nombre));
    }
}
