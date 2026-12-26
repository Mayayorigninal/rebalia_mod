package rebalia.mod;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import rebalia.mod.caminos.Sesion;
import rebalia.mod.charla.Ambiente;
import rebalia.mod.charla.Charlas;
import rebalia.mod.charla.Red;
import rebalia.mod.comandos.Comandos;
import rebalia.mod.editor.Editores;
import rebalia.mod.editor.RedDelEditor;
import rebalia.mod.entidad.Acomodo;
import rebalia.mod.entidad.RedDePrendas;
import rebalia.mod.poblacion.Archivador;
import rebalia.mod.poblacion.Poblacion;

@Mod(RebaliaMod.ID)
public final class RebaliaMod {
    public static final String ID = "rebalia_mod";

    private static Poblacion poblacion;
    private static Charlas charlas;
    private static Ambiente ambiente;

    public RebaliaMod(IEventBus busDelMod, ModContainer contenedor) {
        Registros.registrar(busDelMod);
        busDelMod.addListener(Red::registrar);
        busDelMod.addListener(RedDelEditor::registrar);
        busDelMod.addListener(RedDePrendas::registrar);
        contenedor.registerConfig(ModConfig.Type.SERVER, Ajustes.ESPECIFICACION, ID + "/ajustes.toml");

        String version = contenedor.getModInfo().getVersion().toString();
        IEventBus juego = NeoForge.EVENT_BUS;
        juego.addListener((RegisterCommandsEvent evento) -> Comandos.registrar(evento.getDispatcher(), version));
        juego.addListener(Editores::registrar);
        juego.addListener(RebaliaMod::alIniciar);
        juego.addListener(RebaliaMod::alParar);
        juego.addListener(RebaliaMod::enCadaTick);
        juego.addListener((PlayerTickEvent.Post evento) -> {
            if (evento.getEntity() instanceof ServerPlayer jugador) {
                Sesion.tick(jugador);
            }
        });
        juego.addListener(Acomodo::alTocarUnBloque);
        juego.addListener((PlayerEvent.PlayerLoggedOutEvent evento) -> Sesion.cerrar((ServerPlayer) evento.getEntity()));
    }

    /** Los NPCs del servidor que está corriendo, o null si no hay ninguno. */
    public static Poblacion poblacion() {
        return poblacion;
    }

    /** Las conversaciones de ese servidor, o null. */
    public static Charlas charlas() {
        return charlas;
    }

    private static void alIniciar(ServerStartedEvent evento) {
        charlas = new Charlas();
        poblacion = new Poblacion(evento.getServer());
        ambiente = new Ambiente(poblacion, charlas);
        Archivador.cargar(poblacion);
    }

    private static void alParar(ServerStoppingEvent evento) {
        if (poblacion != null) {
            poblacion.retirarATodos();
            poblacion = null;
            charlas = null;
            ambiente = null;
        }
        Sesion.cerrarTodas();
    }

    private static void enCadaTick(ServerTickEvent.Post evento) {
        if (poblacion != null) {
            poblacion.tick();
            charlas.tick();
            ambiente.tick();
        }
    }
}
