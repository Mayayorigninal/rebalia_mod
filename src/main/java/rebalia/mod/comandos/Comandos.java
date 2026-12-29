package rebalia.mod.comandos;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Problema;
import rebalia.mod.dialogo.RevisionDeDialogos;
import rebalia.mod.poblacion.Archivador;
import rebalia.mod.poblacion.Poblacion;

/** Todo lo que se escribe después de /rebalia. Salvo «version», «cartas», «historial», «responder», «editar», «celular» y «frase», es para quien administra el servidor. */
public final class Comandos {
    static final DynamicCommandExceptionType ERROR =
            new DynamicCommandExceptionType(mensaje -> Component.literal(mensaje.toString()));
    private static final int PROBLEMAS_VISIBLES = 12;

    private Comandos() {
    }

    public static void registrar(CommandDispatcher<CommandSourceStack> despachador, String version) {
        despachador.register(Commands.literal("rebalia")
                .executes(contexto -> ayuda(contexto.getSource()))
                .then(Commands.literal("version").executes(contexto -> {
                    // El texto de respaldo sirve a quien entra sin tener el mod instalado.
                    contexto.getSource().sendSuccess(() -> Component.translatableWithFallback(
                            "rebalia_mod.comando.version", "Rebalia Mod %s", version), false);
                    return 1;
                }))
                .then(Commands.literal("recargar").requires(Comandos::administra)
                        .executes(contexto -> recargar(contexto.getSource())))
                .then(ComandoEditar.crear())
                .then(ComandoEditar.crearEditores())
                .then(ComandoCelular.crear())
                .then(ComandoFrase.crear())
                .then(ComandoFrase.historial())
                .then(ComandoConsumo.crear())
                .then(ComandoNpc.crear())
                .then(ComandoMente.crear())
                .then(ComandoDia.crear())
                .then(ComandoMemoria.crear())
                .then(ComandoMision.crear())
                .then(ComandoCarta.crear())
                .then(ComandoCarta.leer())
                .then(ComandoDinero.crear())
                .then(ComandoResponder.crear())
                .then(ComandoCamino.crear())
                .then(ComandoPrueba.crear()));
    }

    /** Lo que ese jugador puede escribir, con una línea por comando. */
    private static int ayuda(CommandSourceStack quien) {
        if (!administra(quien)) {
            decir(quien, (ComandoEditar.puede(quien) ? "/rebalia editar: crear y cambiar NPCs\n/rebalia celular: caminos, casas y vecinos desde un celular\n/rebalia frase: corregir lo último que oíste decir a un NPC\n" : "")
                    + "/rebalia historial: lo que has hablado con cada NPC\n/rebalia cartas: las que te mandaron los NPCs\n/rebalia version: qué versión del mod tiene el servidor");
            return 1;
        }
        decir(quien, """
                /rebalia editar: crear y cambiar NPCs en una ventana
                /rebalia celular: marcar caminos, reconocer casas con la cámara y ver vecinos, desde un celular
                /rebalia historial: lo que has hablado con cada NPC
                /rebalia frase: corregir lo último que oíste decir a un NPC, o marcar que no te gusta
                /rebalia editores: quién más puede usarla
                /rebalia recargar: vuelve a leer los archivos de los NPCs
                /rebalia npc lista, dia, ir, hablar: quién es quién, qué hace hoy, llegar con él y probar su diálogo
                /rebalia npc difuntos, revivir, reemplazar: quién murió, traerlo de vuelta o que llegue otro
                /rebalia mente ver, pueblo, sentir, olvidar_todo: qué siente cada quien, cómo está el pueblo y provocar un suceso
                /rebalia dia: qué día es hoy, y anunciar uno especial como una fiesta
                /rebalia memoria: lo que los NPCs recuerdan de un jugador
                /rebalia mision: en qué va cada misión de un jugador, y cambiarlo
                /rebalia carta: mandarle a un jugador una carta de cartas/
                /rebalia dinero: ver, dar, quitar o poner dinero en la cuenta de un jugador, y surtir una tienda
                /rebalia camino: marcar por dónde caminan
                /rebalia consumo: cuánto tiempo del servidor usan
                /rebalia prueba: un pueblo inventado, para un mundo de prueba
                /rebalia version
                Cómo se escriben los archivos: config/rebalia_mod/LEEME.md""");
        return 1;
    }

    static boolean administra(CommandSourceStack quien) {
        return quien.hasPermission(Commands.LEVEL_GAMEMASTERS);
    }

    static Poblacion poblacion() throws CommandSyntaxException {
        Poblacion poblacion = RebaliaMod.poblacion();
        if (poblacion == null) {
            throw ERROR.create("El servidor todavía está iniciando");
        }
        return poblacion;
    }

    static void decir(CommandSourceStack a, MutableComponent texto) {
        a.sendSuccess(() -> texto, false);
    }

    static void decir(CommandSourceStack a, String texto) {
        decir(a, Component.literal(texto));
    }

    /** Vuelve a leer los archivos y enseña lo que está mal escrito, con el archivo y la línea. */
    static int recargar(CommandSourceStack quien) throws CommandSyntaxException {
        Poblacion poblacion = poblacion();
        List<Problema> problemas = Archivador.cargar(poblacion);
        for (Problema problema : problemas.subList(0, Math.min(problemas.size(), PROBLEMAS_VISIBLES))) {
            decir(quien, Component.literal(problema.toString())
                    .withStyle(problema.grave() ? ChatFormatting.RED : ChatFormatting.YELLOW));
        }
        if (problemas.size() > PROBLEMAS_VISIBLES) {
            decir(quien, "… y " + (problemas.size() - PROBLEMAS_VISIBLES) + " más. Están todos en el registro del servidor.");
        }
        var datos = poblacion.datos();
        decir(quien, Component.literal(datos.fichas().size() + " NPCs, " + datos.agendas().size() + " agendas, "
                + RevisionDeDialogos.todos(datos).size() + " diálogos y " + datos.caminos().puntos().size() + " puntos" + (problemas.isEmpty() ? ", sin errores" : ""))
                .withStyle(ChatFormatting.GREEN));
        return datos.fichas().size();
    }
}
