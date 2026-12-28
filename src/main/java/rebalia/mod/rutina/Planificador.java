package rebalia.mod.rutina;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Caminos;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Dia;
import rebalia.mod.datos.Faena;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Hora;
import rebalia.mod.datos.Puestos;
import rebalia.mod.datos.Punto;
import rebalia.mod.datos.Ruta;
import rebalia.mod.datos.Semilla;
import rebalia.mod.mente.Cambio;

/**
 * Convierte la agenda de un NPC en su plan del día. El mismo NPC y el mismo día dan siempre el mismo plan,
 * así que no hace falta guardar nada: tras reiniciar el servidor cada quien sigue donde iba. Solo la lluvia lo cambia.
 *
 * <p>El plan empieza cuando termina el «ancla», la actividad de la que se sabe con certeza dónde deja al NPC:
 * dormir en su cama, casi siempre. Así el final de un día coincide con el principio del siguiente. La hora del ancla es
 * la de un día cualquiera, también en los especiales: por eso el de mercado puede seguir a uno normal.
 */
public final class Planificador {
    /** El cuerpo se entera de un cambio hasta medio segundo después. A menos de estos bloques, ya habría pasado la esquina. */
    private static final double ALCANZA_A_DOBLAR = 2;
    /** Con menos ticks que estos ya no vale la pena volver a lo de antes. También distingue lo que se retoma, para que no pasee igual. */
    private static final int RETOMA = 500;
    /** A cuántos bloques se para de quien va a ver. */
    private static final double JUNTO = 1.4;

    private final Ficha ficha;
    private final Caminos caminos;
    private final Puestos puestos;
    private final double ritmo;
    private final boolean lluvia;
    private final List<Cambio> cambios;
    private final long ciclo;
    private final int comienzo;
    private final Ficha.Jornada jornada;
    /** La cama, o donde amanece. */
    private final Ficha.Paso ancla;
    private final List<Tramo> tramos = new ArrayList<>();

    private Punto actual;
    private int reloj;
    private int orden;

    /** Algo de la agenda, a la hora del plan en que toca. */
    private record Toca(int inicio, Ficha.Paso paso, int numero, Cambio cambio) {
        Toca(int inicio, Ficha.Paso paso, int numero) {
            this(inicio, paso, numero, null);
        }
    }

    private Planificador(Ficha ficha, Caminos caminos, Puestos puestos, long hora, double ritmo, boolean lluvia,
                         List<Cambio> cambios, Ficha.Jornada cual) {
        this.cambios = cambios;
        this.ficha = ficha;
        this.caminos = caminos;
        this.puestos = puestos;
        this.ritmo = ritmo;
        this.lluvia = lluvia;
        int[] salidas = salidas(ficha.jornada());
        int numero = ancla(ficha.pasos());
        this.ancla = ficha.pasos().get(numero);
        this.comienzo = salidas[(numero + 1) % salidas.length] % Hora.DIA;
        this.ciclo = Plan.ciclo(hora, comienzo);
        // Quien madruga empieza su plan poco antes del amanecer, pero su día es el que está por empezar.
        this.jornada = cual != null ? cual : ficha.jornadaDe(Dia.numero(ciclo * Hora.DIA + comienzo + Hora.DIA / 2));
    }

    /**
     * @param hora     hora del mundo, contada desde el primer día
     * @param ritmo    cuánto avanza esa hora por cada tick del servidor
     * @param lluvia   si está lloviendo donde vive
     * @param cambios  lo que decidió hacer por su cuenta, en el orden en que lo decidió
     * @param anterior el plan que seguía hoy, si solo cambió el clima o decidió algo; null si no tenía
     */
    public static Plan planear(Ficha ficha, Datos datos, long hora, double ritmo, boolean lluvia, List<Cambio> cambios, Plan anterior) {
        return new Planificador(ficha, datos.caminos(), datos.puestos(), hora, ritmo, lluvia, cambios,
                anterior == null ? null : anterior.jornada()).planear(anterior, hora);
    }

    /** Su plan para un día con esa jornada, aunque hoy no toque. */
    static Plan ensayo(Ficha ficha, Datos datos, Ficha.Jornada jornada) {
        return new Planificador(ficha, datos.caminos(), datos.puestos(), 0, 1, false, List.of(), jornada).planear(null, 0);
    }

