package rebalia.mod.dinero;

import java.util.List;

/**
 * Cuánto vale cada moneda, de la más chica a la más grande. La primera vale 1 y cada una es un múltiplo exacto de la
 * anterior, así que cualquier cantidad se puede pagar justa y siempre hay cambio.
 */
public final class Monedas {
    /** Cuántas clases de moneda hay. */
    public static final int TIERS = 4;
    /** Lo más que puede costar o pagar algo de una vez. */
    public static final long PRECIO_MAXIMO = 1_000_000_000L;
    public static final Monedas DE_FABRICA = new Monedas(List.of(1, 10, 100, 1000));

    private final long[] valores;

    /**
     * Lo que se toma de las monedas de alguien para cobrarle.
     *
     * @param quita  cuántas de cada tier
     * @param vuelto lo que hay que regresarle
     */
    public record Cobro(int[] quita, long vuelto) {
    }

    /** @throws IllegalArgumentException si esos valores no sirven, con el motivo */
    public Monedas(List<? extends Integer> valores) {
        String malo = queTienenDeMalo(valores);
        if (malo != null) {
            throw new IllegalArgumentException(malo);
        }
        this.valores = valores.stream().mapToLong(Integer::longValue).toArray();
    }

    /** Null si sirven. */
    public static String queTienenDeMalo(List<? extends Integer> valores) {
        if (valores.size() != TIERS) {
            return "deben ser " + TIERS + " valores, uno por cada moneda, y hay " + valores.size();
        }
        if (valores.getFirst() != 1) {
            return "la moneda más chica debe valer 1";
        }
        for (int i = 1; i < TIERS; i++) {
            if (valores.get(i) <= valores.get(i - 1) || valores.get(i) % valores.get(i - 1) != 0) {
                return "cada moneda debe valer un múltiplo de la anterior, y " + valores.get(i) + " no lo es de " + valores.get(i - 1);
            }
        }
        return null;
    }

    public long valor(int tier) {
        return valores[tier];
    }

    /** Cuánto suman esas monedas. */
    public long suma(int[] cuantas) {
        long suma = 0;
        for (int i = 0; i < TIERS; i++) {
            suma += cuantas[i] * valores[i];
        }
        return suma;
    }

    /** Las menos monedas que suman esa cantidad. */
    public int[] repartir(long cantidad) {
        int[] cuantas = new int[TIERS];
        long resto = cantidad;
        for (int i = TIERS - 1; i >= 0; i--) {
            cuantas[i] = Math.toIntExact(resto / valores[i]);
            resto %= valores[i];
        }
        return cuantas;
    }

    /**
     * Con qué monedas se paga ese precio. Primero las que caben sin pasarse, de la más grande a la más chica; si aún
     * falta, una más grande y se le da el vuelto.
     *
     * @return null si no le alcanza
     */
    public Cobro cobrar(int[] lleva, long precio) {
        if (precio < 0 || suma(lleva) < precio) {
            return null;
        }
        int[] quita = new int[TIERS];
        long resto = precio;
        for (int i = TIERS - 1; i >= 0; i--) {
            quita[i] = (int) Math.min(lleva[i], resto / valores[i]);
            resto -= quita[i] * valores[i];
        }
        for (int i = 0; i < TIERS && resto > 0; i++) {
            if (lleva[i] > quita[i] && valores[i] > resto) {
                quita[i]++;
                resto -= valores[i];
            }
        }
        long vuelto = -resto;
        for (int i = TIERS - 1; i >= 0; i--) {
            // Las chicas que al final no hacían falta se quedan donde estaban, en vez de volver como cambio.
            long sobran = Math.min(quita[i], vuelto / valores[i]);
            quita[i] -= (int) sobran;
            vuelto -= sobran * valores[i];
        }
        return new Cobro(quita, vuelto);
    }
}
