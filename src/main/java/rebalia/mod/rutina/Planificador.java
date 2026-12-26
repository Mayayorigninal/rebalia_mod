package rebalia.mod.rutina;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Caminos;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Hora;
import rebalia.mod.datos.Puestos;
import rebalia.mod.datos.Punto;
import rebalia.mod.datos.Ruta;
import rebalia.mod.datos.Semilla;

/**
 * Convierte la agenda de un NPC en su plan del día. El mismo NPC y el mismo día dan siempre el mismo plan,
 * así que no hace falta guardar nada: tras reiniciar el servidor cada quien sigue donde iba.
 *
 * <p>El plan empieza cuando termina el «ancla», la actividad de la que se sabe con certeza dónde deja al NPC:
 * dormir en su cama, casi siempre. Así el final de un día coincide con el principio del siguiente.
 */
public final class Planificador {
    private final Ficha ficha;
    private final Caminos caminos;
    private final Puestos puestos;
    private final double ritmo;
    private final int[] salidas;
    private final int ancla;
    private final long ciclo;
    private final List<Tramo> tramos = new ArrayList<>();

    private Punto actual;
    private int reloj;

    private Planificador(Ficha ficha, Caminos caminos, Puestos puestos, long hora, double ritmo) {
        this.ficha = ficha;
        this.caminos = caminos;
        this.puestos = puestos;
        this.ritmo = ritmo;
        this.salidas = salidas(ficha);
        this.ancla = ancla(ficha.pasos());
        this.ciclo = Plan.ciclo(hora, comienzo());
    }

    /**
     * @param hora  hora del mundo, contada desde el primer día
     * @param ritmo cuánto avanza esa hora por cada tick del servidor
     */
    public static Plan planear(Ficha ficha, Caminos caminos, Puestos puestos, long hora, double ritmo) {
        return new Planificador(ficha, caminos, puestos, hora, ritmo).planear();
    }

    /** La hora real a la que sale para cada cosa: la de la agenda más un retraso propio, sin cambiar el orden. */
    private static int[] salidas(Ficha ficha) {
        List<Ficha.Paso> pasos = ficha.pasos();
        int[] salidas = new int[pasos.size()];
        for (int i = 0; i < salidas.length; i++) {
            int hora = pasos.get(i).hora();
            int siguiente = i + 1 < salidas.length ? pasos.get(i + 1).hora() : pasos.getFirst().hora() + Hora.DIA;
            int tope = Math.min(ficha.variacion(), (siguiente - hora) / 2);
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

    private int comienzo() {
        return salidas[(ancla + 1) % salidas.length] % Hora.DIA;
    }

    private Plan planear() {
        int cantidad = salidas.length;
        String casa = ficha.pasos().get(ancla).puntos().getFirst();
        actual = puesto(casa);
        for (int i = 1; i <= cantidad; i++) {
            int paso = (ancla + i) % cantidad;
            int inicio = Math.floorMod(salidas[paso] - comienzo(), Hora.DIA);
            int fin = i == cantidad ? Hora.DIA : Math.floorMod(salidas[(paso + 1) % cantidad] - comienzo(), Hora.DIA);
            reloj = Math.max(reloj, inicio);
            Ficha.Paso datos = ficha.pasos().get(paso);
            if (datos.actividad() == Actividad.PASEAR && datos.puntos().size() > 1) {
                pasear(datos, paso, fin, i == cantidad ? casa : null);
            } else {
                ir(datos.puntos().getFirst(), datos);
            }
        }
        return new Plan(comienzo(), ciclo, ritmo, ficha.velocidad(), tramos.toArray(Tramo[]::new));
    }

    private Punto puesto(String nombre) {
        return puestos.de(ficha.id(), caminos.punto(nombre));
    }

    private String mano(Ficha.Paso paso) {
        return paso.mano() != null ? paso.mano() : ficha.mano();
    }

    private void ir(String nombre, Ficha.Paso paso) {
        Punto destino = puesto(nombre);
        Ruta ruta = ruta(actual, destino);
        int llegada = reloj + duracion(ruta);
        tramos.add(new Tramo(reloj, llegada, ruta, destino, paso.actividad(), mano(paso)));
        actual = destino;
        reloj = llegada;
    }

    /** Va de un lugar a otro con descansos hasta que se acaba el tiempo. */
    private void pasear(Ficha.Paso paso, int numero, int fin, String volverA) {
        Random azar = Semilla.azar(ficha.id(), 13, ciclo, numero);
        boolean primero = true;
        int limite;
        do {
            String siguiente = otroLugar(paso.puntos(), azar);
            int viaje = duracion(ruta(actual, puesto(siguiente)));
            int regreso = volverA == null ? 0 : duracion(ruta(puesto(siguiente), puesto(volverA)));
            if (!primero && reloj + viaje + regreso > fin) {
                break;
            }
            ir(siguiente, paso);
            primero = false;
            int pausa = paso.pausaMinima() + azar.nextInt(paso.pausaMaxima() - paso.pausaMinima() + 1);
            limite = Math.max(reloj, fin - regreso);
            reloj = Math.min(limite, reloj + Math.max(1, (int) (pausa * ritmo)));
        } while (reloj < limite);
        if (volverA != null && !actual.nombre().equals(volverA)) {
            ir(volverA, paso);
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
        if (desde.nombre().equals(hasta.nombre())) {
            return null;
        }
        return rutaEntre(caminos, desde, hasta);
    }

    public static Ruta rutaEntre(Caminos caminos, Punto desde, Punto hasta) {
        Ruta comun = caminos.ruta(desde.nombre(), hasta.nombre());
        if (comun == null || comun.inicio().equals(desde) && comun.fin().equals(hasta)) {
            return comun;
        }
        List<Punto> puntos = new ArrayList<>(comun.puntos());
        puntos.set(0, desde);
        puntos.set(puntos.size() - 1, hasta);
        return new Ruta(puntos);
    }
}
