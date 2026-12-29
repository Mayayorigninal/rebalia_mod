package rebalia.mod.social;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.commands.Commands;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.neoforged.neoforge.network.PacketDistributor;
import rebalia.mod.Ajustes;
import rebalia.mod.celular.Celular;

/** La red social: qué ve cada quien, y lo que publica, comenta, borra o le gusta. Lo que llega se vuelve a comprobar aquí. */
public final class Publicador {
    private static final int UNO = -1;

    private Publicador() {
    }

    /** En un solo renglón y sin colores ni signos raros. */
    static String limpio(String texto) {
        return StringUtil.filterText(texto.replace('\n', ' ')).strip();
    }

    private static void mandar(ServerPlayer jugador, CustomPacketPayload mensaje) {
        PacketDistributor.sendToPlayer(jugador, mensaje);
    }

    static Autor autor(ServerPlayer jugador) {
        return new Autor(Autor.jugador(jugador.getUUID()), jugador.getGameProfile().getName());
    }

    // ---- Lo que se ve ----

    public static void muro(ServerPlayer jugador, int antesDe, int quienes) {
        if (!Ajustes.RED_SOCIAL.get()) {
            mandar(jugador, new RedSocial.Hoja(false, 0, List.of(), false));
            return;
        }
        RedSocial.Quienes[] todos = RedSocial.Quienes.values();
        Predicate<Autor> cuales = switch (quienes >= 0 && quienes < todos.length ? todos[quienes] : RedSocial.Quienes.TODOS) {
            case TODOS -> autor -> true;
            case JUGADORES -> autor -> !autor.esVecino();
            case VECINOS -> Autor::esVecino;
        };
        List<Muro.Entrada> hoja = Almacen.de(jugador.server).muro().hoja(antesDe, cuales, RedSocial.POR_HOJA + 1);
        boolean hayMas = hoja.size() > RedSocial.POR_HOJA;
        mandar(jugador, new RedSocial.Hoja(true, Math.max(0, antesDe),
                hoja.stream().limit(RedSocial.POR_HOJA).map(entrada -> ver(jugador, entrada)).toList(), hayMas));
    }

    private static RedSocial.Publicacion ver(ServerPlayer jugador, Muro.Entrada entrada) {
        int[] cuantas = new int[RedSocial.Reaccion.values().length];
        entrada.reacciones().values().stream().filter(una -> una < cuantas.length).forEach(una -> cuantas[una]++);
        List<Integer> reacciones = new ArrayList<>();
        for (int una : cuantas) {
            reacciones.add(una);
        }
        var cuentas = new RedSocial.Cuentas(reacciones, entrada.reacciones().getOrDefault(Autor.jugador(jugador.getUUID()), UNO),
                (int) entrada.cuantosComentan(false), (int) entrada.cuantosComentan(true));
        return new RedSocial.Publicacion(entrada.id(), firma(entrada.autor(), entrada.cuando()), entrada.texto(), entrada.adjunto(), cuentas,
                puedeBorrar(jugador, entrada.autor()));
    }

    private static RedSocial.Firma firma(Autor autor, long cuando) {
        return new RedSocial.Firma(autor.esVecino() ? RedDeFotos.PARA_TODOS : autor.uuid(), autor.nombre(),
                autor.esVecino() ? Optional.of(Vecindario.cara(autor)) : Optional.empty(), hace(cuando));
    }

    static long hace(long cuando) {
        return Math.max(0, (System.currentTimeMillis() - cuando) / 1000);
    }

    private static boolean puedeBorrar(ServerPlayer jugador, Autor autor) {
        return autor.quien().equals(Autor.jugador(jugador.getUUID())) || jugador.hasPermissions(Commands.LEVEL_GAMEMASTERS);
    }

    private static void verComentarios(ServerPlayer jugador, Muro.Entrada entrada) {
        boolean esSuya = puedeBorrar(jugador, entrada.autor());
        mandar(jugador, new RedSocial.Comentarios(entrada.id(), entrada.comentarios().stream().map(uno -> new RedSocial.Comentario(uno.id(),
                firma(uno.autor(), uno.cuando()), uno.texto(), esSuya || puedeBorrar(jugador, uno.autor()))).toList()));
    }

    // ---- Lo que se hace ----

