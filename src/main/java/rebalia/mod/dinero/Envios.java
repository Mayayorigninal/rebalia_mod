package rebalia.mod.dinero;

import java.util.List;
import java.util.UUID;

/**
 * En qué orden se escribe cada archivo cuando el dinero va de un jugador a otro. Son dos y el servidor se puede caer
 * entre uno y otro, así que va por pasos: sale de la cuenta de quien manda y ese archivo se guarda; entra al buzón y se
 * guarda; se entrega; y se borra del buzón cuando ya está en el archivo de quien recibe. Se caiga donde se caiga, al
 * volver sigue donde iba, y nada se cobra dos veces.
 */
public final class Envios {
    /** Escribe de verdad, y no vuelve hasta que esté escrito. Devuelve false si no se pudo. */
    public interface Disco {
        boolean guardarJugador(UUID quien);

        boolean guardarBuzon();
    }

    private final Buzon buzon;
    private final Disco disco;

    public Envios(Buzon buzon, Disco disco) {
        this.buzon = buzon;
        this.disco = disco;
    }

    /** Devuelve false si no se mandó nada. Ya se comprobó que le alcanza. */
    public boolean mandar(UUID de, String quien, Cuenta suya, UUID para, long cantidad, long reloj) {
        Giro giro = suya.enviar(de, quien, para, cantidad, reloj);
        if (!disco.guardarJugador(de)) {
            suya.arrepentirse(giro);
            return false;
        }
        buzon.dejar(giro);
        if (disco.guardarBuzon()) {
            suya.yaSalio(giro);
        }
        // Si no se guardó, sigue anotado en su cuenta y vuelve a salir la próxima vez que entre.
        return true;
    }

    /**
     * Al entrar alguien: lo que mandó y tal vez no alcanzó a salir. Debe ser antes de que pueda mandar otra cosa.
     *
     * @return a quiénes hay que entregarles
     */
    public List<UUID> alEntrar(Cuenta suya) {
        List<Giro> atorados = suya.enviados();
        if (atorados.isEmpty()) {
            return List.of();
        }
        atorados.forEach(buzon::dejar);
        if (disco.guardarBuzon()) {
            atorados.forEach(suya::yaSalio);
        }
        return atorados.stream().map(Giro::para).distinct().toList();
    }

    /** Un regalo del servidor para alguien que no está. Devuelve false si no se pudo guardar. */
    public boolean regalar(UUID para, String motivo, long cantidad, long reloj) {
        Giro giro = buzon.delServidor(para, motivo, cantidad, reloj);
        if (disco.guardarBuzon()) {
            return true;
        }
        buzon.sacar(giro);
        return false;
    }
}
