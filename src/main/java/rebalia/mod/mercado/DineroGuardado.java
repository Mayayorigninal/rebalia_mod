package rebalia.mod.mercado;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import rebalia.mod.RebaliaMod;
import rebalia.mod.dinero.Buzon;
import rebalia.mod.dinero.Cuenta;
import rebalia.mod.dinero.Existencias;
import rebalia.mod.dinero.Giro;
import rebalia.mod.dinero.Topes;

/** Cómo se escribe cada cosa del dinero en los archivos del mundo. */
public final class DineroGuardado {
    private static final Codec<Map<UUID, Long>> NUMEROS = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG);
    private static final Codec<Giro> GIRO = RecordCodecBuilder.create(campos -> campos.group(
            UUIDUtil.STRING_CODEC.fieldOf("de").forGetter(Giro::de),
            Codec.LONG.fieldOf("numero").forGetter(Giro::numero),
            UUIDUtil.STRING_CODEC.fieldOf("para").forGetter(Giro::para),
            Codec.STRING.fieldOf("quien").forGetter(Giro::quien),
            Codec.LONG.fieldOf("cantidad").forGetter(Giro::cantidad)).apply(campos, Giro::new));
    private static final Codec<Topes> TOPES = RecordCodecBuilder.create(campos -> campos.group(
            Codec.LONG.fieldOf("dia").forGetter(Topes::dia),
            Codec.LONG.fieldOf("total").forGetter(Topes::total),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).fieldOf("por_tienda").forGetter(Topes::porTienda)).apply(campos, Topes::new));

    /** En el archivo de cada jugador. */
    public static final Codec<Cuenta> CUENTA = RecordCodecBuilder.create(campos -> campos.group(
            Codec.LONG.fieldOf("saldo").forGetter(Cuenta::saldo),
            Codec.LONG.optionalFieldOf("ultimo_enviado", 0L).forGetter(Cuenta::ultimoEnviado),
            GIRO.listOf().optionalFieldOf("enviados", List.of()).forGetter(Cuenta::enviados),
            NUMEROS.optionalFieldOf("recibidos", Map.of()).forGetter(Cuenta::recibidos),
            TOPES.optionalFieldOf("hoy", new Topes()).forGetter(Cuenta::topes)).apply(campos, Cuenta::new));

    static final Codec<Buzon> BUZON = RecordCodecBuilder.create(campos -> campos.group(
            GIRO.listOf().fieldOf("pendientes").forGetter(Buzon::pendientes),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING).fieldOf("conocidos").forGetter(Buzon::conocidos),
            Codec.LONG.fieldOf("ultimo_del_servidor").forGetter(Buzon::ultimoDelServidor)).apply(campos, Buzon::new));

    private static final Codec<Map<String, Existencias.Gasto>> GASTOS = Codec.unboundedMap(Codec.STRING,
            RecordCodecBuilder.create(campos -> campos.group(
                    Codec.INT.fieldOf("usados").forGetter(Existencias.Gasto::usados),
                    Codec.LONG.fieldOf("dia").forGetter(Existencias.Gasto::dia)).apply(campos, Existencias.Gasto::new)));

    private DineroGuardado() {
    }

    /**
     * Lo que queda en las tiendas. Se guarda con el mundo y no con cada jugador: si el servidor se cae, pueden no
     * coincidir por unas cuantas piezas, pero el dinero no cambia.
     */
    static Existencias existencias(MinecraftServer servidor) {
        var fabrica = new SavedData.Factory<>(() -> new EnElMundo(Map.of()), (etiqueta, registros) ->
                new EnElMundo(GASTOS.parse(NbtOps.INSTANCE, etiqueta.get(EnElMundo.DENTRO)).getOrThrow()));
        return servidor.overworld().getDataStorage().computeIfAbsent(fabrica, RebaliaMod.ID + "_existencias").existencias;
    }

    private static final class EnElMundo extends SavedData {
        private static final String DENTRO = "gastos";
        private final Existencias existencias;

        private EnElMundo(Map<String, Existencias.Gasto> gastos) {
            existencias = new Existencias(gastos, this::setDirty);
        }

        @Override
        public CompoundTag save(CompoundTag etiqueta, HolderLookup.Provider registros) {
            etiqueta.put(DENTRO, GASTOS.encodeStart(NbtOps.INSTANCE, existencias.gastos()).getOrThrow());
            return etiqueta;
        }
    }
}