    /** La hora real a la que sale para cada cosa: la de la agenda más un retraso propio, sin cambiar el orden. */
    private int[] salidas(Ficha.Jornada una) {
        List<Ficha.Paso> pasos = una.pasos();
        int[] salidas = new int[pasos.size()];
        for (int i = 0; i < salidas.length; i++) {
            int hora = pasos.get(i).hora();
            int siguiente = i + 1 < salidas.length ? pasos.get(i + 1).hora() : pasos.getFirst().hora() + Hora.DIA;
            int tope = Math.min(una.variacion(), (siguiente - hora) / 2);
            salidas[i] = hora + (tope <= 0 ? 0 : Semilla.azar(ficha.id(), 11, i).nextInt(tope + 1));
        }
        return salidas;
    }

    private static int ancla(List<Ficha.Paso> pasos) {
        int fija = -1;
        for (int i = pasos.size() - 1; i >= 0; i--) {
            if (pasos.get(i).actividad() == Actividad.DORMIR) {
                return i;
            }
            if (fija < 0 && pasos.get(i).actividad() != Actividad.PASEAR) {
                fija = i;
            }
        }
        return fija < 0 ? pasos.size() - 1 : fija;
    }

    /** Lo de hoy, en orden, contado desde que empieza el plan. */
    private List<Toca> loDeHoy() {
        List<Ficha.Paso> pasos = jornada.pasos();
        int[] salidas = salidas(jornada);
        int primero = (ancla(pasos) + 1) % salidas.length;
        // En un día especial puede levantarse antes o después que siempre.
        int base = Math.floorMod(salidas[primero] - comienzo + Hora.DIA / 2, Hora.DIA) - Hora.DIA / 2;
        List<Toca> hoy = new ArrayList<>();
        for (int i = 0; i < salidas.length; i++) {
            int cual = (primero + i) % salidas.length;
            int inicio = base + Math.floorMod(salidas[cual] - salidas[primero], Hora.DIA);
            if (inicio <= 0) {
                // Lo que ya habría terminado al empezar el plan no se alcanza a hacer.
                hoy.clear();
            }
            if (inicio < Hora.DIA) {
                hoy.add(new Toca(Math.max(0, inicio), pasos.get(cual), cual));
            }
        }
        if (hoy.getFirst().inicio() > 0) {
            hoy.addFirst(new Toca(0, ancla, -1));
        }
        cambios.forEach(uno -> cambiar(hoy, uno));
        return hoy;
    }

    /** Mete en el día algo que decidió, si a esa hora puede dejar lo que le tocaba. Después retoma lo suyo. */
    private void cambiar(List<Toca> hoy, Cambio uno) {
        long desde = uno.desde() - ciclo * Hora.DIA - comienzo;
        if (desde <= 0 || desde >= Hora.DIA || caminos.punto(uno.punto()) == null) {
            return;
        }
        int cual = 0;
        while (cual + 1 < hoy.size() && hoy.get(cual + 1).inicio() <= desde) {
            cual++;
        }
        Toca antes = hoy.get(cual);
        int fin = cual + 1 < hoy.size() ? hoy.get(cual + 1).inicio() : Hora.DIA;
        int hasta = (int) Math.min(fin, desde + uno.hasta() - uno.desde());
        if (antes.cambio() != null || !Cambio.seDeja(antes.paso().actividad(), uno.urgente())) {
            return;
        }
        hoy.add(cual + 1, new Toca((int) desde, new Ficha.Paso(0, uno.actividad(), List.of(uno.punto()), 0, 0, null, Faena.MANOS, uno.motivo(), true),
                RETOMA, uno));
        if (fin - hasta > RETOMA) {
            hoy.add(cual + 2, new Toca(hasta, antes.paso(), antes.numero() + RETOMA));
        }
    }

