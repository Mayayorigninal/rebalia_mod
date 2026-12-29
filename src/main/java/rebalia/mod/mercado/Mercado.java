package rebalia.mod.mercado;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.network.PacketDistributor;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.charla.Charla;
import rebalia.mod.charla.ContextoDelJuego;
import rebalia.mod.charla.Formato;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Dia;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Textos;
import rebalia.mod.dinero.Buzon;
import rebalia.mod.dinero.LectorDeTienda;
import rebalia.mod.dinero.Renglon;
import rebalia.mod.dinero.Tienda;
import rebalia.mod.mercado.RedDelMercado.Nota;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.poblacion.Vecino;

/** Todo lo del dinero en un servidor abierto: quién está comprando a quién, las existencias, el correo y el registro. */
public final class Mercado {
    /** Cada cuánto se revisa si algo cambió por otro lado, como que alguien más compró lo último. */
    private static final int REVISAR_CADA = 20;

    /**
     * La ventana que alguien tiene abierta.
     *
     * @param vecino  quien atiende, o null si es el bloque
     * @param bloque  el cajero, o null si es un NPC
     * @param tienda  su nombre, o «cajero»
     * @param deLejos si no importa a qué distancia estén
     * @param vista   lo último que se le mandó
     * @param desde   en qué tick la abrió, o hizo algo por última vez
     */
    private record Ventana(ServerPlayer jugador, Vecino vecino, BlockPos bloque, String tienda, boolean deLejos, Object vista, int desde) {
        boolean esCajero() {
            return tienda.equals(LectorDeTienda.CAJERO);
        }

        boolean sigue() {
            if (!Caja.puedeUsarla(jugador)) {
                return false;
            }
            return deLejos || (vecino != null ? Charla.estanCerca(jugador, vecino)
                    : jugador.level().getBlockState(bloque).getBlock() instanceof BloqueCajero && jugador.canInteractWithBlock(bloque, 2));
        }
    }

    private final MinecraftServer servidor;
    private final Libro libro;
    private final Correo correo;
    private final Tratos tratos;
    private final Map<UUID, Ventana> abiertas = new HashMap<>();
    private Datos datos;

    public Mercado(MinecraftServer servidor) {
        Path mundo = servidor.getWorldPath(LevelResource.ROOT);
        this.servidor = servidor;
        this.libro = new Libro(mundo.resolve(RebaliaMod.ID).resolve("pagos"));
        this.correo = new Correo(servidor, mundo.resolve("data").resolve(RebaliaMod.ID + "_buzon.dat"));
        this.tratos = new Tratos(DineroGuardado.existencias(servidor));
    }

    Libro libro() {
        return libro;
    }

    public Buzon buzon() {
        return correo.buzon();
    }

    /** El día del juego, que es cuando se surten las tiendas. */
    static long dia(MinecraftServer servidor) {
        return Dia.numero(Poblacion.hora(servidor.overworld()));
    }

    // ---- Abrir y cerrar ----

    /** @param cual una tienda, o «cajero» */
    public void abrir(ServerPlayer jugador, Vecino vecino, String cual, boolean deLejos) {
        abrir(new Ventana(jugador, vecino, null, cual, deLejos, null, servidor.getTickCount()));
    }

    public void abrirCajero(ServerPlayer jugador, BlockPos bloque) {
        abrir(new Ventana(jugador, null, bloque, LectorDeTienda.CAJERO, false, null, servidor.getTickCount()));
    }

    /** Lleva mucho sin comprar ni vender nada: quien lo atiende tiene cosas que hacer. */
    private boolean seOlvido(Ventana ventana) {
        return ventana.vecino != null && servidor.getTickCount() - ventana.desde > Ajustes.ESPERA_DE_RESPUESTA.get() * 20;
    }

    private void abrir(Ventana ventana) {
        if (!ventana.sigue()) {
            return;
        }
        if (!ventana.esCajero()) {
            Tienda tienda = tienda(ventana);
            if (tienda == null) {
                return;
            }
            var contexto = new ContextoDelJuego(ventana.jugador, ventana.vecino);
            if (!tienda.si().seCumple(contexto)) {
                ventana.jugador.displayClientMessage(Component.literal(ventana.vecino.ficha().nombre() + ": ")
                        .append(Formato.leer(Textos.llenar(tienda.cerrada(), contexto))), true);
                return;
            }
        }
        abiertas.put(ventana.jugador.getUUID(), ventana);
        mostrar(ventana, Nota.NINGUNA, true);
    }

