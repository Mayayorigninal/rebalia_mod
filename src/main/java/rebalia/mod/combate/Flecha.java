package rebalia.mod.combate;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import rebalia.mod.entidad.NpcEntity;

/** La flecha de un NPC. Pasa junto a vecinos y jugadores sin tocarlos: solo le da a su blanco o a otro peligro. */
final class Flecha extends Arrow {
    private final Entity blanco;

    Flecha(NpcEntity quien, Entity blanco) {
        super(quien.level(), quien, new ItemStack(Items.ARROW), quien.getMainHandItem().copy());
        this.blanco = blanco;
        pickup = Pickup.DISALLOWED;
    }

    @Override
    protected boolean canHitEntity(Entity otro) {
        return super.canHitEntity(otro) && (otro == blanco || otro instanceof Mob criatura && !(otro instanceof NpcEntity)
                && Enemigos.esPeligro(criatura));
    }
}
