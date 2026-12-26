package rebalia.mod.entidad;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import rebalia.mod.charla.Objetos;
import rebalia.mod.datos.Combate;
import rebalia.mod.datos.Ficha;

/** Lo que un NPC lleva en las manos y puesto. Todo es de adorno o para pelear: nada termina en el inventario de nadie. */
final class Equipo {
    private final NpcEntity npc;

    Equipo(NpcEntity npc) {
        this.npc = npc;
        for (EquipmentSlot parte : EquipmentSlot.values()) {
            npc.setDropChance(parte, 0);
        }
    }

    /** En la mano, escrito como en /give. Con null o «nada», la deja vacía. */
    void tomar(String objeto) {
        ItemStack leido = objeto == null || objeto.equals(Ficha.NADA) ? null : Objetos.leer(objeto, npc.registryAccess());
        poner(EquipmentSlot.MAINHAND, leido == null ? ItemStack.EMPTY : leido);
    }

    /** Su armadura y su escudo. */
    void vestir(Combate combate, boolean puesta) {
        Map<EquipmentSlot, ItemStack> suyo = new EnumMap<>(EquipmentSlot.class);
        if (puesta && combate != null) {
            for (String pieza : combate.armadura()) {
                ItemStack objeto = Objetos.leer(pieza, npc.registryAccess());
                if (objeto != null) {
                    suyo.put(npc.getEquipmentSlotForItem(objeto), objeto);
                }
            }
            if (combate.escudo()) {
                suyo.put(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            }
        }
        for (EquipmentSlot parte : EquipmentSlot.values()) {
            if (parte != EquipmentSlot.MAINHAND) {
                poner(parte, suyo.getOrDefault(parte, ItemStack.EMPTY));
            }
        }
    }

    private void poner(EquipmentSlot parte, ItemStack objeto) {
        if (!ItemStack.isSameItemSameComponents(npc.getItemBySlot(parte), objeto)) {
            npc.setItemSlot(parte, objeto);
            // Lo que lleva se anuncia a los jugadores dentro del tick completo.
            npc.pedirTicksCompletos(1);
        }
    }
}