    private Plan planear(Plan anterior, long hora) {
        List<Toca> hoy = loDeHoy();
        String casa = ancla.puntos().getFirst();
        actual = puesto(casa);
        int siguiente = 0;
        if (anterior != null) {
            // Lo que ya pasó no cambia. Quien paseaba escoge otros lugares a partir de ahora; lo demás sigue igual.
            Tramo enCurso = anterior.tramo(hora);
            // Quien pasea ya tenía pensado hasta dónde; quien está quieto en un lugar, no.
            boolean cambia = lluvia != anterior.lluvia() && teme(enCurso.paso()) || cambios != anterior.cambios() && enCurso.paso().puntos().size() > 1;
            for (Tramo tramo : anterior.tramos()) {
                if (tramo.inicio() < enCurso.inicio() || !cambia && tramo.orden() <= enCurso.orden()) {
                    tramos.add(tramo);
                }
            }
            if (cambia) {
                tramos.add(anterior.yaLlego(enCurso, hora) ? enCurso : hastaLaEsquina(enCurso, anterior.avance(enCurso, hora)));
            }
            siguiente = enCurso.orden() + (cambia ? 0 : 1);
            actual = tramos.getLast().destino();
            reloj = Math.max(anterior.fase(hora), tramos.getLast().llegada());
        }
        for (orden = siguiente; orden < hoy.size(); orden++) {
            Toca toca = hoy.get(orden);
            boolean ultimo = orden + 1 == hoy.size();
            reloj = Math.max(reloj, toca.inicio());
            hacer(toca, ultimo ? Hora.DIA : hoy.get(orden + 1).inicio(), ultimo ? casa : null);
        }
        if (!actual.equals(puesto(casa))) {
            reloj = Math.max(reloj, Hora.DIA - duracion(ruta(actual, puesto(casa))));
            ir(casa, ancla, false);
        }
        return new Plan(comienzo, ciclo, ritmo, ficha.velocidad(), tramos.toArray(Tramo[]::new), jornada, lluvia, cambios);
    }

    /** Si la lluvia cambia dónde lo hace. */
    private static boolean teme(Ficha.Paso paso) {
        return paso.actividad() == Actividad.PASEAR && !paso.aunqueLlueva();
    }

    /** Ese tramo, pero sin pasar de la próxima esquina, para que ahí pueda tomar otro rumbo. */
    private Tramo hastaLaEsquina(Tramo tramo, double avance) {
        Ruta ruta = tramo.ruta();
        int esquina = Math.min(ruta.tramo(avance + ALCANZA_A_DOBLAR) + 1, ruta.puntos().size() - 1);
        Ruta corta = new Ruta(ruta.puntos().subList(0, esquina + 1), ruta.anchos().subList(0, esquina));
        return new Tramo(tramo.inicio(), tramo.inicio() + duracion(corta), corta, corta.fin(), tramo.paso(), tramo.orden(),
                tramo.refugio());
    }

    private void hacer(Toca toca, int fin, String volverA) {
        Ficha.Paso paso = toca.paso();
        List<String> lugares = paso.puntos();
        boolean refugio = false;
        if (lluvia && teme(paso)) {
            List<String> secos = bajoTecho(lugares);
            refugio = !secos.isEmpty() && !secos.equals(lugares);
            lugares = secos.isEmpty() ? lugares : secos;
        }
        if (toca.cambio() != null) {
            irAVer(paso, toca.cambio());
        } else if (lugares.size() > 1) {
            pasear(paso, lugares, refugio, toca.numero(), fin, volverA);
        } else {
            ir(lugares.getFirst(), paso, refugio);
        }
    }

    /** De esos lugares, los que tienen techo. Si ninguno, el más cercano de los demás de su agenda, como su casa. */
    private List<String> bajoTecho(List<String> lugares) {
        List<String> secos = lugares.stream().filter(uno -> caminos.punto(uno).techo()).toList();
        return !secos.isEmpty() ? secos : Stream.of(ficha.jornada(), jornada).flatMap(una -> una.pasos().stream())
                .flatMap(paso -> paso.puntos().stream()).distinct().filter(uno -> caminos.punto(uno).techo())
                .filter(uno -> uno.equals(actual.nombre()) || caminos.ruta(actual.nombre(), uno) != null)
                .min(Comparator.comparingInt(uno -> duracion(ruta(actual, puesto(uno))))).stream().toList();
    }

    private Punto puesto(String nombre) {
        return puestos.de(ficha.id(), caminos.punto(nombre));
    }

    private void ir(String nombre, Ficha.Paso paso, boolean refugio) {
        Punto destino = puesto(nombre);
        Ruta ruta = ruta(actual, destino);
        int llegada = reloj + duracion(ruta);
        tramos.add(new Tramo(reloj, llegada, ruta, destino, paso, orden, refugio));
        actual = destino;
        reloj = llegada;
    }

