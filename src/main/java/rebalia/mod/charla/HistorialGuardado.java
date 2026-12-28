package rebalia.mod.charla;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import rebalia.mod.dialogo.Historial;
import rebalia.mod.dialogo.Origen;
import rebalia.mod.dialogo.Parte;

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
    private static final Codec<Historial.Linea> LINEA = RecordCodecBuilder.create(campos -> campos.group(
            Codec.STRING.optionalFieldOf("q", "").forGetter(Historial.Linea::quien),
            Codec.LONG.fieldOf("h").forGetter(Historial.Linea::hora),
            PARTE.listOf().fieldOf("p").forGetter(Historial.Linea::partes),
            ESCRITA.listOf().optionalFieldOf("e", List.of()).forGetter(Historial.Linea::escritas)).apply(campos, Historial.Linea::new));
    private static final Codec<Historial.Personaje> PERSONAJE = RecordCodecBuilder.create(campos -> campos.group(
            Codec.STRING.fieldOf("clave").forGetter(Historial.Personaje::clave),
            Codec.STRING.fieldOf("nombre").forGetter(Historial.Personaje::nombre),
            LINEA.listOf().fieldOf("lineas").forGetter(Historial.Personaje::lineas)).apply(campos, Historial.Personaje::new));

    public static final Codec<Historial> CODEC = PERSONAJE.listOf().xmap(Historial::new, Historial::enOrden);

    private HistorialGuardado() {
    }
}
