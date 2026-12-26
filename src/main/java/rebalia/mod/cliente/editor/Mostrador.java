package rebalia.mod.cliente.editor;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.datos.Guardador;
import rebalia.mod.datos.Indice;
import rebalia.mod.datos.Plantilla;
import rebalia.mod.editor.RedDelEditor;

/** Recibe lo que el servidor manda al editor y lo pasa a la ventana que toca. */
public final class Mostrador {
    private static Indice indice = Indice.VACIO;
    private static Catalogo catalogo = Catalogo.incluido();
    /** Lo que se mandó a guardar sin abrirlo en una ventana. */
    private static String nuevo = "";

    private Mostrador() {
    }

    /** Lo que hay en la carpeta del servidor, según lo último que dijo. */
    static Indice indice() {
        return indice;
    }

    /** La ropa y el pelo que hay para escoger, con los del servidor. */
    static Catalogo catalogo() {
        return catalogo;
    }

    public static void recibir(CustomPacketPayload mensaje) {
        PantallaDelEditor abierta = abierta();
        switch (mensaje) {
            case RedDelEditor.Catalogo llegado -> {
                indice = llegado.indice();
                catalogo = Catalogo.incluido().con(indice.prendas().stream().collect(Collectors.toMap(Prenda::id, Function.identity())));
                if (abierta != null) {
                    abierta.alCambiarElIndice();
                } else if (llegado.abrir()) {
                    Minecraft.getInstance().setScreen(new ListaDeNpcs());
                }
            }
            case RedDelEditor.Archivo archivo -> abrir(archivo, abierta);
            case RedDelEditor.Respuesta respuesta -> {
                if (respuesta.archivo().equals(nuevo) && abierta != null) {
                    nuevo = "";
                    boolean bien = respuesta.fin() == Guardador.Fin.GUARDADO.ordinal();
                    abierta.avisar(bien ? "Guardada en «Apariencias»" : "No se guardó: " + (respuesta.problemas().isEmpty()
                            ? "ya hay una con ese nombre" : respuesta.problemas().getFirst().mensaje()), !bien);
                }
                Editor editor = editorDe(respuesta.archivo(), abierta);
                if (editor != null) {
                    editor.alResponder(Guardador.Fin.values()[respuesta.fin()], respuesta.huella(), respuesta.problemas());
                }
            }
            case RedDelEditor.Noticia noticia -> {
                if (Minecraft.getInstance().screen instanceof SubirPrenda ventana) {
                    ventana.fallo(noticia.texto());
                } else if (abierta != null) {
                    abierta.avisar(noticia.texto(), noticia.esError());
                    if (abierta instanceof Editor editor) {
                        editor.dejarDeEsperar();
                    }
                } else if (Minecraft.getInstance().player != null) {
                    Minecraft.getInstance().player.displayClientMessage(Component.literal(noticia.texto()), false);
                }
            }
            case RedDelEditor.Subida subida -> {
                if (Minecraft.getInstance().screen instanceof SubirPrenda ventana) {
                    ventana.onClose();
                }
                if (abierta instanceof Editor editor && editor.tieneCuerpo()) {
                    editor.ponerse(subida.prenda(), Prenda.Tipo.values()[subida.tipo()]);
                } else if (abierta != null) {
                    abierta.avisar("Ya está en el servidor, para todos", false);
                }
            }
            case RedDelEditor.Sacados sacados -> SacarVarios.listos(sacados.nombres(), sacados.sinCama());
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

    static void guardarNuevo(String archivo, String texto) {
        nuevo = archivo;
        PacketDistributor.sendToServer(new RedDelEditor.Guardar(archivo, "", Optional.of(texto)));
    }

    static void subir(String nombre, Prenda.Tipo tipo, String genero, List<String> etiquetas, byte[] png) {
        PacketDistributor.sendToServer(new RedDelEditor.Subir(nombre, tipo.ordinal(), genero, etiquetas, png));
    }

    static void sacarVarios(String archivo, int cuantos, Plantilla.Ropa ropa, boolean mezclados) {
        PacketDistributor.sendToServer(new RedDelEditor.SacarVarios(archivo, cuantos, ropa.ordinal(), mezclados));
    }

    static void borrarLosQueSalieron() {
        PacketDistributor.sendToServer(new RedDelEditor.SacarVarios("", 0, 0, false));
    }

    static void crear(String nombre, String como) {
        PacketDistributor.sendToServer(new RedDelEditor.Crear(nombre, como));
    }

    static void marcarLugar(String nombre) {
        PacketDistributor.sendToServer(new RedDelEditor.MarcarLugar(nombre));
    }
}
