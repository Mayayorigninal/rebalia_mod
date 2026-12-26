package rebalia.mod.entidad;

import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import rebalia.mod.apariencia.Andar;
import rebalia.mod.apariencia.Apariencia;

/** Cómo viaja una apariencia del servidor a los jugadores: unos 100 bytes, una vez por NPC que aparece. */
public final class AparienciaEnRed {
    public static final Apariencia NINGUNA = new Apariencia(false, 1, 1, false, "piel/hombre/0", 0xc69076,
            "ojos/0", 0x5a3a22, 0x5a3a22, 0, "ropa/unisex/civil/0", List.of(), 0x4a3020, Andar.NORMAL);

    public static final StreamCodec<RegistryFriendlyByteBuf, Apariencia> CODEC =
            StreamCodec.of(AparienciaEnRed::escribir, AparienciaEnRed::leer);
    private static final int LARGO = 128;
    private static final int CAPAS = 8;

    private AparienciaEnRed() {
    }

    private static void escribir(RegistryFriendlyByteBuf salida, Apariencia a) {
        salida.writeByte((a.mujer() ? 1 : 0) | (a.brazosDelgados() ? 2 : 0));
        salida.writeFloat(a.estatura());
        salida.writeFloat(a.ancho());
        salida.writeUtf(a.piel(), LARGO);
        salida.writeInt(a.colorPiel());
        salida.writeUtf(a.ojos(), LARGO);
        salida.writeInt(a.colorOjoDerecho());
        salida.writeInt(a.colorOjoIzquierdo());
        salida.writeByte(a.alturaOjos());
        salida.writeUtf(a.ropa(), LARGO);
        salida.writeCollection(a.pelo(), (buf, capa) -> buf.writeUtf(capa, LARGO));
        salida.writeInt(a.colorPelo());
        salida.writeByte(a.andar().ordinal());
    }

    private static Apariencia leer(RegistryFriendlyByteBuf entrada) {
        int marcas = entrada.readByte();
        return new Apariencia((marcas & 1) != 0, entrada.readFloat(), entrada.readFloat(), (marcas & 2) != 0,
                entrada.readUtf(LARGO), entrada.readInt(),
                entrada.readUtf(LARGO), entrada.readInt(), entrada.readInt(), entrada.readByte(),
                entrada.readUtf(LARGO),
                entrada.readCollection(FriendlyByteBuf.limitValue(java.util.ArrayList::new, CAPAS), buf -> buf.readUtf(LARGO)),
                entrada.readInt(), Andar.conNumero(entrada.readByte()));
    }
}
