package rebalia.mod.celular;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.commands.Commands;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.caminos.Sesion;
import rebalia.mod.casas.Casa;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Hora;
import rebalia.mod.datos.Posicion;
import rebalia.mod.editor.Editores;
import rebalia.mod.editor.Mesa;
import rebalia.mod.mercado.Caja;
import rebalia.mod.mercado.Dinero;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.poblacion.Vecino;
import rebalia.mod.rutina.Plan;
import rebalia.mod.rutina.QueHace;
import rebalia.mod.rutina.Tramo;

/** Lo que el celular hace en el servidor. Lo que llega no se cree: cada vez se comprueba el permiso y que la opción exista. */
public final class Celular {
    private static final Map<UUID, Camara.Toma> TOMAS = new HashMap<>();
    public static final String SIN_CELULAR = "Necesitas llevar tu celular contigo";
    private static int fotos;

    private Celular() {
    }

    /** Algo que puede salir mal con un motivo que se le dice al jugador. */
    private interface Tarea {
        void hacer(Poblacion poblacion) throws IOException;
    }

    private static void hacer(ServerPlayer jugador, Tarea tarea) {
        if (RebaliaMod.poblacion() == null) {
            return;
        }
        if (!Editores.puede(jugador)) {
            decir(jugador, "El modo edición es de quien arma el pueblo. Pide permiso a quien administra el servidor", true);
            return;
        }
        try {
            tarea.hacer(RebaliaMod.poblacion());
        } catch (IllegalStateException noSePuede) {
            decir(jugador, noSePuede.getMessage(), true);
        } catch (IOException error) {
            decir(jugador, "No se pudo escribir el archivo: " + error.getMessage(), true);
        }
    }

    static void decir(ServerPlayer jugador, String texto, boolean esError) {
        mandar(jugador, new RedDelCelular.Noticia(Character.toUpperCase(texto.charAt(0)) + texto.substring(1), esError));
    }

    private static void mandar(ServerPlayer jugador, CustomPacketPayload mensaje) {
        PacketDistributor.sendToPlayer(jugador, mensaje);
    }

    public static void abrir(ServerPlayer jugador) {
        mandar(jugador, new RedDelCelular.Abrir(Editores.puede(jugador)));
    }

    /** Si lo lleva consigo. Sin él no se publica, no se escribe ni se llama. */
    public static boolean lleva(ServerPlayer jugador) {
        return jugador.getInventory().contains(objeto -> objeto.is(Registros.CELULAR.get()));
    }

    // ---- Banco ----

    /** @param para a quién le manda de su cuenta, o null si solo quiere ver cuánto tiene */
    public static void banco(ServerPlayer jugador, String para, long cantidad) {
        if (RebaliaMod.mercado() == null) {
            return;
        }
        String motivo = null;
        if (para != null) {
            motivo = lleva(jugador) ? RebaliaMod.mercado().mandar(jugador, para, cantidad) : SIN_CELULAR;
        }
        long saldo = jugador.getData(Registros.CUENTA).saldo();
        String dicho = para == null ? "" : motivo == null ? "Mandaste " + Dinero.texto(cantidad) + " a " + para.strip() : motivo;
        mandar(jugador, new RedDelCelular.Banco(saldo, Dinero.texto(saldo), Dinero.texto(Caja.tiene(jugador) - saldo), dicho, motivo != null));
    }

    public static void olvidar(ServerPlayer jugador) {
        TOMAS.remove(jugador.getUUID());
    }

    public static void olvidarTodo() {
        TOMAS.clear();
    }

    // ---- Cámara ----

    public static void foto(ServerPlayer jugador) {
        hacer(jugador, poblacion -> {
            Camara.Toma toma = Camara.tomar(jugador, ++fotos);
            TOMAS.put(jugador.getUUID(), toma);
            mandar(jugador, toma.visto());
        });
    }

    public static void elegir(ServerPlayer jugador, int foto, int opcion, String dato) {
        hacer(jugador, poblacion -> {
            Camara.Toma toma = TOMAS.get(jugador.getUUID());
            if (toma == null || toma.visto().foto() != foto || !toma.acciones().containsKey(opcion)) {
                throw new IllegalStateException("Esa foto ya es vieja. Toma otra");
            }
            toma.acciones().get(opcion).accept(dato);
        });
    }

