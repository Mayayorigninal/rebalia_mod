package rebalia.mod.datos;

import java.io.IOException;
import java.nio.charset.MalformedInputException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.dialogo.LectorDeDialogo;
import rebalia.mod.dialogo.LectorDeRepertorio;
import rebalia.mod.dialogo.Repertorio;

/**
 * Lee la carpeta del servidor: caminos/, agendas/, dialogos/, repertorios/ y npcs/. No usa nada de Minecraft, así que también
 * funciona desde la terminal (ver {@link Validador}).
 */
public final class Carpeta {
    private final Path raiz;
    private final Catalogo catalogo;
    private final Datos anteriores;
    /** Lo que diría cada archivo si se guardara un cambio. Null si se borrara. */
    private final Map<String, String> cambios;
    private final List<Problema> problemas = new ArrayList<>();
    private final Map<String, Object> archivos = new HashMap<>();

    private Carpeta(Path raiz, Catalogo catalogo, Datos anteriores, Map<String, String> cambios) {
        this.raiz = raiz;
        this.catalogo = catalogo;
        this.anteriores = anteriores;
        this.cambios = cambios;
    }

    /** @param anteriores de aquí sale la versión que sí servía de un archivo que ahora está roto */
    public static Datos.Lectura leer(Path raiz, Catalogo catalogo, Datos anteriores) {
        return leer(raiz, catalogo, anteriores, Map.of());
    }

    /** Lo mismo, como si esos archivos ya dijeran otra cosa. Así se sabe si un cambio sirve antes de guardarlo. */
    static Datos.Lectura leer(Path raiz, Catalogo catalogo, Datos anteriores, Map<String, String> cambios) {
        return new Carpeta(raiz, catalogo, anteriores, cambios).leer();
    }

    private Datos.Lectura leer() {
        List<Archivos.Mapa> mapas = leerTodos("caminos",
                (archivo, nodo) -> Archivos.mapa(archivo, nodo, problemas::add));
        Caminos caminos = juntar(mapas);

        Map<String, Agenda> agendas = new TreeMap<>();
        List<Agenda> leidas = leerTodos("agendas", (archivo, nodo) ->
                Archivos.agenda(archivo, nombreCorto(archivo), nodo, problemas::add));
        leidas.forEach(agenda -> agendas.put(agenda.id(), agenda));

        Map<String, Dialogo> dialogos = new TreeMap<>();
        for (Dialogo dialogo : leerTodos("dialogos", this::dialogo)) {
            Dialogo otro = dialogos.putIfAbsent(dialogo.id(), dialogo);
            if (otro != null) {
                problemas.add(new Problema(dialogo.archivo(), 0, "ya hay un diálogo con ese nombre en " + otro.archivo()));
            }
        }

        Map<String, Repertorio> repertorios = new TreeMap<>();
        for (Repertorio repertorio : leerTodos("repertorios", this::repertorio)) {
            Repertorio otro = repertorios.putIfAbsent(repertorio.id(), repertorio);
            if (otro != null) {
                problemas.add(new Problema(repertorio.archivo(), 0, "ya hay un repertorio con ese nombre en " + otro.archivo()));
            }
        }

        List<Archivos.Npc> npcs = leerTodos("npcs", this::npc);
        Map<String, Ficha> fichas = new TreeMap<>();
        Map<String, String> dueno = new HashMap<>();
        for (Archivos.Npc npc : npcs) {
            String otro = dueno.putIfAbsent(npc.id(), npc.archivo());
            if (otro != null) {
                problemas.add(new Problema(npc.archivo(), 0, "el id «" + npc.id() + "» ya lo usa " + otro));
                continue;
            }
            Ficha ficha = resolver(npc, caminos, agendas, dialogos, repertorios);
            if (ficha != null) {
                fichas.put(ficha.id(), ficha);
            }
        }
        var datos = new Datos(caminos, agendas, dialogos, repertorios, fichas,
                Puestos.repartir(caminos, fichas.values()), archivos);
        return new Datos.Lectura(datos, List.copyOf(problemas));
    }

