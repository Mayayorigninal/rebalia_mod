package rebalia.mod.editor;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;
import rebalia.mod.RebaliaMod;
import rebalia.mod.charla.Oidas;
import rebalia.mod.charla.RedDeFrases;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Guardador;
import rebalia.mod.datos.LectorYaml;
import rebalia.mod.datos.Problema;
import rebalia.mod.dialogo.Correccion;
import rebalia.mod.dialogo.Correcciones;
import rebalia.mod.dialogo.LectorDeCorrecciones;
import rebalia.mod.dialogo.Motivo;
import rebalia.mod.dialogo.NotaDeFrase;
import rebalia.mod.dialogo.Trozo;

/** Corrige lo que un NPC acaba de decir. Se usa al momento y se guarda en correcciones/, sin volver a leer lo demás. */
public final class MesaDeFrases {
    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final int LAS_ULTIMAS = 20;

    private MesaDeFrases() {
    }

    public static void pedir(ServerPlayer jugador) {
        if (Editores.puede(jugador) && RebaliaMod.oidas() != null) {
            PacketDistributor.sendToPlayer(jugador, RedDeFrases.corregibles(Oidas.AL_AIRE, RebaliaMod.oidas().de(jugador, LAS_ULTIMAS)));
        }
    }

    /** Desde la ventana. */
    public static void corregir(ServerPlayer jugador, RedDeFrases.Corregir pedido) {
        corregir(jugador, pedido, error -> {
            Oidas.Oida una = RebaliaMod.oidas() == null ? null : RebaliaMod.oidas().buscar(jugador, pedido.numero());
            if (una != null) {
                PacketDistributor.sendToPlayer(jugador, RedDeFrases.Corregida.de(jugador, error, una));
            } else {
                Mesa.decir(jugador, error, true);
            }
        });
    }

    /**
     * @param despues recibe "" si se guardó o qué está mal, ya en el hilo del servidor
     */
    public static void corregir(ServerPlayer jugador, RedDeFrases.Corregir pedido, Consumer<String> despues) {
        Oidas.Oida una = RebaliaMod.oidas() == null || !Editores.puede(jugador) ? null : RebaliaMod.oidas().buscar(jugador, pedido.numero());
        if (una == null) {
            despues.accept(Editores.puede(jugador) ? "Esa frase ya pasó hace mucho. Espera a oírla otra vez" : "No tienes permiso para corregir frases");
            return;
        }
        RebaliaMod.charlas().sigueAhi(jugador);
        Trozo trozo = una.trozo();
        String quien = jugador.getGameProfile().getName();
        List<Motivo> motivos = pedido.motivos().stream().map(Motivo::conNumero).filter(Objects::nonNull).distinct().toList();
        String nota = pedido.nota().replaceAll("\\s+", " ").strip();
        boolean opina = !motivos.isEmpty() || !nota.isEmpty();
        Correccion nueva;
        try {
            if (nota.length() > NotaDeFrase.LARGO_MAXIMO) {
                throw new IllegalArgumentException("Lo que escribiste es muy largo: tiene " + nota.length() + " letras y caben " + NotaDeFrase.LARGO_MAXIMO);
            }
            if (pedido.que() == RedDeFrases.SOLO_NOTA && !opina) {
                throw new IllegalArgumentException("Falta decir qué tiene la frase: marca un motivo o escríbelo");
            }
            nueva = pedido.que() == RedDeFrases.SOLO_NOTA ? null : nueva(trozo, pedido.que(), pedido.texto(), quien);
        } catch (IllegalArgumentException noSirve) {
            despues.accept(noSirve.getMessage());
            return;
        }
        Mesa.hacer(jugador, (guardador, datos) -> {
            String error = nueva == null ? "" : guardar(guardador, nueva);
            Mesa.enElServidor(jugador, poblacion -> {
                if (error.isEmpty() && nueva != null) {
                    Correcciones todas = poblacion.datos().reglas().correcciones().con(nueva);
                    poblacion.corregir(todas);
                    RebaliaMod.oidas().corregir(todas);
                    REGISTRO.info("{} corrigió «{}» ({}): {}", nueva.quien(), nueva.antes(), nueva.origen().archivo(),
                            nueva.noMeGusta() ? "no le gusta" : nueva.ahora() == null ? "vuelve a la de antes" : "«" + nueva.ahora() + "»");
                }
                if (!error.isEmpty() || !opina) {
                    despues.accept(error);
                    return;
                }
                // Ya con lo que quedó escrito.
                NotaDeFrase opinion = una.anotar(motivos, nota, quien);
                una.opinar(opinion);
                Mesa.hacer(jugador, (otraVez, enUso) -> {
                    otraVez.anotar(NotaDeFrase.ARCHIVO, opinion.en(otraVez.leer(NotaDeFrase.ARCHIVO)), quien);
                    Mesa.enElServidor(jugador, igual -> despues.accept(""));
                });
            });
        });
    }

    private static Correccion nueva(Trozo trozo, int que, String texto, String quien) {
        // Lo que ya se había corregido se conserva al marcarla.
        String ahora = trozo.texto().equals(trozo.original()) ? null : trozo.texto();
        return switch (que) {
            case RedDeFrases.CAMBIAR -> {
                String limpio = Correccion.limpiar(trozo.origen(), trozo.original(), texto);
                yield new Correccion(trozo.origen(), trozo.original(), limpio.equals(trozo.original()) ? null : limpio, false, quien);
            }
            case RedDeFrases.NO_ME_GUSTA -> new Correccion(trozo.origen(), trozo.original(), ahora, true, quien);
            case RedDeFrases.VOLVER -> new Correccion(trozo.origen(), trozo.original(), null, false, quien);
            default -> throw new IllegalArgumentException("No se entendió qué hacer con esa frase");
        };
    }

    /** @return "" o por qué no se guardó. Se lee el archivo otra vez, por si alguien lo cambió a mano. */
    private static String guardar(Guardador guardador, Correccion nueva) throws IOException {
        String actual = guardador.leer(LectorDeCorrecciones.ARCHIVO);
        List<Correccion> escritas = List.of();
        if (actual != null) {
            List<Problema> problemas = new ArrayList<>();
            escritas = LectorDeCorrecciones.leer(new Campos(LectorDeCorrecciones.ARCHIVO,
                    LectorYaml.leer(LectorDeCorrecciones.ARCHIVO, actual, problemas::add), problemas::add));
            var grave = problemas.stream().filter(Problema::grave).findFirst();
            if (grave.isPresent()) {
                return "No se guardó, porque alguien dejó mal escrito el archivo de correcciones. " + grave.get();
            }
        }
        guardador.anotar(LectorDeCorrecciones.ARCHIVO, Correcciones.de(escritas).con(nueva).enArchivo(), nueva.quien());
        return "";
    }
}
