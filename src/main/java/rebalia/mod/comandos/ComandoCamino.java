package rebalia.mod.comandos;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.caminos.Grabacion;
import rebalia.mod.caminos.Sesion;
import rebalia.mod.mente.Necesidad;

/** «/rebalia camino»: marcar caminos caminando, sin escribir coordenadas. */
final class ComandoCamino {
    private static final String NOMBRE = "nombre";

    private ComandoCamino() {
    }

    /** Un paso de la sesión. Devuelve lo que se le dice al jugador. */
    private interface Accion {
        String hacer(Sesion sesion, ServerPlayer jugador, String nombre) throws IOException;
    }

    static LiteralArgumentBuilder<CommandSourceStack> crear() {
        return Commands.literal("camino").requires(Comandos::administra)
                .then(Commands.literal("editar").then(Commands.argument(NOMBRE, StringArgumentType.greedyString())
                        .suggests((contexto, opciones) -> SharedSuggestionProvider.suggest(Comandos.poblacion().datos()
                                .archivosDeCaminos().stream().map(a -> a.replaceAll("^caminos/|\\.ya?ml$", "")), opciones))
                        .executes(ComandoCamino::editar)))
                .then(Commands.literal("listo").executes(ComandoCamino::listo))
                .then(Commands.literal("deshacer").executes(contexto -> en(contexto, "", (sesion, jugador, nada) -> {
                    sesion.deshacer();
                    return "Deshecho el último cambio";
                })))
                .then(Commands.literal("techos").executes(contexto -> en(contexto, "", (sesion, jugador, nada) -> {
                    int cambiaron = sesion.techos(jugador);
                    return cambiaron == 0 ? "Los techos ya estaban bien anotados" : "Cambió el techo de " + cambiaron + " puntos";
                })))
                .then(conPunto("punto", (sesion, jugador, punto) -> {
                    sesion.punto(jugador, punto);
                    return "«" + punto + "» queda aquí";
                }))
                .then(conPunto("mirar", (sesion, jugador, punto) -> {
                    sesion.mirar(jugador, punto);
                    return "Quien llegue a «" + punto + "» mirará hacia allá";
                }))
                .then(Commands.literal("sirve_para").then(Commands.argument(NOMBRE, StringArgumentType.greedyString())
                        .suggests((contexto, opciones) -> {
                            String resto = opciones.getRemaining();
                            int espacio = resto.lastIndexOf(' ');
                            if (espacio < 0) {
                                return SharedSuggestionProvider.suggest(Comandos.poblacion().datos().caminos().nombres(), opciones);
                            }
                            return SharedSuggestionProvider.suggest(
                                    Stream.concat(Necesidad.nombres().stream(), Stream.of("nada")),
                                    opciones.createOffset(opciones.getStart() + espacio + 1));
                        })
                        .executes(contexto -> en(contexto, StringArgumentType.getString(contexto, NOMBRE), (sesion, jugador, escritos) -> {
                            String[] partes = escritos.strip().split("\\s+");
                            String punto = partes[0];
                            List<String> necesidades = partes.length > 1 ? List.of(partes).subList(1, partes.length) : List.of();
                            List<String> limpias = necesidades.stream()
                                    .filter(una -> !una.isBlank() && !una.equals("nada") && !una.equals("ninguna"))
                                    .distinct().toList();
                            sesion.sirvePara(jugador, punto, necesidades);
                            return limpias.isEmpty() ? "«" + punto + "» ya no tiene «sirve_para»"
                                    : "«" + punto + "» ahora sirve para: " + String.join(", ", limpias);
                        }))))
                .then(conPunto("borrar", (sesion, jugador, punto) -> {
                    sesion.borrar(jugador, punto);
                    return "«" + punto + "» borrado. Los caminos que pasaban por ahí siguen de largo";
                }))
                .then(conPunto("unir", (sesion, jugador, escritos) -> {
                    List<String> puntos = List.of(escritos.strip().split("\\s+"));
                    sesion.unir(jugador, puntos);
                    return "Unidos" + aviso(sesion.estorbados(jugador, puntos));
                }))
                .then(conPunto("grabar", (sesion, jugador, punto) -> {
                    sesion.grabar(jugador, punto);
                    return "Grabando desde «" + punto + "». Camina al otro lugar y escribe /rebalia camino terminar <nombre>";
                }).executes(contexto -> en(contexto, "", (sesion, jugador, nada) -> {
                    sesion.grabar(jugador, "");
                    return "Grabando. Camina hasta el final de la calle y escribe /rebalia camino terminar";
                })))
                .then(conPunto("terminar", (sesion, jugador, punto) -> {
                    return guardado(sesion, jugador, punto);
                }).executes(contexto -> en(contexto, "", ComandoCamino::guardado)));
    }

