package rebalia.mod.combate;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import rebalia.mod.RebaliaMod;

/** Le cuenta a {@link Vigilancia} lo que pasa en el mundo y podría asustar a alguien. */
public final class Oidos {
    private Oidos() {
    }

    public static void registrar(IEventBus juego) {
        juego.addListener(Oidos::alExplotar);
        juego.addListener(Oidos::alAparecer);
        juego.addListener((LivingDeathEvent evento) -> perdonar(evento.getEntity()));
        juego.addListener((PlayerEvent.PlayerLoggedOutEvent evento) -> perdonar(evento.getEntity()));
    }

    private static void alExplotar(ExplosionEvent.Detonate evento) {
        if (evento.getLevel() instanceof ServerLevel nivel && RebaliaMod.vigilancia() != null) {
            RebaliaMod.vigilancia().explosion(nivel, evento.getExplosion().center());
        }
    }

    /** Las balas de otros mods también son proyectiles, así que no hace falta conocer esos mods. */
    private static void alAparecer(EntityJoinLevelEvent evento) {
        if (!evento.loadedFromDisk() && evento.getEntity() instanceof Projectile tiro && evento.getLevel() instanceof ServerLevel nivel
                && RebaliaMod.vigilancia() != null && tiro.getOwner() instanceof ServerPlayer
                && !(tiro instanceof ThrowableProjectile || tiro instanceof FishingHook || tiro instanceof FireworkRocketEntity)) {
            RebaliaMod.vigilancia().disparo(nivel, tiro.position(), !(tiro instanceof AbstractArrow));
        }
    }

    private static void perdonar(Entity quien) {
        if (quien instanceof ServerPlayer jugador && RebaliaMod.vigilancia() != null) {
            RebaliaMod.vigilancia().perdonar(jugador);
        }
    }
}