    /** Mientras se guarda, esa foto ya no sirve: así dos clics seguidos no guardan dos casas. */
    static void gastarFoto(ServerPlayer jugador) {
        TOMAS.remove(jugador.getUUID());
    }

    /** Vuelve a mirar lo mismo después de guardar, para seguir desde ahí con lo que ahora se puede hacer. */
    static void mirarOtraVez(ServerPlayer jugador) {
        if (!jugador.hasDisconnected()) {
            foto(jugador);
        }
    }

    // ---- Aplicaciones ----

    public static void pedir(ServerPlayer jugador, int cual) {
        if (cual < 0 || cual >= RedDelCelular.Aplicacion.values().length) {
            return;
        }
        hacer(jugador, poblacion -> mandar(jugador, switch (RedDelCelular.Aplicacion.values()[cual]) {
            case CAMINOS -> trazo(jugador, "", false);
            case VECINOS -> vecinos(jugador, poblacion);
            case CASAS -> casas(jugador, poblacion.datos());
            case AVISOS -> new RedDelCelular.Avisos(Revisor.avisos(jugador, poblacion));
            case MAPA -> Cartografo.mapa(jugador, poblacion);
        }));
    }

    static Tramo ahora(Vecino vecino) {
        ServerLevel nivel = vecino.poblacion().nivel(vecino);
        long hora = Poblacion.hora(nivel);
        return vecino.plan(hora, Poblacion.ritmo(nivel)).tramo(hora);
    }

    static Posicion donde(Vecino vecino, ServerLevel nivel) {
        var cuerpo = vecino.cuerpo();
        Posicion p = vecino.dondeLeToca(Poblacion.hora(nivel), Poblacion.ritmo(nivel));
        return cuerpo == null ? p : p.poner(cuerpo.getX(), cuerpo.getY(), cuerpo.getZ(), cuerpo.getYRot());
    }

    private static RedDelCelular.Vecinos vecinos(ServerPlayer jugador, Poblacion poblacion) {
        Datos datos = poblacion.datos();
        List<RedDelCelular.Vecino> todos = new ArrayList<>();
        for (Vecino vecino : poblacion.vecinos()) {
            ServerLevel nivel = poblacion.nivel(vecino);
            var ficha = vecino.ficha();
            String hace = "Su mundo no existe";
            int aCuanto = -1;
            if (nivel != null) {
                long hora = Poblacion.hora(nivel);
                Plan plan = vecino.plan(hora, Poblacion.ritmo(nivel));
                hace = vecino.falta() ? "Murió" : QueHace.de(ficha, plan.tramo(hora), !plan.yaLlego(plan.tramo(hora), hora));
                Posicion p = donde(vecino, nivel);
                aCuanto = nivel == jugador.serverLevel() ? (int) Math.sqrt(jugador.distanceToSqr(p.x, p.y, p.z)) : -1;
            }
            var hogar = datos.casas().de(ficha.id());
            todos.add(new RedDelCelular.Vecino(ficha.id(), ficha.nombre(), hace, casaDe(datos, hogar.vive(), "").orElse(""),
                    casaDe(datos, hogar.trabaja(), "").orElse(""), aCuanto));
        }
        todos.sort(porCercania(RedDelCelular.Vecino::aCuanto));
        return new RedDelCelular.Vecinos(todos);
    }

    private static <T> Comparator<T> porCercania(Function<T, Integer> aCuanto) {
        return Comparator.comparingInt(uno -> aCuanto.apply(uno) < 0 ? Integer.MAX_VALUE : aCuanto.apply(uno));
    }

    static Optional<String> casaDe(Datos datos, String id, String antes) {
        return Optional.ofNullable(id == null ? null : datos.casas().todas().get(id)).map(casa -> antes + casa.nombre());
    }

    private static RedDelCelular.Casas casas(ServerPlayer jugador, Datos datos) {
        String mundo = jugador.level().dimension().location().toString();
        List<RedDelCelular.UnaCasa> todas = new ArrayList<>();
        for (Casa casa : datos.casas().todas().values()) {
            var punto = datos.caminos().punto(casa.id());
            todas.add(new RedDelCelular.UnaCasa(casa.id(), casa.nombre(), casa.cupo(),
                    datos.casas().vivenEn(casa.id()).stream().map(Casero::nombre).toList(), datos.casas().trabajanEn(casa.id()).stream().map(Casero::nombre).toList(),
                    casa.mundo().equals(mundo) ? (int) Math.sqrt(jugador.distanceToSqr(punto.x(), punto.y(), punto.z())) : -1));
        }
        todas.sort(porCercania(RedDelCelular.UnaCasa::aCuanto));
        return new RedDelCelular.Casas(todas);
    }