    private static String guardado(Sesion sesion, ServerPlayer jugador, String hasta) throws IOException {
        Grabacion.Resultado camino = sesion.terminar(jugador, hasta);
        String ancho = camino.ancho() == 0 ? "" : " de " + Math.round(camino.ancho()) + " bloques de ancho";
        String dicho = camino.carrilDe() != null
                ? "Es otro carril de la calle de «" + camino.carrilDe() + "». Queda como una sola calle" + ancho
                : "Camino guardado" + (hasta.isEmpty() ? "" : " hasta «" + hasta + "»") + ancho + " con " + camino.puntos().size() + " puntos";
        return dicho + (camino.cruces() == 0 ? "" : camino.cruces() == 1 ? ". Se unió con la calle que cruza"
                : ". Se unió con las " + camino.cruces() + " calles que cruza") + aviso(sesion.estorbados(jugador, camino.puntos()));
    }

    private static String aviso(List<String> estorbados) {
        return estorbados.isEmpty() ? "" : ", pero no se puede ir y volver entre " + String.join(", ", estorbados)
                + ". Quita lo que estorba o marca un punto en medio";
    }

    /** Los nombres pueden llevar acentos, que un argumento de una palabra no acepta. */
    private static LiteralArgumentBuilder<CommandSourceStack> conPunto(String verbo, Accion accion) {
        RequiredArgumentBuilder<CommandSourceStack, String> nombre =
                Commands.argument(NOMBRE, StringArgumentType.greedyString()).suggests((contexto, opciones) -> {
                    int ultimaPalabra = opciones.getInput().lastIndexOf(' ') + 1;
                    return SharedSuggestionProvider.suggest(Comandos.poblacion().datos().caminos().nombres(),
                            opciones.createOffset(Math.max(opciones.getStart(), ultimaPalabra)));
                });
        return Commands.literal(verbo).then(nombre.executes(contexto ->
                en(contexto, StringArgumentType.getString(contexto, NOMBRE), accion)));
    }

    private static int editar(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException {
        String archivo = StringArgumentType.getString(contexto, NOMBRE);
        try {
            Sesion.abrir(contexto.getSource().getPlayerOrException(), Comandos.poblacion(), archivo);
        } catch (IllegalStateException error) {
            throw Comandos.ERROR.create(error.getMessage());
        }
        Comandos.decir(contexto.getSource(), "Lo nuevo irá a caminos/" + archivo + ".yml. Párate en un lugar y escribe "
                + "/rebalia camino grabar <nombre>, camina, y /rebalia camino terminar <otro>. Al acabar, /rebalia camino listo");
        Comandos.decir(contexto.getSource(), Component.literal("Verde: se puede ir y volver. Rojo: algo estorba "
                + "o un escalón pasa de un bloque. Amarillo: puntos.").withStyle(ChatFormatting.GRAY));
        return 1;
    }

    private static int listo(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException {
        boolean habia = Sesion.cerrar(contexto.getSource().getPlayerOrException());
        Comandos.decir(contexto.getSource(), habia ? "Todo quedó guardado" : "No estabas marcando caminos");
        return habia ? 1 : 0;
    }

    private static int en(CommandContext<CommandSourceStack> contexto, String nombre, Accion accion)
            throws CommandSyntaxException {
        ServerPlayer jugador = contexto.getSource().getPlayerOrException();
        Sesion sesion = Sesion.de(jugador);
        if (sesion == null) {
            throw Comandos.ERROR.create("Primero di en qué archivo van: /rebalia camino editar <nombre>");
        }
        try {
            Comandos.decir(contexto.getSource(), accion.hacer(sesion, jugador, nombre));
            return 1;
        } catch (IllegalStateException error) {
            throw Comandos.ERROR.create(error.getMessage());
        } catch (IOException error) {
            throw Comandos.ERROR.create("No se pudo escribir el archivo: " + error.getMessage());
        }
    }
}
