package rebalia.mod.mercado;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.slf4j.Logger;
import rebalia.mod.Ajustes;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Problema;
import rebalia.mod.dialogo.Escrito;
import rebalia.mod.dialogo.Menciones;
import rebalia.mod.dialogo.RevisionDeDialogos;
import rebalia.mod.dinero.Renglon;
import rebalia.mod.dinero.Tienda;

/** Lo del dinero que depende de las recetas de los mods y de los ajustes, así que se revisa con el servidor abierto. */
public final class RevisionDelMercado {
    private static final Logger REGISTRO = LogUtils.getLogger();
    /** Diferencias más chicas que esto son del redondeo. */
    private static final double NADA = 1e-6;
    /** Cuántos pasos de fabricación seguidos se siguen, por si las recetas dan vueltas. */
    private static final int VUELTAS = 30;

    /** Lo menos que cuesta conseguir algo pagando, y con qué receta. Null si se compra ya hecho. */
    private record Costo(double cada, ResourceLocation receta) {
    }

    /** @param salen cuántos da la receta */
    private record Receta(ResourceLocation id, List<Item[]> lleva, Item sale, int salen) {
    }

    private RevisionDelMercado() {
    }

    public static List<Problema> avisos(Datos datos, MinecraftServer servidor) {
        List<Problema> avisos = new ArrayList<>(pagosQueNuncaSeHacen(datos));
        Collection<Tienda> tiendas = datos.tiendas().values();
        if (tiendas.stream().allMatch(una -> una.compra().isEmpty()) || tiendas.stream().allMatch(una -> una.vende().isEmpty())) {
            return avisos;
        }
        Map<Item, Costo> costos = costos(tiendas, servidor);
        for (Tienda tienda : tiendas) {
            for (Renglon compra : tienda.compra()) {
                Costo costo = costos.get(objeto(compra));
                // Lo que se compra ya hecho lo avisa RevisionDeTiendas. Lo que sale de una receta no trae nombre ni encantos.
                if (costo == null || costo.receta() == null || !compra.cualquiera() && compra.objeto().contains("[")) {
                    continue;
                }
                double paga = (double) compra.precio() / compra.cantidad();
                if (paga > costo.cada() + NADA) {
                    avisos.add(new Problema(tienda.archivo(), compra.linea(), "se puede fabricar «" + compra.id()
                            + "» con cosas que venden los NPCs, por " + redondo(costo.cada()) + " cada uno, y aquí se paga a "
                            + redondo(paga) + ". Quien lo haga sacará dinero de la nada. La última receta es «" + costo.receta()
                            + "»: baja lo que se paga o sube el precio de lo que lleva", false));
                }
            }
        }
        return avisos;
    }

    private static List<Problema> pagosQueNuncaSeHacen(Datos datos) {
        long tope = Ajustes.TOPE_TOTAL.get() == 0 ? Long.MAX_VALUE : Ajustes.TOPE_TOTAL.get();
        long porTienda = Ajustes.TOPE_POR_TIENDA.get() == 0 ? Long.MAX_VALUE : Ajustes.TOPE_POR_TIENDA.get();
        // Un NPC cuya tienda tiene más tope también puede pagar más hablando.
        long mayor = Math.min(tope, Math.max(porTienda, datos.tiendas().values().stream().filter(una -> una.tope() != null)
                .mapToLong(una -> una.tope() == 0 ? Long.MAX_VALUE : una.tope()).max().orElse(0)));
        List<Problema> avisos = new ArrayList<>();
        for (Escrito escrito : RevisionDeDialogos.escritos(datos)) {
            escrito.menciones().de(Menciones.Tipo.PAGO).filter(pago -> Long.parseLong(pago.nombre()) > mayor)
                    .forEach(pago -> avisos.add(new Problema(escrito.archivo(), pago.linea(), "«pagar: " + pago.nombre()
                            + "» nunca se va a poder: lo más que un NPC le paga a alguien por día es " + mayor + ". Si es un premio "
                            + "de una sola vez, agrégale «sin_tope: sí»; si no, sube el tope en ajustes.toml", false)));
        }
        return avisos;
    }

    private static Item objeto(Renglon renglon) {
        ResourceLocation id = ResourceLocation.tryParse(renglon.id());
        return id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
    }

    /** Lo menos que cuesta cada cosa que se compra o que se fabrica solo con cosas compradas. */
    private static Map<Item, Costo> costos(Collection<Tienda> tiendas, MinecraftServer servidor) {
        Map<Item, Costo> costos = new HashMap<>();
        tiendas.stream().flatMap(una -> una.vende().stream()).filter(uno -> objeto(uno) != Items.AIR).forEach(vende ->
                costos.merge(objeto(vende), new Costo((double) vende.precio() / vende.cantidad(), null),
                        (a, b) -> a.cada() <= b.cada() ? a : b));
        List<Receta> recetas = recetas(servidor);
        for (int vuelta = 0; vuelta < VUELTAS; vuelta++) {
            boolean cambio = false;
            for (Receta receta : recetas) {
                double cada = cuesta(receta, costos) / receta.salen();
                Costo antes = costos.get(receta.sale());
                if (cada < (antes == null ? Double.MAX_VALUE : antes.cada() - NADA)) {
                    costos.put(receta.sale(), new Costo(cada, receta.id()));
                    cambio = true;
                }
            }
            if (!cambio) {
                break;
            }
        }
        return costos;
    }

    private static double cuesta(Receta receta, Map<Item, Costo> costos) {
        double suma = 0;
        for (Item[] opciones : receta.lleva()) {
            double menor = Double.POSITIVE_INFINITY;
            for (Item opcion : opciones) {
                Costo costo = costos.get(opcion);
                menor = costo == null ? menor : Math.min(menor, costo.cada());
            }
            suma += menor;
            if (suma == Double.POSITIVE_INFINITY) {
                break;
            }
        }
        return suma;
    }

    /** Las de todos los mods. Las que no dicen lo que llevan, como teñir armadura, no se pueden revisar. */
    private static List<Receta> recetas(MinecraftServer servidor) {
        HolderLookup.Provider registros = servidor.registryAccess();
        List<Receta> recetas = new ArrayList<>();
        for (RecipeHolder<?> una : servidor.getRecipeManager().getRecipes()) {
            try {
                ItemStack sale = una.value().getResultItem(registros);
                List<Item[]> lleva = new ArrayList<>();
                for (Ingredient ingrediente : una.value().getIngredients()) {
                    if (ingrediente != Ingredient.EMPTY) {
                        lleva.add(Arrays.stream(ingrediente.getItems()).map(ItemStack::getItem).distinct().toArray(Item[]::new));
                    }
                }
                if (sale != null && !sale.isEmpty() && !lleva.isEmpty()) {
                    recetas.add(new Receta(una.id(), lleva, sale.getItem(), sale.getCount()));
                }
            } catch (RuntimeException error) {
                // Una receta de otro mod que no se deja leer no debe impedir que se carguen los NPCs.
                REGISTRO.debug("No se pudo leer la receta {}", una.id(), error);
            }
        }
        return recetas;
    }

    private static String redondo(double cantidad) {
        return cantidad == Math.rint(cantidad) ? Dinero.numero((long) cantidad) : String.format(Locale.ROOT, "%,.2f", cantidad);
    }
}
