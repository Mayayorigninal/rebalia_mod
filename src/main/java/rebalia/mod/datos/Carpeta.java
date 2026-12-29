package rebalia.mod.datos;

import java.io.IOException;
import java.nio.charset.MalformedInputException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.casas.Casa;
import rebalia.mod.casas.Casas;
import rebalia.mod.casas.Enlazador;
import rebalia.mod.casas.LectorDeBloques;
import rebalia.mod.casas.LectorDeCasas;
import rebalia.mod.casas.Mueble;
import rebalia.mod.casas.Reparto;
import rebalia.mod.dialogo.Carta;
import rebalia.mod.dialogo.Correccion;
import rebalia.mod.dialogo.Correcciones;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.dialogo.LectorDeCorrecciones;
import rebalia.mod.dialogo.LectorDeCarta;
import rebalia.mod.dialogo.LectorDeDialogo;
import rebalia.mod.dialogo.LectorDePiezas;
import rebalia.mod.dialogo.LectorDeRepertorio;
import rebalia.mod.dialogo.Repertorio;
import rebalia.mod.dinero.LectorDeTienda;
import rebalia.mod.dinero.Tienda;

/**
 * Lee la carpeta del servidor: caminos/, casas/, bloques/, agendas/, dias/, dialogos/, repertorios/, tiendas/, cartas/, prendas/, apariencias/,
 * mente/ y npcs/. No usa nada de Minecraft, así que también funciona desde la terminal (ver {@link Validador}).
 */
public final class Carpeta {
    private final Path raiz;
    /** Lo que trae el mod; al leer prendas/ se le suma lo del servidor. */
    private Catalogo catalogo;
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
        Ropero.Prendas prendas = Ropero.Prendas.de(prendas(), problemas);
        catalogo = prendas.conLasDelMod(catalogo);
        Map<String, Guardada> apariencias = new TreeMap<>();
        leerTodos("apariencias", (archivo, nodo) -> Guardada.leer(archivo, new Campos(archivo, nodo, problemas::add), catalogo))
                .forEach(una -> apariencias.put(una.id(), una));

        List<Archivos.Mapa> mapas = leerTodos("caminos",
                (archivo, nodo) -> Archivos.mapa(archivo, nodo, problemas::add));
        Map<String, Casa> casas = new TreeMap<>();
        for (Casa casa : leerTodos(LectorDeCasas.CARPETA, (archivo, nodo) -> LectorDeCasas.leer(new Campos(archivo, nodo, problemas::add))).stream()
                .flatMap(leidas -> leidas.casas().stream()).toList()) {
            Casa otra = casas.putIfAbsent(casa.id(), casa);
            if (otra != null) {
                problemas.add(new Problema(casa.archivo(), casa.linea(), "ya hay una casa «" + casa.id() + "» en " + otra.archivo()));
            }
        }
        Map<String, Mueble> bloques = new TreeMap<>();
        leerTodos(LectorDeBloques.CARPETA, (archivo, nodo) -> LectorDeBloques.leer(new Campos(archivo, nodo, problemas::add))).forEach(bloques::putAll);
        Caminos caminos = juntar(mapas, casas.values());

        Map<String, Agenda> agendas = new TreeMap<>();
        List<Agenda> leidas = leerTodos("agendas", (archivo, nodo) ->
                LectorDeAgenda.leer(archivo, nombreCorto(archivo), nodo, problemas::add));
        leidas.forEach(agenda -> agendas.put(agenda.id(), agenda));

        Map<String, Dia> dias = new TreeMap<>();
        leerTodos("dias", (archivo, nodo) -> Dia.leer(nombreCorto(archivo), new Campos(archivo, nodo, problemas::add)))
                .forEach(dia -> dias.put(dia.id(), dia));
        archivos.forEach((archivo, leido) -> {
            if (leido instanceof Agenda agenda) {
                Resolvedor.revisarDias(archivo, agenda, dias.keySet(), agendas.keySet(), problemas);
            }
        });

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

        Map<String, Tienda> tiendas = new TreeMap<>();
        for (Tienda tienda : leerTodos("tiendas", (archivo, nodo) ->
                LectorDeTienda.leer(nombreCorto(archivo), new Campos(archivo, nodo, problemas::add)))) {
            Tienda otra = tiendas.putIfAbsent(tienda.id(), tienda);
            if (otra != null) {
                problemas.add(new Problema(tienda.archivo(), 0, "ya hay una tienda con ese nombre en " + otra.archivo()));
            }
        }

