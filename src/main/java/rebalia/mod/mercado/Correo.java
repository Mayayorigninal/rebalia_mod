package rebalia.mod.mercado;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import rebalia.mod.Registros;
import rebalia.mod.dinero.Buzon;
import rebalia.mod.dinero.Cuenta;
import rebalia.mod.dinero.Envios;
import rebalia.mod.dinero.Giro;

/** El dinero que pasa de un jugador a otro. Los pasos, y por qué son esos, están en {@link Envios}. */
final class Correo implements Envios.Disco {
    private static final Logger REGISTRO = LogUtils.getLogger();
    /** Mandar guarda dos archivos. Con esta pausa nadie puede trabar el servidor con eso. */
    private static final int PAUSA = 20;

    private final MinecraftServer servidor;
    private final Path archivo;
    private final Buzon buzon;
    private final Envios envios;
    private final Map<UUID, Integer> ultimaVez = new HashMap<>();
    /** De quién se acaba de guardar el archivo. */
    private UUID guardado;
    private boolean porGuardar;

    Correo(MinecraftServer servidor, Path archivo) {
        this.servidor = servidor;
        this.archivo = archivo;
        this.buzon = leer();
        this.envios = new Envios(buzon, this);
    }

    Buzon buzon() {
        return buzon;
    }

    private Buzon leer() {
        if (!Files.exists(archivo)) {
            return new Buzon();
        }
        try {
            CompoundTag etiqueta = NbtIo.readCompressed(archivo, NbtAccounter.unlimitedHeap());
            return DineroGuardado.BUZON.parse(NbtOps.INSTANCE, etiqueta).getOrThrow();
        } catch (IOException | IllegalStateException error) {
            // Mejor que no abra a que empiece vacío y borre el dinero que iba en camino.
            throw new IllegalStateException("No se pudo leer " + archivo + ", donde está el dinero que va de un jugador a otro. "
                    + "Recupéralo de una copia del mundo, o de " + anterior().getFileName(), error);
        }
    }

    private Path anterior() {
        return archivo.resolveSibling(archivo.getFileName() + "_anterior");
    }

    @Override
    public boolean guardarBuzon() {
        try {
            Files.createDirectories(archivo.getParent());
            Path aparte = Files.createTempFile(archivo.getParent(), "buzon-", ".dat");
            NbtIo.writeCompressed((CompoundTag) DineroGuardado.BUZON.encodeStart(NbtOps.INSTANCE, buzon).getOrThrow(), aparte);
            Util.safeReplaceFile(archivo, aparte, anterior());
            porGuardar = false;
            return true;
        } catch (IOException | IllegalStateException error) {
            REGISTRO.error("No se pudo guardar {}", archivo, error);
            return false;
        }
    }

    // ---- Mandar ----

    /** @return por qué no se pudo, o null si ya va en camino */
    String mandar(ServerPlayer de, String nombre, long cantidad) {
        UUID para = buzon.buscar(nombre.strip());
        Cuenta cuenta = de.getData(Registros.CUENTA);
        if (!Caja.puedeUsarla(de)) {
            return "Ahora no puedes hacer eso";
        }
        if (para == null) {
            return "No conozco a «" + nombre.strip() + "». Debe haber entrado alguna vez al servidor";
        }
        if (para.equals(de.getUUID())) {
            return "No te puedes mandar dinero a ti";
        }
        if (cantidad <= 0 || cantidad > cuenta.saldo()) {
            return cantidad <= 0 ? "Escribe cuánto" : "En tu cuenta solo hay " + Dinero.texto(cuenta.saldo());
        }
        int ahora = servidor.getTickCount();
        if (ahora - ultimaVez.getOrDefault(de.getUUID(), -PAUSA) < PAUSA) {
            return "Espera un segundo entre un envío y otro";
        }
        ultimaVez.put(de.getUUID(), ahora);

        if (!envios.mandar(de.getUUID(), de.getGameProfile().getName(), cuenta, para, cantidad, System.currentTimeMillis())) {
            return "El servidor no pudo guardar. No se mandó nada";
        }
        Caja.anotar(de, new Caja.Movimiento("envío", buzon.conocidos().get(para), "", -cantidad), new Bolsa(de).encima(), cuenta.saldo());
        ServerPlayer quien = servidor.getPlayerList().getPlayer(para);
        if (quien != null) {
            entregar(quien);
        }
        return null;
    }

    @Override
    public boolean guardarJugador(UUID quien) {
        ServerPlayer jugador = servidor.getPlayerList().getPlayer(quien);
        guardado = null;
        servidor.playerDataStorage.save(jugador);
        if (servidor.isSingleplayerOwner(jugador.getGameProfile())) {
            // Quien abre el mundo en su computadora no se guarda en su archivo, sino en el del mundo.
            servidor.saveEverything(true, true, true);
        }
        return quien.equals(guardado);
    }

    /** Un regalo a la cuenta de alguien, aunque no esté o acabe de morir. Devuelve false si no se pudo guardar. */
    boolean regalar(UUID para, String motivo, long cantidad) {
        if (!envios.regalar(para, motivo, cantidad, System.currentTimeMillis())) {
            return false;
        }
        ServerPlayer quien = servidor.getPlayerList().getPlayer(para);
        if (quien != null) {
            entregar(quien);
        }
        return true;
    }

    // ---- Recibir ----

    /** Cuando alguien entra: lo que mandó y no alcanzó a salir, y lo que le mandaron. */
    void alEntrar(ServerPlayer jugador) {
        porGuardar |= buzon.conocer(jugador.getUUID(), jugador.getGameProfile().getName());
        envios.alEntrar(jugador.getData(Registros.CUENTA)).stream().map(servidor.getPlayerList()::getPlayer)
                .filter(uno -> uno != null).forEach(this::entregar);
        entregar(jugador);
    }

    private void entregar(ServerPlayer jugador) {
        Cuenta cuenta = jugador.getData(Registros.CUENTA);
        for (Giro giro : buzon.entregar(jugador.getUUID(), cuenta)) {
            Caja.anotar(jugador, new Caja.Movimiento("recibo", giro.quien(), "", giro.cantidad()), new Bolsa(jugador).encima(), cuenta.saldo());
            jugador.sendSystemMessage(Component.literal(giro.quien() + " te mandó " + Dinero.texto(giro.cantidad())
                    + ". Está en tu cuenta").withStyle(ChatFormatting.GOLD));
        }
    }

    /** El archivo de ese jugador ya se escribió: lo que recibió está a salvo. */
    void alGuardar(ServerPlayer jugador) {
        guardado = jugador.getUUID();
        porGuardar |= buzon.yaSeGuardo(jugador.getUUID(), jugador.getData(Registros.CUENTA));
    }

    void tick() {
        // Que tarde un poco no importa: un giro de más en el buzón se reconoce por su número.
        if (porGuardar && servidor.getTickCount() % PAUSA == 0) {
            guardarBuzon();
        }
    }

    void cerrar() {
        if (porGuardar) {
            guardarBuzon();
        }
    }
}
