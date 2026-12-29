package rebalia.mod;

import java.util.function.BiConsumer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import rebalia.mod.caminos.Sesion;
import rebalia.mod.celular.Celular;
import rebalia.mod.celular.RedDelCelular;
import rebalia.mod.charla.Ambiente;
import rebalia.mod.charla.Cartero;
import rebalia.mod.charla.Charlas;
import rebalia.mod.charla.Corazones;
import rebalia.mod.charla.Oidas;
import rebalia.mod.charla.Red;
import rebalia.mod.charla.RedDeCartas;
import rebalia.mod.charla.RedDeFrases;
import rebalia.mod.charla.RedDeVecinos;
import rebalia.mod.comandos.Comandos;
import rebalia.mod.combate.Oidos;
import rebalia.mod.combate.Vigilancia;
import rebalia.mod.editor.Editores;
import rebalia.mod.editor.RedDelEditor;
import rebalia.mod.entidad.Acomodo;
import rebalia.mod.entidad.RedDePrendas;
import rebalia.mod.llamadas.RedDeLlamadas;
import rebalia.mod.llamadas.Telefonista;
import rebalia.mod.mercado.Mercado;
import rebalia.mod.mercado.RedDelMercado;
import rebalia.mod.poblacion.Archivador;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.social.Mensajero;
import rebalia.mod.social.RedDeFotos;
import rebalia.mod.social.RedDeMensajes;
import rebalia.mod.social.RedSocial;
import rebalia.mod.social.Subidas;
import rebalia.mod.social.Vecindario;

@Mod(RebaliaMod.ID)
public final class RebaliaMod {
    public static final String ID = "rebalia_mod";

    private static Poblacion poblacion;
    private static Charlas charlas;
    private static Ambiente ambiente;
    private static Mercado mercado;
    private static Vigilancia vigilancia;
    private static Corazones corazones;
    private static Oidas oidas;

    public RebaliaMod(IEventBus busDelMod, ModContainer contenedor) {
        Registros.registrar(busDelMod);
        busDelMod.addListener(Red::registrar);
        busDelMod.addListener(RedDeCartas::registrar);
        busDelMod.addListener(RedDeFrases::registrar);
        busDelMod.addListener(RedDeVecinos::registrar);
        busDelMod.addListener(RedDelEditor::registrar);
        busDelMod.addListener(RedDePrendas::registrar);
        busDelMod.addListener(RedDelMercado::registrar);
        busDelMod.addListener(RedDelCelular::registrar);
        busDelMod.addListener(RedDeFotos::registrar);
        busDelMod.addListener(RedSocial::registrar);
        busDelMod.addListener(RedDeMensajes::registrar);
        busDelMod.addListener(RedDeLlamadas::registrar);
        busDelMod.addListener(RebaliaMod::ofrecerPaquetes);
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
        Oidos.registrar(juego);
        juego.addListener(Acomodo::alTocarUnBloque);
        juego.addListener((PlayerEvent.PlayerLoggedOutEvent evento) -> {
            Sesion.cerrar((ServerPlayer) evento.getEntity());
            Celular.olvidar((ServerPlayer) evento.getEntity());
            Subidas.olvidar((ServerPlayer) evento.getEntity());
            Telefonista.olvidar((ServerPlayer) evento.getEntity());
            if (oidas != null) {
                oidas.olvidar((ServerPlayer) evento.getEntity());
            }
        });
        juego.addListener((PlayerEvent.PlayerLoggedInEvent evento) -> enElMercado(evento, Mercado::alEntrar));
        juego.addListener((PlayerEvent.PlayerLoggedInEvent evento) -> Cartero.alEntrar((ServerPlayer) evento.getEntity()));
        juego.addListener((PlayerEvent.PlayerLoggedInEvent evento) -> Mensajero.alEntrar((ServerPlayer) evento.getEntity()));
        juego.addListener((PlayerEvent.PlayerLoggedInEvent evento) -> Telefonista.alEntrar((ServerPlayer) evento.getEntity()));
        juego.addListener((PlayerEvent.PlayerLoggedOutEvent evento) -> enElMercado(evento, Mercado::alSalir));
        juego.addListener((PlayerEvent.SaveToFile evento) -> enElMercado(evento, Mercado::alGuardar));
    }

    /**
     * Las monedas en Selling Bin. Queda apagado hasta que alguien lo encienda con /datapack: lo que paga ese mod no pasa
     * por los topes ni por el registro.
     */
    private static void ofrecerPaquetes(AddPackFindersEvent evento) {
        if (evento.getPackType() == PackType.SERVER_DATA && ModList.get().isLoaded("selling_bin")) {
            evento.addPackFinders(ResourceLocation.fromNamespaceAndPath(ID, "paquetes/selling_bin"), PackType.SERVER_DATA,
                    Component.literal("Monedas de Rebalia Mod en Selling Bin"), PackSource.create(nombre -> nombre, false), false,
                    Pack.Position.TOP);
        }
    }

    private static void enElMercado(PlayerEvent evento, BiConsumer<Mercado, ServerPlayer> hacer) {
        if (mercado != null && evento.getEntity() instanceof ServerPlayer jugador) {
            hacer.accept(mercado, jugador);
        }
    }

    /** Los NPCs del servidor que está corriendo, o null si no hay ninguno. */
    public static Poblacion poblacion() {
        return poblacion;
    }

    /** Las conversaciones de ese servidor, o null. */
    public static Charlas charlas() {
        return charlas;
    }

    /** El dinero y las tiendas de ese servidor, o null. */
    public static Mercado mercado() {
        return mercado;
    }

    /** Lo que los NPCs dicen y hacen solos en ese servidor, o null. */
    public static Ambiente ambiente() {
        return ambiente;
    }

    /** Quién pelea y quién huye en ese servidor, o null. */
    /** Lo último que leyó quien puede corregir frases, o null. */
    public static Oidas oidas() {
        return oidas;
    }

    public static Vigilancia vigilancia() {
        return vigilancia;
    }

    private static void alIniciar(ServerStartedEvent evento) {
        charlas = new Charlas();
        oidas = new Oidas();
        poblacion = new Poblacion(evento.getServer());
        ambiente = new Ambiente(poblacion, charlas);
        vigilancia = new Vigilancia(poblacion);
        corazones = new Corazones(poblacion);
        mercado = new Mercado(evento.getServer());
        Archivador.cargar(poblacion);
    }

    private static void alParar(ServerStoppingEvent evento) {
        if (poblacion != null) {
            poblacion.retirarATodos();
            poblacion = null;
            charlas = null;
            ambiente = null;
            vigilancia = null;
            corazones = null;
            oidas = null;
        }
        if (mercado != null) {
            mercado.cerrarTodo();
            mercado = null;
        }
        Sesion.cerrarTodas();
        Celular.olvidarTodo();
        Subidas.olvidarTodo();
        Mensajero.olvidarTodo();
        Vecindario.olvidarTodo();
        Telefonista.olvidarTodo();
    }

    private static void enCadaTick(ServerTickEvent.Post evento) {
        if (poblacion != null) {
            poblacion.tick();
            poblacion.sentidos().tick();
            corazones.tick();
            charlas.tick();
            ambiente.tick();
            vigilancia.tick();
            mercado.tick();
            Cartero.tick(evento.getServer());
            Subidas.tick(evento.getServer());
            Vecindario.tick(evento.getServer());
            Telefonista.tick(evento.getServer());
        }
    }
}
