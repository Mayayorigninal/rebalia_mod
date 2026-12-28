package rebalia.mod.datos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.dialogo.Menciones;
import rebalia.mod.dialogo.Repertorio;
import rebalia.mod.dinero.Tienda;
import rebalia.mod.mente.Fe;

/**
 * Qué hay en la carpeta del servidor, para que el editor lo ofrezca en sus listas.
 *
 * @param valores     lo que a alguien le puede importar; su apodo es cómo se dice
 * @param fes         en qué se puede creer, igual
 * @param casas       sus usos son cuántos viven ahí, y su apodo cómo se llama
 * @param apariencias las guardadas, como si fueran personas: solo les falta el título
 */
public record Indice(List<Persona> npcs, List<Suelto> agendas, List<Suelto> dias, List<Suelto> dialogos, List<Suelto> repertorios,
                     List<Suelto> tiendas, List<Suelto> cartas, List<Suelto> valores, List<Suelto> fes, List<Suelto> casas,
                     List<Punto> puntos, List<Prenda> prendas, List<Persona> apariencias) {
    public static final Indice VACIO = new Indice(List.of(), List.of(), List.of(),
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());

    /** @param apariencia null si su archivo está mal escrito y por eso no aparece en el mundo */
    public record Persona(String id, String archivo, String nombre, String titulo, Apariencia apariencia) {
    }

    /**
     * Una agenda, un día, un diálogo, un repertorio o una tienda que varios NPCs pueden usar.
     *
     * @param usos   cuántos NPCs lo usan
     * @param apodos en una agenda, los lugares que no son puntos del mapa: cada NPC dice cuál es el suyo
     */
    public record Suelto(String id, String archivo, int usos, List<String> apodos) {
    }

    public static Indice de(Datos datos, Path raiz) throws IOException {
        List<Archivos.Npc> leidos = datos.archivos().values().stream()
                .filter(Archivos.Npc.class::isInstance).map(Archivos.Npc.class::cast).toList();
        List<Persona> npcs = new ArrayList<>();
        for (String archivo : enDisco(raiz.resolve("npcs"), raiz)) {
            Archivos.Npc leido = leidos.stream().filter(npc -> npc.archivo().equals(archivo)).findFirst().orElse(null);
            String id = leido != null ? leido.id() : Carpeta.nombreCorto(archivo);
            Ficha ficha = leido == null ? null : datos.fichas().get(id);
            npcs.add(ficha == null ? new Persona(id, archivo, id, "", null)
                    : new Persona(id, archivo, ficha.nombre(), ficha.titulo(), ficha.apariencia()));
        }
        npcs.sort(Comparator.comparing(Persona::nombre, String.CASE_INSENSITIVE_ORDER));
        List<Suelto> agendas = new ArrayList<>();
        for (Map.Entry<String, Object> archivo : datos.archivos().entrySet()) {
            if (archivo.getValue() instanceof Agenda agenda) {
                agendas.add(new Suelto(agenda.id(), archivo.getKey(), usos(leidos, "agenda", agenda.id()),
                        Stream.concat(agenda.entradas().stream(), agenda.otrosDias().stream().flatMap(otro -> horas(otro, datos)))
                                .flatMap(entrada -> entrada.lugares().stream()).distinct()
                                .filter(lugar -> datos.caminos().punto(lugar) == null).toList()));
            }
        }
        agendas.sort(Comparator.comparing(Suelto::id));
        return new Indice(npcs, agendas, datos.dias().values().stream().map(dia -> new Suelto(dia.id(), dia.archivo(),
                (int) datos.fichas().values().stream().filter(ficha -> ficha.otras().stream().anyMatch(una -> una.dia() == dia)).count(),
                List.of())).toList(),
                datos.dialogos().values().stream().map((Dialogo uno) ->
                        new Suelto(uno.id(), uno.archivo(), usos(leidos, "dialogo", uno.id()), List.of())).toList(),
                datos.repertorios().values().stream().map((Repertorio uno) -> new Suelto(uno.id(), uno.archivo(),
                        uno.id().equals(Repertorio.TODOS) ? leidos.size() : usos(leidos, "repertorio", uno.id()), List.of())).toList(),
                datos.tiendas().values().stream().map((Tienda una) ->
                        new Suelto(una.id(), una.archivo(), usos(leidos, "tienda", una.id()), List.of())).toList(),
                datos.cartas().values().stream().map(una -> new Suelto(una.id(), una.archivo(), quienesLaMandan(datos, una.id()), List.of())).toList(),
                sueltos(datos.reglas().costumbres().valores()),
                sueltos(datos.reglas().costumbres().fes().values().stream().collect(Collectors.toMap(Fe::id, Fe::nombre))),
                datos.casas().todas().values().stream().map(casa -> new Suelto(casa.id(), casa.archivo(), datos.casas().vivenEn(casa.id()).size(),
                        casa.seLlama() == null ? List.of() : List.of(casa.seLlama()))).toList(),
                datos.caminos().puntos(), List.copyOf(datos.prendas().todas().values()),
                datos.apariencias().values().stream().map(una -> new Persona(una.id(), una.archivo(), una.nombre(), "", una.apariencia())).toList());
    }

    private static List<Suelto> sueltos(Map<String, String> nombres) {
        return new TreeMap<>(nombres).entrySet().stream().map(par -> new Suelto(par.getKey(), "", 0, List.of(par.getValue()))).toList();
    }

    private static Stream<Agenda.Entrada> horas(Agenda.OtroDia otro, Datos datos) {
        Agenda otra = otro.otra() == null ? null : datos.agendas().get(otro.otra());
        return otra == null ? otro.horas().stream() : otra.entradas().stream();
    }

    private static int quienesLaMandan(Datos datos, String carta) {
        return (int) datos.fichas().values().stream().filter(ficha -> ficha.dialogo() != null && ficha.dialogo().menciones()
                .de(Menciones.Tipo.CARTA).anyMatch(una -> una.nombre().equals(carta))).count();
    }

    private static int usos(List<Archivos.Npc> npcs, String campo, String id) {
        return (int) npcs.stream().map(Archivos.Npc::raiz).filter(Nodo::esMapa).map(raiz -> raiz.mapa().get(campo))
                .filter(nodo -> nodo != null && (id.equals(nodo.contenido()) || nodo.esLista()
                        && nodo.lista().stream().anyMatch(uno -> id.equals(uno.contenido())))).count();
    }

    private static List<String> enDisco(Path carpeta, Path raiz) throws IOException {
        if (!Files.isDirectory(carpeta)) {
            return List.of();
        }
        try (Stream<Path> rutas = Files.walk(carpeta)) {
            return rutas.filter(Files::isRegularFile).map(ruta -> raiz.relativize(ruta).toString().replace('\\', '/'))
                    .filter(Guardador::sePuedeEditar).toList();
        }
    }
}
