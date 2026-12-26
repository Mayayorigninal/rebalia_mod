package rebalia.mod.comandos;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import rebalia.mod.Ajustes;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.datos.Dia;
import rebalia.mod.datos.Guardador;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.Parecidos;
import rebalia.mod.poblacion.Archivador;
import rebalia.mod.poblacion.Poblacion;

/** «/rebalia dia»: qué día es hoy para los NPCs, y anunciar una fiesta. Lo anunciado queda en las «fechas» de su archivo. */
final class ComandoDia {
    private static final String CUAL = "cual";
    private static final String EN = "en_cuantos_dias";

    private ComandoDia() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> crear() {
        return Commands.literal("dia").requires(Comandos::administra)
                .executes(contexto -> hoy(contexto.getSource()))
                .then(Commands.literal("anunciar").then(cual(true)))
                .then(Commands.literal("cancelar").then(cual(false)));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> cual(boolean poner) {
        return Commands.argument(CUAL, StringArgumentType.word())
                .suggests((contexto, opciones) -> SharedSuggestionProvider.suggest(Comandos.poblacion().datos().dias().keySet(), opciones))
                .executes(contexto -> cambiar(contexto, 0, poner))
                .then(Commands.argument(EN, IntegerArgumentType.integer(0, 1000))
                        .executes(contexto -> cambiar(contexto, IntegerArgumentType.getInteger(contexto, EN), poner)));
    }

    private static long numero(CommandSourceStack quien) {
        return Dia.numero(Poblacion.hora(quien.getLevel()));
    }

    private static int hoy(CommandSourceStack quien) throws CommandSyntaxException {
        long hoy = numero(quien);
        var datos = Comandos.poblacion().datos();
        Comandos.decir(quien, "Hoy es el día " + hoy + nombres(datos.dias().values().stream().filter(dia -> dia.toca(hoy, "")
                && !dia.cadaQuien()).toList()));
        for (Dia dia : datos.dias().values()) {
            long proximo = hoy + 1;
            while (proximo < hoy + 1000 && !dia.toca(proximo, "")) {
                proximo++;
            }
            long quienes = datos.fichas().values().stream().filter(ficha -> ficha.jornadaDe(hoy).dia() == dia).count();
            Comandos.decir(quien, dia.id() + ": " + (dia.cadaQuien() ? "cada quien tiene el suyo" : proximo < hoy + 1000
                    ? "el próximo es el día " + proximo : "solo cuando se anuncia")
                    + (quienes == 0 ? "" : ". Hoy cambia lo que hacen " + quienes + " NPCs"));
        }
        if (datos.dias().isEmpty()) {
            Comandos.decir(quien, "Todos los días son iguales. Para uno distinto, crea un archivo en la carpeta dias/, como explica LEEME.md");
        }
        return 1;
    }

    private static String nombres(List<Dia> dias) {
        return dias.isEmpty() ? ", uno cualquiera" : ": " + String.join(", ", dias.stream().map(Dia::nombre).toList());
    }

    private static int cambiar(CommandContext<CommandSourceStack> contexto, int dentroDe, boolean poner) throws CommandSyntaxException {
        CommandSourceStack quien = contexto.getSource();
        Poblacion poblacion = Comandos.poblacion();
        String id = StringArgumentType.getString(contexto, CUAL);
        Dia dia = poblacion.datos().dias().get(id);
        if (dia == null) {
            throw Comandos.ERROR.create("No existe el día «" + id + "»" + Parecidos.pista(id, poblacion.datos().dias().keySet()));
        }
        long hoy = numero(quien);
        long fecha = hoy + dentroDe;
        var fechas = new TreeSet<>(dia.fechas());
        if (poner ? !fechas.add(fecha) : !fechas.remove(fecha)) {
            throw Comandos.ERROR.create(poner ? "El día " + fecha + " ya estaba anunciado"
                    : "El día " + fecha + " no estaba anunciado. Si se repite solo, cambia «cada» en " + dia.archivo());
        }
        fechas.removeIf(una -> una < hoy);
        try {
            guardar(quien, poblacion, dia, fechas);
        } catch (IOException error) {
            throw Comandos.ERROR.create("No se pudo escribir " + dia.archivo() + ": " + error.getMessage());
        }
        Comandos.decir(quien, dia.nombre() + (poner ? ": será " : ": ya no será ")
                + (dentroDe == 0 ? "hoy" : dentroDe == 1 ? "mañana" : "en " + dentroDe + " días") + ", el día " + fecha);
        return 1;
    }

    private static void guardar(CommandSourceStack quien, Poblacion poblacion, Dia dia, TreeSet<Long> fechas)
            throws IOException, CommandSyntaxException {
        var guardador = new Guardador(Archivador.carpeta(), Catalogo.incluido(), Ajustes.COPIAS_POR_ARCHIVO.get());
        String actual = guardador.leer(dia.archivo());
        var hoja = new Hoja(actual == null ? "" : actual);
        if (fechas.isEmpty()) {
            hoja.quitar("fechas");
        } else {
            hoja.poner(fechas.toString(), "fechas");
        }
        if (hoja.texto().isBlank()) {
            hoja.escribir(dia.nombre(), "nombre");
        }
        var resultado = guardador.guardar(dia.archivo(), Guardador.huella(actual), hoja.texto(), quien.getTextName(), poblacion.datos());
        if (resultado.fin() != Guardador.Fin.GUARDADO) {
            throw Comandos.ERROR.create(resultado.problemas().isEmpty() ? "Alguien más cambiaba ese archivo. Inténtalo otra vez"
                    : resultado.problemas().getFirst().toString());
        }
        Archivador.usar(poblacion, resultado.lectura(), true);
    }
}
