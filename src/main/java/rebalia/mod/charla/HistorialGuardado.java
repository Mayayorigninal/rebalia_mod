package rebalia.mod.charla;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import rebalia.mod.dialogo.Historial;
import rebalia.mod.dialogo.Origen;
import rebalia.mod.dialogo.Parte;
import rebalia.mod.mente.Perfil;

/** Cómo se guarda lo que un jugador ha hablado con cada personaje, en su archivo. Los nombres son cortos porque se repiten mucho. */
public final class HistorialGuardado {
    private static final Codec<Historial.Escrita> ESCRITA = RecordCodecBuilder.create(campos -> campos.group(
            Codec.STRING.fieldOf("a").forGetter(una -> una.origen().archivo()),
            Codec.STRING.optionalFieldOf("m", "").forGetter(una -> una.origen().momento()),
            Codec.STRING.optionalFieldOf("c", "").forGetter(una -> una.origen().codigo()),
            Codec.STRING.fieldOf("t").forGetter(Historial.Escrita::texto)
    ).apply(campos, (archivo, momento, codigo, texto) -> new Historial.Escrita(new Origen(archivo, momento, codigo), texto)));
    private static final Codec<Parte> PARTE = RecordCodecBuilder.create(campos -> campos.group(
            Codec.STRING.xmap(Parte.Clase::valueOf, Parte.Clase::name).optionalFieldOf("k", Parte.Clase.DICHO).forGetter(Parte::clase),
            Codec.STRING.fieldOf("t").forGetter(Parte::texto),
            Codec.STRING.optionalFieldOf("o", "").forGetter(Parte::objeto)).apply(campos, Parte::new));
    private static final Codec<Perfil.Dato> DATO = RecordCodecBuilder.create(campos -> campos.group(
            Codec.STRING.fieldOf("i").forGetter(Perfil.Dato::icono),
            Codec.BOOL.optionalFieldOf("s", true).forGetter(Perfil.Dato::siempre),
            Codec.STRING.fieldOf("t").forGetter(Perfil.Dato::texto),
            Codec.STRING.listOf().optionalFieldOf("d", List.of()).forGetter(Perfil.Dato::detalle)).apply(campos, Perfil.Dato::new));
    /** @param estaba qué lugar ocupa cada dato en {@link Guardado#datos}: casi todos se repiten de una línea a la siguiente */
    private record Renglon(String quien, long hora, List<Parte> partes, List<Historial.Escrita> escritas, List<Integer> estaba) {
        private static final Codec<Renglon> CODEC = RecordCodecBuilder.create(campos -> campos.group(
                Codec.STRING.optionalFieldOf("q", "").forGetter(Renglon::quien),
                Codec.LONG.fieldOf("h").forGetter(Renglon::hora),
                PARTE.listOf().fieldOf("p").forGetter(Renglon::partes),
                ESCRITA.listOf().optionalFieldOf("e", List.of()).forGetter(Renglon::escritas),
                Codec.INT.listOf().optionalFieldOf("s", List.of()).forGetter(Renglon::estaba)).apply(campos, Renglon::new));
    }

    private record Guardado(String clave, String nombre, List<Perfil.Dato> datos, List<Renglon> lineas) {
        private static final Codec<Guardado> CODEC = RecordCodecBuilder.create(campos -> campos.group(
                Codec.STRING.fieldOf("clave").forGetter(Guardado::clave),
                Codec.STRING.fieldOf("nombre").forGetter(Guardado::nombre),
                DATO.listOf().optionalFieldOf("datos", List.of()).forGetter(Guardado::datos),
                Renglon.CODEC.listOf().fieldOf("lineas").forGetter(Guardado::lineas)).apply(campos, Guardado::new));

        static Guardado de(Historial.Personaje uno) {
            Map<Perfil.Dato, Integer> lugares = new LinkedHashMap<>();
            List<Renglon> lineas = uno.lineas().stream().map(una -> new Renglon(una.quien(), una.hora(), una.partes(), una.escritas(),
                    una.estaba().stream().map(dato -> {
                        lugares.putIfAbsent(dato, lugares.size());
                        return lugares.get(dato);
                    }).toList())).toList();
            return new Guardado(uno.clave(), uno.nombre(), List.copyOf(lugares.keySet()), lineas);
        }

        Historial.Personaje leer() {
            return new Historial.Personaje(clave, nombre, lineas.stream().map(una -> new Historial.Linea(una.quien, una.hora, una.partes, una.escritas,
                    una.estaba.stream().filter(cual -> cual >= 0 && cual < datos.size()).map(datos::get).toList())).toList());
        }
    }

    private static final Codec<Historial.Personaje> PERSONAJE = Guardado.CODEC.xmap(Guardado::leer, Guardado::de);

    public static final Codec<Historial> CODEC = PERSONAJE.listOf().xmap(Historial::new, Historial::enOrden);

    private HistorialGuardado() {
    }
}
