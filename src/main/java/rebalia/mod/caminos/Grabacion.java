package rebalia.mod.caminos;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.caminos.Calzada.Franja;
import rebalia.mod.caminos.Trazo.Huella;
import rebalia.mod.datos.HojaDeCaminos;
import rebalia.mod.datos.Punto;

/** Convierte lo que alguien caminó en una calle con su ancho, o en otro carril de una que ya estaba. */
public final class Grabacion {
    /** Si se sale de la calle más de estos bloques, eso ya es otro camino. */
    private static final double RABO = 6;
    /** Los nombres que pone el mod. Los que escribió una persona nunca se mueven de lugar. */
    private static final Predicate<String> AUTOMATICO = nombre -> nombre.matches(".*_\\d+");

    /**
     * @param puntos   por dónde pasa, en orden
     * @param ancho    lo que mide su parte más larga, o 0 si no es una calle
     * @param carrilDe uno de los puntos de la calle que ya estaba, o null si es nueva
     * @param cruces   con cuántas calles se unió sola
     */
    public record Resultado(List<String> puntos, double ancho, String carrilDe, int cruces) {
    }

    private final Sesion sesion;
    private final ServerPlayer jugador;
    private final Suelo suelo;
    private final Set<String> dados = new HashSet<>();

    Grabacion(Sesion sesion, ServerPlayer jugador) {
        this.sesion = sesion;
        this.jugador = jugador;
        this.suelo = new SueloDelJuego(jugador.level());
    }

    Resultado guardar(Trazo trazo) throws IOException {
        List<Huella> huellas = trazo.huellas();
        Carril carril = Carril.de(huellas, tramos(), suelo);
        if (carril == null) {
            return nueva(huellas);
        }
        Resultado resultado = ensanchar(carril, huellas);
        Set<String> suyos = new HashSet<>(resultado.puntos());
        int primera = 0;
        while (!junto(carril, huellas.get(primera))) {
            primera++;
        }
        int ultima = huellas.size() - 1;
        while (!junto(carril, huellas.get(ultima))) {
            ultima--;
        }
        // Lo que se sale de la calle por una punta es un camino aparte, unido a ella.
        int cruces = 0;
        for (List<Huella> rabo : List.of(huellas.subList(0, Math.min(huellas.size(), primera + 5)).reversed(),
                huellas.subList(Math.max(0, ultima - 4), huellas.size()))) {
            String lugar = rabo.getLast().punto();
            if (rabo.size() > 1 && (largo(rabo) > RABO || lugar != null && !suyos.contains(lugar))) {
                cruces += nueva(rabo).cruces();
                sesion.juntarCambios();
            }
        }
        return new Resultado(resultado.puntos(), resultado.ancho(), resultado.carrilDe(), cruces);
    }

    private List<Carril.Tramo> tramos() {
        return Carril.tramos(sesion.datos().caminos(), Sesion.mundo(jugador));
    }

    private static boolean junto(Carril carril, Huella huella) {
        return carril.pisados().keySet().stream().anyMatch(tramo -> {
            double parte = tramo.parte(huella.x(), huella.z());
            return parte >= 0 && parte <= 1 && Math.abs(tramo.aLaDerecha(huella.x(), huella.z())) < tramo.ancho() / 2 + 3.5;
        });
    }

    private static double largo(List<Huella> huellas) {
        return new Calzada.Tramo(huellas, 0).largo();
    }

    private String nombreLibre(String base) {
        int numero = 1;
        while (sesion.datos().caminos().punto(base + numero) != null || dados.contains(base + numero)) {
            numero++;
        }
        dados.add(base + numero);
        return base + numero;
    }

    private static Huella con(Huella huella, String nombre) {
        return new Huella(nombre, huella.x(), huella.y(), huella.z(), huella.puerta());
    }

    // ---- Una calle nueva ----

    private Resultado nueva(List<Huella> huellas) throws IOException {
        List<Huella> esquinas = Trazo.esquinas(huellas, suelo::seCamina);
        if (esquinas.size() < 2) {
            throw new IllegalStateException("Camina hasta otro lugar antes de terminar");
        }
        var calzada = new Calzada(suelo, huellas);
        List<Franja> franjas = new ArrayList<>();
        for (int i = 1; i < esquinas.size(); i++) {
            franjas.add(calzada.medir(esquinas.get(i - 1), esquinas.get(i)));
        }
        String desde = esquinas.getFirst().punto();
        String hasta = esquinas.getLast().punto();
        String base = desde != null && hasta != null ? desde + "_" + hasta + "_"
                : desde != null ? desde + "_" : hasta != null ? hasta + "_" : "calle_";
        var enlaces = new Enlaces(tramos(), suelo, () -> nombreLibre("cruce_"));
        List<Calzada.Tramo> calle = Calzada.juntar(enlaces.unir(
                Calzada.juntar(calzada.centrar(esquinas, franjas, huella -> huella.punto() != null || huella.puerta()))));
        // El último punto de un pedazo es el primero del siguiente: debe llamarse igual.
        List<Calzada.Tramo> conNombre = new ArrayList<>();
        Huella anterior = null;
        for (Calzada.Tramo tramo : calle) {
            List<Huella> puntos = new ArrayList<>();
            for (Huella huella : tramo.puntos()) {
                if (puntos.isEmpty() && anterior != null) {
                    puntos.add(anterior);
                } else {
                    puntos.add(huella.punto() != null ? huella : con(huella, nombreLibre(base)));
                }
            }
            anterior = puntos.getLast();
            conNombre.add(new Calzada.Tramo(puntos, tramo.ancho()));
        }
        List<List<Huella>> partidos = enlaces.partidos();
        sesion.cambiar(jugador, sesion.todosLosArchivos(), (archivo, hoja) -> {
            partidos.forEach(tramo -> hoja.cambiarTramo(nombres(tramo), Double.NaN));
            if (archivo.equals(sesion.archivo())) {
                Sesion.exigirMundo(hoja, jugador);
                partidos.forEach(tramo -> tramo.forEach(huella -> ponerSiEsNuevo(hoja, huella)));
                for (Calzada.Tramo tramo : conNombre) {
                    tramo.puntos().forEach(huella -> ponerSiEsNuevo(hoja, huella));
                    hoja.unir(nombres(tramo.puntos()), tramo.ancho());
                }
            }
        });
        Set<String> todos = new LinkedHashSet<>();
        conNombre.forEach(tramo -> todos.addAll(nombres(tramo.puntos())));
        return new Resultado(List.copyOf(todos), principal(conNombre), null,
                (int) partidos.stream().mapToLong(tramo -> tramo.size() - 2).sum());
    }