    /** Lee una subcarpeta. De un archivo con errores se usa la versión anterior, si la hay. */
    @SuppressWarnings("unchecked")
    private <T> List<T> leerTodos(String subcarpeta, BiFunction<String, Nodo, T> interprete) {
        Path carpeta = raiz.resolve(subcarpeta);
        Set<String> nombres = new TreeSet<>();
        if (Files.isDirectory(carpeta)) {
            try (Stream<Path> todas = Files.walk(carpeta)) {
                todas.filter(ruta -> ruta.toString().matches(".*\\.ya?ml") && Files.isRegularFile(ruta))
                        .forEach(ruta -> nombres.add(raiz.relativize(ruta).toString().replace('\\', '/')));
            } catch (IOException error) {
                problemas.add(new Problema(subcarpeta, 0, "no se pudo leer la carpeta: " + error.getMessage()));
                return List.of();
            }
        }
        cambios.keySet().stream().filter(archivo -> archivo.startsWith(subcarpeta + "/")).forEach(nombres::add);
        nombres.removeIf(archivo -> cambios.containsKey(archivo) && cambios.get(archivo) == null);
        List<T> leidos = new ArrayList<>();
        for (String archivo : nombres) {
            long antes = graves();
            Nodo nodo = nodo(archivo);
            T leido = nodo == null ? null : interprete.apply(archivo, nodo);
            if (graves() > antes) {
                leido = (T) anteriores.archivos().get(archivo);
            }
            if (leido != null) {
                archivos.put(archivo, leido);
                leidos.add(leido);
            }
        }
        return leidos;
    }

    private long graves() {
        return problemas.stream().filter(Problema::grave).count();
    }

    private Nodo nodo(String archivo) {
        try {
            String texto = cambios.containsKey(archivo) ? cambios.get(archivo) : Files.readString(raiz.resolve(archivo));
            return LectorYaml.leer(archivo, texto, problemas::add);
        } catch (MalformedInputException error) {
            problemas.add(new Problema(archivo, 0, "guarda el archivo con codificación UTF-8"));
        } catch (IOException error) {
            problemas.add(new Problema(archivo, 0, "no se pudo leer: " + error.getMessage()));
        }
        return null;
    }

    static String nombreCorto(String archivo) {
        return archivo.substring(archivo.lastIndexOf('/') + 1, archivo.lastIndexOf('.'));
    }

    private Caminos juntar(List<Archivos.Mapa> mapas) {
        Map<String, Punto> puntos = new LinkedHashMap<>();
        Map<String, String> dueno = new HashMap<>();
        for (Archivos.Mapa mapa : mapas) {
            mapa.puntos().forEach((nombre, leido) -> {
                String otro = dueno.putIfAbsent(nombre, mapa.archivo());
                if (otro == null) {
                    puntos.put(nombre, leido.punto());
                } else {
                    problemas.add(new Problema(mapa.archivo(), leido.linea(), "el punto «" + nombre + "» ya está en " + otro));
                }
            });
        }
        List<List<String>> calles = new ArrayList<>();
        for (Archivos.Mapa mapa : mapas) {
            for (Archivos.Calle calle : mapa.calles()) {
                String falta = calle.puntos().stream().filter(p -> !puntos.containsKey(p)).findFirst().orElse(null);
                if (falta != null) {
                    problemas.add(new Problema(mapa.archivo(), calle.linea(),
                            "no existe el punto «" + falta + "»" + Parecidos.pista(falta, puntos.keySet())));
                } else if (calle.puntos().stream().map(p -> puntos.get(p).mundo()).distinct().count() > 1) {
                    problemas.add(new Problema(mapa.archivo(), calle.linea(), "un camino no puede unir dos mundos"));
                } else {
                    calles.add(calle.puntos());
                }
            }
        }
        return new Caminos(puntos.values(), calles);
    }

    private Dialogo dialogo(String archivo, Nodo raizNodo) {
        Campos campos = new Campos(archivo, raizNodo, problemas::add);
        Dialogo dialogo = LectorDeDialogo.leer(nombreCorto(archivo), campos);
        campos.cerrar();
        return dialogo;
    }

    private Repertorio repertorio(String archivo, Nodo raizNodo) {
        Campos campos = new Campos(archivo, raizNodo, problemas::add);
        Repertorio repertorio = LectorDeRepertorio.leer(nombreCorto(archivo), campos);
        if (repertorio == null) {
            campos.error(campos.linea(), "un repertorio lleva «saludos», «frases» o «charlas»");
        }
        campos.cerrar();
        return repertorio;
    }

    private Archivos.Npc npc(String archivo, Nodo raizNodo) {
        // Se lee para anotar sus errores; se vuelve a leer al unirlo con su agenda y sus lugares.
        Campos campos = new Campos(archivo, raizNodo, problemas::add);
        String id = campos.texto("id", nombreCorto(archivo));
        if (!id.matches("[a-z0-9_]+")) {
            campos.error(campos.linea("id"), "el id «" + id + "» solo puede llevar minúsculas sin acento, números y _");
        }
        new LectorDeFicha(campos, catalogo, id).leer(problemas::add);
        return new Archivos.Npc(archivo, id, raizNodo);
    }

