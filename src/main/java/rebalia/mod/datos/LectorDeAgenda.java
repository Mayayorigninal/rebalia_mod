package rebalia.mod.datos;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Lee un archivo de agendas/, o la agenda escrita dentro de un NPC. */
final class LectorDeAgenda {
    private final Campos campos;

    private LectorDeAgenda(Campos campos) {
        this.campos = campos;
    }

    static Agenda leer(String archivo, String id, Nodo raiz, Consumer<Problema> problemas) {
        // Una agenda corta puede ser solo la lista de horas.
        Nodo mapa = raiz.esLista() ? new Nodo(Map.of("horas", raiz), raiz.linea()) : raiz;
        return new LectorDeAgenda(new Campos(archivo, mapa, problemas)).leer(id);
    }

    private Agenda leer(String id) {
        int variacion = Hora.minutosATicks(campos.numero("variacion", 15, 0, 120));
        Nodo horas = campos.nodo("horas");
        List<Agenda.Entrada> entradas = List.of();
        if (horas == null || !horas.esLista() || horas.lista().isEmpty()) {
            campos.error(campos.linea("horas"), "falta «horas», la lista de lo que hace durante el día");
        } else {
            entradas = entradas(horas);
        }
        List<Agenda.OtroDia> otros = new ArrayList<>();
        Campos dias = campos.dentro("otros_dias");
        for (String dia : dias == null ? List.<String>of() : List.copyOf(dias.nombres())) {
            Nodo cambio = dias.nodo(dia);
            if (cambio != null && cambio.esTexto()) {
                otros.add(new Agenda.OtroDia(dia, cambio.texto().strip(), List.of(), dias.linea(dia)));
            } else if (cambio != null && cambio.esLista() && !cambio.lista().isEmpty()) {
                otros.add(new Agenda.OtroDia(dia, null, entradas(cambio), dias.linea(dia)));
            } else {
                dias.error(dias.linea(dia), "en «" + dia + "» va el nombre de otra agenda, o una lista de horas como la de «horas»");
            }
        }
        campos.cerrar();
        return new Agenda(id, variacion, entradas, List.copyOf(otros));
    }

    private List<Agenda.Entrada> entradas(Nodo horas) {
        List<Agenda.Entrada> entradas = new ArrayList<>();
        for (Nodo hora : horas.lista()) {
            Agenda.Entrada entrada = entrada(campos.de(hora));
            if (entrada != null) {
                entradas.add(entrada);
            }
        }
        entradas.sort((a, b) -> Integer.compare(a.hora(), b.hora()));
        for (int i = 1; i < entradas.size(); i++) {
            if (entradas.get(i).hora() == entradas.get(i - 1).hora()) {
                campos.error(entradas.get(i).linea(), "ya hay otra cosa a las " + Hora.deTicks(entradas.get(i).hora()));
            }
        }
        return List.copyOf(entradas);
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
        Faena faena = faena(campos);
        String haciendo = campos.texto("se_lee", null);
        boolean aunqueLlueva = campos.siNo("aunque_llueva", false);
        campos.cerrar();
        return ticks < 0 || actividad == null || lugares.isEmpty() ? null : new Agenda.Entrada(ticks, actividad, lugares,
                (int) (pausa[0] * 20), (int) (pausa[1] * 20), mano, faena, haciendo, aunqueLlueva, campos.linea());
    }

    /** Cómo trabaja, o null si no lo dice. */
    static Faena faena(Campos campos) {
        String nombre = campos.texto("faena", null);
        Faena faena = nombre == null ? null : Faena.conNombre(nombre);
        if (nombre != null && faena == null) {
            campos.error(campos.linea("faena"), "no sé trabajar en «" + nombre + "». Puede ser: "
                    + String.join(", ", Faena.nombres()) + Parecidos.pista(nombre, Faena.nombres()));
        }
        return faena;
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