    private void ponerSiEsNuevo(HojaDeCaminos hoja, Huella huella) {
        if (sesion.datos().caminos().punto(huella.punto()) == null && !hoja.tiene(huella.punto())) {
            Sesion.poner(hoja, huella, jugador);
        }
    }

    private static List<String> nombres(List<Huella> huellas) {
        return huellas.stream().map(Huella::punto).toList();
    }

    /** El ancho que más bloques ocupa. */
    private static double principal(List<Calzada.Tramo> tramos) {
        Map<Double, Double> largos = new TreeMap<>();
        tramos.forEach(tramo -> largos.merge(tramo.ancho(), tramo.largo(), Double::sum));
        return largos.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
    }

    // ---- Otro carril ----

    private Resultado ensanchar(Carril carril, List<Huella> huellas) throws IOException {
        var calzada = new Calzada(suelo, huellas);
        List<List<Huella>> cambiados = new ArrayList<>();
        List<Double> anchos = new ArrayList<>();
        List<Huella> movidos = new ArrayList<>();
        Set<String> todos = new LinkedHashSet<>();
        double ancho = 0;
        double masLargo = 0;
        for (List<Punto> fila : carril.filas()) {
            List<Huella> puntos = fila.stream().map(punto -> new Huella(punto.nombre(), punto.x(), punto.y(), punto.z(),
                    punto.estrecho())).toList();
            List<Franja> franjas = new ArrayList<>();
            for (int i = 1; i < fila.size(); i++) {
                Carril.Tramo tramo = carril.entre(fila.get(i - 1), fila.get(i));
                Franja orillas = carril.orillas(tramo, calzada);
                franjas.add(tramo.a().equals(fila.get(i)) ? new Franja(-orillas.derecha(), -orillas.izquierda()) : orillas);
            }
            List<Calzada.Tramo> nuevos = calzada.centrar(puntos, franjas, huella -> huella.puerta() || !seMueve(huella.punto(), fila));
            double suyo = principal(nuevos);
            for (Calzada.Tramo nuevo : nuevos) {
                List<Huella> conNombre = nuevo.puntos().stream()
                        .map(huella -> huella.punto() != null ? huella : con(huella, nombreLibre("calle_"))).toList();
                cambiados.add(conNombre);
                anchos.add(Math.abs(nuevo.ancho() - suyo) <= 1 ? suyo : nuevo.ancho());
                conNombre.stream().filter(huella -> !puntos.contains(huella)).forEach(movidos::add);
                todos.addAll(nombres(conNombre));
            }
            double largo = nuevos.stream().mapToDouble(Calzada.Tramo::largo).sum();
            if (largo > masLargo) {
                masLargo = largo;
                ancho = suyo;
            }
        }
        sesion.cambiar(jugador, sesion.todosLosArchivos(), (archivo, hoja) -> {
            for (Huella huella : movidos) {
                boolean estaba = sesion.datos().caminos().punto(huella.punto()) != null;
                if (estaba ? hoja.tiene(huella.punto()) : archivo.equals(sesion.archivo()) && !hoja.tiene(huella.punto())) {
                    Sesion.poner(hoja, huella, jugador);
                }
            }
            for (int i = 0; i < cambiados.size(); i++) {
                hoja.cambiarTramo(nombres(cambiados.get(i)), anchos.get(i));
            }
        });
        return new Resultado(List.copyOf(todos), ancho, carril.filas().getFirst().getFirst().nombre(), 0);
    }

    /** Solo se mueven los puntos que puso el mod, que nadie usa en su agenda y en los que no se junta otra calle. */
    private boolean seMueve(String punto, List<Punto> fila) {
        boolean esDeOtra = sesion.datos().caminos().tramos().stream().anyMatch(tramo ->
                (tramo[0].nombre().equals(punto) || tramo[1].nombre().equals(punto))
                        && !(fila.contains(tramo[0]) && fila.contains(tramo[1])));
        return AUTOMATICO.test(punto) && !esDeOtra && sesion.quienUsa(punto).isEmpty();
    }
}
