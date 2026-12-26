package rebalia.mod.cliente;

import java.util.List;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import rebalia.mod.entidad.Gesto;
import rebalia.mod.entidad.NpcEntity;

/**
 * Lo que suena y salta cuando alguien trabaja: el golpe en el yunque, la harina, el polvo de la escoba. Lo hace cada
 * computadora con quien tiene cerca, en los segundos que dice la animación, sin que el servidor mande nada.
 */
final class Talleres {
    private static final double ALCANCE = 16;
    private static final int PARTICULAS = 4;

    private Talleres() {
    }

    static void tick(List<NpcEntity> npcs, Entity camara, Animaciones animaciones) {
        for (NpcEntity npc : npcs) {
            if (!npc.isRemoved() && npc.presencia().gesto() == Gesto.TRABAJAR && npc.distanceToSqr(camara) < ALCANCE * ALCANCE) {
                Animacion animacion = animaciones.de(Gesto.TRABAJAR, npc.faena(), true);
                if (animacion != null) {
                    float ahora = npc.presencia().segundos(npc.tickCount);
                    animacion.entre(ahora - 0.05f, ahora, suceso -> hacer(npc, suceso));
                }
            }
        }
    }

    private static void hacer(NpcEntity npc, Animacion.Suceso suceso) {
        double volumen = AjustesDelCliente.VOLUMEN_DEL_TRABAJO.get() / 100.0;
        ResourceLocation id = ResourceLocation.tryParse(suceso.que());
        if (suceso.suena()) {
            var sonido = id == null || volumen == 0 ? null : BuiltInRegistries.SOUND_EVENT.getOptional(id).orElse(null);
            if (sonido != null) {
                // Cada golpe un poco distinto, como los de Minecraft.
                float tono = 0.9f + npc.getRandom().nextFloat() * 0.25f;
                npc.level().playLocalSound(npc.getX(), npc.getY() + 1, npc.getZ(), sonido, SoundSource.NEUTRAL,
                        (float) (volumen * suceso.fuerza()), tono, false);
            }
            return;
        }
        // Las que piden más datos, como un bloque roto, no se pueden escribir solo con su nombre.
        if (id != null && BuiltInRegistries.PARTICLE_TYPE.get(id) instanceof ParticleOptions particula) {
            float giro = npc.yBodyRot * Mth.DEG_TO_RAD;
            float estatura = npc.apariencia().estatura();
            double x = npc.getX() - Mth.sin(giro) * suceso.adelante() * estatura;
            double z = npc.getZ() + Mth.cos(giro) * suceso.adelante() * estatura;
            for (int i = 0; i < PARTICULAS; i++) {
                npc.level().addParticle(particula, x + npc.getRandom().nextGaussian() * 0.08, npc.getY() + suceso.altura() * estatura,
                        z + npc.getRandom().nextGaussian() * 0.08, npc.getRandom().nextGaussian() * suceso.fuerza() * 0.1,
                        suceso.fuerza() * 0.1, npc.getRandom().nextGaussian() * suceso.fuerza() * 0.1);
            }
        }
    }
}