    public static void hacerCon(ServerPlayer jugador, String npc, int que) {
        if (que < 0 || que >= RedDelCelular.ConVecino.values().length) {
            return;
        }
        hacer(jugador, poblacion -> {
            Vecino vecino = poblacion.vecino(npc);
            ServerLevel nivel = vecino == null ? null : poblacion.nivel(vecino);
            if (nivel == null) {
                throw new IllegalStateException("Ese vecino ya no está");
            }
            switch (RedDelCelular.ConVecino.values()[que]) {
                case RUTINA -> mandar(jugador, rutina(vecino, nivel));
                case EDITAR -> Mesa.abrir(jugador, poblacion.datos().archivoDelNpc(npc));
                case IR -> {
                    if (!jugador.hasPermissions(Commands.LEVEL_GAMEMASTERS)) {
                        throw new IllegalStateException("Solo quien administra el servidor puede aparecer junto a alguien");
                    }
                    Posicion p = donde(vecino, nivel);
                    jugador.teleportTo(nivel, p.x, p.y, p.z, p.giro, 0);
                }
            }
        });
    }

    private static RedDelCelular.Rutina rutina(Vecino vecino, ServerLevel nivel) {
        long hora = Poblacion.hora(nivel);
        Plan plan = vecino.plan(hora, Poblacion.ritmo(nivel));
        Tramo ahora = plan.tramo(hora);
        List<RedDelCelular.Rato> ratos = new ArrayList<>();
        for (Tramo tramo : plan.tramos()) {
            var destino = tramo.destino();
            ratos.add(new RedDelCelular.Rato(Hora.deTicks((long) plan.comienzo() + tramo.inicio()), tramo.actividad().nombre(),
                    destino.seLlama() == null ? destino.nombre() : destino.seLlama(), tramo == ahora));
        }
        return new RedDelCelular.Rutina(vecino.ficha().id(), vecino.ficha().nombre(), ratos);
    }

    // ---- Caminos ----

    private static RedDelCelular.Trazo trazo(ServerPlayer jugador, String dicho, boolean esError) {
        Sesion sesion = Sesion.de(jugador);
        return new RedDelCelular.Trazo(sesion != null, sesion != null && sesion.grabando(), dicho, esError);
    }

    public static void trazar(ServerPlayer jugador, int cual, String dato) {
        if (cual < 0 || cual >= RedDelCelular.Paso.values().length) {
            return;
        }
        hacer(jugador, poblacion -> {
            RedDelCelular.Paso paso = RedDelCelular.Paso.values()[cual];
            if (paso == RedDelCelular.Paso.OCULTAR) {
                Sesion.cerrar(jugador);
                mandar(jugador, trazo(jugador, "", false));
                return;
            }
            if (Sesion.de(jugador) == null) {
                String mundo = jugador.level().dimension().location().toString();
                Sesion.abrir(jugador, poblacion, "calles" + (mundo.equals("minecraft:overworld") ? "" : "_" + mundo.replaceAll("[^a-z0-9]+", "_")));
            }
            Sesion sesion = Sesion.de(jugador);
            String lugar = dato.strip().replace(' ', '_');
            try {
                String dicho = switch (paso) {
                    case GRABAR -> {
                        sesion.grabar(jugador, lugar);
                        yield "Camina por la calle hasta el final. Con una pasada basta";
                    }
                    case TERMINAR -> sesion.terminarYContar(jugador, lugar);
                    case CANCELAR -> {
                        sesion.cancelar();
                        yield "No se guardó";
                    }
                    case DESHACER -> {
                        sesion.deshacer();
                        yield "Deshecho el último cambio";
                    }
                    default -> "";
                };
                mandar(jugador, trazo(jugador, dicho, false));
            } catch (IllegalStateException noSePuede) {
                mandar(jugador, trazo(jugador, noSePuede.getMessage(), true));
            }
        });
    }
}
