package rebalia.mod.charla;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Hora;
import rebalia.mod.dialogo.AlDecirlo;
import rebalia.mod.dialogo.Conversacion;
import rebalia.mod.dialogo.Historial;
import rebalia.mod.dialogo.Parte;
import rebalia.mod.dialogo.Situacion;
import rebalia.mod.dialogo.Trozo;
import rebalia.mod.editor.Editores;
import rebalia.mod.mente.Perfil;
import rebalia.mod.poblacion.Vecino;

/** Le enseña a cada jugador quién es el vecino con quien habla y lo que se han dicho. */
public final class Recordador {
    private Recordador() {
    }

    /** La persona, y no solo su lugar: a quien lo reemplace no le tocan sus pláticas. */
    private static String clave(Vecino vecino) {
        return vecino.poblacion().mentes().pueblo().personaDe(vecino.ficha().id());
    }

    // ---- Anotar ----

    /** Lo que dijeron en esa charla. */
    static void anotar(Charla charla, List<Conversacion.Dicho> dichos) {
        long hora = ahora(charla.jugador);
        guardar(charla.jugador, charla.vecino, dichos.stream().filter(uno -> !uno.trozos().isEmpty())
                .map(uno -> new Historial.Linea(charla.nombre(uno), hora, uno.partes(), escritas(uno.trozos()), estaba(charla, uno))).toList());
    }

    /** Lo que le contestó el jugador. */
    static void contesto(Charla charla, String texto) {
        if (!texto.isEmpty()) {
            guardar(charla.jugador, charla.vecino, List.of(new Historial.Linea(ahora(charla.jugador), Parte.dicho(texto))));
        }
    }

    /** Lo que le dijo al verlo pasar. */
    static void saludo(ServerPlayer jugador, Vecino vecino, List<Trozo> trozos) {
        guardar(jugador, vecino, List.of(new Historial.Linea(vecino.ficha().nombre(), ahora(jugador), Trozo.partes(trozos), escritas(trozos),
                AlDecirlo.con(AlDecirlo.comoEsta(vecino.poblacion().mentes().interior(vecino, jugador)), trozos))));
    }

    /** Algo que pasó de verdad entre los dos. Si están hablando, también lo verá en la ventana. */
    public static void ocurrio(ServerPlayer jugador, Vecino vecino, String que) {
        Parte una = Parte.evento(que, "");
        ocurrio(jugador, vecino, List.of(una));
        RebaliaMod.charlas().ocurrio(jugador, vecino, una);
    }

    static void ocurrio(ServerPlayer jugador, Vecino vecino, List<Parte> todo) {
        todo.forEach(una -> jugador.getData(Registros.HISTORIAL).ocurrio(clave(vecino), vecino.ficha().nombre(), ahora(jugador), una, Ajustes.HISTORIAL.get()));
    }

    private static void guardar(ServerPlayer jugador, Vecino vecino, List<Historial.Linea> lineas) {
        jugador.getData(Registros.HISTORIAL).anotar(clave(vecino), vecino.ficha().nombre(), lineas, Ajustes.HISTORIAL.get());
    }

    private static List<Historial.Escrita> escritas(List<Trozo> trozos) {
        return trozos.stream().map(uno -> new Historial.Escrita(uno.origen(), uno.original())).toList();
    }

    private static List<Perfil.Dato> estaba(Charla charla, Conversacion.Dicho dicho) {
        Vecino otro = dicho.quien() == null ? null : charla.quienDice(dicho);
        return AlDecirlo.con(otro == null ? dicho.estaba() : AlDecirlo.comoEsta(otro.poblacion().mentes().interior(otro, charla.jugador)), dicho.trozos());
    }

    /** En qué momento de la charla lo dijo. Se pide ya anotado. */
    static Situacion situacion(Charla charla, Conversacion.Dicho dicho) {
        var suyo = charla.jugador.getData(Registros.HISTORIAL).con(clave(charla.vecino));
        List<Historial.Linea> lineas = suyo == null ? List.of() : suyo.lineas();
        for (int i = lineas.size() - 1; i >= 0; i--) {
            if (lineas.get(i).partes().equals(dicho.partes())) {
                return Situacion.de(lineas, i);
            }
        }
        // Si el historial está apagado, al menos cómo se sentía.
        return Situacion.de(List.of(), estaba(charla, dicho));
    }