    public void cerrar(ServerPlayer jugador) {
        abiertas.remove(jugador.getUUID());
    }

    public boolean estaAtendiendo(ServerPlayer jugador) {
        return abiertas.containsKey(jugador.getUUID());
    }

    private Tienda tienda(Ventana ventana) {
        return RebaliaMod.poblacion().datos().tiendas().get(ventana.tienda);
    }

    /** La ventana de ese jugador si todavía vale, o null. Si no, se la cierra. */
    private Ventana vigente(ServerPlayer jugador, boolean cajero) {
        Ventana ventana = abiertas.get(jugador.getUUID());
        if (ventana != null && ventana.jugador == jugador && ventana.sigue() && ventana.esCajero() == cajero
                && (cajero || tienda(ventana) != null)) {
            return ventana;
        }
        terminar(jugador);
        return null;
    }

    private void terminar(ServerPlayer jugador) {
        abiertas.remove(jugador.getUUID());
        if (!jugador.hasDisconnected()) {
            PacketDistributor.sendToPlayer(jugador, new RedDelMercado.Cerrar());
        }
    }

    // ---- Lo que pide el jugador ----

    public void tratar(ServerPlayer jugador, RedDelMercado.Tratar pedido) {
        Ventana ventana = vigente(jugador, false);
        if (ventana == null) {
            return;
        }
        Tienda tienda = tienda(ventana);
        var contexto = new ContextoDelJuego(jugador, ventana.vecino);
        Renglon renglon = tienda.renglon(pedido.clave());
        String motivo = renglon == null || !tienda.si().seCumple(contexto) || !renglon.si().seCumple(contexto) ? "Eso ya no se puede"
                : renglon.precio() != pedido.precio() ? "El precio cambió. Fíjate otra vez"
                : tratos.hacer(jugador, tienda, renglon, pedido.veces());
        if (motivo != null) {
            mostrar(ventana, new Nota(motivo, false));
            return;
        }
        int cuantos = renglon.cantidad() * pedido.veces();
        // El nombre viaja sin traducir, para que cada quien lo lea en su idioma.
        mostrar(ventana, new Nota(Component.literal((renglon.seVende() ? "Compraste " : "Vendiste ") + cuantos + " × ")
                .append(tratos.muestra(jugador, renglon).getHoverName())
                .append(" por " + Dinero.texto(renglon.precio() * pedido.veces())), true));
    }

    public void usarCajero(ServerPlayer jugador, RedDelMercado.UsarCajero pedido) {
        Ventana ventana = vigente(jugador, true);
        RedDelMercado.Orden[] ordenes = RedDelMercado.Orden.values();
        if (ventana != null && pedido.orden() >= 0 && pedido.orden() < ordenes.length) {
            mostrar(ventana, Cajero.hacer(jugador, correo, ordenes[pedido.orden()], pedido.cantidad(), pedido.para()));
        }
    }

    // ---- Lo que ve ----

    private void mostrar(Ventana ventana, Nota nota) {
        mostrar(ventana, nota, false);
    }

    private void mostrar(Ventana ventana, Nota nota, boolean abre) {
        ServerPlayer jugador = ventana.jugador;
        var bolsa = new Bolsa(jugador);
        var mensaje = ventana.esCajero() ? Cajero.ver(jugador, bolsa, correo.buzon(), nota, abre)
                : ver(ventana, bolsa, nota, abre);
        abiertas.put(jugador.getUUID(), new Ventana(jugador, ventana.vecino, ventana.bloque, ventana.tienda, ventana.deLejos,
                resumen(mensaje), nota == Nota.NINGUNA ? ventana.desde : servidor.getTickCount()));
        PacketDistributor.sendToPlayer(jugador, mensaje);
    }

