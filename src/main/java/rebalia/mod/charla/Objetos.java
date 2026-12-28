package rebalia.mod.charla;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import rebalia.mod.RebaliaMod;
import rebalia.mod.dialogo.Pedido;
import rebalia.mod.mercado.Moneda;

/**
 * Los objetos de los diálogos. Se escriben como en /give, con sus componentes entre corchetes si hace falta, y
 * también como «#etiqueta» cuando solo se preguntan o se quitan.
 */
public final class Objetos {
    /** Lo que un NPC agradece de verdad. Se cambia con un paquete de datos. */
    static final TagKey<Item> BUEN_REGALO = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "buen_regalo"));

    private Objetos() {
    }

    /** Null si no existe o está mal escrito. */
    public static ItemStack leer(String texto, HolderLookup.Provider registros) {
        try {
            var lector = new StringReader(texto);
            var leido = new ItemParser(registros).parse(lector);
            return lector.canRead() ? null : new ItemStack(leido.item(), 1, leido.components());
        } catch (CommandSyntaxException error) {
            return null;
        }
    }

    /** Las monedas no se regalan, porque no quedarían en el registro, ni una caja con cosas adentro, que se perderían. */
    static boolean seRegala(ItemStack objeto) {
        return !objeto.isEmpty() && !(objeto.getItem() instanceof Moneda) && !objeto.has(DataComponents.CONTAINER)
                && !objeto.has(DataComponents.BUNDLE_CONTENTS);
    }

    private static TagKey<Item> etiqueta(String texto) {
        ResourceLocation id = ResourceLocation.tryParse(texto.substring(1));
        return id == null ? null : TagKey.create(Registries.ITEM, id);
    }

    static Component nombre(String texto, HolderLookup.Provider registros) {
        if (texto.startsWith("#")) {
            TagKey<Item> etiqueta = etiqueta(texto);
            return etiqueta == null ? Component.literal(texto)
                    : Component.translatableWithFallback(Tags.getTagTranslationKey(etiqueta), texto);
        }
        ItemStack objeto = leer(texto, registros);
        return objeto == null ? Component.literal(texto) : objeto.getHoverName();
    }

    /** Si pide componentes, como un nombre, el objeto debe tener esos mismos; los demás no importan. */
    private static Predicate<ItemStack> filtro(String texto, HolderLookup.Provider registros) {
        if (texto.startsWith("#")) {
            TagKey<Item> etiqueta = etiqueta(texto);
            return etiqueta == null ? objeto -> false : objeto -> objeto.is(etiqueta);
        }
        ItemStack pedido = leer(texto, registros);
        if (pedido == null) {
            return objeto -> false;
        }
        var componentes = pedido.getComponentsPatch().entrySet();
        return objeto -> objeto.is(pedido.getItem()) && componentes.stream()
                .allMatch(uno -> uno.getValue().orElse(null) instanceof Object valor
                        ? valor.equals(objeto.get(uno.getKey())) : !objeto.has(uno.getKey()));
    }

    static boolean es(ItemStack objeto, String texto, HolderLookup.Provider registros) {
        return filtro(texto, registros).test(objeto);
    }

    /** Lo que lleva encima, sin contar la armadura puesta. Al final, lo que tiene nombre, encantos o desgaste. */
    private static List<ItemStack> mochila(ServerPlayer jugador) {
        List<ItemStack> todo = new ArrayList<>(jugador.getInventory().items);
        todo.addAll(jugador.getInventory().offhand);
        todo.removeIf(ItemStack::isEmpty);
        todo.sort((a, b) -> Boolean.compare(!a.isComponentsPatchEmpty(), !b.isComponentsPatchEmpty()));
        return todo;
    }

    static int cuantos(ServerPlayer jugador, String texto) {
        Predicate<ItemStack> filtro = filtro(texto, jugador.registryAccess());
        return mochila(jugador).stream().filter(filtro).mapToInt(ItemStack::getCount).sum();
    }

    /** El primer pedido que no alcanza a entregar después de entregar los anteriores, o null. */
    static Pedido leFalta(ServerPlayer jugador, List<Pedido> pedidos) {
        List<ItemStack> copia = mochila(jugador).stream().map(ItemStack::copy).toList();
        for (Pedido pedido : pedidos) {
            if (!tomar(copia, filtro(pedido.objeto(), jugador.registryAccess()), pedido.cantidad())) {
                return pedido;
            }
        }
        return null;
    }

    static void quitar(ServerPlayer jugador, String texto, int cantidad) {
        tomar(mochila(jugador), filtro(texto, jugador.registryAccess()), cantidad);
        jugador.getInventory().setChanged();
    }

    /** Devuelve false si no había tantos. */
    private static boolean tomar(List<ItemStack> de, Predicate<ItemStack> filtro, int cantidad) {
        int faltan = cantidad;
        for (ItemStack objeto : de) {
            if (faltan > 0 && filtro.test(objeto)) {
                int toma = Math.min(faltan, objeto.getCount());
                objeto.shrink(toma);
                faltan -= toma;
            }
        }
        return faltan == 0;
    }

    /** Lo que no quepa cae a sus pies. Devuelve false si el objeto no existe. */
    static boolean dar(ServerPlayer jugador, String texto, int cantidad) {
        ItemStack objeto = leer(texto, jugador.registryAccess());
        if (objeto == null) {
            return false;
        }
        for (int faltan = cantidad; faltan > 0; faltan -= objeto.getMaxStackSize()) {
            ItemHandlerHelper.giveItemToPlayer(jugador, objeto.copyWithCount(Math.min(faltan, objeto.getMaxStackSize())));
        }
        return true;
    }
}