    static Situacion alAire(ServerPlayer jugador, Vecino vecino, List<Trozo> trozos) {
        return !Editores.puede(jugador) ? Situacion.NADA
                : Situacion.de(List.of(), AlDecirlo.con(AlDecirlo.comoEsta(vecino.poblacion().mentes().interior(vecino, jugador)), trozos));
    }

    private static long ahora(ServerPlayer jugador) {
        return MemoriaGuardada.ahora(jugador.server).hora();
    }

    // ---- Enseñar ----

    /** @param clave la de un personaje, o "" para la lista de todos */
    public static void pedir(ServerPlayer jugador, String clave) {
        if (RebaliaMod.oidas() == null) {
            return;
        }
        // Quien lee lo de antes no está dejando a nadie con la palabra en la boca.
        RebaliaMod.charlas().sigueAhi(jugador);
        long ahora = ahora(jugador);
        Historial suyo = jugador.getData(Registros.HISTORIAL);
        Historial.Personaje quien = clave.isEmpty() ? null : suyo.con(clave);
        if (clave.isEmpty()) {
            PacketDistributor.sendToPlayer(jugador, new RedDeVecinos.Conocidos(suyo.todos().stream().map(uno -> new RedDeVecinos.Conocido(uno.clave(),
                    uno.nombre(), cuando(uno.lineas().getLast().hora(), ahora), uno.lineas().size())).toList()));
            return;
        }
        List<Historial.Linea> lineas = quien == null ? List.of() : quien.lineas();
        List<List<Oidas.Oida>> corregibles = RebaliaMod.oidas().leer(jugador, lineas);
        boolean edita = Editores.puede(jugador);
        List<RedDeVecinos.Linea> todas = new ArrayList<>();
        for (int i = 0; i < lineas.size(); i++) {
            Historial.Linea una = lineas.get(i);
            todas.add(new RedDeVecinos.Linea(tipo(una), una.quien(), cuando(una.hora(), ahora), Formato.leer(una.partes(), jugador.registryAccess()),
                    corregibles.isEmpty() ? List.of() : corregibles.get(i).stream().map(RedDeFrases.Trozo::de).toList(),
                    una.estaba().stream().filter(uno -> edita || !uno.icono().equals(AlDecirlo.PORQUE)).map(RedDeVecinos.Dato::de).toList()));
        }
        PacketDistributor.sendToPlayer(jugador, new RedDeVecinos.Historial(clave, quien == null ? "" : quien.nombre(), todas));
    }

    private static String tipo(Historial.Linea una) {
        return una.tiene(Parte.Clase.EVENTO) ? "evento" : una.quien().isEmpty() ? "jugador" : una.tiene(Parte.Clase.RUMOR) ? "rumor" : "dicho";
    }

    /** «Ayer, 8:05». */
    private static String cuando(long hora, long ahora) {
        long dias = Math.floorDiv(ahora, (long) Hora.DIA) - Math.floorDiv(hora, (long) Hora.DIA);
        return (dias <= 0 ? "Hoy" : dias == 1 ? "Ayer" : "Hace " + dias + " días") + ", " + Hora.deTicks(hora);
    }

    static RedDeVecinos.DeQuien deQuien(Charla charla, int turno, List<Component> ocurrido) {
        Vecino vecino = charla.vecino;
        Ficha ficha = vecino.ficha();
        List<RedDeVecinos.Dato> datos = new ArrayList<>();
        datos.add(new RedDeVecinos.Dato("trabajo", true, trabajo(ficha), List.of()));
        var interior = charla.contexto.interior();
        if (interior != null) {
            Perfil.de(interior, ficha.alma().edad()).forEach(uno -> datos.add(RedDeVecinos.Dato.de(uno)));
        }
        return new RedDeVecinos.DeQuien(turno, clave(vecino), vecino.cuerpo() == null ? -1 : vecino.cuerpo().getId(), ficha.nombre(), datos, ocurrido);
    }

    private static String trabajo(Ficha ficha) {
        if (!ficha.titulo().isEmpty()) {
            return ficha.titulo();
        }
        return ficha.pasos().stream().anyMatch(paso -> paso.actividad() == Actividad.TRABAJAR) ? "Trabaja en el pueblo" : "Sin trabajo";
    }
}
