package rebalia.mod.charla;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import rebalia.mod.dialogo.Cartas;

/** Cómo se guardan las cartas de un jugador, en su archivo, junto a su inventario y a lo que los NPCs recuerdan de él. */
public final class CartasGuardadas {
    private static final Codec<Cartas.Sobre> SOBRE = RecordCodecBuilder.create(campos -> campos.group(
            Codec.INT.fieldOf("numero").forGetter(Cartas.Sobre::numero),
            Codec.STRING.fieldOf("carta").forGetter(Cartas.Sobre::carta),
            Codec.STRING.optionalFieldOf("npc", "").forGetter(Cartas.Sobre::npc),
            Codec.INT.optionalFieldOf("dias", 0).forGetter(Cartas.Sobre::dias),
            MemoriaGuardada.INSTANTE.fieldOf("enviada").forGetter(Cartas.Sobre::enviada),
            Codec.BOOL.optionalFieldOf("avisada", false).forGetter(Cartas.Sobre::avisada),
            Codec.BOOL.optionalFieldOf("leida", false).forGetter(Cartas.Sobre::leida)).apply(campos, Cartas.Sobre::new));

    public static final Codec<Cartas> CODEC = SOBRE.listOf().xmap(Cartas::new, Cartas::todas);

    private CartasGuardadas() {
    }
}