    /** Llega por el camino y se para un poco antes, para no encimarse con quien ya está ahí. */
    private void irAVer(Ficha.Paso paso, Cambio cambio) {
        Punto destino = puesto(cambio.punto());
        Ruta ruta = actual.nombre().equals(destino.nombre()) ? null : ruta(actual, destino);
        if (ruta == null) {
            // Ya estaba ahí, o no hay cómo llegar.
            tramos.add(new Tramo(reloj, reloj, null, actual, paso, orden, false));
            return;
        }
        double falta = cambio.con() != null ? JUNTO : destino.radio() * (0.2 + 0.7 * Semilla.azar(ficha.id(), 17, ciclo).nextDouble());
        List<Punto> puntos = new ArrayList<>(ruta.puntos());
        Punto previo = puntos.get(puntos.size() - 2);
        double parte = Math.min(0.6, falta / Math.max(0.01, previo.distancia(destino)));
        if (parte > 0) {
            double dx = previo.x() - destino.x();
            double dz = previo.z() - destino.z();
            destino = new Punto(destino.nombre(), destino.mundo(), destino.x() + dx * parte, destino.y() + (previo.y() - destino.y()) * parte,
                    destino.z() + dz * parte, Ruta.giro(-dx, -dz), 0, false, destino.techo(), destino.seLlama());
            puntos.set(puntos.size() - 1, destino);
            ruta = new Ruta(puntos, ruta.anchos());
        }
        int llegada = reloj + duracion(ruta);
        tramos.add(new Tramo(reloj, llegada, ruta, destino, paso, orden, false));
        actual = destino;
        reloj = llegada;
    }

    /** Va de un lugar a otro con descansos hasta que se acaba el tiempo. */
    private void pasear(Ficha.Paso paso, List<String> lugares, boolean refugio, int numero, int fin, String volverA) {
        Random azar = Semilla.azar(ficha.id(), 13, ciclo, numero);
        boolean primero = true;
        int limite;
        do {
            String siguiente = otroLugar(lugares, azar);
            int viaje = duracion(ruta(actual, puesto(siguiente)));
            int regreso = volverA == null ? 0 : duracion(ruta(puesto(siguiente), puesto(volverA)));
            if (!primero && reloj + viaje + regreso > fin) {
                break;
            }
            ir(siguiente, paso, refugio);
            primero = false;
            int pausa = paso.pausaMinima() + azar.nextInt(paso.pausaMaxima() - paso.pausaMinima() + 1);
            limite = Math.max(reloj, fin - regreso);
            reloj = Math.min(limite, reloj + Math.max(1, (int) (pausa * ritmo)));
        } while (reloj < limite);
        if (volverA != null && !actual.equals(puesto(volverA))) {
            ir(volverA, paso, refugio);
        }
    }

    private String otroLugar(List<String> lugares, Random azar) {
        int elegido = azar.nextInt(lugares.size());
        String nombre = lugares.get(elegido);
        return nombre.equals(actual.nombre()) ? lugares.get((elegido + 1) % lugares.size()) : nombre;
    }

    private int duracion(Ruta ruta) {
        return ruta == null ? 0 : (int) Math.ceil(ruta.largo() / ficha.velocidad() * ritmo);
    }

    /** La ruta entre dos lugares, o null si es el mismo o no hay camino. Sale y llega al puesto exacto del NPC. */
    private Ruta ruta(Punto desde, Punto hasta) {
        if (desde.equals(hasta)) {
            return null;
        }
        return rutaEntre(caminos, desde, hasta);
    }

    public static Ruta rutaEntre(Caminos caminos, Punto desde, Punto hasta) {
        if (desde.nombre().equals(hasta.nombre())) {
            // Unos pasos en el mismo lugar: se había parado junto a alguien.
            return new Ruta(List.of(desde, hasta), List.of(0.0));
        }
        Ruta comun = caminos.ruta(desde.nombre(), hasta.nombre());
        if (comun == null || comun.inicio().equals(desde) && comun.fin().equals(hasta)) {
            return comun;
        }
        List<Punto> puntos = new ArrayList<>(comun.puntos());
        puntos.set(0, desde);
        puntos.set(puntos.size() - 1, hasta);
        return new Ruta(puntos, comun.anchos());
    }
}