    static void publicar(ServerPlayer jugador, String texto, Adjunto adjunto) {
        Vecindario.alPublicar(jugador, publicar(jugador.server, autor(jugador), texto, adjunto));
        if (!jugador.hasDisconnected()) {
            muro(jugador, 0, RedSocial.Quienes.TODOS.ordinal());
        }
    }

    static Muro.Entrada publicar(MinecraftServer servidor, Autor autor, String texto, Adjunto adjunto) {
        Almacen almacen = Almacen.de(servidor);
        Muro.Entrada nueva = almacen.muro().publicar(autor, texto, adjunto, System.currentTimeMillis());
        almacen.recortar();
        return nueva;
    }

    /** Null, después de decírselo, si ya no existe. */
    private static Muro.Entrada buscar(ServerPlayer jugador, int publicacion) {
        Muro.Entrada entrada = Ajustes.RED_SOCIAL.get() ? Almacen.de(jugador.server).muro().una(publicacion) : null;
        if (entrada == null) {
            mandar(jugador, new RedSocial.SeFue(publicacion));
        }
        return entrada;
    }

    public static void reaccionar(ServerPlayer jugador, int publicacion, int reaccion) {
        Muro.Entrada entrada = buscar(jugador, publicacion);
        if (entrada == null || !Celular.lleva(jugador) || reaccion >= RedSocial.Reaccion.values().length) {
            return;
        }
        reaccionar(jugador.server, entrada, autor(jugador), Math.max(UNO, reaccion));
        mandar(jugador, new RedSocial.Cambio(ver(jugador, entrada)));
    }

    static void reaccionar(MinecraftServer servidor, Muro.Entrada entrada, Autor quien, int reaccion) {
        if (entrada.reaccionar(quien.quien(), reaccion)) {
            avisar(servidor, entrada, quien, reaccion, "");
        }
        Almacen.de(servidor).setDirty();
    }

    public static void comentar(ServerPlayer jugador, int publicacion, String texto) {
        Muro.Entrada entrada = buscar(jugador, publicacion);
        if (entrada == null) {
            return;
        }
        String limpio = limpio(texto);
        if (!limpio.isEmpty() && Celular.lleva(jugador) && Mensajero.noVaMuyRapido(jugador)) {
            comentar(jugador.server, entrada, autor(jugador), limpio);
            mandar(jugador, new RedSocial.Cambio(ver(jugador, entrada)));
        }
        verComentarios(jugador, entrada);
    }

    static void comentar(MinecraftServer servidor, Muro.Entrada entrada, Autor quien, String texto) {
        entrada.comentar(quien, texto, System.currentTimeMillis());
        Almacen.de(servidor).setDirty();
        if (!quien.quien().equals(entrada.autor().quien())) {
            avisar(servidor, entrada, quien, UNO, texto);
        }
    }

    private static void avisar(MinecraftServer servidor, Muro.Entrada entrada, Autor quien, int reaccion, String texto) {
        UUID autor = entrada.autor().uuid();
        ServerPlayer jugador = autor == null ? null : servidor.getPlayerList().getPlayer(autor);
        if (jugador != null) {
            mandar(jugador, new RedSocial.Novedad(entrada.id(), quien.nombre(), quien.esVecino(), reaccion, texto));
        }
    }

    public static void borrar(ServerPlayer jugador, int publicacion, int comentario) {
        Muro.Entrada entrada = buscar(jugador, publicacion);
        if (entrada == null) {
            return;
        }
        Almacen almacen = Almacen.de(jugador.server);
        boolean esSuya = puedeBorrar(jugador, entrada.autor());
        if (comentario == 0) {
            if (esSuya) {
                almacen.muro().borrar(publicacion);
                almacen.tirar(entrada.adjunto().album());
                almacen.setDirty();
                mandar(jugador, new RedSocial.SeFue(publicacion));
            }
            return;
        }
        boolean puede = entrada.comentarios().stream().anyMatch(uno -> uno.id() == comentario && (esSuya || puedeBorrar(jugador, uno.autor())));
        if (puede && entrada.quitarComentario(comentario)) {
            almacen.setDirty();
            mandar(jugador, new RedSocial.Cambio(ver(jugador, entrada)));
        }
        verComentarios(jugador, entrada);
    }
}