    /** Une un NPC con su agenda y sus lugares. Devuelve null si algo no existe. */
    private Ficha resolver(Archivos.Npc npc, Caminos caminos, Map<String, Agenda> agendas,
                           Map<String, Dialogo> dialogos, Map<String, Repertorio> repertorios) {
        // Sus errores propios ya se anotaron al leer el archivo.
        Campos campos = new Campos(npc.archivo(), npc.raiz(), problema -> { });
        LectorDeFicha.Leida leida = new LectorDeFicha(campos, catalogo, npc.id()).leer(problema -> { });
        long antes = graves();
        Agenda agenda = leida.agendaPropia();
        if (agenda == null) {
            agenda = agendas.get(leida.agenda());
            if (agenda == null) {
                problemas.add(new Problema(npc.archivo(), campos.linea("agenda"), "no existe la agenda «"
                        + leida.agenda() + "»" + Parecidos.pista(leida.agenda(), agendas.keySet())));
                return null;
            }
        }
        List<Ficha.Paso> pasos = new ArrayList<>();
        Set<String> mundos = new HashSet<>();
        for (Agenda.Entrada entrada : agenda.entradas()) {
            List<String> puntos = new ArrayList<>();
            for (String lugar : entrada.lugares()) {
                String nombre = leida.lugares().getOrDefault(lugar, lugar);
                Punto punto = caminos.punto(nombre);
                if (punto != null) {
                    puntos.add(nombre);
                    mundos.add(punto.mundo());
                } else if (leida.lugares().containsKey(lugar)) {
                    problemas.add(new Problema(npc.archivo(), campos.linea("lugares"), "«" + lugar + "» apunta a «"
                            + nombre + "», que no existe" + Parecidos.pista(nombre, caminos.nombres())));
                } else {
                    problemas.add(new Problema(npc.archivo(), campos.linea("lugares"), "su agenda usa «" + lugar
                            + "» y no es un punto del mapa. Escribe «lugares: {" + lugar + ": nombre_del_punto}»"));
                }
            }
            pasos.add(new Ficha.Paso(entrada.hora(), entrada.actividad(), List.copyOf(puntos), entrada.pausaMinima(),
                    entrada.pausaMaxima(), entrada.mano()));
        }
        if (graves() > antes) {
            return null;
        }
        if (mundos.size() > 1) {
            problemas.add(new Problema(npc.archivo(), 0, "su agenda usa lugares de dos mundos distintos"));
            return null;
        }
        revisarRutas(npc, caminos, pasos);
        Dialogo dialogo = leida.dialogo() == null ? leida.dialogoPropio() : dialogos.get(leida.dialogo());
        if (dialogo == null && leida.dialogo() != null) {
            problemas.add(new Problema(npc.archivo(), campos.linea("dialogo"), "no existe el diálogo «" + leida.dialogo()
                    + "»" + Parecidos.pista(leida.dialogo(), dialogos.keySet()) + ". Mientras tanto no contestará", false));
        }
        return new Ficha(npc.id(), leida.nombre(), leida.titulo(), mundos.iterator().next(), leida.velocidad(),
                leida.mano(), leida.apariencia(), agenda.variacion(), List.copyOf(pasos), dialogo,
                queDice(npc, campos.linea("repertorio"), leida, repertorios));
    }

    /** Lo suyo, lo de los repertorios que nombra y lo que dicen todos. */
    private List<Repertorio> queDice(Archivos.Npc npc, int linea, LectorDeFicha.Leida leida, Map<String, Repertorio> repertorios) {
        if (leida.repertorios().contains(Repertorio.NADA)) {
            return List.of();
        }
        Set<Repertorio> suyos = new LinkedHashSet<>();
        if (leida.frasesPropias() != null) {
            suyos.add(leida.frasesPropias());
        }
        for (String nombre : leida.repertorios()) {
            if (repertorios.containsKey(nombre)) {
                suyos.add(repertorios.get(nombre));
            } else {
                problemas.add(new Problema(npc.archivo(), linea, "no existe el repertorio «" + nombre + "»"
                        + Parecidos.pista(nombre, repertorios.keySet()), false));
            }
        }
        if (repertorios.containsKey(Repertorio.TODOS)) {
            suyos.add(repertorios.get(Repertorio.TODOS));
        }
        return List.copyOf(suyos);
    }

    private void revisarRutas(Archivos.Npc npc, Caminos caminos, List<Ficha.Paso> pasos) {
        Set<String> puntos = new HashSet<>();
        pasos.forEach(paso -> puntos.addAll(paso.puntos()));
        String primero = pasos.getFirst().puntos().getFirst();
        for (String punto : puntos) {
            if (caminos.ruta(primero, punto) == null) {
                problemas.add(new Problema(npc.archivo(), 0, "no hay camino marcado entre «" + primero + "» y «" + punto
                        + "»: aparecerá allá sin caminar", false));
            }
        }
    }
}
