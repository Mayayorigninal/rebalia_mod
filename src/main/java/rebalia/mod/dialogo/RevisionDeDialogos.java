package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Parecidos;
import rebalia.mod.datos.Problema;
import rebalia.mod.dinero.LectorDeTienda;
import rebalia.mod.mente.Fe;
import rebalia.mod.mente.Respuesta;

/** Busca en los diálogos, repertorios, tiendas y cartas nombres de otros archivos que no existen, y recuerdos que nadie anota. */
public final class RevisionDeDialogos {
    private RevisionDeDialogos() {
    }

    /** Los de dialogos/ y los escritos dentro de npcs/. */
    public static Collection<Dialogo> todos(Datos datos) {
        Map<String, Dialogo> todos = new TreeMap<>();
        datos.dialogos().values().forEach(dialogo -> todos.put(dialogo.archivo(), dialogo));
        todos.put(datos.reglas().dialogo().archivo(), datos.reglas().dialogo());
        datos.fichas().values().stream().filter(ficha -> ficha.dialogo() != null)
                .forEach(ficha -> todos.put(ficha.dialogo().archivo(), ficha.dialogo()));
        return todos.values();
    }

    /** Los diálogos, los repertorios, las tiendas, las cartas y a quién ataca cada NPC. */
    public static Collection<Escrito> escritos(Datos datos) {
        List<Escrito> escritos = new ArrayList<>(todos(datos));
        Map<String, Repertorio> repertorios = new TreeMap<>();
        datos.repertorios().values().forEach(uno -> repertorios.put(uno.archivo(), uno));
        datos.fichas().values().forEach(ficha -> ficha.repertorios().forEach(uno -> repertorios.put(uno.archivo(), uno)));
        escritos.addAll(repertorios.values());
        escritos.addAll(datos.reglas().archivosDePiezas().values());
        escritos.addAll(datos.tiendas().values());
        escritos.addAll(datos.cartas().values());
        datos.fichas().values().stream().filter(ficha -> ficha.combate() != null).forEach(ficha -> escritos.add(ficha.combate()));
        return escritos;
    }

    public static List<Problema> avisos(Datos datos) {
        Collection<Escrito> escritos = escritos(datos);
        Set<String> anotadas = escritos.stream().flatMap(uno -> uno.menciones().de(Menciones.Tipo.ANOTA))
                .map(Menciones.Mencion::nombre).collect(Collectors.toSet());
        List<Problema> avisos = new ArrayList<>();
        Set<String> tiendas = new TreeSet<>(datos.tiendas().keySet());
        tiendas.addAll(List.of(LectorDeTienda.CAJERO, LectorDeTienda.LA_SUYA));
        Set<String> iniciadas = escritos.stream().flatMap(uno -> uno.menciones().de(Menciones.Tipo.INICIA))
                .map(Menciones.Mencion::nombre).collect(Collectors.toSet());
        Set<String> fes = new TreeSet<>(datos.reglas().costumbres().fes().keySet());
        fes.add(Fe.NINGUNA);
        Set<String> acciones = new TreeSet<>(datos.reglas().costumbres().acciones().keySet());
        acciones.addAll(Respuesta.nombres());
        for (Escrito dialogo : escritos) {
            faltan(avisos, dialogo, Menciones.Tipo.TIENDA, tiendas, "no existe la tienda «%s»%s. Se escriben en tiendas/");
            faltan(avisos, dialogo, Menciones.Tipo.CARTA, datos.cartas().keySet(), "no existe la carta «%s»%s. Se escriben en cartas/");
            faltan(avisos, dialogo, Menciones.Tipo.NPC, datos.fichas().keySet(), "no existe el NPC «%s»%s");
            faltan(avisos, dialogo, Menciones.Tipo.HECHO, datos.reglas().hechos().keySet(), "no existe el suceso «%s»%s. Se escriben en mente/sucesos/");
            faltan(avisos, dialogo, Menciones.Tipo.FE, fes, "no existe la fe «%s»%s. Se escriben en mente/fes.yml");
            faltan(avisos, dialogo, Menciones.Tipo.ACCION, acciones, "no se puede contestar a «%s»%s: no es una acción de mente/acciones.yml ni una respuesta");
            faltan(avisos, dialogo, Menciones.Tipo.PUNTO, datos.caminos().nombres(), "no existe el punto «%s»%s");
            faltan(avisos, dialogo, Menciones.Tipo.DIA, datos.dias().keySet(), "no existe el día «%s»%s. Se escriben en dias/");
            faltan(avisos, dialogo, Menciones.Tipo.LEE, anotadas,
                    "ningún diálogo anota «%s»%s. Si lo anota un comando, ignora este aviso");
            faltan(avisos, dialogo, Menciones.Tipo.MISION, iniciadas,
                    "ningún diálogo inicia la misión «%s»%s. Si la inicia FTB Quests o un comando, ignora este aviso");
        }
        return avisos;
    }

    private static void faltan(List<Problema> avisos, Escrito dialogo, Menciones.Tipo tipo, Collection<String> validos,
                               String mensaje) {
        dialogo.menciones().de(tipo).filter(mencion -> !validos.contains(mencion.nombre())).forEach(mencion ->
                avisos.add(new Problema(dialogo.archivo(), mencion.linea(),
                        mensaje.formatted(mencion.nombre(), Parecidos.pista(mencion.nombre(), validos)), false)));
    }
}
