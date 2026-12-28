package rebalia.mod.poblacion;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Posicion;
import rebalia.mod.datos.Vida;
import rebalia.mod.editor.MesaDeRelevos;

/** Los NPCs que murieron y cuyo lugar todavía no ocupa nadie. Es lo único de ellos que se guarda en el mundo. */
public final class Difuntos extends SavedData {
    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final int UN_DIA = 24000;
    private static final double SE_ENTERAN = 48;
    private static final String DENTRO = "difuntos";

    /**
     * @param nombre  el que tenía; el archivo puede decir otro después
     * @param hora    la del mundo al morir
     * @param ticks   los del mundo al morir, por si el reloj está detenido
     */
    public record Difunto(String nombre, String causa, long hora, long ticks) {
        private static final Codec<Difunto> CODEC = RecordCodecBuilder.create(campos -> campos.group(
                Codec.STRING.fieldOf("nombre").forGetter(Difunto::nombre), Codec.STRING.fieldOf("causa").forGetter(Difunto::causa),
                Codec.LONG.fieldOf("hora").forGetter(Difunto::hora), Codec.LONG.fieldOf("ticks").forGetter(Difunto::ticks))
                .apply(campos, Difunto::new));

        /** Cuántos amaneceres han pasado. */
        long dias(ServerLevel mundo) {
            return Math.max(Math.floorDiv(mundo.getDayTime(), UN_DIA) - Math.floorDiv(hora, UN_DIA), (mundo.getGameTime() - ticks) / UN_DIA);
        }
    }

    private static final Codec<Map<String, Difunto>> TODOS = Codec.unboundedMap(Codec.STRING, Difunto.CODEC);

    private final Map<String, Difunto> difuntos;
    /** Para quienes ya se está buscando a alguien. */
    private final Set<String> enTramite = new HashSet<>();

    private Difuntos(Map<String, Difunto> difuntos) {
        this.difuntos = new HashMap<>(difuntos);
    }

    static Difuntos de(MinecraftServer servidor) {
        var fabrica = new SavedData.Factory<>(() -> new Difuntos(Map.of()), (etiqueta, registros) ->
                new Difuntos(TODOS.parse(NbtOps.INSTANCE, etiqueta.get(DENTRO)).getOrThrow()));
        return servidor.overworld().getDataStorage().computeIfAbsent(fabrica, RebaliaMod.ID + "_difuntos");
    }

    @Override
    public CompoundTag save(CompoundTag etiqueta, HolderLookup.Provider registros) {
        etiqueta.put(DENTRO, TODOS.encodeStart(NbtOps.INSTANCE, difuntos).getOrThrow());
        return etiqueta;
    }

    public Map<String, Difunto> todos() {
        return Map.copyOf(difuntos);
    }

    public boolean tiene(String id) {
        return difuntos.containsKey(id);
    }

    /** Acaba de morir, y así se cuenta. */
    public void anotar(Vecino vecino, Component causa) {
        ServerLevel mundo = vecino.poblacion().servidor().overworld();
        difuntos.put(vecino.ficha().id(), new Difunto(vecino.ficha().nombre(), causa.getString(), mundo.getDayTime(), mundo.getGameTime()));
        setDirty();
        REGISTRO.info("Murió {} ({}): {}", vecino.ficha().nombre(), vecino.ficha().id(), causa.getString());
        if (Ajustes.AVISAR_MUERTES.get()) {
            ServerLevel nivel = vecino.poblacion().nivel(vecino);
            var donde = vecino.cuerpo() != null ? new Posicion().poner(vecino.cuerpo().getX(), vecino.cuerpo().getY(), vecino.cuerpo().getZ(), 0)
                    : vecino.dondeLeToca(Poblacion.hora(nivel), Poblacion.ritmo(nivel));
            nivel.getPlayers(jugador -> jugador.distanceToSqr(donde.x, donde.y, donde.z) < SE_ENTERAN * SE_ENTERAN)
                    .forEach(jugador -> jugador.sendSystemMessage(causa));
        }
    }

    /** Regresa la misma persona. Devuelve false si no estaba muerta. */
    public boolean revivir(Vecino vecino) {
        if (difuntos.remove(vecino.ficha().id()) == null) {
            return false;
        }
        setDirty();
        Mentes mentes = vecino.poblacion().mentes();
        mentes.releva(vecino);
        mentes.pueblo().falta(mentes.pueblo().personaDe(vecino.ficha().id()), false);
        vecino.ponerVida(Float.MAX_VALUE);
        return true;
    }

    /** Trae a quienes ya les toca. */
    void revisar(Poblacion poblacion) {
        if (difuntos.isEmpty()) {
            return;
        }
        ServerLevel mundo = poblacion.servidor().overworld();
        for (String id : List.copyOf(difuntos.keySet())) {
            Vecino vecino = poblacion.vecino(id);
            if (vecino == null) {
                // Borraron su archivo.
                difuntos.remove(id);
                setDirty();
                continue;
            }
            Vida.AlMorir despues = vecino.ficha().vida().alMorir();
            if (despues == Vida.AlMorir.NADIE || vecino.cuerpo() != null || enTramite.contains(id)
                    || difuntos.get(id).dias(mundo) < Ajustes.DIAS_SIN_REEMPLAZO.get()) {
                continue;
            }
            if (despues == Vida.AlMorir.VUELVE) {
                revivir(vecino);
            } else {
                reemplazar(vecino);
            }
        }
    }

    /** Busca a otra persona para ese lugar. Llega en cuanto queda escrita en su archivo. */
    public void reemplazar(Vecino vecino) {
        String id = vecino.ficha().id();
        if (!tiene(id) || !enTramite.add(id)) {
            return;
        }
        MesaDeRelevos.buscar(vecino, () -> {
            enTramite.remove(id);
            revivir(vecino);
        });
    }
}
