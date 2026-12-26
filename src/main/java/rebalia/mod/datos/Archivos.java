package rebalia.mod.datos;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** Interpreta cada tipo de archivo por separado, sin mirar los demás. */
final class Archivos {
    static final Pattern NOMBRE = Pattern.compile("[\\p{L}\\d_-]+");
    static final String MUNDO = "minecraft:overworld";

    /** Lo que dice un archivo de caminos/. */
    record Mapa(String archivo, Map<String, PuntoLeido> puntos, List<Calle> calles) {
    }

    record PuntoLeido(Punto punto, int linea) {
    }

    record Calle(List<String> puntos, int linea) {
    }

    /** Lo que dice un archivo de npcs/, antes de buscar sus lugares y su agenda. */
    record Npc(String archivo, String id, Nodo raiz) {
    }

    private Archivos() {
    }

    static Mapa mapa(String archivo, Nodo raiz, Consumer<Problema> problemas) {
        Campos campos = new Campos(archivo, raiz, problemas);
        String mundo = campos.texto("mundo", MUNDO);
        Map<String, PuntoLeido> puntos = new LinkedHashMap<>();
        Nodo lista = campos.nodo("puntos");
        if (lista != null && lista.esMapa()) {
            lista.mapa().forEach((nombre, nodo) -> {
                if (!NOMBRE.matcher(nombre).matches()) {
                    campos.error(nodo.linea(), "el punto «" + nombre + "» solo puede llevar letras, números y _");
                }
                Punto punto = punto(archivo, mundo, nombre, nodo, problemas);
                if (punto != null) {
                    puntos.put(nombre, new PuntoLeido(punto, nodo.linea()));
                }
            });
        } else if (lista != null) {
            campos.error(lista.linea(), "«puntos» lleva un nombre y una posición por línea, como «plaza: [0, 64, 0]»");
        }
        List<Calle> calles = new ArrayList<>();
        Nodo caminos = campos.nodo("caminos");
        if (caminos != null && caminos.esLista()) {
            for (Nodo calle : caminos.lista()) {
                if (calle.esLista() && calle.lista().size() > 1 && calle.lista().stream().allMatch(Nodo::esTexto)) {
                    calles.add(new Calle(calle.lista().stream().map(n -> n.texto().strip()).toList(), calle.linea()));
                } else {
                    campos.error(calle.linea(), "un camino es una lista de dos o más puntos, como «- [plaza, esquina]»");
                }
            }
        } else if (caminos != null) {
            campos.error(caminos.linea(), "«caminos» es una lista, con un camino por línea");
        }
        campos.cerrar();
        return new Mapa(archivo, puntos, calles);
    }

    private static Punto punto(String archivo, String mundo, String nombre, Nodo nodo, Consumer<Problema> problemas) {
        if (nodo.esLista()) {
            double[] en = new Campos(archivo, new Nodo(Map.of(), nodo.linea()), problemas).posicion(nombre, nodo);
            return en == null ? null : new Punto(nombre, mundo, en[0], en[1], en[2], Float.NaN, 0, false);
        }
        Campos campos = new Campos(archivo, nodo, problemas);
        double[] en = campos.posicion("en");
        float mira = (float) campos.numero("mira", Double.NaN, -360, 360);
        double radio = campos.numero("radio", 0, 0, 64);
        boolean estrecho = campos.siNo("estrecho", false);
        campos.cerrar();
        if (en == null) {
            if (nodo.esMapa() && !campos.tiene("en")) {
                campos.error(nodo.linea(), "al punto «" + nombre + "» le falta «en: [x, y, z]»");
            }
            return null;
        }
        return new Punto(nombre, mundo, en[0], en[1], en[2], mira, radio, estrecho);
    }

    static Agenda agenda(String archivo, String id, Nodo raiz, Consumer<Problema> problemas) {
        Campos campos = new Campos(archivo, raiz.esLista() ? new Nodo(Map.of("horas", raiz), raiz.linea()) : raiz,
                problemas);
        int variacion = Hora.minutosATicks(campos.numero("variacion", 15, 0, 120));
        List<Agenda.Entrada> entradas = new ArrayList<>();
        Nodo horas = campos.nodo("horas");
        if (horas == null || !horas.esLista() || horas.lista().isEmpty()) {
            campos.error(campos.linea("horas"), "falta «horas», la lista de lo que hace durante el día");
        } else {
            for (Nodo hora : horas.lista()) {
                Agenda.Entrada entrada = entrada(new Campos(archivo, hora, problemas));
                if (entrada != null) {
                    entradas.add(entrada);
                }
            }
        }
        campos.cerrar();
        entradas.sort((a, b) -> Integer.compare(a.hora(), b.hora()));
        for (int i = 1; i < entradas.size(); i++) {
            if (entradas.get(i).hora() == entradas.get(i - 1).hora()) {
                campos.error(entradas.get(i).linea(), "ya hay otra cosa a las " + Hora.deTicks(entradas.get(i).hora()));
            }
        }
        return new Agenda(id, variacion, List.copyOf(entradas));
    }

    private static Agenda.Entrada entrada(Campos campos) {
        String hora = campos.textoObligatorio("hora");
        int ticks = Hora.aTicks(hora);
        if (ticks < 0 && !hora.isEmpty()) {
            campos.error(campos.linea("hora"), "«" + hora + "» no es una hora; escríbela como 6:30 o 18:00");
        }
        String nombre = campos.textoObligatorio("hacer");
        Actividad actividad = Actividad.conNombre(nombre);
        if (actividad == null && !nombre.isEmpty()) {
            campos.error(campos.linea("hacer"), "no sé «" + nombre + "». Puede ser: "
                    + String.join(", ", Actividad.nombres()) + Parecidos.pista(nombre, Actividad.nombres()));
        }
        List<String> lugares = campos.textos("en");
        if (lugares.isEmpty()) {
            campos.error(campos.linea("en"), "falta «en», el lugar donde lo hace");
        } else if (lugares.size() > 1 && actividad != null && actividad != Actividad.PASEAR) {
            campos.error(campos.linea("en"), "solo «pasear» acepta varios lugares");
        }
        double[] pausa = pausa(campos);
        String mano = campos.texto("mano", null);
        campos.cerrar();
        return ticks < 0 || actividad == null || lugares.isEmpty() ? null : new Agenda.Entrada(ticks, actividad,
                lugares, (int) (pausa[0] * 20), (int) (pausa[1] * 20), mano, campos.linea());
    }

    /** Segundos que se queda en cada lugar al pasear: «10» o «10-40». */
    private static double[] pausa(Campos campos) {
        String texto = campos.texto("pausa", null);
        if (texto == null) {
            return new double[] {8, 30};
        }
        String[] partes = texto.split("-", -1);
        try {
            double minima = Double.parseDouble(partes[0].strip());
            double maxima = partes.length > 1 ? Double.parseDouble(partes[1].strip()) : minima;
            if (partes.length <= 2 && minima >= 0 && maxima >= minima && maxima <= 3600) {
                return new double[] {minima, maxima};
            }
        } catch (NumberFormatException noEsNumero) {
            // Se avisa abajo, igual que con los números al revés.
        }
        campos.error(campos.linea("pausa"), "«pausa» son segundos, como 10 o 10-40, y dice «" + texto + "»");
        return new double[] {8, 30};
    }
}
