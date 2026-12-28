package rebalia.mod.poblacion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/** Pasa mapas, listas, textos y números al formato en que Minecraft guarda, y de regreso. */
public final class Arbol {
    private Arbol() {
    }

    public static CompoundTag guardar(Map<String, ?> mapa) {
        CompoundTag etiqueta = new CompoundTag();
        mapa.forEach((clave, valor) -> etiqueta.put(clave, uno(valor)));
        return etiqueta;
    }

    private static Tag uno(Object valor) {
        if (valor instanceof Map<?, ?> mapa) {
            CompoundTag etiqueta = new CompoundTag();
            mapa.forEach((clave, otro) -> etiqueta.put(clave.toString(), uno(otro)));
            return etiqueta;
        }
        if (valor instanceof List<?> lista) {
            ListTag etiquetas = new ListTag();
            lista.forEach(otro -> etiquetas.add(uno(otro)));
            return etiquetas;
        }
        return valor instanceof Double || valor instanceof Float ? DoubleTag.valueOf(((Number) valor).doubleValue())
                : valor instanceof Number numero ? LongTag.valueOf(numero.longValue()) : StringTag.valueOf(valor.toString());
    }

    public static Map<String, Object> leer(CompoundTag etiqueta) {
        Map<String, Object> mapa = new HashMap<>();
        etiqueta.getAllKeys().forEach(clave -> mapa.put(clave, leer(etiqueta.get(clave))));
        return mapa;
    }

    private static Object leer(Tag etiqueta) {
        if (etiqueta instanceof CompoundTag mapa) {
            return leer(mapa);
        }
        if (etiqueta instanceof ListTag lista) {
            List<Object> todos = new ArrayList<>();
            lista.forEach(una -> todos.add(leer(una)));
            return todos;
        }
        return etiqueta instanceof DoubleTag decimal ? (Object) decimal.getAsDouble()
                : etiqueta instanceof NumericTag numero ? (Object) numero.getAsLong() : etiqueta.getAsString();
    }
}
