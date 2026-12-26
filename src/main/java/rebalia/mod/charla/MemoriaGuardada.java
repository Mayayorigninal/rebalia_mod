package rebalia.mod.charla;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import rebalia.mod.RebaliaMod;
import rebalia.mod.dialogo.Instante;
import rebalia.mod.dialogo.Memoria;
import rebalia.mod.dialogo.Recuerdo;

/**
 * Cómo se guarda lo que recuerdan los NPCs. Lo de cada jugador va en su propio archivo, junto a su inventario: si el
 * servidor se cae, vuelven los dos al mismo momento y nadie se queda con un premio que el NPC olvidó. Lo que es igual
 * para todos va en el mundo.
 */
public final class MemoriaGuardada extends SavedData {
    static final Codec<Instante> INSTANTE = RecordCodecBuilder.create(campos -> campos.group(
            Codec.LONG.fieldOf("hora").forGetter(Instante::hora), Codec.LONG.fieldOf("ticks").forGetter(Instante::ticks),
            Codec.LONG.fieldOf("real").forGetter(Instante::real)).apply(campos, Instante::new));
    private static final Codec<Recuerdo> RECUERDO = RecordCodecBuilder.create(campos -> campos.group(
            Codec.LONG.fieldOf("valor").forGetter(Recuerdo::valor),
            Codec.LONG.fieldOf("hora").forGetter(recuerdo -> recuerdo.cuando().hora()),
            Codec.LONG.fieldOf("ticks").forGetter(recuerdo -> recuerdo.cuando().ticks()),
            Codec.LONG.fieldOf("real").forGetter(recuerdo -> recuerdo.cuando().real())
    ).apply(campos, (valor, hora, ticks, real) -> new Recuerdo(valor, new Instante(hora, ticks, real))));
    private static final Codec<Map<String, Recuerdo>> TODO = Codec.unboundedMap(Codec.STRING, RECUERDO);

    public static final Codec<Memoria> DE_UN_JUGADOR =
            TODO.xmap(guardado -> new Memoria(guardado, () -> { }), Memoria::todo);

    private static final String ARCHIVO = RebaliaMod.ID + "_memoria";
    private static final String DENTRO = "recuerdos";

    private final Memoria memoria;

    private MemoriaGuardada(Map<String, Recuerdo> guardado) {
        memoria = new Memoria(guardado, this::setDirty);
    }

    public static Memoria deTodos(MinecraftServer servidor) {
        var fabrica = new SavedData.Factory<>(() -> new MemoriaGuardada(Map.of()), (etiqueta, registros) ->
                new MemoriaGuardada(TODO.parse(NbtOps.INSTANCE, etiqueta.get(DENTRO)).getOrThrow()));
        return servidor.overworld().getDataStorage().computeIfAbsent(fabrica, ARCHIVO).memoria;
    }

    public static Instante ahora(MinecraftServer servidor) {
        ServerLevel mundo = servidor.overworld();
        return new Instante(mundo.getDayTime(), mundo.getGameTime(), System.currentTimeMillis());
    }

    @Override
    public CompoundTag save(CompoundTag etiqueta, HolderLookup.Provider registros) {
        etiqueta.put(DENTRO, TODO.encodeStart(NbtOps.INSTANCE, memoria.todo()).getOrThrow());
        return etiqueta;
    }
}
