package rebalia.mod.social;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/** Los cuadros de una foto o de un video en un solo archivo: cuántos son y, de cada uno, cuánto pesa y sus bytes. */
public final class Album {
    private Album() {
    }

    public static byte[] juntar(List<byte[]> cuadros) {
        var salida = ByteBuffer.allocate(4 + cuadros.stream().mapToInt(uno -> 4 + uno.length).sum()).putInt(cuadros.size());
        cuadros.forEach(uno -> salida.putInt(uno.length).put(uno));
        return salida.array();
    }

    /** @throws IllegalArgumentException si está cortado o no es un álbum */
    public static List<byte[]> separar(byte[] todo) {
        List<byte[]> cuadros = new ArrayList<>();
        var entrada = ByteBuffer.wrap(todo);
        try {
            for (int faltan = entrada.getInt(); faltan > 0; faltan--) {
                int largo = entrada.getInt();
                if (largo < 0 || largo > entrada.remaining()) {
                    throw new IllegalArgumentException("El álbum está cortado");
                }
                byte[] cuadro = new byte[largo];
                entrada.get(cuadro);
                cuadros.add(cuadro);
            }
        } catch (BufferUnderflowException corto) {
            throw new IllegalArgumentException("El álbum está cortado", corto);
        }
        return cuadros;
    }
}
