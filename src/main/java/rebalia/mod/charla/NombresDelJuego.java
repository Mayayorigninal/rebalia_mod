package rebalia.mod.charla;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Problema;
import rebalia.mod.dialogo.Escrito;
import rebalia.mod.dialogo.Menciones;
import rebalia.mod.dialogo.RevisionDeDialogos;

/** Busca objetos, sonidos, logros y comandos que no existen. Depende de los mods instalados en el servidor. */
public final class NombresDelJuego {
    private NombresDelJuego() {
    }

    public static List<Problema> avisos(Datos datos, MinecraftServer servidor) {
        List<Problema> avisos = new ArrayList<>();
        for (Escrito dialogo : RevisionDeDialogos.escritos(datos)) {
            revisar(avisos, dialogo, Menciones.Tipo.OBJETO, nombre ->
                    Objetos.leer(nombre, servidor.registryAccess()) != null ? null : "no existe el objeto «" + nombre + "»");
            revisar(avisos, dialogo, Menciones.Tipo.ETIQUETA_DE_OBJETO, nombre -> {
                ResourceLocation id = ResourceLocation.tryParse(nombre);
                return id != null && BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, id)).isPresent() ? null
                        : "no existe la etiqueta de objetos «#" + nombre + "»";
            });
            revisar(avisos, dialogo, Menciones.Tipo.CRIATURA, nombre ->
                    EntityType.byString(nombre).isPresent() ? null : "no existe la criatura «" + nombre + "»");
            revisar(avisos, dialogo, Menciones.Tipo.ETIQUETA_DE_CRIATURA, nombre -> {
                ResourceLocation id = ResourceLocation.tryParse(nombre);
                return id != null && BuiltInRegistries.ENTITY_TYPE.getTag(TagKey.create(Registries.ENTITY_TYPE, id)).isPresent() ? null
                        : "no existe la etiqueta de criaturas «#" + nombre + "»";
            });
            revisar(avisos, dialogo, Menciones.Tipo.SONIDO, nombre -> {
                ResourceLocation id = ResourceLocation.tryParse(nombre);
                return id != null && BuiltInRegistries.SOUND_EVENT.containsKey(id) ? null : "no conozco el sonido «" + nombre
                        + "». Si viene de un paquete de recursos, ignora este aviso";
            });
            revisar(avisos, dialogo, Menciones.Tipo.LOGRO, nombre -> {
                ResourceLocation id = ResourceLocation.tryParse(nombre);
                return id != null && servidor.getAdvancements().get(id) != null ? null : "no existe el logro «" + nombre + "»";
            });
            revisar(avisos, dialogo, Menciones.Tipo.COMANDO, comando -> {
                String problema = LimiteDeComandos.revisar(servidor, comando.replaceFirst("^/", ""));
                return problema == null ? null : "el comando «" + comando + "» no va a funcionar: " + problema;
            });
        }
        return avisos;
    }

    private static void revisar(List<Problema> avisos, Escrito dialogo, Menciones.Tipo tipo, Function<String, String> queTieneDeMalo) {
        dialogo.menciones().de(tipo).forEach(mencion -> {
            String mensaje = queTieneDeMalo.apply(mencion.nombre());
            if (mensaje != null) {
                avisos.add(new Problema(dialogo.archivo(), mencion.linea(), mensaje, false));
            }
        });
    }
}
