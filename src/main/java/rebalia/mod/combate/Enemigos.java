package rebalia.mod.combate;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import rebalia.mod.Ajustes;
import rebalia.mod.charla.ContextoDelJuego;
import rebalia.mod.datos.Combate;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.poblacion.Vecino;

/** A quién hay que temerle y a quién ataca cada NPC. */
final class Enemigos {
    private Enemigos() {
    }

    /** Un jugador u otro vecino: de ellos se guarda rencor, de un zombi solo se guarda el susto. */
    static boolean esPersona(LivingEntity quien) {
        return quien instanceof ServerPlayer || quien instanceof NpcEntity;
    }

    /** Un monstruo de los que atacan sin motivo, o cualquier criatura que ya persiga a un NPC. */
    static boolean esPeligro(Mob criatura) {
        if (criatura.getTarget() instanceof NpcEntity) {
            return true;
        }
        // Un enderman o un piglin zombi no le hace nada a quien no se mete con él.
        return criatura instanceof Enemy && !(criatura instanceof NeutralMob && criatura.getTarget() == null);
    }

    /** Si alguien con «ataca: [monstruos]» se lanza contra esa criatura. */
    static boolean seProvoca(Mob criatura) {
        return !Ajustes.NUNCA_ATACAN.get().contains(BuiltInRegistries.ENTITY_TYPE.getKey(criatura.getType()).toString());
    }

    static boolean loAtaca(Combate combate, Mob criatura, boolean peligro) {
        for (String cual : combate.ataca()) {
            if (cual.equals(Combate.MONSTRUOS) ? peligro && seProvoca(criatura) : es(criatura, cual)) {
                return true;
            }
        }
        return false;
    }

    static boolean loAtaca(Vecino vecino, ServerPlayer jugador) {
        Combate combate = vecino.ficha().combate();
        return combate.ataca().contains(Combate.JUGADORES) && jugador.canBeSeenAsEnemy()
                && combate.si().seCumple(new ContextoDelJuego(jugador, vecino));
    }

    /** Si algún NPC ataca por su nombre a esa criatura. */
    static boolean laNombran(List<String> nombres, LivingEntity criatura) {
        return nombres.stream().anyMatch(cual -> es(criatura, cual));
    }

    static boolean esNombre(String cual) {
        return !cual.equals(Combate.MONSTRUOS) && !cual.equals(Combate.JUGADORES);
    }

    private static boolean es(LivingEntity criatura, String cual) {
        if (!esNombre(cual)) {
            return false;
        }
        if (cual.startsWith("#")) {
            return criatura.getType().is(TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(cual.substring(1))));
        }
        return BuiltInRegistries.ENTITY_TYPE.getKey(criatura.getType()).toString().equals(cual);
    }
}
