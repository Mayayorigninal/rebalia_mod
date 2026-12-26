package rebalia.mod.dinero;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * El dinero que alguien tiene guardado, como un solo número en monedas de tier 1. Viaja en el archivo del jugador junto a
 * su inventario, así que depositar o comprar cambia los dos a la vez aunque el servidor se caiga.
 *
 * <p>Lo único que pasa de un archivo a otro es un {@link Giro}. Quien lo manda lo anota aquí y se guarda antes de que
 * salga; quien lo recibe anota cuál fue el último, y así uno repetido no se cobra dos veces.
 */
public final class Cuenta {
    /** Muy lejos de donde un número se desborda, y de lo que alguien puede juntar. */
    public static final long MAXIMO = 1_000_000_000_000_000L;

    private long saldo;
    private long ultimoEnviado;
    private final List<Giro> enviados;
    private final Map<UUID, Long> recibidos;
    private final Topes topes;

    public Cuenta() {
        this(0, 0, List.of(), Map.of(), new Topes());
    }

    public Cuenta(long saldo, long ultimoEnviado, List<Giro> enviados, Map<UUID, Long> recibidos, Topes topes) {
        this.saldo = Math.clamp(saldo, 0, MAXIMO);
        this.ultimoEnviado = ultimoEnviado;
        this.enviados = new ArrayList<>(enviados);
        this.recibidos = new HashMap<>(recibidos);
        this.topes = topes;
    }

    public long saldo() {
        return saldo;
    }

    public long ultimoEnviado() {
        return ultimoEnviado;
    }

    /** Los que ya salieron de aquí y aún no se sabe si llegaron al buzón. */
    public List<Giro> enviados() {
        return List.copyOf(enviados);
    }

    /** El número del último giro cobrado de cada persona. */
    public Map<UUID, Long> recibidos() {
        return Map.copyOf(recibidos);
    }

    /** Lo que los NPCs ya le pagaron hoy. */
    public Topes topes() {
        return topes;
    }

    public boolean estaVacia() {
        return saldo == 0 && ultimoEnviado == 0 && recibidos.isEmpty() && topes.estaVacio();
    }

    public boolean cabe(long cantidad) {
        return cantidad >= 0 && cantidad <= MAXIMO - saldo;
    }

    /** Falla antes que perder o inventar dinero: quien llama ya comprobó que se puede. */
    public void poner(long nuevo) {
        if (nuevo < 0 || nuevo > MAXIMO) {
            throw new IllegalArgumentException("Una cuenta no puede quedar en " + nuevo);
        }
        saldo = nuevo;
    }

    // ---- Giros ----

    /** Saca esa cantidad para mandársela a alguien. Hay que guardar esta cuenta antes de que el giro salga. */
    public Giro enviar(UUID de, String quien, UUID para, long cantidad, long reloj) {
        if (cantidad <= 0) {
            throw new IllegalArgumentException("No se puede mandar " + cantidad);
        }
        poner(saldo - cantidad);
        // Con el reloj, ni regresar a una copia vieja del mundo repite un número.
        ultimoEnviado = Math.max(ultimoEnviado + 1, reloj);
        var giro = new Giro(de, ultimoEnviado, para, quien, cantidad);
        enviados.add(giro);
        return giro;
    }

    /** El buzón ya lo guardó: de ahí en adelante responde él. */
    public void yaSalio(Giro giro) {
        enviados.removeIf(giro::esElMismo);
    }

    /** No se pudo mandar: el dinero vuelve. */
    public void arrepentirse(Giro giro) {
        if (enviados.removeIf(giro::esElMismo)) {
            poner(saldo + giro.cantidad());
        }
    }

    public boolean yaRecibio(Giro giro) {
        return giro.numero() <= recibidos.getOrDefault(giro.de(), Long.MIN_VALUE);
    }

    /** Devuelve false si ya lo había cobrado o si no le cabe. */
    public boolean recibir(Giro giro) {
        if (yaRecibio(giro) || !cabe(giro.cantidad())) {
            return false;
        }
        poner(saldo + giro.cantidad());
        recibidos.put(giro.de(), giro.numero());
        return true;
    }
}