        Map<String, Carta> cartas = new TreeMap<>();
        for (Carta carta : leerTodos("cartas", (archivo, nodo) ->
                LectorDeCarta.leer(nombreCorto(archivo), new Campos(archivo, nodo, problemas::add)))) {
            Carta otra = cartas.putIfAbsent(carta.id(), carta);
            if (otra != null) {
                problemas.add(new Problema(carta.archivo(), 0, "ya hay una carta con ese nombre en " + otra.archivo()));
            }
        }

        Reglas reglas = Reglas.delMod().con(leerTodos(Reglas.CARPETA, (archivo, nodo) -> Reglas.leer(archivo, nodo, problemas::add)),
                leerTodos(LectorDePiezas.CARPETA, (archivo, nodo) -> Reglas.piezas(new Campos(archivo, nodo, problemas::add))))
                .con(Correcciones.de(this.<List<Correccion>>leerTodos(LectorDeCorrecciones.CARPETA, (archivo, nodo) ->
                        LectorDeCorrecciones.leer(new Campos(archivo, nodo, problemas::add))).stream().flatMap(List::stream).toList()));
        reglas.peligros().faltantes(reglas.costumbres().valores().keySet()).forEach(falta -> problemas.add(new Problema(Reglas.CARPETA, 0, falta, false)));
        reglas.costumbres().faltantes().forEach(falta -> problemas.add(new Problema(Reglas.CARPETA, 0, falta, false)));

        List<Archivos.Npc> npcs = leerTodos("npcs", this::npc);
        List<Resolvedor> porResolver = new ArrayList<>();
        Map<String, String> dueno = new HashMap<>();
        for (Archivos.Npc npc : npcs) {
            String otro = dueno.putIfAbsent(npc.id(), npc.archivo());
            if (otro != null) {
                problemas.add(new Problema(npc.archivo(), 0, "el id «" + npc.id() + "» ya lo usa " + otro));
                continue;
            }
            porResolver.add(new Resolvedor(npc, catalogo, caminos, agendas, dias, dialogos, repertorios, tiendas, reglas, problemas));
        }
        Casas reparto = Reparto.hacer(casas, porResolver.stream().map(Resolvedor::dondeVive).filter(uno -> uno.vive() != null || uno.trabaja() != null).toList(),
                problemas::add);
        Map<String, Ficha> fichas = new TreeMap<>();
        for (Resolvedor uno : porResolver) {
            Ficha ficha = uno.ficha(reparto);
            if (ficha != null) {
                fichas.put(ficha.id(), ficha);
            }
        }
        var datos = new Datos(caminos, agendas, dias, dialogos, repertorios, tiendas, cartas, fichas, reparto, bloques,
                Puestos.repartir(caminos, fichas.values()), reglas, prendas, apariencias, archivos);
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

    private List<Ropero.Colgada> prendas() {
        List<Ropero.Colgada> todas = new ArrayList<>(leerTodos(Ropero.CARPETA, this::prenda));
        List<String> descritas = new ArrayList<>(cambios.keySet());
        try (Stream<Path> rutas = Files.isDirectory(raiz.resolve(Ropero.CARPETA)) ? Files.walk(raiz.resolve(Ropero.CARPETA)) : Stream.empty()) {
            rutas.map(ruta -> raiz.relativize(ruta).toString().replace('\\', '/')).forEach(descritas::add);
            for (String archivo : Ropero.sinDescribir(raiz, descritas)) {
                Ropero.Colgada una = prenda(archivo, new Nodo(Map.of(), 0));
                if (una != null) {
                    archivos.put(archivo, una);
                    todas.add(una);
                }
            }
        } catch (IOException error) {
            problemas.add(new Problema(Ropero.CARPETA, 0, "no se pudo leer la carpeta: " + error.getMessage()));
        }
        return todas;
    }

    private Ropero.Colgada prenda(String archivo, Nodo nodo) {
        return Ropero.leer(raiz, archivo, new Campos(archivo, nodo, problemas::add));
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

    private Caminos juntar(List<Archivos.Mapa> mapas, Collection<Casa> casas) {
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
        var enlazador = new Enlazador(puntos, casas, problemas::add);
        List<Calle> calles = new ArrayList<>();
        for (Archivos.Mapa mapa : mapas) {
            for (Calle calle : mapa.calles()) {
                String falta = calle.puntos().stream().filter(p -> !puntos.containsKey(p)).findFirst().orElse(null);
                if (falta != null) {
                    problemas.add(new Problema(mapa.archivo(), calle.linea(),
                            "no existe el punto «" + falta + "»" + Parecidos.pista(falta, puntos.keySet())));
                } else if (calle.puntos().stream().map(p -> puntos.get(p).mundo()).distinct().count() > 1) {
                    problemas.add(new Problema(mapa.archivo(), calle.linea(), "un camino no puede unir dos mundos"));
                } else {
                    calles.add(calle);
                }
            }
        }
        return enlazador.unir(calles);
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
}