    private RedDelMercado.VerTienda ver(Ventana ventana, Bolsa bolsa, Nota nota, boolean abre) {
        ServerPlayer jugador = ventana.jugador;
        Tienda tienda = tienda(ventana);
        Contexto contexto = new ContextoDelJuego(jugador, ventana.vecino);
        List<RedDelMercado.Oferta> ofertas = new ArrayList<>();
        tienda.renglones().forEach(renglon -> {
            boolean seOfrece = renglon.si().seCumple(contexto);
            ItemStack muestra = tratos.muestra(jugador, renglon);
            if (muestra.isEmpty() || !seOfrece && renglon.motivo() == null) {
                return;
            }
            ofertas.add(new RedDelMercado.Oferta(renglon.clave(), renglon.seVende(), muestra, renglon.cantidad(), renglon.precio(),
                    tratos.existencias().quedan(tienda.id(), renglon, dia(servidor)),
                    seOfrece ? tratos.puede(jugador, bolsa, tienda, renglon) : 0,
                    seOfrece ? Optional.empty() : Optional.of(Formato.leer(Textos.llenar(renglon.motivo(), contexto)))));
        });
        long queda = Caja.queda(jugador, Tratos.tope(tienda));
        var ficha = ventana.vecino.ficha();
        return new RedDelMercado.VerTienda(tienda.nombre() == null ? ficha.nombre() : tienda.nombre(), ficha.nombre(),
                Optional.of(ficha.apariencia()), ofertas, bolsa.encima(), bolsa.saldo(),
                tienda.compra().isEmpty() || queda == Long.MAX_VALUE ? -1 : queda, nota, abre);
    }

    /** Lo que puede cambiar solo, para saber si hay que mandarlo otra vez. */
    private static Object resumen(Object mensaje) {
        return switch (mensaje) {
            case RedDelMercado.VerTienda una -> List.of(una.encima(), una.saldo(), una.porPagarle(), una.ofertas().stream()
                    .map(oferta -> List.of(oferta.clave(), oferta.precio(), oferta.quedan(), oferta.puede(), oferta.motivo().isEmpty())).toList());
            case RedDelMercado.VerCajero uno -> List.of(uno.monedas(), uno.saldo());
            default -> mensaje;
        };
    }

    // ---- Cada tick ----

    public void tick() {
        correo.tick();
        if (RebaliaMod.poblacion().datos() != datos) {
            datos = RebaliaMod.poblacion().datos();
            tratos.olvidarMuestras();
        }
        for (Ventana ventana : List.copyOf(abiertas.values())) {
            if (vigente(ventana.jugador, ventana.esCajero()) == null) {
                continue;
            }
            if (seOlvido(ventana)) {
                terminar(ventana.jugador);
                continue;
            }
            if (ventana.vecino != null) {
                ventana.vecino.atender(ventana.jugador);
            }
            if (servidor.getTickCount() % REVISAR_CADA == 0) {
                revisar(ventana);
            }
        }
    }

    private void revisar(Ventana ventana) {
        if (!ventana.esCajero() && !tienda(ventana).si().seCumple(new ContextoDelJuego(ventana.jugador, ventana.vecino))) {
            terminar(ventana.jugador);
            return;
        }
        var bolsa = new Bolsa(ventana.jugador);
        var ahora = ventana.esCajero() ? Cajero.ver(ventana.jugador, bolsa, correo.buzon(), Nota.NINGUNA, false)
                : ver(ventana, bolsa, Nota.NINGUNA, false);
        if (!resumen(ahora).equals(ventana.vista)) {
            mostrar(ventana, Nota.NINGUNA);
        }
    }

    // ---- Jugadores que entran, salen y se guardan ----

    public void alEntrar(ServerPlayer jugador) {
        correo.alEntrar(jugador);
    }

    public void alGuardar(ServerPlayer jugador) {
        correo.alGuardar(jugador);
    }

    public void alSalir(ServerPlayer jugador) {
        abiertas.remove(jugador.getUUID());
    }

    public void cerrarTodo() {
        correo.cerrar();
        libro.cerrar();
    }

    // ---- Lo que hace quien administra ----

    /** A la cuenta de alguien, aunque no esté conectado. Devuelve false si no se pudo guardar. */
    public boolean regalar(UUID para, String motivo, long cantidad) {
        return correo.regalar(para, motivo, cantidad);
    }

    /** De la cuenta de alguien a la de otro, sin cajero. @return por qué no se pudo, o null */
    public String mandar(ServerPlayer de, String para, long cantidad) {
        return correo.mandar(de, para, cantidad);
    }

    public void surtir(String tienda) {
        tratos.existencias().surtir(tienda);
    }
}
