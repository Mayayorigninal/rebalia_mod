package rebalia.mod.cliente;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Compositor;

/**
 * Guarda a los NPCs ya vestidos en el {@link Atlas}. Vestir a uno se hace en otro hilo, así que el juego
 * no se traba al llegar a un pueblo: cada quien aparece en cuanto está listo, un par de cuadros después.
 */
final class Guardarropa {
    private static final int SUBIDAS_POR_CUADRO = 8;

    /** Un NPC vestido: en qué parte del atlas está y qué capas de afuera tiene. */
    static final class Vestido {
        private final int celda;
        private final TextureAtlasSprite recorte;
        private CompletableFuture<int[]> pintando;
        private Set<Compositor.Capa> capas = EnumSet.noneOf(Compositor.Capa.class);
        private long ultimoCuadro;

        private Vestido(int celda) {
            this.celda = celda;
            this.recorte = Atlas.recorte(celda);
        }

        TextureAtlasSprite recorte() {
            return recorte;
        }

        Set<Compositor.Capa> capas() {
            return capas;
        }
    }

    private record Clave(Apariencia apariencia, boolean ojosCerrados) {
    }

    private final Map<Clave, Vestido> vestidos = new LinkedHashMap<>(256, 0.75f, true);
    private final Deque<Integer> libres = new ArrayDeque<>();
    private Atlas atlas;
    private long cuadro;
    private int subidas;

    /** Se llama al empezar a dibujar cada cuadro. */
    void nuevoCuadro() {
        cuadro++;
        subidas = 0;
    }

    /** Olvida todo. Se usa al cambiar de paquete de recursos. */
    void vaciar() {
        vestidos.clear();
        Partes.olvidarLasDelMod();
        libres.clear();
        atlas = null;
    }

    /** Cómo se ve ese NPC, o null si todavía se está vistiendo. */
    Vestido de(Apariencia apariencia, boolean ojosCerrados) {
        if (atlas == null) {
            atlas = new Atlas();
            Minecraft.getInstance().getTextureManager().register(Atlas.LUGAR, atlas);
            for (int i = 0; i < Atlas.CELDAS; i++) {
                libres.add(i);
            }
        }
        Clave clave = new Clave(apariencia, ojosCerrados);
        Vestido vestido = vestidos.get(clave);
        if (vestido == null) {
            if (!Partes.estan(apariencia)) {
                return null;
            }
            Integer celda = celdaLibre();
            if (celda == null) {
                return null;
            }
            vestido = new Vestido(celda);
            vestido.pintando = CompletableFuture.supplyAsync(
                    () -> Compositor.componer(apariencia, ojosCerrados, Partes::dibujo), Util.backgroundExecutor());
            vestidos.put(clave, vestido);
        }
        vestido.ultimoCuadro = cuadro;
        return estaListo(vestido) ? vestido : null;
    }

    private boolean estaListo(Vestido vestido) {
        if (vestido.pintando == null) {
            return true;
        }
        if (!vestido.pintando.isDone() || subidas >= SUBIDAS_POR_CUADRO) {
            return false;
        }
        subidas++;
        int[] pixeles = vestido.pintando.join();
        vestido.pintando = null;
        atlas.subir(vestido.celda, pixeles);
        for (Compositor.Capa capa : Compositor.Capa.values()) {
            if (capa.tieneAlgo(pixeles)) {
                vestido.capas.add(capa);
            }
        }
        return true;
    }

    /** Si ya no queda lugar, desocupa la de quien lleva más tiempo sin verse. */
    private Integer celdaLibre() {
        if (!libres.isEmpty()) {
            return libres.remove();
        }
        Iterator<Vestido> masViejos = vestidos.values().iterator();
        Vestido viejo = masViejos.next();
        // Lo de este cuadro y el anterior puede estar todavía en camino a la tarjeta de video.
        if (viejo.ultimoCuadro >= cuadro - 1) {
            return null;
        }
        masViejos.remove();
        return viejo.celda;
    }
}
